(ns notify.marketing
  (:require [notify.retry :as retry]))

(defn step [notification hour]
  (retry/next-step notification hour {:marketing? true}))
