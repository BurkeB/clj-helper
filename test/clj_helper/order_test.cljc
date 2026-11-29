;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.order-test
  (:require [clj-helper.order :as sut]
            #?(:clj [clojure.test :refer [deftest is testing]]
               :cljs [cljs.test :refer-macros [deftest is testing]])))

(deftest fractional-indexing-invariants-test
  (testing "initial-positions generates strictly ascending valid Base-62 keys"
    (let [ps (sut/initial-positions 10)]
      (is (= 10 (count ps)))
      (is (every? sut/valid-position? ps))
      (is (= ps (sort ps)))
      (is (= (count ps) (count (distinct ps))))))

  (testing "pos-between stays strictly ordered over 100 repeated bisections"
    (let [a (sut/pos-after nil)
          b (sut/pos-after a)]
      (loop [i 0
             lo a
             hi b]
        (when (< i 100)
          (let [mid (sut/pos-between lo hi)]
            (is (sut/valid-position? mid))
            (is (neg? (compare lo mid)))
            (is (neg? (compare mid hi)))
            (if (even? i)
              (recur (inc i) lo mid)
              (recur (inc i) mid hi)))))))

  (testing "pos-before and pos-after extend bounds"
    (let [p1 (sut/pos-after nil)
          p0 (sut/pos-before p1)
          p2 (sut/pos-after p1)]
      (is (neg? (compare p0 p1)))
      (is (neg? (compare p1 p2)))))

  (testing "pos-between rejects inverted bounds"
    (is (thrown? #?(:clj clojure.lang.ExceptionInfo :cljs ExceptionInfo)
                 (sut/pos-between "Z" "A")))))

(deftest reorder-position-test
  (let [ps (sut/initial-positions 4)]
    (testing "moves item to start, middle, and end with single key update"
      (let [p-start (sut/reorder-position ps 3 0)]
        (is (neg? (compare p-start (nth ps 0)))))
      (let [p-mid (sut/reorder-position ps 0 2)]
        (is (neg? (compare (nth ps 2) p-mid)))
        (is (neg? (compare p-mid (nth ps 3)))))
      (let [p-end (sut/reorder-position ps 0 3)]
        (is (neg? (compare (nth ps 3) p-end))))
      (is (nil? (sut/reorder-position ps 1 1)))
      (is (nil? (sut/reorder-position [] 0 0))))))
