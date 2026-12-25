(ns kmet-skill-patch.document
  "A SKILL.md with patch files applied. Patches see only the body, which is what
   the agent is told to follow; kmet reads the frontmatter itself."
  (:require [clojure.string :as str]
            [kmet-skill-patch.patch :as patch]))

(defn- split-frontmatter
  "RAW as [frontmatter body], where kmet.app.yaml/parse-frontmatter ends the
   frontmatter. That one trims the body and normalizes the whole text, so it
   cannot say what to put back; here the frontmatter keeps every character."
  [raw]
  (let [frontmatter (or (re-find #"(?s)\A---.*?(?:\r\n|\r|\n)---(?:\r\n|\r|\n)?" raw) "")]
    [frontmatter (str/replace (subs raw (count frontmatter)) #"\r\n|\r" "\n")]))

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

(defn- directory-note [base-dir]
  (str "\nThis skill's directory is " base-dir
       ". Its relative references are relative to that directory.\n\n"))

(defn patched
  "RAW, a SKILL.md, with the patch FILES applied in order:
   :raw      the whole document
   :body     its body, as kmet holds it
   :copy     :raw with BASE-DIR, if any, named above the body: the model reads
             the copy from another directory
   :results  what became of each file: [{:file :status :detail}]"
  [raw files base-dir]
  (let [[frontmatter body] (split-frontmatter raw)
        {:keys [text results]} (reduce apply-file {:text body :results []} files)]
    {:raw (str frontmatter text)
     ;; kmet trims a body only when there is frontmatter above it
     :body (if (= "" frontmatter) text (str/trim text))
     :copy (if base-dir
             (str frontmatter (directory-note base-dir) (str/triml text))
             (str frontmatter text))
     :results results}))
