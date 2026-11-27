(ns s-exp.legba.middleware
  "Ring middlewares performing OpenAPI validation of a single operation and
  turning validation errors into rfc9457 problem responses"
  (:require [clojure.string :as str]
            [exoscale.ex :as ex]
            [jsonista.core :as json]
            [s-exp.legba.openapi-schema :as schema]
            [s-exp.legba.request :as request]
            [s-exp.legba.response :as response]))

(defn wrap-validation
  "Middleware that wraps a standard RING handler with OpenAPI request and response validation.
  Validates both the incoming request and outgoing response according to the
  provided `schema`, for the specified HTTP `method` and `path`. Additional
  options, such as including the validation schema with each
  request (`include-schema`)."
  [handler schema method path {:as opts :keys [include-schema]}]
  (let [openapi-schema (:openapi-schema schema)
        path-schema (schema/path-item openapi-schema path)
        path-parameters (-> (schema/resolve-operation-refs
                             openapi-schema
                             (select-keys path-schema ["parameters"]))
                            (get "parameters"))
        sub-schema (-> (schema/resolve-operation-refs
                        openapi-schema
                        (get path-schema (name method)))
                       (schema/merge-path-parameters path-parameters))
        _ (request/ensure-params-supported! openapi-schema sub-schema)]
    (-> (fn [request]
          (let [request (request/validate
                         request
                         schema
                         sub-schema
                         opts)
                request (cond-> request
                          include-schema
                          (assoc :s-exp.legba/schema sub-schema))
                response ((:validate-response opts)
                          (handler request)
                          schema
                          sub-schema
                          opts)]
            (cond-> response
              (:write-response-json-body opts)
              response/encode-body)))
        (vary-meta assoc
                   :schema schema
                   :sub-schema sub-schema))))

(defmulti ex->rfc9457-type ex/ex-type
  :hierarchy ex/hierarchy)

(def ^:private keyword->rfc9457-type
  (memoize
   (fn [k]
     (str/replace (namespace k) "s-exp.legba." ""))))

(defmethod ex->rfc9457-type :default
  [ex]
  (when-let [t (ex/ex-type ex)]
    (format "#/http-problem-types/%s-%s"
            (keyword->rfc9457-type t)
            (name t))))

(defmulti ex->response
  (fn [e _opts] (some-> e ex/ex-type))
  :hierarchy ex/hierarchy)

(defn- problem-response
  "Returns a rfc9457 problem+json response with `status` for exception `e`"
  [status e {:as _opts
             :keys [include-error-schema rfc9457-type-fn]
             :or {rfc9457-type-fn ex->rfc9457-type}}]
  (let [data (ex-data e)
        type' (rfc9457-type-fn e)]
    {:status status
     :headers {"Content-Type" "application/problem+json"}
     :body (json/write-value-as-string
            (cond-> (dissoc data :response)
              (not include-error-schema)
              (dissoc :schema)
              type'
              (assoc :type type')
              :then
              (assoc :title (ex-message e))))}))

(defmethod ex->response
  :s-exp.legba/invalid
  [e opts]
  (problem-response 400 e opts))

;; an invalid response is a server error, not a client one
(defmethod ex->response
  :s-exp.legba.response/invalid
  [e opts]
  (problem-response 500 e opts))

(defn wrap-error-response-fn
  [handler req opts]
  (ex/try+
    (handler req)
    #_{:clj-kondo/ignore [:unresolved-symbol]}
    (catch :s-exp.legba/invalid _
      #_{:clj-kondo/ignore [:unresolved-symbol]}
      (ex->response &ex opts))))

(defn wrap-error-response
  "Wraps handler with error checking middleware that will transform validation
  Exceptions to equivalent http response, as infered per `ex->response`"
  [handler opts]
  (fn [req]
    (wrap-error-response-fn handler req opts)))
