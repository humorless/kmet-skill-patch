(ns kmet-skill-patch.patch-test
  (:require [clojure.test :refer [are deftest is testing]]
            [kmet-skill-patch.patch :refer [apply-patch parse-patch plain-segment?]]))

(defn- block [from to]
  (str "<replace>\n" from "\n</replace>\n<with>\n" to "\n</with>"))

(deftest parses
  (is (= {:blocks [] :addition "Prewarm the cup."} (parse-patch "\nPrewarm the cup.\n")))
  (is (= {:blocks [{:from "a\nb" :to "c"}] :addition "x\n\ny"}
         (parse-patch (str "x\n" (block "a\nb" "c") "\n\ny"))))
  (testing "a byte order mark and CRLF"
    (is (= {:blocks [{:from "a" :to ""}] :addition ""}
           (parse-patch (str (char 0xFEFF)
                             "<replace>\r\na\r\n</replace>\r\n<with>\r\n</with>"))))))

(deftest refuses
  (are [message source] (= {:error message} (parse-patch source))
    "line 1: nothing to replace" "<replace>\n</replace>\n<with>\n</with>"
    "line 4: expected <with>" "<replace>\na\n</replace>\ntext"
    "line 4: expected <with>" "<replace>\na\n</replace>"
    "line 1: <replace> is not closed" "<replace>\na"
    "line 4: <with> is not closed" "<replace>\na\n</replace>\n<with>\nb"
    "line 1: unexpected </with>" "</with>"
    "line 1: <replace> must stand alone on its line" "<replace>a</replace>"))

(deftest names-that-are-paths
  (are [s] (plain-segment? s) "tea-guide" "tea.pack" "a..b")
  (are [s] (not (plain-segment? s)) nil "" "." ".." "../x" "/x" "a/b" "a\\b" "C:x"))

(deftest applies
  (testing "a single match is replaced literally, and the addition follows"
    (is (= {:text "steep $1 now\n\nmore" :misses []}
           (apply-patch "steep 3 now\n" {:blocks [{:from "3" :to "$1"}] :addition "more"}))))
  (testing "no match, several, or overlapping ones skip the block"
    (is (= {:text "aaa" :misses [{:count 0 :passage "b"} {:count 2 :passage "aa"}]}
           (apply-patch "aaa" {:blocks [{:from "b" :to "x"} {:from "aa" :to "x"}] :addition ""})))))
