;; Copyright © 2026 Bruno Burke
;; Copyright © 2020-2026 FH Münster and contributors
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.crypto
  "Cross-platform cryptographic hash, CSPRNG token, and constant-time comparison utilities."
  #?(:cljs (:require [clojure.string :as str]
                     [goog.crypt :as crypt]
                     [goog.crypt.Md5]
                     [goog.crypt.Sha1]
                     [goog.crypt.Sha256]
                     [goog.crypt.base64 :as b64])
     :clj (:require [clj-commons.digest :as digest]))
  #?(:clj (:import [java.nio.charset StandardCharsets]
                   [java.security MessageDigest SecureRandom]
                   [java.util Base64])))

#?(:clj (defonce ^:private secure-random (SecureRandom.)))

#?(:cljs
   (defn- digest-string [h ^String s]
     (.update h (crypt/stringToUtf8ByteArray s))
     (crypt/byteArrayToHex (.digest h))))

(defn md5
  "Calculates MD5 hex digest. Note: MD5 is intended for non-security checksums."
  [s]
  #?(:clj (digest/md5 s)
     :cljs (digest-string (goog.crypt.Md5.) s)))

(def string->md5
  "Alias for md5 for backward compatibility."
  md5)

(defn sha1
  "Calculates SHA-1 hex digest. Note: SHA-1 is intended for non-security checksums."
  [s]
  #?(:clj (digest/sha1 s)
     :cljs (digest-string (goog.crypt.Sha1.) s)))

(def string->sha1
  "Alias for sha1 for backward compatibility."
  sha1)

(defn sha256
  "Calculates SHA-256 hex digest."
  [s]
  #?(:clj (digest/sha256 s)
     :cljs (digest-string (goog.crypt.Sha256.) s)))

(def string->sha256
  "Alias for sha256 for backward compatibility."
  sha256)

(defn base64-encode
  "Encodes a string to Base64 using standard alphabet."
  [s]
  #?(:cljs (b64/encodeString s)
     :clj  (let [bytes (.getBytes (str s) StandardCharsets/UTF_8)]
             (.encodeToString (Base64/getEncoder) bytes))))

(defn random-bytes
  "Generates `n` cryptographically secure random bytes (byte-array on JVM,
   `js/Uint8Array` on CLJS)."
  [n]
  (let [len (max 0 (int n))]
    #?(:clj
       (let [buf (byte-array len)]
         (when (pos? len)
           (.nextBytes ^SecureRandom secure-random buf))
         buf)
       :cljs
       (let [arr (js/Uint8Array. len)]
         (when (pos? len)
           (if (and (exists? js/crypto) (exists? js/crypto.getRandomValues))
             (js/crypto.getRandomValues arr)
             (dotimes [i len]
               (aset arr i (rand-int 256)))))
         arr))))

(defn random-hex
  "Generates a cryptographically secure lowercase hex string from `n-bytes`
   random bytes (default 32 bytes = 64 hex chars)."
  ([] (random-hex 32))
  ([n-bytes]
   (let [bs (random-bytes n-bytes)]
     #?(:clj
        (let [sb (StringBuilder. (* 2 (alength ^bytes bs)))]
          (dotimes [i (alength ^bytes bs)]
            (.append sb (format "%02x" (bit-and 0xff (aget ^bytes bs i)))))
          (.toString sb))
        :cljs
        (crypt/byteArrayToHex bs)))))

(defn random-token
  "Generates a cryptographically secure URL-safe Base64 token without padding
   from `n-bytes` random bytes (default 32 bytes = 43 chars)."
  ([] (random-token 32))
  ([n-bytes]
   (let [bs (random-bytes n-bytes)]
     #?(:clj
        (.encodeToString (.withoutPadding (Base64/getUrlEncoder)) ^bytes bs)
        :cljs
        (-> (b64/encodeByteArray bs)
            (str/replace "+" "-")
            (str/replace "/" "_")
            (str/replace #"=+$" ""))))))

(defn constant-time=?
  "Compares two strings in constant time to prevent timing side-channel leaks
   when verifying tokens, hashes, or signatures. Returns `false` if either
   argument is not a string."
  [a b]
  (if (and (string? a) (string? b))
    #?(:clj
       (MessageDigest/isEqual
        (.getBytes ^String a StandardCharsets/UTF_8)
        (.getBytes ^String b StandardCharsets/UTF_8))
       :cljs
       (let [ba (crypt/stringToUtf8ByteArray a)
             bb (crypt/stringToUtf8ByteArray b)
             la (alength ba)
             lb (alength bb)]
         (if (not= la lb)
           false
           (loop [i 0
                  diff 0]
             (if (< i la)
               (recur (inc i) (bit-or diff (bit-xor (aget ba i) (aget bb i))))
               (zero? diff))))))
    false))

