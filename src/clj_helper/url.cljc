;; Copyright © 2026 Bruno Burke
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.url
  "Cross-platform URL hostname extraction, URI component encoding, and query string helpers."
  (:require [clojure.string :as str])
  #?(:clj (:import [java.net URI URLEncoder]
                   [java.nio.charset StandardCharsets])))

(defn- strip-host-prefixes [host prefixes]
  (reduce (fn [h pfx]
            (if (str/starts-with? h pfx)
              (subs h (count pfx))
              h))
          host
          prefixes))

(defn extract-host
  "Extracts a normalized lowercase hostname from a URL string.
   Prepends `https://` when scheme is omitted and strips `:strip-prefixes`
   (defaults to `[\"www.\" \"m.\"]`). Returns `\"\"` when blank or invalid."
  ([url-str]
   (extract-host url-str {}))
  ([url-str {:keys [strip-prefixes] :or {strip-prefixes ["www." "m."]}}]
   (if (str/blank? url-str)
     ""
     (try
       (let [trimmed (str/trim url-str)
             clean-url (if (re-find #"(?i)^[a-z][a-z0-9+.-]*://" trimmed)
                         trimmed
                         (str "https://" trimmed))
             raw-host #?(:clj (.getHost (URI. clean-url))
                         :cljs (.-hostname (js/URL. clean-url)))]
         (if (str/blank? raw-host)
           ""
           (strip-host-prefixes (str/lower-case raw-host) strip-prefixes)))
       (catch #?(:clj Exception :cljs :default) _
         "")))))

(defn encode-uri-component
  "Percent-encodes a string as UTF-8 URI component (spaces as `%20`)."
  [s]
  #?(:clj (-> (URLEncoder/encode (str s) (.name StandardCharsets/UTF_8))
              (str/replace "+" "%20"))
     :cljs (js/encodeURIComponent (str s))))

(defn build-query-string
  "Builds a URL query string from a map, omitting `nil` and blank string values."
  [params]
  (->> params
       (keep (fn [[k v]]
               (when (and (some? v)
                          (not (and (string? v) (str/blank? v))))
                 (str (encode-uri-component (name k))
                      "="
                      (encode-uri-component v)))))
       (str/join "&")))

