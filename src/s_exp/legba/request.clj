(ns s-exp.legba.request
  "Validation of ring requests parameters and body against an OpenAPI
  operation"
  (:require [clojure.string :as str]
            [exoscale.ex :as ex]
            [ring.middleware.multipart-params :as ring-multipart]
            [s-exp.legba.coercion :as coercion]
            [s-exp.legba.json :as json]
            [s-exp.legba.mime-type :as mime-type]
            [s-exp.legba.openapi-schema :as schema])
  (:import (com.fasterxml.jackson.core JsonProcessingException)
           (org.apache.commons.fileupload2.core FileUploadException)
           (java.io ByteArrayInputStream InputStream PushbackInputStream)))

(defn- match->params-schema-fn
  "Returns a fn that will match schema \"parameters\" by `param-type`"
  [param-type]
  (fn [sub-schema]
    (not-empty
     (into {}
           (keep (fn [param]
                   (when (= param-type (get param "in"))
                     [(get param "name") param])))
           (get sub-schema "parameters")))))

(def query-params-schema
  "Matches `param-type` for \"query\""
  (match->params-schema-fn "query"))

(def path-params-schema
  "Matches `param-type` for \"path\""
  (match->params-schema-fn "path"))

(def cookie-params-schema
  "Matches `param-type` for \"cookie\""
  (match->params-schema-fn "cookie"))

(def header-params-schema
  "Matches `param-type` for \"header\""
  (match->params-schema-fn "header"))

(defn- param-value-schema
  "Returns `[schema media-type]` of `param`: its \"schema\", or the schema of its
  single \"content\" media type"
  [param]
  (if-let [[media-type media-type-object] (first (get param "content"))]
    [(get media-type-object "schema") media-type]
    [(get param "schema") nil]))

(defn- param-json-node
  "Returns parameter value `v` as a JsonNode, parsing it when its `media-type`
  is json. Returns `[node error-message]`"
  [v media-type]
  (if (and (string? v) (json/json-content-type? media-type))
    (try
      [(json/str->json-node v) nil]
      (catch JsonProcessingException e
        [nil (.getOriginalMessage e)]))
    [(json/clj->json-node (or v "")) nil]))

