(ns s-exp.legba.coercion
  "Conversion of string values, such as parameters, headers or form fields, to
  the json types of their schemas before validation"
  (:require [s-exp.legba.openapi-schema :as schema]))

(defn resolve-schema
  "Returns `value-schema`, following a local top level $ref"
  [openapi-schema value-schema]
  (try
    (schema/resolve-ref openapi-schema value-schema)
    (catch clojure.lang.ExceptionInfo _
      value-schema)))

(defn- types
  "Returns the set of json types of the \"type\" of `value-schema`"
  [value-schema]
  (let [t (get value-schema "type")]
    (cond
      (string? t) #{t}
      (sequential? t) (set t)
      :else #{})))

(defn schema-types
  "Returns the set of json types allowed by `value-schema`, including the ones
  of its oneOf/anyOf/allOf schemas"
  [openapi-schema value-schema]
  (let [value-schema (resolve-schema openapi-schema value-schema)]
    (into (types value-schema)
          (comp (mapcat #(get value-schema %))
                (mapcat #(types (resolve-schema openapi-schema %))))
          ["oneOf" "anyOf" "allOf"])))

(def ^:private integer-re #"-?\d+")

(def ^:private number-re #"-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?")

(defn- coerce-string
  "Returns string `v` converted to the first of the json `types` it can be
  converted to, or as is"
  [types ^String v]
  (cond
    (contains? types "string") v
    (and (contains? types "integer") (re-matches integer-re v)) (or (parse-long v) (BigInteger. v))
    (and (contains? types "number") (re-matches number-re v)) (BigDecimal. v)
    (and (contains? types "boolean") (#{"true" "false"} v)) (= "true" v)
    :else v))

(defn coercer
  "Returns a fn converting the strings of a value to the json types of
  `value-schema` where possible. Values that cannot be converted are left as
  is, for validation to report them"
  [openapi-schema value-schema]
  (let [value-schema (resolve-schema openapi-schema value-schema)
        types (schema-types openapi-schema value-schema)
        ;; single values of form fields or headers are one element arrays
        array (and (contains? types "array") (not (contains? types "string")))
        ;; delayed, schemas can be recursive
        items (delay (coercer openapi-schema (get value-schema "items")))
        properties (delay (update-vals (get value-schema "properties" {})
                                       #(coercer openapi-schema %)))
        additional-properties (delay (coercer openapi-schema
                                              (get value-schema "additionalProperties")))]
    (fn [v]
      (cond
        (and array (some? v) (not (sequential? v)))
        (mapv @items [v])

        (string? v)
        (coerce-string types v)

        (sequential? v)
        (mapv @items v)

        (map? v)
        (into {}
              (map (fn [[k x]]
                     [k ((get @properties k @additional-properties) x)]))
              v)

        :else v))))

(defn coerce
  "Returns `v` converted with `(coercer openapi-schema value-schema)`"
  [openapi-schema value-schema v]
  ((coercer openapi-schema value-schema) v))
