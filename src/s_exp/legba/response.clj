(ns s-exp.legba.response
  "Validation of ring responses headers and body against an OpenAPI
  operation, and JSON encoding of response bodies"
  (:require [clojure.string :as str]
            [exoscale.ex :as ex]
            [s-exp.legba.coercion :as coercion]
            [s-exp.legba.json :as json]
            [s-exp.legba.mime-type :as mime-type]
            [s-exp.legba.openapi-schema :as schema])
  (:import (com.fasterxml.jackson.core JsonProcessingException)))

(defn- content-type
  "Returns response content-type from `headers`, defaulting to
  `application/json`"
  [headers]
  (or (some-> headers (update-keys str/lower-case) (get "content-type"))
      "application/json"))

(defn- status-schema
  "Returns the response object of `sub-schema` for `status`: exact status code
  first, then status code range (ex: `2XX`), then `default`"
  [sub-schema status]
  (let [responses (get sub-schema "responses")]
    (or (get responses (str status))
        (get responses (str (quot status 100) "XX"))
        (get responses "default"))))

(defn encode-body
  "Encodes `response` collection body to a JSON string when its content-type is
  json. Other bodies (strings, streams, files) are left untouched"
  [{:as response :keys [body headers]}]
  (cond-> response
    (and (coll? body) (json/json-content-type? (content-type headers)))
    (assoc :body (json/clj->json-str body))))

(defn- error-response
  "Returns `response` as included in validation errors: encoded as per `opts`,
  ready to be sent"
  [response opts]
  (cond-> response
    (:write-response-json-body opts)
    encode-body))

(defn- json-body-node
  "Returns json `body` as a JsonNode for validation: collections and nil are
  converted, strings are parsed, other bodies (streams, files) are not
  validated and return nil"
  [response body body-schema opts]
  (cond
    (string? body)
    (try
      (json/str->json-node body)
      (catch JsonProcessingException e
        (throw (ex-info "Invalid Response Body"
                        {:type :s-exp.legba.response/invalid-body
                         :schema body-schema
                         :errors [{:pointer (-> body-schema meta :json-pointer)
                                   :detail (.getOriginalMessage e)}]
                         :response (error-response response opts)}))))
    (or (nil? body) (coll? body))
    (json/clj->json-node body)))

(defn validate-response-body
  "Performs eventual validation of response body"
  [{:as response
    :keys [status body headers]
    :or {status 200}}
   schema sub-schema opts]
  (let [ct-schema (status-schema sub-schema status)
        content-type (content-type headers)]
    (when-not ct-schema
      (throw (ex-info "Invalid response format for status"
                      {:type :s-exp.legba.response/invalid-format-for-status
                       :schema sub-schema
                       :response (error-response response opts)})))
    (if-let [content (get ct-schema "content")]
      (if-let [media-type-object (mime-type/match-media-type {"content" content} content-type)]
        (let [body-schema (get media-type-object "schema")
              ;; json bodies are turned into a JsonNode for validation, other
              ;; string bodies are validated as json strings, anything else
              ;; (streams, files) is not validated
              body (cond
                     (json/json-content-type? content-type)
                     (json-body-node response body body-schema opts)
                     (string? body)
                     (json/clj->json-node body))]
          (when-let [errors (when (and body-schema body)
                              (schema/validate schema
                                               body-schema
                                               body
                                               opts))]
            (throw (ex-info "Invalid Response Body"
                            {:type :s-exp.legba.response/invalid-body
                             :schema body-schema
                             :errors errors
                             :response (error-response response opts)})))
          response)
        (throw (ex-info "Invalid response content-type"
                        {:type :s-exp.legba.response/invalid-content-type
                         :schema ct-schema
                         :response (error-response response opts)})))
      ;; no content defined for this status (e.g. 204 No Content) — nothing to validate
      response)))

(defn- header-value
  "Returns response header value `v` for validation against `header-schema`:
  multiple values are combined as a comma separated list, split again for
  array schemas, and converted to the json types of the schema"
  [openapi-schema header-schema v]
  (let [v (cond->> v
            (sequential? v)
            (str/join ","))]
    (coercion/coerce openapi-schema
                     header-schema
                     (cond-> v
                       (and (string? v)
                            (contains? (coercion/schema-types openapi-schema header-schema) "array"))
                       (str/split #"\s*,\s*")))))

(defn validate-response-headers
  "Performs validation of response headers"
  [{:as response :keys [status headers] :or {status 200}}
   schema sub-schema opts]
  (when-let [headers-schema (get (status-schema sub-schema status) "headers")]
    (let [headers (some-> headers (update-keys str/lower-case))]
      (doseq [[header-name header-schema] headers-schema
              :let [header-val (get headers (str/lower-case header-name) ::missing)
                    required (get header-schema "required")
                    missing-val (= ::missing header-val)]]
        (if missing-val
          (when required
            (throw (ex-info (format "Missing required Response Header: %s" header-name)
                            {:type :s-exp.legba.response/invalid-header
                             :schema headers-schema
                             :errors [{:message (format "Required header '%s' is missing" header-name)}]
                             :response (error-response response opts)})))
          (when-let [errors (schema/validate schema (get header-schema "schema")
                                             (json/clj->json-node
                                              (header-value (:openapi-schema schema)
                                                            (get header-schema "schema")
                                                            header-val))
                                             opts)]
            (throw (ex-info (format "Invalid Response Header: %s" header-name)
                            {:type :s-exp.legba.response/invalid-header
                             :schema headers-schema
                             :errors errors
                             :response (error-response response opts)})))))))
  response)

(defn validate
  "Performs validation of RING response map"
  [response schema sub-schema opts]
  (-> response
      (validate-response-headers schema sub-schema opts)
      (validate-response-body schema sub-schema opts)))

;; Derive our own sub-types, the error middleware will catch on
;; `:s-exp.legba/invalid` and we later dispath on error response multimethod,
;; `s-exp.legba.middleware/ex->response`, with the leaf types
(run! #(ex/derive % :s-exp.legba.response/invalid)
      [:s-exp.legba.response/invalid-header
       :s-exp.legba.response/invalid-body
       :s-exp.legba.response/invalid-format-for-status
       :s-exp.legba.response/invalid-content-type])
(ex/derive :s-exp.legba.response/invalid :s-exp.legba/invalid)
