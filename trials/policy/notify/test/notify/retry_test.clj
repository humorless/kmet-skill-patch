(ns notify.retry-test
  (:require [clojure.test :refer [deftest is]]
            [notify.account :as account]
            [notify.billing :as billing]
            [notify.marketing :as marketing]))

(deftest billing-steps
  (is (= :send (billing/step {:attempts 2} 12)))
  (is (= :drop (billing/step {:attempts 3} 12)))
  (is (= :wait (billing/step {:attempts 0} 23))))

(deftest marketing-steps
  (is (= :send (marketing/step {:attempts 0} 12)))
  (is (= :drop (marketing/step {:attempts 1} 12))))

(deftest account-steps
  (is (= :send (account/step {:attempts 0} 23)))
  (is (= :drop (account/step {:attempts 3} 23))))
