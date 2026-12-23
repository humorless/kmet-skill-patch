(ns kmet-skill-patch.copies
  "The patched copies on disk: <root>/<project>/<package>/<skill>/SKILL.md."
  (:require [babashka.fs :as fs]))

(defn write!
  "Make PATH hold TEXT, and mark it as in use now."
  [path text]
  (if (and (fs/regular-file? path) (= text (slurp path)))
    (fs/set-last-modified-time path (System/currentTimeMillis))
    (do (fs/create-dirs (fs/parent path))
        (spit path text))))

(defn- delete-with-empty-parents! [root path]
  (fs/delete-if-exists path)
  (doseq [dir (take-while #(not= root %) (iterate fs/parent (fs/parent path)))
          :while (empty? (fs/list-dir dir))]
    (fs/delete dir)))

(defn prune!
  "Delete the copies under ROOT that no `write!` named for MAX-AGE-MS."
  [root max-age-ms]
  (let [root (fs/path root)
        oldest (- (System/currentTimeMillis) max-age-ms)]
    (when (fs/directory? root)
      ;; :hidden, for a package such as .kmet
      (doseq [path (fs/glob root "*/*/*/SKILL.md" {:hidden true})
              :when (< (fs/file-time->millis (fs/last-modified-time path)) oldest)]
        (delete-with-empty-parents! root path)))))
