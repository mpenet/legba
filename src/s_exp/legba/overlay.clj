(ns s-exp.legba.overlay
  "Provides overlay manipulation utilities for OpenAPI schemas, enabling dynamic
  updates or removals on schema documents using OpenAPI Overlay instructions.
https://spec.openapis.org/overlay/latest.html  "
  (:require [jsonista.core :as json])
  (:refer-clojure :exclude [update apply])
  (:import (com.jayway.jsonpath DocumentContext
                                JsonPath
                                MapFunction
                                PathNotFoundException
                                Predicate)
           (java.util ArrayList LinkedHashMap List Map)))

(set! *warn-on-reflection* true)

(def ^:private preds (into-array Predicate []))

(defn- mutable-copy
  "Returns a deep copy of `x` as mutable maps and lists, so that later actions
  can modify it"
  [x]
  (cond
    (instance? Map x)
    (let [m (LinkedHashMap.)]
      (doseq [[k v] x]
        (.put m k (mutable-copy v)))
      m)
    (instance? List x)
    (ArrayList. ^java.util.Collection (mapv mutable-copy x))
    :else x))

(defn- deep-merge
  "Merges `update` into `target`: objects are merged recursively, any other
  value is replaced by `update`"
  [target update]
  (if (and (instance? Map target) (instance? Map update))
    (let [m (LinkedHashMap. ^Map target)]
      (doseq [[k v] update]
        (.put m k (deep-merge (.get m k) v)))
      m)
    (mutable-copy update)))

(defn- apply-update
  "Apply an update to the OpenAPI schema at the given target path.

  Parameters:
  - openapi: The OpenAPI schema data structure (map)
  - target: JSONPath expression indicating where the update applies
  - update: The value to merge into target objects, append to target arrays or
  replace other target values with

  Returns the updated OpenAPI schema."
  [^DocumentContext openapi ^String target update]
  (try
    (.map openapi
          (JsonPath/compile target preds)
          (reify MapFunction
            (map [_ current _configuration]
              (if (instance? List current)
                (doto (ArrayList. ^List current) (.add (mutable-copy update)))
                (deep-merge current update)))))
    (catch PathNotFoundException _e
      openapi)))

(defn- apply-remove
  "Remove data from the OpenAPI schema at the given target path.

  Parameters:
  - openapi: The OpenAPI schema data structure (map)
  - target: JSONPath expression indicating where the remove applies
  - remove: Boolean; if true, excise data at the target path

  Returns the updated OpenAPI schema."
  [^DocumentContext openapi ^String target remove]
  (try
    (cond-> openapi
      remove
      (.delete (JsonPath/compile target preds)))
    (catch PathNotFoundException _e
      openapi)))

(defn apply
  "Apply overlay actions (update/remove) to the given OpenAPI schema string.

  Parameters:
  - openapi-string: String, JSON representation of the OpenAPI schema
  - overlay-string: String, JSON representation of the overlay instructions

  Returns the OpenAPI schema with all overlay actions applied as String"
  [^String openapi-string overlay-string]
  (let [overlay (json/read-value overlay-string)
        openapi (JsonPath/parse openapi-string)]
    (.jsonString ^DocumentContext
     (reduce (fn [openapi {:as _action :strs [target remove update]}]
               ;; update has no impact when remove is true
               (cond
                 remove (apply-remove openapi target remove)
                 update (apply-update openapi target update)
                 :else openapi))
             openapi
             (get overlay "actions")))))
