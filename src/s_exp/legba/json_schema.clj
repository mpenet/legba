(ns s-exp.legba.json-schema
  "JSON Schema validation utilities.
   Provides helpers to load, cache, and validate JSON Schemas"
  (:require [s-exp.legba.json :as json])
  (:import (com.fasterxml.jackson.databind JsonNode)
           (com.networknt.schema Result SpecificationVersion)
           (com.networknt.schema Schema
                                 SchemaRegistry
                                 SchemaRegistry$Builder
                                 SchemaRegistryConfig
                                 InputFormat
                                 OutputFormat
                                 SchemaLocation)
           (com.networknt.schema.path PathType)
           (java.io InputStream)
           (java.util HashMap)))

(set! *warn-on-reflection* true)

(def schema-registry-config
  "Default reusable `SchemaRegistryConfig` instance.

  This configures the validator to:
  - Enable JSON Schema reference preloading and caching
  - Enable format assertions (per the JSON Schema spec)
  - Use `JSON_PATH` for error paths in validation results

  This config can be reused for schema load/validation for performance and consistency."
  (let [b (SchemaRegistryConfig/builder)]
    (doto b
      (.preloadSchema true)
      (.cacheRefs true)
      (.formatAssertionsEnabled true)
      (.pathType PathType/JSON_PATH))
    (.build b)))

(defn validation-result
  "Extracts and formats schema validation errors from a ValidationResult object.

  Takes a NetworkNT ValidationResult and returns a vector of error maps,
  where each map contains:
    - :path     (string)   JSON path of the error location
    - :pointer  (string)   JSON pointer to the schema fragment
    - :location (string)   Instance location in the JSON document
    - :detail   (string)   Validation error message/detail

  Returns nil if there are no errors. Useful for turning validator output into
  a more consumable shape for clients, APIs, or error reporting."

  [^Result r]
  (let [errors (.getErrors r)]
    (when-not (empty? errors)
      (into []
            (map (fn [^com.networknt.schema.Error m]
                   {:path (.toString (.getEvaluationPath m))
                    :pointer (str "#" (.getFragment (.getSchemaLocation m)))
                    :location (.toString (.getInstanceLocation m))
                    :detail (.getMessage m)}))
            errors))))

(def ^:private meta-schema-uri
  "URI of the JSON Schema draft 2020-12 meta-schema used to validate user schemas."
  "https://json-schema.org/draft/2020-12/schema")

(defn validate-schema!
  "Validates a loaded JSON Schema against the JSON Schema draft 2020-12
  meta-schema. Throws an ex-info with `:type
  :s-exp.legba.json-schema/invalid-schema` and `:errors` if the schema does not
  conform."
  [^Schema user-schema]
  (let [registry (SchemaRegistry/withDefaultDialect
                  SpecificationVersion/DRAFT_2020_12
                  (fn [^SchemaRegistry$Builder builder] builder))
        meta-schema (.getSchema registry (SchemaLocation/of meta-schema-uri))
        errors (-> meta-schema
                   (.validate (.getSchemaNode user-schema) OutputFormat/RESULT)
                   validation-result)]
    (when (seq errors)
      (throw (ex-info "Schema invalid" {:type :s-exp.legba.json-schema/invalid-schema
                                        :errors errors})))))

(defn- schema-registry
  "Returns a draft 2020-12 `SchemaRegistry` using `config`. `schemas` is an
  optional map of schema-uri -> schema string to load schemas from"
  [^SchemaRegistryConfig config schemas]
  (SchemaRegistry/withDefaultDialect
   SpecificationVersion/DRAFT_2020_12
   (fn [^SchemaRegistry$Builder builder]
     (doto builder
       (.schemaCacheEnabled true)
       (.schemaRegistryConfig config))
     (when schemas
       (.schemas builder ^java.util.Map (HashMap. ^java.util.Map schemas))))))

(defn- load-schema
  "Loads schema at `schema-uri` from `schema-registry`, validating it against
  the draft 2020-12 meta-schema when `validate-schema`"
  [^SchemaRegistry schema-registry ^String schema-uri validate-schema]
  (let [s (.getSchema schema-registry (SchemaLocation/of schema-uri))]
    (when validate-schema
      (validate-schema! s))
    s))

