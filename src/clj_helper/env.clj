;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.env
  "JVM .env parser and environment variable helpers (process env overrides .env)."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clj-helper.string :as s])
  (:import [java.io File]))

(defn parse-dotenv
  "Parses a `.env` `File` or raw string content into a `string->string` map."
  [source]
  (let [content (cond
                  (nil? source) ""
                  (instance? File source) (when (.exists ^File source) (slurp source))
                  (string? source) (let [f (io/file source)]
                                     (if (and (not (str/includes? source "\n"))
                                              (not (str/includes? source "="))
                                              (.exists f)
                                              (.isFile f))
                                       (slurp f)
                                       (if (or (str/includes? source "=")
                                               (str/includes? source "\n")
                                               (str/starts-with? (str/trim source) "#"))
                                         source
                                         "")))
                  :else "")]
    (if (str/blank? content)
      {}
      (->> (str/split-lines content)
           (reduce (fn [acc line]
                     (let [trimmed (str/trim line)]
                       (if (or (str/blank? trimmed)
                               (str/starts-with? trimmed "#"))
                         acc
                         (let [idx (str/index-of trimmed "=")]
                           (if (nil? idx)
                             acc
                             (let [k (str/trim (subs trimmed 0 idx))
                                   v (s/strip-quotes (subs trimmed (inc idx)))]
                               (if (str/blank? k)
                                 acc
                                 (assoc acc k v))))))))
                   {})))))

(defn load-dotenv
  "Loads the first existing `.env` file from `paths` (defaults to `[\".env\"]`)."
  [& paths]
  (let [candidates (if (seq paths) paths [".env"])]
    (or (some (fn [p]
                (let [f (io/file p)]
                  (when (and (.exists f) (.isFile f))
                    (parse-dotenv f))))
              candidates)
        {})))

(defn env-str
  "Resolves string key `k` from `System/getenv` first, then `dotenv`, then `default`."
  ([dotenv k] (env-str dotenv k nil))
  ([dotenv k default]
   (or (not-empty (System/getenv (str k)))
       (not-empty (get dotenv (str k)))
       default)))

(defn env-int
  "Resolves integer key `k` from `System/getenv` / `dotenv`, falling back to `default`."
  ([dotenv k] (env-int dotenv k nil))
  ([dotenv k default]
   (if-let [raw (env-str dotenv k nil)]
     (or (s/parse-long raw) default)
     default)))

(defn env-bool
  "Resolves boolean key `k` (`true`/`1`/`yes`/`on`) from `System/getenv` / `dotenv`."
  ([dotenv k] (env-bool dotenv k false))
  ([dotenv k default]
   (if-let [raw (env-str dotenv k nil)]
     (contains? #{"true" "1" "yes" "on"} (str/lower-case (str/trim raw)))
     (boolean default))))

(defn env-kw
  "Resolves keyword key `k` from `System/getenv` / `dotenv` (trimmed & lowercased).
   If `allowed` set is provided and the parsed keyword is not a member, falls back
   to `default`."
  ([dotenv k] (env-kw dotenv k nil nil))
  ([dotenv k default] (env-kw dotenv k default nil))
  ([dotenv k default allowed]
   (if-let [raw (env-str dotenv k nil)]
     (let [trimmed (str/trim raw)]
       (if (str/blank? trimmed)
         default
         (let [kw (keyword (str/lower-case trimmed))]
           (if (and allowed (not (contains? (set allowed) kw)))
             default
             kw))))
     default)))

(defn env-csv
  "Resolves a comma-separated environment key `k` into a vector (or set when
   `:as-set? true`) of trimmed non-blank strings. Supports `:lower-case? true`."
  ([dotenv k] (env-csv dotenv k [] {}))
  ([dotenv k default] (env-csv dotenv k default {}))
  ([dotenv k default {:keys [lower-case? as-set?]}]
   (if-let [raw (env-str dotenv k nil)]
     (let [items (cond->> (s/split-csv raw)
                   lower-case? (mapv str/lower-case))]
       (if as-set? (set items) items))
     (if as-set? (set default) (vec default)))))


