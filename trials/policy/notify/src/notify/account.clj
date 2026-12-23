(ns notify.account
  (:require [notify.retry :as retry]))

(defn step [notification hour]
  (retry/next-step notification hour {:ignore-quiet-hours? true}))
