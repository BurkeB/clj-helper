;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.log
  "Lightweight, thread-safe structured JVM logger supporting dual console +
   size-rotating file output with zero external logging framework dependencies."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clj-helper.env :as env])
  (:import [java.io File FileOutputStream OutputStreamWriter PrintWriter StringWriter]
           [java.nio.charset StandardCharsets]
           [java.time Instant]))

(def ^:private level-rank
  {:debug 10
   :info  20
   :warn  30
   :error 40
   :off   100})

(def ^:private level-label
  {:debug "DEBUG"
   :info  "INFO "
   :warn  "WARN "
   :error "ERROR"})

(def ^:private disabled-file-values
  #{"none" "false" "off" "stdout"})

(defonce ^:private log-lock (Object.))

(defonce ^:private state
  (atom {:level :info
         :file nil
         :max-bytes (* 10 1024 1024)
         :max-backups 5
         :stdout? true}))

(def ^:dynamic *config*
  "Optional thread-local config override used by `with-config`."
  nil)

(defn parse-level
  "Parses a log level keyword or string (`:debug`, `:info`, `:warn`, `:error`, `:off`).
   Falls back to `default` (default `:info`) for unrecognized values."
  ([x] (parse-level x :info))
  ([x default]
   (let [k (cond
             (keyword? x) x
             (string? x) (keyword (str/lower-case (str/trim x)))
             :else nil)]
     (if (contains? level-rank k) k default))))

(defn- normalize-config
  [{:keys [level file max-bytes max-backups stdout?]
    :or {level :info
         max-bytes (* 10 1024 1024)
         max-backups 5
         stdout? true}}]
  (let [clean-file (when (and (string? file)
                              (not (str/blank? file))
                              (not (contains? disabled-file-values
                                              (str/lower-case (str/trim file)))))
                     (str/trim file))]
    {:level (parse-level level :info)
     :file clean-file
     :max-bytes (max 1024 (long (or max-bytes (* 10 1024 1024))))
     :max-backups (max 1 (int (or max-backups 5)))
     :stdout? (boolean stdout?)}))

(defn env->config
  "Builds a logger config map from process env + `dotenv` map using standard keys:
   `LOG_LEVEL`, `LOG_FILE`, `LOG_MAX_BYTES`, `LOG_MAX_BACKUPS`, `LOG_TO_STDOUT`.
   Optional `opts` supports `:prefix` (e.g. `\"APP_\"`) and `:default-file`."
  ([dotenv] (env->config dotenv {}))
  ([dotenv {:keys [prefix default-file default-level default-max-bytes default-max-backups default-stdout?]
            :or {prefix ""
                 default-level :info
                 default-max-bytes (* 10 1024 1024)
                 default-max-backups 5
                 default-stdout? true}}]
   (let [k (fn [suffix] (str prefix suffix))]
     (normalize-config
      {:level (env/env-str dotenv (k "LOG_LEVEL") (name default-level))
       :file (env/env-str dotenv (k "LOG_FILE") default-file)
       :max-bytes (env/env-int dotenv (k "LOG_MAX_BYTES") default-max-bytes)
       :max-backups (env/env-int dotenv (k "LOG_MAX_BACKUPS") default-max-backups)
       :stdout? (env/env-bool dotenv (k "LOG_TO_STDOUT") default-stdout?)}))))

(defn configure!
  "Configures global logger settings:
   - `:level` (`:debug`, `:info`, `:warn`, `:error`, `:off`; default `:info`)
   - `:file` (path string, or `nil`/`\"none\"`/`\"off\"`/`\"stdout\"` to disable file output)
   - `:max-bytes` (rotation threshold in bytes, min 1024, default 10 MiB)
   - `:max-backups` (number of rotated backups `.1`..`.N`, min 1, default 5)
   - `:stdout?` (whether to also log to stdout/stderr, default `true`)"
  [opts]
  (let [cfg (normalize-config (or opts {}))]
    (when-let [f (:file cfg)]
      (when-let [parent (.getParentFile (io/file f))]
        (.mkdirs parent)))
    (reset! state cfg)))

(defn current-config
  "Returns the active logger configuration map."
  []
  (or *config* @state))

(defmacro with-config
  "Executes `body` with a thread-local logger configuration override merged onto
   the current configuration (ideal for isolated tests)."
  [opts & body]
  `(binding [*config* (#'normalize-config (merge (current-config) ~opts))]
     ~@body))

(defn- format-throwable [^Throwable t]
  (when t
    (let [sw (StringWriter.)
          pw (PrintWriter. sw)]
      (.printStackTrace t pw)
      (.flush pw)
      (str "\n" (str/trim-newline (.toString sw))))))

(defn- format-line [level component msg data throwable]
  (str (Instant/now)
       " [" (get level-label level "INFO ") "] "
       "[" (if (or (keyword? component) (symbol? component))
             (name component)
             (str component)) "] "
       msg
       (when (and (map? data) (seq data))
         (str " " (pr-str data)))
       (format-throwable throwable)))

(defn- rotate-if-needed! [^File f max-bytes max-backups]
  (when (and (.exists f) (>= (.length f) max-bytes))
    (let [base-path (.getPath f)]
      (let [oldest (io/file (str base-path "." max-backups))]
        (when (.exists oldest) (.delete oldest)))
      (doseq [i (range (dec max-backups) 0 -1)]
        (let [src (io/file (str base-path "." i))
              dst (io/file (str base-path "." (inc i)))]
          (when (.exists src)
            (.renameTo src dst))))
      (.renameTo f (io/file (str base-path ".1"))))))

(defn- write-file-line! [file-path max-bytes max-backups line]
  (let [f (io/file file-path)]
    (when-let [parent (.getParentFile f)]
      (when-not (.exists parent) (.mkdirs parent)))
    (rotate-if-needed! f max-bytes max-backups)
    (with-open [w (OutputStreamWriter. (FileOutputStream. f true) StandardCharsets/UTF_8)]
      (.write w ^String line)
      (.write w "\n")
      (.flush w))))

(defn log!
  "Writes a structured log entry if `level` meets or exceeds the configured threshold.
   When 4 arguments are given and the 4th is a `Throwable`, it is treated as the
   exception with `nil` data map."
  ([level component msg]
   (log! level component msg nil nil))
  ([level component msg data-or-throwable]
   (if (instance? Throwable data-or-throwable)
     (log! level component msg nil data-or-throwable)
     (log! level component msg data-or-throwable nil)))
  ([level component msg data throwable]
   (let [{:keys [file max-bytes max-backups stdout?] cfg-level :level} (current-config)]
     (when (>= (get level-rank level 20) (get level-rank cfg-level 20))
       (let [line (format-line level component msg data throwable)]
         (locking log-lock
           (when stdout?
             (if (= level :error)
               (.println System/err line)
               (.println System/out line)))
           (when file
             (try
               (write-file-line! file max-bytes max-backups line)
               (catch Exception ex
                 (.println System/err (str "Failed to write log file " file ": " (.getMessage ex))))))))))))

(defn debug
  "Logs a `:debug` entry."
  ([component msg] (log! :debug component msg))
  ([component msg data] (log! :debug component msg data)))

(defn info
  "Logs an `:info` entry."
  ([component msg] (log! :info component msg))
  ([component msg data] (log! :info component msg data)))

(defn warn
  "Logs a `:warn` entry (optionally with structured `data` map and/or `Throwable`)."
  ([component msg] (log! :warn component msg))
  ([component msg data-or-ex] (log! :warn component msg data-or-ex))
  ([component msg data ex] (log! :warn component msg data ex)))

(defn error
  "Logs an `:error` entry (optionally with structured `data` map and/or `Throwable`)."
  ([component msg] (log! :error component msg))
  ([component msg data-or-ex] (log! :error component msg data-or-ex))
  ([component msg data ex] (log! :error component msg data ex)))
