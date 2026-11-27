(ns s-exp.legba.request
  (:require [exoscale.ex :as ex]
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

(defn validate-query-params
  "Performs eventual validation of \"parameters\" of type \"query\""
  [request schema sub-schema {:as opts :keys [query-string-params-key]}]
  (when-let [m-query-params (query-params-schema sub-schema)]
    (doseq [[schema-key {:as query-schema :strs [required]}] m-query-params
            :let [param-val (get-in request [query-string-params-key (name schema-key)]
                                    :s-exp.legba.request/missing)
                  missing (= :s-exp.legba.request/missing param-val)]]
      (cond
        (and required missing)
        (throw (ex-info "Missing Required Query Parameter"
                        {:type :s-exp.legba.request/missing-query-parameter
                         :errors [{:pointer (-> query-schema meta :json-pointer)
                                   :detail "required query parameter missing"}]
                         :schema query-schema}))
        (not missing)
        (when-let [errors (schema/validate schema
                                           (get query-schema "schema")
                                           (json/clj->json-node (or param-val ""))
                                           opts)]
          (throw (ex-info "Invalid Query Parameters"
                          {:type :s-exp.legba.request/invalid-query-parameters
                           :schema m-query-params
                           :errors errors}))))))
  request)

(defn validate-cookie-params
  "Performs eventual validation of \"parameters\" of type \"cookie\""
  [request schema sub-schema opts]
  (when-let [m-cookie-params (cookie-params-schema sub-schema)]
    (doseq [[schema-key {:as cookie-schema :strs [required]}] m-cookie-params
            :let [param-val (get-in request [:cookies schema-key]
                                    :s-exp.legba.request/missing)
                  missing (= :s-exp.legba.request/missing param-val)]]
      (cond
        (and required missing)
        (throw (ex-info "Missing Required Cookie Parameter"
                        {:type :s-exp.legba.request/missing-cookie-parameter
                         :errors [{:pointer (-> cookie-schema meta :json-pointer)
                                   :detail "required cookie parameter missing"}]
                         :schema cookie-schema}))
        (not missing)
        (when-let [errors (schema/validate schema
                                           (get cookie-schema "schema")
                                           (json/clj->json-node (or param-val ""))
                                           opts)]
          (throw (ex-info "Invalid Cookie Parameters"
                          {:type :s-exp.legba.request/invalid-cookie-parameters
                           :schema m-cookie-params
                           :errors errors}))))))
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
       :s-exp.legba.request/invalid-content-type
       :s-exp.legba.request/missing-body
       :s-exp.legba.request/missing-cookie-parameter
       :s-exp.legba.request/missing-query-parameter])
(ex/derive :s-exp.legba.request/invalid :s-exp.legba/invalid)
