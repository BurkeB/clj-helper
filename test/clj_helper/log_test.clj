;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.log-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [clj-helper.log :as sut])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(deftest parse-level-and-env-config-test
  (testing "parse-level handles strings, keywords, and fallback"
    (is (= :debug (sut/parse-level " DEBUG ")))
    (is (= :warn (sut/parse-level :warn)))
    (is (= :info (sut/parse-level "invalid")))
    (is (= :error (sut/parse-level nil :error))))

  (testing "env->config reads standard LOG_* keys and respects disabled files"
    (let [cfg (sut/env->config {"LOG_LEVEL" "warn"
                                "LOG_FILE" "none"
                                "LOG_MAX_BYTES" "4096"
                                "LOG_MAX_BACKUPS" "3"
                                "LOG_TO_STDOUT" "false"})]
      (is (= :warn (:level cfg)))
      (is (nil? (:file cfg)))
      (is (= 4096 (:max-bytes cfg)))
      (is (= 3 (:max-backups cfg)))
      (is (false? (:stdout? cfg))))))

(deftest file-logging-level-filtering-and-rotation-test
  (let [tmp-dir (.toFile (Files/createTempDirectory "clj-helper-log-" (into-array FileAttribute [])))
        log-file (io/file tmp-dir "app.log")
        rot-file (io/file tmp-dir "rot.log")]
    (try
      (testing "level filtering, structured data, and exception formatting"
        (sut/with-config {:level :info
                          :file (.getAbsolutePath log-file)
                          :max-bytes (* 1024 1024)
                          :max-backups 2
                          :stdout? false}
          (sut/debug :test "hidden debug message")
          (sut/info :http "server started" {:port 8081})
          (sut/error :http "boom" {:path "/test"} (ex-info "failure" {:code 500}))
          (sut/error :http "bare ex" (RuntimeException. "direct"))

          (let [content (slurp log-file)]
            (is (not (str/includes? content "hidden debug message")))
            (is (str/includes? content "[INFO ] [http] server started {:port 8081}"))
            (is (str/includes? content "[ERROR] [http] boom {:path \"/test\"}"))
            (is (str/includes? content "failure"))
            (is (str/includes? content "[ERROR] [http] bare ex"))
            (is (str/includes? content "direct")))))

      (testing "size-based rotation creates .1..N backups"
        (sut/with-config {:level :info
                          :file (.getAbsolutePath rot-file)
                          :max-bytes 1024
                          :max-backups 2
                          :stdout? false}
          (dotimes [i 40]
            (sut/info :rot (str "payload-line-" i "-" (apply str (repeat 60 "x")))))
          (is (.exists rot-file))
          (is (.exists (io/file (str (.getAbsolutePath rot-file) ".1"))))
          (is (.exists (io/file (str (.getAbsolutePath rot-file) ".2"))))
          (is (not (.exists (io/file (str (.getAbsolutePath rot-file) ".3")))))))
      (finally
        (doseq [f (reverse (file-seq tmp-dir))]
          (.delete f))))))
