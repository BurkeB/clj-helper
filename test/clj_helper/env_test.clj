;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.env-test
  (:require [clojure.test :refer [deftest is testing]]
            [clj-helper.env :as sut])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(deftest parse-and-load-dotenv-test
  (testing "parses raw dotenv string with comments and quotes"
    (let [m (sut/parse-dotenv "# comment\n\nPORT=8080\nSECRET=\"abc 123\"\nMODE='prod'\n")]
      (is (= {"PORT" "8080" "SECRET" "abc 123" "MODE" "prod"} m))))

  (testing "loads first existing file and resolves typed env values"
    (let [tmp (.toFile (Files/createTempFile "clj-helper-env-" ".env" (into-array FileAttribute [])))]
      (try
        (spit tmp "PORT=9090\nENABLE_SYNC=true\nAPP_NAME=\"demo\"\n")
        (let [dotenv (sut/load-dotenv "/nonexistent/.env" (.getAbsolutePath tmp))]
          (is (= "demo" (sut/env-str dotenv "APP_NAME" "fallback")))
          (is (= "fallback" (sut/env-str dotenv "MISSING_KEY" "fallback")))
          (is (= 9090 (sut/env-int dotenv "PORT" 8080)))
          (is (= 8080 (sut/env-int dotenv "MISSING_PORT" 8080)))
          (is (true? (sut/env-bool dotenv "ENABLE_SYNC" false)))
          (is (false? (sut/env-bool dotenv "MISSING_FLAG" false))))
        (finally
          (.delete tmp)))))

  (testing "env-kw validates allowed keywords and env-csv parses lists/sets"
    (let [dotenv {"REG_MODE" " Open "
                  "BAD_MODE" "wildcard"
                  "ALLOWED" "Alice@Example.com, bob@example.com , "}]
      (is (= :open (sut/env-kw dotenv "REG_MODE" :invite-only #{:open :closed :invite-only})))
      (is (= :invite-only (sut/env-kw dotenv "BAD_MODE" :invite-only #{:open :closed :invite-only})))
      (is (= :invite-only (sut/env-kw dotenv "MISSING" :invite-only #{:open :invite-only})))
      (is (= ["Alice@Example.com" "bob@example.com"]
             (sut/env-csv dotenv "ALLOWED")))
      (is (= #{"alice@example.com" "bob@example.com"}
             (sut/env-csv dotenv "ALLOWED" #{} {:lower-case? true :as-set? true})))
      (is (= ["fallback"] (sut/env-csv dotenv "MISSING" ["fallback"]))))))


