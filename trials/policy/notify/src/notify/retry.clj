(ns notify.retry)

(defn next-step
  "What to do with a notification that failed: :send, :wait or :drop.
   HOUR is the local hour, 0-23."
  [{:keys [attempts]} hour & [{:keys [marketing? ignore-quiet-hours?]}]]
  (cond
    (>= attempts (if marketing? 1 3)) :drop
    (and (not ignore-quiet-hours?) (or (>= hour 22) (< hour 8))) :wait
    :else :send))
