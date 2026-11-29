;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.date
  "Cross-platform ISO-8601 (`YYYY-MM-DD`) calendar date utilities with zero
   external dependencies."
  #?(:clj (:import [java.time LocalDate ZoneOffset])))

(def ^:private ms-per-day 86400000)

(defn- pad2 [n]
  (if (< n 10) (str "0" n) (str n)))

(defn- pad4 [n]
  (cond
    (< n 10) (str "000" n)
    (< n 100) (str "00" n)
    (< n 1000) (str "0" n)
    :else (str n)))

(defn format-iso-date
  "Formats a calendar date as `\"YYYY-MM-DD\"`. Accepts either `{:year :month :day}`
   or three integers `(format-iso-date year month day)`."
  ([{:keys [year month day]}]
   (format-iso-date year month day))
  ([year month day]
   (str (pad4 (long year)) "-" (pad2 (long month)) "-" (pad2 (long day)))))

(defn parse-iso-date
  "Parses and calendar-validates an ISO-8601 date string (`\"YYYY-MM-DD\"`).
   Returns `{:year y :month m :day d}` or `nil` if malformed or invalid
   (e.g., `\"2026-02-30\"`)."
  [s]
  (when (string? s)
    (when-let [[_ ys ms ds] (re-matches #"^(\d{4})-(\d{2})-(\d{2})$" s)]
      (let [y #?(:clj (Integer/parseInt ys) :cljs (js/parseInt ys 10))
            m #?(:clj (Integer/parseInt ms) :cljs (js/parseInt ms 10))
            d #?(:clj (Integer/parseInt ds) :cljs (js/parseInt ds 10))]
        #?(:clj
           (try
             (let [ld (LocalDate/of (int y) (int m) (int d))]
               {:year (.getYear ld)
                :month (.getMonthValue ld)
                :day (.getDayOfMonth ld)})
             (catch Exception _ nil))
           :cljs
           (when (and (<= 1 m 12) (<= 1 d 31))
             (let [dt (js/Date. (js/Date.UTC y (dec m) d))]
               (when (and (= (.getUTCFullYear dt) y)
                          (= (inc (.getUTCMonth dt)) m)
                          (= (.getUTCDate dt) d))
                 {:year y :month m :day d}))))))))

(defn valid-iso-date?
  "Returns `true` if `s` is a valid calendar date in `YYYY-MM-DD` format."
  [s]
  (boolean (parse-iso-date s)))

(defn today-iso
  "Returns today's date as `\"YYYY-MM-DD\"` in local timezone by default,
   or UTC when `{:utc? true}` is passed."
  ([] (today-iso {}))
  ([{:keys [utc?]}]
   #?(:clj
      (let [ld (if utc? (LocalDate/now ZoneOffset/UTC) (LocalDate/now))]
        (.toString ld))
      :cljs
      (let [d (js/Date.)]
        (if utc?
          (format-iso-date (.getUTCFullYear d) (inc (.getUTCMonth d)) (.getUTCDate d))
          (format-iso-date (.getFullYear d) (inc (.getMonth d)) (.getDate d)))))))

(defn iso->epoch-day
  "Converts a valid `\"YYYY-MM-DD\"` string to days since `1970-01-01` UTC,
   or `nil` if invalid."
  [iso-str]
  (when-let [{:keys [year month day]} (parse-iso-date iso-str)]
    #?(:clj (.toEpochDay (LocalDate/of (int year) (int month) (int day)))
       :cljs (long (Math/floor (/ (js/Date.UTC year (dec month) day) ms-per-day))))))

(defn epoch-day->iso
  "Converts days since `1970-01-01` UTC back to `\"YYYY-MM-DD\"`."
  [epoch-day]
  (when (number? epoch-day)
    #?(:clj (.toString (LocalDate/ofEpochDay (long epoch-day)))
       :cljs (let [dt (js/Date. (* (long epoch-day) ms-per-day))]
               (format-iso-date (.getUTCFullYear dt)
                                (inc (.getUTCMonth dt))
                                (.getUTCDate dt))))))

(defn days-between
  "Computes whole days from `from-iso` to `to-iso`.
   Positive when `to-iso` is after `from-iso`, `0` on the same day,
   negative when `to-iso` is earlier. Returns `nil` if either date is invalid."
  [from-iso to-iso]
  (let [a (iso->epoch-day from-iso)
        b (iso->epoch-day to-iso)]
    (when (and (some? a) (some? b))
      (long (- b a)))))

(defn add-days
  "Adds `n` (positive or negative) whole days to `iso-str`, returning a new
   `\"YYYY-MM-DD\"` string or `nil` if `iso-str` is invalid."
  [iso-str n]
  (when-let [day (iso->epoch-day iso-str)]
    (epoch-day->iso (+ day (long n)))))

(defn overdue?
  "Returns `true` if `due-iso` is strictly before `reference-iso` (defaults to `today-iso`).
   Returns `false` if `due-iso` is `nil` or invalid."
  ([due-iso] (overdue? due-iso (today-iso)))
  ([due-iso reference-iso]
   (if-let [diff (days-between reference-iso due-iso)]
     (neg? diff)
     false)))
