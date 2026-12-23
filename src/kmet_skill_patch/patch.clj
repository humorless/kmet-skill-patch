(ns kmet-skill-patch.patch
  "The patch format: replace blocks, and text to add around them. A port of
   skill-patch's hooks/patch.ts; the two read the same files."
  (:require [clojure.string :as str]))

(def ^:private tags ["<replace>" "</replace>" "<with>" "</with>"])

(def ^:private bom (str (char 0xFEFF)))

(defn- normalize [text]
  (str/replace (if (str/starts-with? text bom) (subs text 1) text) "\r\n" "\n"))

(defn plain-segment?
  "Whether S can be one step of a path, and nothing more. A skill's name comes
   from its author, and kmet only warns about a bad one."
  [s]
  (boolean (and (string? s)
                (not (contains? #{"" "." ".."} s))
                (not (re-find #"[/\\:]" s)))))

(defn- step
  "One LINE, numbered AT, over the parser state."
  [{:keys [state opened-at from to] :as acc} [at line]]
  (let [tag (some #{(str/trimr line)} tags)
        crowded (some #(when (str/starts-with? (str/triml line) %) %) tags)
        fail #(reduced {:error (str "line " at ": " %)})]
    (cond
      (and crowded (not tag)) (fail (str crowded " must stand alone on its line"))
      (and (= :between state) (not= "<with>" tag)) (fail "expected <with>")
      (= :between state) (assoc acc :state :with :opened-at at :to [])
      (nil? tag) (update acc (case state :outside :outside :replace :from :with :to) conj line)
      (= [:outside "<replace>"] [state tag]) (assoc acc :state :replace :opened-at at :from [])
      (= [:replace "</replace>"] [state tag])
      (if (= "" (str/join "\n" from))
        (reduced {:error (str "line " opened-at ": nothing to replace")})
        (assoc acc :state :between))
      (= [:with "</with>"] [state tag])
      (-> acc
          (assoc :state :outside)
          (update :blocks conj {:from (str/join "\n" from) :to (str/join "\n" to)}))
      :else (fail (str "unexpected " tag)))))

(defn parse-patch
  "SOURCE as {:blocks [{:from :to}] :addition text}, or {:error message}."
  [source]
  (let [lines (str/split (normalize source) #"\n" -1)
        {:keys [error state opened-at blocks outside] :as result}
        (reduce step
                {:state :outside :opened-at 0 :blocks [] :outside [] :from [] :to []}
                (map-indexed (fn [i line] [(inc i) line]) lines))]
    (cond
      error (select-keys result [:error])
      (= :between state) {:error (str "line " (inc (count lines)) ": expected <with>")}
      (not= :outside state) {:error (str "line " opened-at ": <" (name state) "> is not closed")}
      :else {:blocks blocks :addition (str/trim (str/join "\n" outside))})))

(defn- count-of
  "How often PASSAGE occurs in TEXT, overlaps included."
  [text passage]
  (loop [n 0 at (str/index-of text passage)]
    (if at (recur (inc n) (str/index-of text passage (inc at))) n)))

(defn- apply-block [{:keys [text] :as acc} {:keys [from to]}]
  (let [n (count-of text from)]
    (if (= 1 n)
      (let [at (str/index-of text from)]
        (assoc acc :text (str (subs text 0 at) to (subs text (+ at (count from))))))
      (let [line (or (first (remove str/blank? (str/split-lines from))) from)]
        (update acc :misses conj {:count n :passage (subs line 0 (min 60 (count line)))})))))

(defn apply-patch
  "TEXT with each block whose passage occurs exactly once replaced, then the
   addition: {:text :misses [{:count :passage}]}."
  [text {:keys [blocks addition]}]
  (cond-> (reduce apply-block {:text (normalize text) :misses []} blocks)
    (seq addition) (update :text #(str (str/trimr %) "\n\n" addition))))
