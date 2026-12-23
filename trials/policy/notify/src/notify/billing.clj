(ns notify.billing
  (:require [notify.retry :as retry]))

(defn step [notification hour]
  (retry/next-step notification hour))