(defn- param-style
  "Returns serialization style of parameter `param`, defaulting as per its
  location"
  [{:as param :strs [in]}]
  (get param "style" (if (#{"query" "cookie"} in) "form" "simple")))

(defn- param-explode
  "Returns explode property of parameter `param`, defaulting as per its style"
  [param]
  (get param "explode" (= "form" (param-style param))))

(defn- object-query-param-value
  "Returns the value of object query parameter `param` from `query-params` as a
  map, as per the parameter style and explode properties, or nil if absent:
  form exploded objects are made of the query params named after the object
  schema `properties`, deepObject of `name[property]` query params and non
  exploded ones of comma separated property/value pairs"
  [query-params param-name param properties]
  (let [style (param-style param)
        explode (param-explode param)]
    (cond
      (= "deepObject" style)
      (let [prefix (str param-name "[")]
        (not-empty
         (into {}
               (keep (fn [[k v]]
                       (when (and (str/starts-with? k prefix)
                                  (str/ends-with? k "]"))
                         [(subs k (count prefix) (dec (count k))) v])))
               query-params)))

      explode
      (not-empty (select-keys query-params (keys properties)))

      :else
      (when-let [v (get query-params param-name)]
        (let [pairs (str/split v #",")]
          (if (even? (count pairs))
            (into {} (map vec) (partition 2 pairs))
            ;; returned as is so that it fails object validation
            v))))))

(defn- array-param-value
  "Returns value `v` of array parameter `param` as a vector, splitting values
  as per the parameter style and explode properties"
  [v param]
  (let [style (param-style param)
        explode (param-explode param)
        delimiter (case style
                    "spaceDelimited" #" "
                    "pipeDelimited" #"\|"
                    ;; header lists allow whitespace around commas
                    (if (= "header" (get param "in")) #"\s*,\s*" #","))
        vs (if (sequential? v) v [v])]
    (if (or (= "simple" style) (not explode))
      (into [] (mapcat #(str/split % delimiter)) vs)
      (vec vs))))

(defn- param-support-error
  "Returns why parameter `param` serialization cannot be validated, or nil if it
  can"
  [openapi-schema {:as param :strs [in]}]
  (let [[value-schema media-type] (param-value-schema param)
        value-schema (coercion/resolve-schema openapi-schema value-schema)
        object (and (nil? media-type)
                    (contains? (coercion/schema-types openapi-schema value-schema) "object"))
        style (param-style param)]
    (cond
      (#{"label" "matrix"} style)
      (format "style %s is not supported" style)

      (and (= "deepObject" style) (not (and object (= "query" in))))
      "deepObject style is only supported for object query parameters"

      (and object (#{"spaceDelimited" "pipeDelimited"} style))
      (format "style %s is not supported for objects" style)

      (and object (not= "query" in))
      "object parameters are only supported in query"

      (and object
           (= "form" style)
           (param-explode param)
           (empty? (get value-schema "properties")))
      "exploded form object parameters need declared properties")))

(defn ensure-params-supported!
  "Throws if a parameter of operation `sub-schema` uses a serialization that
  cannot be validated"
  [openapi-schema sub-schema]
  (doseq [param (get sub-schema "parameters")
          :let [error (param-support-error openapi-schema param)]
          :when error]
    (ex/ex-incorrect! (format "Unsupported parameter %s in %s: %s"
                              (get param "name")
                              (get param "in")
                              error)
                      {:pointer (:json-pointer (meta param))})))

(defn- param-coercer
  "Returns a fn turning values of parameter `param` into the json types of its
  schema, splitting array values as per its style, or nil for parameters
  defined with content"
  [openapi-schema param]
  (let [[value-schema media-type] (param-value-schema param)]
    (when (and value-schema (nil? media-type))
      (let [coerce (coercion/coercer openapi-schema value-schema)]
        (if (contains? (coercion/schema-types openapi-schema value-schema) "array")
          #(coerce (array-param-value % param))
          coerce)))))

(defn- validate-params
  "Validates `params`, a map of parameter name -> parameter object, against
  values returned by `(param-val request param-name param)`. `coercers` maps
  parameter names to their `param-coercer`. `in` is the parameters location
  (\"query\", \"cookie\", ...) used in error types and messages"
  [request schema params coercers param-val in opts]
  (doseq [[param-name {:as param-schema :strs [required]}] params
          :let [v (param-val request param-name param-schema)
                missing (= :s-exp.legba.request/missing v)]]
    (cond
      (and required missing)
      (throw (ex-info (format "Missing Required %s Parameter" (str/capitalize in))
                      {:type (keyword "s-exp.legba.request" (str "missing-" in "-parameter"))
                       :errors [{:pointer (-> param-schema meta :json-pointer)
                                 :detail (format "required %s parameter missing" in)}]
                       :schema param-schema}))
      (not missing)
      (let [[value-schema media-type] (param-value-schema param-schema)
            ;; values are strings, they are converted to the json types of
            ;; their schema for validation
            v (if-let [coerce (get coercers param-name)]
                (coerce v)
                v)
            [node parse-error] (param-json-node v media-type)]
        (when-let [errors (cond
                            parse-error
                            [{:pointer (-> value-schema meta :json-pointer)
                              :detail parse-error}]
                            value-schema
                            (schema/validate schema value-schema node opts))]
          (throw (ex-info (format "Invalid %s Parameters" (str/capitalize in))
                          {:type (keyword "s-exp.legba.request" (str "invalid-" in "-parameters"))
                           :schema params
                           :errors errors})))))))

(defn- params-validator
  "Returns a fn validating `params` of a request and returning it, see
  `validate-params`, or nil when there are no `params`"
  [schema params param-val in opts]
  (when params
    (let [coercers (update-vals params #(param-coercer (:openapi-schema schema) %))]
      (fn [request]
        (validate-params request schema params coercers param-val in opts)
        request))))

(defn- run-validator
  "Returns `request` validated by `validator`, if any"
  [validator request]
  (if validator
    (validator request)
    request))

(defn- query-params-validator
  [schema sub-schema {:as opts :keys [query-string-params-key]}]
  (let [params (query-params-schema sub-schema)
        ;; param-name -> schema properties, of object params
        object-params (into {}
                            (keep (fn [[param-name param]]
                                    (let [openapi-schema (:openapi-schema schema)
                                          value-schema (some->> (first (param-value-schema param))
                                                                (coercion/resolve-schema openapi-schema))]
                                      (when (and (contains? (coercion/schema-types openapi-schema value-schema)
                                                            "object")
                                                 (not (contains? param "content")))
                                        [param-name (get value-schema "properties")]))))
                            params)]
    (params-validator schema
                      params
                      (fn [request param-name param]
                        (let [query-params (get request query-string-params-key)]
                          (if (contains? object-params param-name)
                            (or (object-query-param-value query-params
                                                          param-name
                                                          param
                                                          (get object-params param-name))
                                :s-exp.legba.request/missing)
                            (get query-params param-name :s-exp.legba.request/missing))))
                      "query"
                      opts)))

(defn validate-query-params
  "Performs eventual validation of \"parameters\" of type \"query\""
  [request schema sub-schema opts]
  (run-validator (query-params-validator schema sub-schema opts) request))

(defn- cookie-params-validator
  [schema sub-schema opts]
  (params-validator schema
                    (cookie-params-schema sub-schema)
                    (fn [request param-name _param]
                      (if-let [cookie (get-in request [:cookies param-name])]
                        (:value cookie)
                        :s-exp.legba.request/missing))
                    "cookie"
                    opts))

(defn validate-cookie-params
  "Performs eventual validation of \"parameters\" of type \"cookie\""
  [request schema sub-schema opts]
  (run-validator (cookie-params-validator schema sub-schema opts) request))

(def ^:private ignored-header-params
  "Header parameters the OpenAPI spec says must be ignored"
  #{"accept" "content-type" "authorization"})

(defn- header-params-validator
  [schema sub-schema opts]
  (params-validator schema
                    (some->> (header-params-schema sub-schema)
                             (remove (fn [[param-name _]]
                                       (contains? ignored-header-params
                                                  (str/lower-case param-name))))
                             (into {})
                             not-empty)
                    (fn [request param-name _param]
                      (get-in request [:headers (str/lower-case param-name)]
                              :s-exp.legba.request/missing))
                    "header"
                    opts))

(defn validate-header-params
  "Performs eventual validation of \"parameters\" of type \"header\""
  [request schema sub-schema opts]
  (run-validator (header-params-validator schema sub-schema opts) request))

(defn- path-params-validator
  [schema sub-schema {:as opts :keys [path-params-key]}]
  (params-validator schema
                    (path-params-schema sub-schema)
                    (fn [request param-name _param]
                      (get-in request [path-params-key (keyword param-name)]
                              :s-exp.legba.request/missing))
                    "path"
                    opts))

(defn validate-path-params
  "Performs eventual validation of \"parameters\" of type \"path\""
  [request schema sub-schema opts]
  (run-validator (path-params-validator schema sub-schema opts) request))

(defn- body-bytes
  "Returns request `body` content as a byte array"
  ^bytes [body]
  (cond
    (instance? InputStream body) (.readAllBytes ^InputStream body)
    (string? body) (.getBytes ^String body "UTF-8")
    :else (.getBytes ^String (slurp body) "UTF-8")))

(defn- read-json-body
  "Parses json request `body` bytes into a JsonNode, throws an invalid-body
  error if it is not valid json"
  [^bytes body body-schema]
  (try
    (json/bytes->json-node body)
    (catch JsonProcessingException e
      (throw (ex-info "Invalid Request Body"
                      {:type :s-exp.legba.request/invalid-body
                       :schema body-schema
                       :errors [{:pointer (-> body-schema meta :json-pointer)
                                 :detail (.getOriginalMessage e)}]})))))

(defn- multipart-params->json-node
  "Returns `multipart-params` as a JsonNode for validation against
  `body-schema`. Uploaded files are turned into their filename, as file content
  cannot be validated, and fields to the json types of their schema"
  [openapi-schema body-schema multipart-params]
  (let [file->str (fn [v]
                    (if (and (map? v) (contains? v :filename))
                      (str (:filename v))
                      v))]
    (->> (update-vals multipart-params
                      (fn [v]
                        (if (sequential? v)
                          (mapv file->str v)
                          (file->str v))))
         (coercion/coerce openapi-schema body-schema)
         json/clj->json-node)))

(defn- non-empty-body
  "Returns `body` stream, or nil if it is empty. The stream is peeked and
  returned as a PushbackInputStream with the peeked byte unread"
  [^InputStream body]
  (let [in (PushbackInputStream. body)
        b (.read in)]
    (when-not (neg? b)
      (.unread in b)
      in)))

(defn- parse-multipart-params
  "Parses `request` multipart params when it is a multipart request with a body
  whose params are not parsed already. Throws an invalid-body error if the body
  cannot be parsed"
  [request]
  (if (and (some? (:body request))
           (not (contains? request :multipart-params))
           (some-> (get-in request [:headers "content-type"])
                   json/multipart-content-type?))
    (try
      (ring-multipart/multipart-params-request request)
      (catch FileUploadException e
        (throw (ex-info "Invalid Request Body"
                        {:type :s-exp.legba.request/invalid-body
                         :errors [{:detail (ex-message e)}]}))))
    request))

(defn validate-body
  "Performs eventual validation of request `:body`"
  [{:as request :keys [body headers]} schema sub-schema opts]
  (let [req-body-schema (get sub-schema "requestBody")]
    (if-not req-body-schema
      request
      (let [required (get req-body-schema "required")
            content-type (get headers "content-type")
            multipart-body (some-> content-type json/multipart-content-type?)
            form-body (some-> content-type json/form-urlencoded-content-type?)
            ;; multipart bodies are only parsed for operations accepting them
            request (cond-> request
                      (and multipart-body
                           (mime-type/match-media-type req-body-schema content-type))
                      parse-multipart-params)
            ;; servers pass empty streams for requests without body, so body
            ;; streams are peeked to tell if there is a body
            request (cond-> request
                      (and (not multipart-body)
                           (not form-body)
                           (instance? InputStream body))
                      (assoc :body (non-empty-body body)))
            body (:body request)
            ;; for multipart and forms, body lives in :multipart-params and
            ;; :form-params; for others check :body
            body-present (cond
                           multipart-body (some? (:multipart-params request))
                           form-body (seq (:form-params request))
                           :else (some? body))]
        (if-not body-present
          (if required
            (throw (ex-info "Missing Required Request Body"
                            {:type :s-exp.legba.request/missing-body
                             :errors [{:pointer (-> req-body-schema meta :json-pointer)
                                       :detail "required request body missing"}]
                             :schema req-body-schema}))
            request)
          (if-let [media-type-object (mime-type/match-media-type req-body-schema
                                                                 content-type)]
            ;; we must ensure we don't force double parsing of the input json, if
            ;; content-type is json we load into jsonnode and pass it along to
            ;; validator and then later turn that jsonnode into a clj thing.
            ;; For multipart/form-data and application/x-www-form-urlencoded,
            ;; Ring parses fields into :multipart-params/:form-params, so we
            ;; convert that map to a JsonNode for schema validation.
            ;; Other content types are not validated and the body is left untouched.
            (let [body-schema (get media-type-object "schema")
                  json-body (json/json-content-type? content-type)
                  json-bytes (when json-body (body-bytes body))
                  body (cond
                         json-body (read-json-body json-bytes body-schema)
                         multipart-body (multipart-params->json-node (:openapi-schema schema)
                                                                     body-schema
                                                                     (:multipart-params request))
                         form-body (->> (:form-params request)
                                        (coercion/coerce (:openapi-schema schema) body-schema)
                                        json/clj->json-node)
                         :else body)]
              (when-let [errors (when (and body-schema (or json-body multipart-body form-body))
                                  (schema/validate schema
                                                   body-schema
                                                   body
                                                   opts))]
                (throw (ex-info "Invalid Request Body"
                                {:type :s-exp.legba.request/invalid-body
                                 :schema body-schema
                                 :errors errors})))
              (cond-> request
                json-body
                (assoc :body (if (:read-request-json-body opts)
                               (json/json-node->clj body opts)
                               (ByteArrayInputStream. ^bytes json-bytes)))))
            (throw (ex-info "Invalid content type for request"
                            {:type :s-exp.legba.request/invalid-content-type
                             :errors [{:pointer (-> req-body-schema meta :json-pointer)
                                       :detail "No matching content-type"}]
                             :schema req-body-schema}))))))))

(defn validator
  "Returns a fn validating ring requests against operation `sub-schema`,
  returning the validated request. Parameters are looked up once, when creating
  the validator"
  [schema sub-schema opts]
  (let [params-validators (into []
                                (keep identity)
                                [(path-params-validator schema sub-schema opts)
                                 (query-params-validator schema sub-schema opts)
                                 (header-params-validator schema sub-schema opts)
                                 (cookie-params-validator schema sub-schema opts)])]
    (fn [request]
      (-> (reduce (fn [request validate] (validate request))
                  request
                  params-validators)
          (validate-body schema sub-schema opts)))))

(defn validate
  "Performs validation of RING request map"
  [request schema sub-schema opts]
  ((validator schema sub-schema opts) request))

;; Derive our own sub-types, the error middleware will catch on
;; `:s-exp.legba/invalid` and we later dispath on error response multimethod,
;; `s-exp.legba.middleware/ex->response`, with the leaf types
(run! #(ex/derive % :s-exp.legba.request/invalid)
      [:s-exp.legba.request/invalid-body
       :s-exp.legba.request/invalid-path-parameters
       :s-exp.legba.request/invalid-query-parameters
       :s-exp.legba.request/invalid-cookie-parameters
       :s-exp.legba.request/invalid-header-parameters
       :s-exp.legba.request/invalid-content-type
       :s-exp.legba.request/missing-body
       :s-exp.legba.request/missing-cookie-parameter
       :s-exp.legba.request/missing-header-parameter
       :s-exp.legba.request/missing-path-parameter
       :s-exp.legba.request/missing-query-parameter])
(ex/derive :s-exp.legba.request/invalid :s-exp.legba/invalid)
