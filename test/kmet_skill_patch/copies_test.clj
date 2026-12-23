(ns kmet-skill-patch.copies-test
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kmet-skill-patch.copies :as copies]))

(def ^:private day (* 24 60 60 1000))

(defn- age! [path days]
  (fs/set-last-modified-time path (- (System/currentTimeMillis) (* days day))))

(defn- copy! [root project package days]
  (let [path (str (fs/path root project package "tea-guide" "SKILL.md"))]
    (copies/write! path "text")
    (age! path days)
    path))

(deftest writing-marks-a-copy-as-used
  (fs/with-temp-dir [root]
    (let [path (copy! root "-p" "tea-pack" 30)]
      (copies/write! path "text")
      (copies/prune! root (* 7 day))
      (is (= "text" (slurp path)))
      (copies/write! path "new")
      (is (= "new" (slurp path))))))

(deftest prunes-only-copies-out-of-use
  (fs/with-temp-dir [root]
    (let [stale (copy! root "-old" ".kmet" 8)
          same-project (copy! root "-new" "gone-pack" 8)
          used (copy! root "-new" "tea-pack" 6)
          other (str (fs/path root "notes.md"))]
      (spit other "mine")
      (age! other 30)
      (copies/prune! root (* 7 day))
      (is (not (fs/exists? stale)))
      (is (not (fs/exists? (fs/path root "-old"))) "no empty directories stay")
      (is (not (fs/exists? same-project)))
      (is (fs/exists? used))
      (is (fs/exists? other) "a file that is no copy stays"))))

(deftest prune-needs-no-directory
  (testing "nothing was ever patched"
    (fs/with-temp-dir [root]
      (is (nil? (copies/prune! (fs/path root "none") day))))))
