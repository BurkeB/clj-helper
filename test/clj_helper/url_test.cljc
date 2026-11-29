;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.url-test
  (:require [clj-helper.url :as sut]
            #?(:clj [clojure.test :refer :all]
               :cljs [cljs.test :refer-macros [deftest is testing]])))

(deftest extract-host-test
  (testing "normalizes hostnames and strips prefixes"
    (is (= "youtube.com" (sut/extract-host "https://www.youtube.com/channel/123")))
    (is (= "youtube.com" (sut/extract-host "https://m.youtube.com/feed")))
    (is (= "blog.github.com" (sut/extract-host "https://blog.github.com/posts")))
    (is (= "youtube.com" (sut/extract-host "youtube.com/feeds")))
    (is (= "www.example.com" (sut/extract-host "https://www.example.com" {:strip-prefixes []}))))
  (testing "handles blank and invalid URLs"
    (is (= "" (sut/extract-host "")))
    (is (= "" (sut/extract-host nil)))
    (is (= "" (sut/extract-host "not a valid :// url")))))

(deftest encode-and-query-string-test
  (is (= "hello%20world" (sut/encode-uri-component "hello world")))
  (is (= "hello world" (sut/decode-uri-component "hello%20world")))
  (is (= "a+b" (sut/decode-uri-component "a+b")))
  (is (= "a b" (sut/decode-uri-component "a+b" {:plus-as-space? true})))
  (is (= "page=2&search=clojure%20lisp"
         (sut/build-query-string [[:page 2] [:search "clojure lisp"] [:empty ""] [:ignored nil]])))
  (is (= {"page" "2" "search" "clojure lisp" "flag" ""}
         (sut/parse-query-string "?page=2&search=clojure+lisp&flag")))
  (is (= {:invite "abc-123" :next "/home"}
         (sut/parse-query-string "invite=abc-123&next=%2Fhome" {:keywordize? true})))
  (is (= {} (sut/parse-query-string "")))
  (is (= {} (sut/parse-query-string nil))))