(defn read-schema
  "Loads and builds a JSON Schema validator instance from a URI or file path.

  Arguments:
    - `schema-uri` (string): Location of the JSON Schema (file:/..., http:/...,
  classpath:/..., etc)

    - `:schema-registry-config` (optional): Custom
  `SchemaRegistryConfig` (default: this namespace's `schema-registry-config`).

    - `:validate-schema` (optional, default true): When true, validates the
  loaded schema against the JSON Schema draft 2020-12 meta-schema and throws if
  it does not conform.

  Returns:

    An instance of the JSON Schema validator (`com.networknt.schema.Schema`).
    This object can be reused to validate multiple values or payloads.

  Example:
    (read-schema \"classpath:///tmp/foo.schema.json\")
    (read-schema \"file:///data/schema/bar.json\")
    (read-schema \"https://schemas.org/example.schema.json\")"
  [^String schema-uri
   & {:as _opts :keys [schema-registry-config validate-schema]
      :or {schema-registry-config schema-registry-config
           validate-schema true}}]
  (load-schema (schema-registry schema-registry-config nil)
               schema-uri
               validate-schema))

(def ^:deprecated schema
  "Alias for `read-schema`. Loads and builds a JSON Schema validator from a URI."
  read-schema)

(defn read-schema-str
  "Loads and builds a JSON Schema validator from a raw JSON string `s`.

  An optional `:schema-uri` can be provided to anchor `$ref` resolution; if
  omitted a random `urn:legba:<uuid>` URI is generated.

  Options mirror `read-schema`: `:schema-registry-config`, `:validate-schema`
  (default true).

  Returns a `com.networknt.schema.Schema` instance."
  [^String s
   & {:as _opts :keys [schema-uri schema-registry-config validate-schema]
      :or {schema-registry-config schema-registry-config
           validate-schema true}}]
  (let [schema-uri (or schema-uri (str "urn:legba:" (random-uuid)))]
    (load-schema (schema-registry schema-registry-config {schema-uri s})
                 schema-uri
                 validate-schema)))

(defn validate
  "Validates a value against a previously loaded or constructed schema.

  Arguments:
    - `schema`: The schema object returned from `read-schema`
    - `val`: The input to validate. Can be a JsonNode, a JSON string, an
  InputStream of JSON or clojure collections.
    - `:validation-result` (optional): Override for the function used to extract
  validation errors (defaults to this namespace's `validation-result`).

  Returns:
    A sequence of error maps (see `validation-result`), or nil if valid.

  Example:
    (validate myschema \"{\"foo\":42}\")
    (validate myschema my-jackson-json-node)"
  [^Schema schema val
   & {:as _opts
      :keys [validation-result]
      :or {validation-result validation-result}}]
  (validation-result
   (cond
     (instance? JsonNode val)
     (.validate schema ^JsonNode val
                OutputFormat/RESULT)

     (coll? val)
     (.validate schema ^JsonNode (json/clj->json-node val)
                OutputFormat/RESULT)

     (instance? InputStream val)
     (.validate schema
                ^String (slurp val)
                InputFormat/JSON
                OutputFormat/RESULT)
     :else
     (.validate schema (or ^String val "")
                InputFormat/JSON
                OutputFormat/RESULT))))

(defn validate!
  "Validates a value against a given JSON Schema and throws if invalid.

  Arguments:
    - `schema` (Schema): A schema instance created by `read-schema`.
    - `val`: The data to validate (see `validate`).
    - Optional keyword arguments:
        - `:validation-result`: Custom function to extract validation errors
          (defaults to this namespace's `validation-result`).

  Behavior:
    - If validation succeeds (no errors), returns nil.
    - If validation fails, throws an ex-info exception with:
        :type   --> :s-exp.legba.json-schema/failed-validation
        :errors --> Sequence of error maps (see `validation-result`).
        :val    --> The input value that failed validation.

  Example:
    (validate! myschema \"{\"name\":42}\") ; throws if invalid
    (validate! myschema my-jackson-json-node)

  Useful for workflows where validation failure should abort or be handled via exception."
  [^Schema schema val & {:as opts}]
  (when-let [errors (validate schema val opts)]
    (throw (ex-info "Invalid value"
                    {:type :s-exp.legba.json-schema/invalid-value
                     :errors errors
                     :val val}))))
