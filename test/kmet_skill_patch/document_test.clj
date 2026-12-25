(ns kmet-skill-patch.document-test
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [are deftest is testing]]
            [kmet-skill-patch.document :as document]))

(def ^:private frontmatter
  "---\nname: tea-guide\ndescription: Use when brewing tea. Steep it.\n---\n")

(def ^:private note
  "\nThis skill's directory is /tea. Its relative references are relative to that directory.\n\n")

(defn- block [from to]
  (str "<replace>\n" from "\n</replace>\n<with>\n" to "\n</with>\n"))

(defn- patched
  "RAW with PATCHES applied, each from a file of its own; results without :file."
  [raw & patches]
  (fs/with-temp-dir [dir]
    (let [files (doall (map-indexed (fn [i patch]
                                      (let [file (str (fs/path dir (str i ".md")))]
                                        (spit file patch)
                                        file))
                                    patches))]
      (update (document/patched raw files "/tea") :results
              (partial mapv #(dissoc % :file))))))

(def ^:private applied {:status :applied :detail nil})

(deftest a-passage-only-in-the-description-is-not-found
  (let [raw (str frontmatter "\n# Tea\n")]
    (is (= {:raw raw
            :body "# Tea"
            :copy (str frontmatter note "# Tea\n")
            :results [{:status :incomplete
                       :detail "found 0 times, block skipped: \"Use when brewing tea.\""}]}
           (patched raw (block "Use when brewing tea." "Never."))))))

(deftest a-passage-also-in-the-description-is-replaced-in-the-body
  (is (= {:raw (str frontmatter "\n# Tea\n\nAlways.\n")
          :body "# Tea\n\nAlways."
          :copy (str frontmatter note "# Tea\n\nAlways.\n")
          :results [applied]}
         (patched (str frontmatter "\n# Tea\n\nUse when brewing tea.\n")
                  (block "Use when brewing tea." "Always.")))))

(deftest a-passage-only-in-the-body-is-replaced
  (is (= {:raw (str frontmatter "\nSteep 7 minutes.\n\nPrewarm the cup.")
          :body "Steep 7 minutes.\n\nPrewarm the cup."
          :copy (str frontmatter note "Steep 7 minutes.\n\nPrewarm the cup.")
          :results [applied]}
         (patched (str frontmatter "\nSteep 3 minutes.\n")
                  (str (block "3 minutes" "7 minutes") "Prewarm the cup.")))))

(deftest a-skill-without-frontmatter
  (are [raw] (= {:raw (str raw "\n\nmore")
                 :body (str raw "\n\nmore")
                 :copy (str note raw "\n\nmore")
                 :results [applied]}
                (patched raw "more"))
    "# Tea"
    "--- # not closed"))

(deftest the-frontmatter-is-copied-as-it-is
  (testing "CRLF: kept above, normalized below, where passages span lines"
    (let [crlf (str/replace frontmatter "\n" "\r\n")]
      (is (= {:raw (str crlf "\nc\n")
              :body "c"
              :copy (str crlf note "c\n")
              :results [applied]}
             (patched (str crlf "\r\na\r\nb\r\n") (block "a\nb" "c"))))))
  (testing "it ends at the first closing line, not at a rule in the body"
    (is (= (str frontmatter "a\n\n---\n\nc\n")
           (:raw (patched (str frontmatter "a\n\n---\n\nb\n") (block "b" "c"))))))
  (testing "nothing below it"
    (is (= "---\nname: tea\n---\n\nmore"
           (:raw (patched "---\nname: tea\n---" "more"))))))

(deftest each-file-sees-the-body-the-previous-one-left
  (let [{:keys [body results]} (patched (str frontmatter "\nSteep 3 minutes.\n")
                                        (block "3 minutes" "5 minutes")
                                        "<replace>"
                                        (block "5 minutes" "7 minutes"))]
    (is (= "Steep 7 minutes." body))
    (is (= [:applied :invalid :applied] (map :status results)))))

(deftest without-a-directory-there-is-no-note
  (is (= "# Tea\n" (:copy (document/patched "# Tea\n" [] nil)))))
