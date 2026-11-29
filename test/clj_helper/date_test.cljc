;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.date-test
  (:require [clj-helper.date :as sut]
            #?(:clj [clojure.test :refer [deftest is testing]]
               :cljs [cljs.test :refer-macros [deftest is testing]])))

(deftest parse-and-validate-iso-date-test
  (testing "valid dates including leap years"
    (is (= {:year 2026 :month 11 :day 29} (sut/parse-iso-date "2026-11-29")))
    (is (true? (sut/valid-iso-date? "2024-02-29")))
    (is (= "2026-03-05" (sut/format-iso-date 2026 3 5)))
    (is (= "2026-03-05" (sut/format-iso-date {:year 2026 :month 3 :day 5}))))

  (testing "rejects invalid calendar dates and malformed strings"
    (is (nil? (sut/parse-iso-date "2026-02-29")))
    (is (false? (sut/valid-iso-date? "2026-02-30")))
    (is (false? (sut/valid-iso-date? "2026-13-01")))
    (is (false? (sut/valid-iso-date? "not-a-date")))
    (is (false? (sut/valid-iso-date? nil)))))

(deftest date-arithmetic-and-overdue-test
  (testing "epoch day round-trip and days-between"
    (is (= 0 (sut/iso->epoch-day "1970-01-01")))
    (is (= "1970-01-01" (sut/epoch-day->iso 0)))
    (is (= 10 (sut/days-between "2026-06-01" "2026-06-11")))
    (is (= 0 (sut/days-between "2026-06-01" "2026-06-01")))
    (is (= -3 (sut/days-between "2026-06-04" "2026-06-01")))
    (is (nil? (sut/days-between "bad" "2026-06-01"))))

  (testing "add-days crosses month and leap-year boundaries"
    (is (= "2024-02-29" (sut/add-days "2024-02-28" 1)))
    (is (= "2024-03-01" (sut/add-days "2024-02-28" 2)))
    (is (= "2026-03-01" (sut/add-days "2026-02-28" 1)))
    (is (= "2025-12-31" (sut/add-days "2026-01-01" -1))))

  (testing "overdue? and today-iso"
    (is (true? (sut/valid-iso-date? (sut/today-iso))))
    (is (true? (sut/valid-iso-date? (sut/today-iso {:utc? true}))))
    (is (true? (sut/overdue? "2026-11-28" "2026-11-29")))
    (is (false? (sut/overdue? "2026-11-29" "2026-11-29")))
    (is (false? (sut/overdue? "2026-11-30" "2026-11-29")))
    (is (false? (sut/overdue? nil "2026-11-29")))))
