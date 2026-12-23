(ns kmet-skill-patch.skills
  "Puts patched skills in the place of the originals in kmet's skill registry.

   kmet has no event for a skill load. /skill:name expands the :body in the
   registry, and the model reads the file at :location with any tool it likes.
   So a patched copy takes the original's name, with a patched :body and a
   :location that is a patched file of our own. /reload empties the registry
   after extensions load, so `sync!` runs before each use rather than once."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kmet-skill-patch.copies :as copies]
            [kmet-skill-patch.patch :as patch]
            [kmet.app.config :as cfg]
            [kmet.app.registry :as registry]
            [kmet.app.yaml :as yaml]))

(def ^:private tag :kmet/skill)
(def ^:private owner [:app :extensions "skill-patch"])

;; {skill name → {:from original location, :to our copy's}} for every skill this
;; process ever patched: a prompt built earlier may name either.
(defonce ^:private locations (atom {}))

(defn patch-dirs
  "Where patches are looked up: the user's directory, then the project's."
  []
  (distinct [(str (fs/path (cfg/get-agent-dir) "skill-patches"))
             (str (fs/path (fs/cwd) ".kmet" "skill-patches"))]))

(defn- package-of
  "The package a skill came from: the directory that holds its skills/ — or the
   extension that registered it."
  [{:keys [file-path extension]}]
  (or extension
      (some->> file-path
               fs/path
               (iterate fs/parent)
               (take-while some?)
               (some #(when (= "skills" (fs/file-name %)) (fs/file-name (fs/parent %)))))))

(defn- patch-files
  "SKILL's patch files. None when its name or package is no plain path segment,
   so `copy-path` never builds a path from one."
  [{:keys [name] :as skill}]
  (let [package (package-of skill)]
    (for [dir (when (and (patch/plain-segment? name)
                         (or (nil? package) (patch/plain-segment? package)))
                (patch-dirs))
          path [(when package (fs/path dir package (str name ".md")))
                (fs/path dir (str name ".md"))]
          :when (and path (fs/regular-file? path))]
      (str path))))

(defn- apply-file [{:keys [text] :as acc} file]
  (let [{:keys [error] :as parsed} (try (patch/parse-patch (slurp file))
                                        (catch Exception _ {:error "cannot be read"}))
        {patched :text :keys [misses]} (when-not error (patch/apply-patch text parsed))
        detail (cond
                 error (str "not applied, " error)
                 (seq misses) (str/join "; " (for [{:keys [count passage]} misses]
                                               (str "found " count " times, block skipped: \""
                                                    passage "\""))))]
    (-> acc
        (assoc :text (or patched text))
        (update :results conj {:file file
                               :status (cond error :invalid detail :incomplete :else :applied)
                               :detail detail}))))

(defn- copies-dir []
  (fs/path (cfg/get-agent-dir) "skill-patch-copies"))

(defn- copy-path
  "Where SKILL's patched copy goes. Per project, because its patches are."
  [skill]
  (str (fs/path (copies-dir)
                (str/replace (str (fs/cwd)) #"[^A-Za-z0-9.]+" "-")
                (or (package-of skill) "_") (:name skill) "SKILL.md")))

(defn- with-directory-note
  "RAW with its original directory named: the model reads it from another one."
  [raw {:keys [base-dir]}]
  (let [{:keys [body]} (yaml/parse-frontmatter raw)]
    (if (and base-dir (str/ends-with? raw body))
      (str (subs raw 0 (- (count raw) (count body)))
           "\nThis skill's directory is " base-dir
           ". Its relative references are relative to that directory.\n\n"
           (str/triml body))
      raw)))

(defn- patched-skill
  "ORIGINAL with FILES applied, as the registry should hold it."
  [original original-owner files]
  (let [source (if-let [path (:file-path original)] (slurp path) (:raw original))
        {:keys [text results]} (reduce apply-file {:text source :results []} files)
        copy (copy-path original)]
    (copies/write! copy (with-directory-note text original))
    (assoc original
           :raw text
           :body (:body (yaml/parse-frontmatter text))
           :location copy
           ::original original
           ::owner original-owner
           ::results results)))

(defn- swap-skill!
  "Register SKILL under TO, then drop FROM's: a reader in between finds one."
  [handle skill from to]
  (registry/register! handle tag (:name skill) skill to)
  (when (not= from to)
    (registry/deregister! handle tag (:name skill) from)))

(defn sync!
  "Make the registry hold a patched copy of each skill that has a patch file,
   and the original of each that has none. Cheap when nothing changed."
  []
  (let [handle (registry/current)]
    (doseq [[name current] (registry/effective-entries handle tag)
            :let [original (::original current current)
                  original-owner (or (::owner current)
                                     (some (fn [[o v]] (when (identical? v current) o))
                                           (registry/by-owner handle tag name)))
                  files (patch-files original)]]
      (cond
        (and (seq files) (:raw original))
        (let [patched (patched-skill original original-owner files)]
          (swap! locations assoc name {:from (:location original) :to (:location patched)})
          (when (not= patched current)
            (swap-skill! handle patched (if (::original current) owner original-owner) owner)))

        (::original current)
        (do (swap-skill! handle original owner original-owner)
            (fs/delete-if-exists (:location current)))))))

(def ^:private unused-copy-ms (* 7 24 60 60 1000))

(defn prune-copies!
  "Delete the copies no kmet has used for a week. Not on exit: another kmet in
   the same project may be reading them."
  []
  (try (copies/prune! (copies-dir) unused-copy-ms)
       ;; another kmet may be pruning too, and leftovers are harmless
       (catch java.io.IOException _ nil)))

(defn restore!
  "Put every original back."
  []
  (let [handle (registry/current)]
    (doseq [[_ {::keys [original] :as current}] (registry/effective-entries handle tag)
            :when original]
      (swap-skill! handle original owner (::owner current)))))

(defn results
  "What became of each patch file: [{:skill :file :status :detail}]."
  []
  (for [[name skill] (registry/effective-entries (registry/current) tag)
        result (::results skill)]
    (assoc result :skill name)))

(defn fix-locations
  "SYSTEM-PROMPT with each skill's <location> as the registry has it now. The
   prompt is built before this extension can run, and again on /reload."
  [system-prompt]
  (let [current (into {} (registry/effective-entries (registry/current) tag))
        element #(str "<location>" % "</location>")]
    (reduce-kv (fn [prompt name {:keys [from to]}]
                 (let [patched? (::original (current name))]
                   (str/replace prompt
                                (element (if patched? from to))
                                (element (if patched? to from)))))
               system-prompt
               @locations)))
