;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.order
  "Cross-platform Base-62 lexicographical fractional indexing for single-delta
   CRDT/sync-safe and drag-and-drop list ordering.

   ASCII order of digits (`0`-`9`, `A`-`Z`, `a`-`z`) matches numeric rank 0..61,
   so standard string comparison orders keys identically across Clojure,
   ClojureScript, and SQL databases."
  (:require [clojure.string :as str]))

(def ^:const alphabet
  "Base-62 digits ordered strictly by ASCII code point."
  "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz")

(def ^:const base
  "Radix of the fractional index alphabet (62)."
  (count alphabet))

(def ^:private char->idx
  (into {} (map-indexed (fn [i c] [c i]) alphabet)))

(defn- idx->char [i]
  (nth alphabet i))

(defn- digit-at [s i]
  (if (and s (< i (count s)))
    (get char->idx (nth s i) 0)
    0))

(defn valid-position?
  "Returns `true` if `s` is a non-empty string composed exclusively of Base-62
   alphabet characters."
  [s]
  (boolean
   (and (string? s)
        (pos? (count s))
        (every? #(contains? char->idx %) s))))

(defn pos-between
  "Computes a lexicographical fractional index strictly between `a` and `b`.
   Either `a` or `b` (or both) may be `nil` (or blank) to represent unbounded ends.
   Guarantees `(compare a mid) < 0 < (compare mid b)` whenever `a < b`."
  [a b]
  (let [a (when (and (string? a) (not (str/blank? a))) a)
        b (when (and (string? b) (not (str/blank? b))) b)]
    (when (and a b (not (neg? (compare a b))))
      (throw (ex-info "Invalid fractional index bounds: a must be < b" {:a a :b b})))
    (loop [i 0
           b-active? (some? b)
           out (transient [])]
      (let [da (digit-at a i)
            db (if (and b-active? (< i (count b)))
                 (digit-at b i)
                 (if b-active? 0 base))
            diff (- db da)]
        (cond
          (zero? diff)
          (recur (inc i) b-active? (conj! out (idx->char da)))

          (= diff 1)
          (recur (inc i) false (conj! out (idx->char da)))

          :else
          (let [mid (quot (+ da db) 2)]
            (apply str (persistent! (conj! out (idx->char mid))))))))))

(defn pos-after
  "Generates a position key strictly greater than `prev-pos`."
  [prev-pos]
  (pos-between prev-pos nil))

(defn pos-before
  "Generates a position key strictly smaller than `next-pos`."
  [next-pos]
  (pos-between nil next-pos))

(defn initial-positions
  "Generates `n` ascending initial position keys."
  [n]
  (if (<= n 0)
    []
    (loop [k 0
           prev nil
           acc []]
      (if (= k n)
        acc
        (let [p (pos-after prev)]
          (recur (inc k) p (conj acc p)))))))

(defn reorder-position
  "Given an ordered vector/sequence of existing `positions`, computes a single new
   fractional index that moves the item at `from-idx` to `to-idx` (0-based, clamped
   to valid bounds). Returns `nil` when `positions` is empty or `from-idx` is out
   of range or equals `to-idx`."
  [positions from-idx to-idx]
  (let [v (vec positions)
        n (count v)]
    (when (and (pos? n) (<= 0 from-idx (dec n)))
      (let [target (max 0 (min (dec n) to-idx))]
        (when (not= from-idx target)
          (let [without (into (subvec v 0 from-idx) (subvec v (inc from-idx)))
                prev-pos (when (pos? target) (nth without (dec target)))
                next-pos (when (< target (count without)) (nth without target))]
            (pos-between prev-pos next-pos)))))))
