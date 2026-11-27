(ns s-exp.legba.request
  (:require [clojure.string :as str]
            [exoscale.ex :as ex]
            [s-exp.legba.json :as json]
            [s-exp.legba.mime-type :as mime-type]
            [s-exp.legba.openapi-schema :as schema])
  (:import (com.fasterxml.jackson.core JsonProcessingException)
           (java.io ByteArrayInputStream)))

(defn- match->params-schema-fn
  "Returns a fn that will match schema \"parameters\" by `param-type`"
  [param-type]
  (fn [sub-schema]
    (not-empty
     (into {}
           (keep (fn [param]
                   (when (= param-type (get param "in"))
                     [(keyword (get param "name")) param])))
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

(defn- validate-params
  "Validates `params`, a map of parameter name -> parameter object, against
  values returned by `(param-val request param-name)`. `in` is the parameters
  location (\"query\", \"cookie\", ...) used in error types and messages"
  [request schema params param-val in opts]
  (doseq [[param-name {:as param-schema :strs [required]}] params
          :let [v (param-val request param-name)
                missing (= :s-exp.legba.request/missing v)]]
    (cond
      (and required missing)
      (throw (ex-info (format "Missing Required %s Parameter" (str/capitalize in))
                      {:type (keyword "s-exp.legba.request" (str "missing-" in "-parameter"))
                       :errors [{:pointer (-> param-schema meta :json-pointer)
                                 :detail (format "required %s parameter missing" in)}]
                       :schema param-schema}))
      (not missing)
      (when-let [errors (schema/validate schema
                                         (get param-schema "schema")
                                         (json/clj->json-node (or v ""))
                                         opts)]
        (throw (ex-info (format "Invalid %s Parameters" (str/capitalize in))
                        {:type (keyword "s-exp.legba.request" (str "invalid-" in "-parameters"))
                         :schema params
                         :errors errors}))))))

(defn validate-query-params
  "Performs eventual validation of \"parameters\" of type \"query\""
  [request schema sub-schema {:as opts :keys [query-string-params-key]}]
  (when-let [params (query-params-schema sub-schema)]
    (validate-params request schema params
                     (fn [request param-name]
                       (get-in request [query-string-params-key (name param-name)]
                               :s-exp.legba.request/missing))
                     "query"
                     opts))
  request)

(defn validate-cookie-params
  "Performs eventual validation of \"parameters\" of type \"cookie\""
  [request schema sub-schema opts]
  (when-let [params (cookie-params-schema sub-schema)]
    (validate-params request schema params
                     (fn [request param-name]
                       (if-let [cookie (get-in request [:cookies (name param-name)])]
                         (:value cookie)
                         :s-exp.legba.request/missing))
                     "cookie"
                     opts))
  request)

(def ^:private ignored-header-params
  "Header parameters the OpenAPI spec says must be ignored"
  #{"accept" "content-type" "authorization"})

(defn validate-header-params
  "Performs eventual validation of \"parameters\" of type \"header\""
  [request schema sub-schema opts]
  (when-let [params (some->> (header-params-schema sub-schema)
                             (remove (fn [[param-name _]]
                                       (contains? ignored-header-params
                                                  (str/lower-case (name param-name)))))
                             (into {})
                             not-empty)]
    (validate-params request schema params
                     (fn [request param-name]
                       (get-in request [:headers (str/lower-case (name param-name))]
                               :s-exp.legba.request/missing))
                     "header"
                     opts))
  request)

(defn validate-method-params
  "Performs extensive validation of \"path\" \"parameters\""
  [request schema sub-schema {:as opts :keys [path-params-key]}]
  (when-let [m-path-params (path-params-schema sub-schema)]
    (doseq [[schema-key param-schema] m-path-params
            :let [param-val (get-in request [path-params-key schema-key])]]
      (when-let [errors (schema/validate schema
                                         (get param-schema "schema")
                                         (json/clj->json-node param-val)
                                         opts)]
        (throw (ex-info "Invalid Path Parameters"
                        {:type :s-exp.legba.request/invalid-path-parameters
                         :schema m-path-params
                         :errors errors})))))
  request)

(defn validate-path-params
  "Performs extensive validation of \"path\" \"parameters\""
  [request schema
   {:as _sub-schema :keys [path-parameters]}
   {:as opts :keys [path-params-key]}]
  (when path-parameters
    (when-let [m-path-params (path-params-schema path-parameters)]
      (doseq [[schema-key param-schema] m-path-params
              :let [param-val (get-in request [path-params-key schema-key])]]
        (when-let [errors (schema/validate schema
                                           (get param-schema "schema")
                                           (json/clj->json-node param-val)
                                           opts)]
          (throw (ex-info "Invalid Path Parameters"
                          {:type :s-exp.legba.request/invalid-path-parameters
                           :schema m-path-params
                           :errors errors}))))))
  request)

(defn- read-json-body
  "Parses json request `body-str` into a JsonNode, throws an invalid-body error
  if it is not valid json"
  [^String body-str body-schema]
  (try
    (json/str->json-node body-str)
    (catch JsonProcessingException e
      (throw (ex-info "Invalid Request Body"
                      {:type :s-exp.legba.request/invalid-body
                       :schema body-schema
                       :errors [{:pointer (-> body-schema meta :json-pointer)
                                 :detail (.getOriginalMessage e)}]})))))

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
            ;; for multipart, body lives in :multipart-params; for others check :body
            body-present (if multipart-body
                           (some? (:multipart-params request))
                           (some? body))]
        (if-not body-present
          (if required
            (throw (ex-info "Missing Required Request Body"
                            {:type :s-exp.legba.request/missing-body
                             :errors [{:pointer (-> req-body-schema meta :json-pointer)
                                       :detail "required request body missing"}]
                             :schema req-body-schema}))
            request)
          (if-let [body-schema (mime-type/match-schema-mime-type req-body-schema
                                                                 content-type)]
            ;; we must ensure we don't force double parsing of the input json, if
            ;; content-type is json we load into jsonnode and pass it along to
            ;; validator and then later turn that jsonnode into a clj thing.
            ;; For multipart/form-data and application/x-www-form-urlencoded,
            ;; Ring parses fields into :multipart-params/:form-params, so we
            ;; convert that map to a JsonNode for schema validation.
            ;; Other content types are not validated and the body is left untouched.
            (let [json-body (json/json-content-type? content-type)
                  body-str (when json-body (slurp body))
                  body (cond
                         json-body (read-json-body body-str body-schema)
                         multipart-body (json/clj->json-node (:multipart-params request))
                         form-body (json/clj->json-node (:form-params request))
                         :else body)]
              (when-let [errors (when (or json-body multipart-body form-body)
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
                               (ByteArrayInputStream. (.getBytes ^String body-str "UTF-8"))))))
            (throw (ex-info "Invalid content type for request"
                            {:type :s-exp.legba.request/invalid-content-type
                             :errors [{:pointer (-> req-body-schema meta :json-pointer)
                                       :detail "No matching content-type"}]
                             :schema req-body-schema}))))))))

(defn validate
  "Performs validation of RING request map"
  [request schema sub-schema opts]
  (-> request
      (validate-path-params schema sub-schema opts)
      (validate-method-params schema sub-schema opts)
      (validate-query-params schema sub-schema opts)
      (validate-header-params schema sub-schema opts)
      (validate-cookie-params schema sub-schema opts)
      (validate-body schema sub-schema opts)))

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
       :s-exp.legba.request/missing-query-parameter])
(ex/derive :s-exp.legba.request/invalid :s-exp.legba/invalid)
