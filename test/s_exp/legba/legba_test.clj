(ns s-exp.legba.legba-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [jsonista.core :as jsonista]
            [s-exp.legba :as l]
            [s-exp.legba.json :as json]
            [s-exp.legba.json-pointer :as jp]
            [s-exp.legba.mime-type :as mime-type]
            [s-exp.legba.openapi-schema :as oas]
            [s-exp.legba.response :as response]))

(def item-id (str (random-uuid)))

(defn input-stream
  [s]
  (io/input-stream (.getBytes s)))

(defn test-routing-handler
  "Same as `l/routing-handler`, with handlers answering 200 for the schema
  operations not in `routes`"
  [routes schema-path & [opts]]
  (l/routing-handler (merge (into {}
                                  (map (fn [coords] [coords (fn [_] {:status 200})]))
                                  (keys (oas/schema->routes-schema (oas/read-schema schema-path))))
                            routes)
                     schema-path
                     opts))

(defn make-handler
  [{:as _response-mocks
    :keys [item-by-id-response
           list-items-response
           post-items-response
           search-items-response
           headers-test-response
           schema-path]
    :or {schema-path "classpath://schema/oas/3.1/store.json"
         item-by-id-response
         {:body {:id item-id
                 :name "foo"
                 :value 1.0}
          :status 200}
         list-items-response
         {:body
          [{:id item-id
            :name "foo"
            :value 1.0}]}
         search-items-response
         {:status 200
          :body
          [{:id item-id
            :name "foo"
            :value 1.0}]}
         post-items-response
         {:body {:name "yolo"
                 :id item-id
                 :value 1.0}
          :status 201}
         headers-test-response
         {:status 200
          :headers {"content-type" "application/json"
                    "X-Required-Header" "present"}
          :body {:ok true}}}}
   & [opts]]
  (l/routing-handler {[:get "/item/{itemId}"]
                      (fn [_request] item-by-id-response)
                      [:post "/item/{itemId}"]
                      (fn [_request] post-items-response)
                      [:get "/items"]
                      (fn [_request] list-items-response)
                      [:get "/search"]
                      (fn [_request] search-items-response)
                      [:post "/items"] (fn [_request] post-items-response)
                      [:post "/upload"] (fn [_request] {:status 201 :body {:ok true}})
                      [:post "/notes"] (fn [_request] {:status 204})
                      [:get "/headers-test"] (fn [_request] headers-test-response)}
                     schema-path
                     (merge {:validate-response response/validate} opts)))

(deftest requests-test-yaml
  (let [h (make-handler {:schema-path "classpath://schema/oas/3.1/store.yaml"})]
    (is (= 404 (:status (h {:request-method :get :uri "/yolo"}))))
    (is (string? (:body (h {:request-method :get :uri (str "/item/" item-id)}))))))

(defn read-body-as-edn
  [response]
  (update response :body jsonista/read-value))

(deftest requests-test
  (let [h (make-handler {} {})]
    (is (= 404 (:status (h {:request-method :get :uri "/yolo"}))))
    (is (= {:status 400,
            :headers {"Content-Type" "application/problem+json"},
            :body
            {"errors"
             [{"detail" "does not match the uuid pattern must be a valid RFC 4122 UUID",
               "path" "$.format",
               "pointer" "#/paths/~1item~1{itemId}/get/parameters/0/schema/format",
               "location" "$"}],
             "title" "Invalid Path Parameters",
             "type" "#/http-problem-types/request-invalid-path-parameters"}}
           (read-body-as-edn (h {:request-method :get :uri "/item/ab"}))))

    (is (string? (:body (h {:request-method :get :uri (str "/item/" item-id)}))))

    (is (= 201
           (:status (h {:request-method :post
                        :headers {"content-type" "application/json"}
                        :uri "/items"
                        :body (input-stream "{\"name\": \"asdf\", \"value\":1}")}))))

    (is (= {:status 400,
            :headers {"Content-Type" "application/problem+json"},
            :body {"errors"
                   [{"detail" "No matching content-type",
                     "pointer" "/paths/~1items/post/requestBody"}],
                   "title" "Invalid content type for request",
                   "type" "#/http-problem-types/request-invalid-content-type"}}
           (read-body-as-edn
            (h {:request-method :post
                :headers {"content-type" "application/boom"}
                :uri "/items"
                :body (input-stream "{\"name\": \"asdf\", \"value\":1}")}))))

    (is (= {:status 400,
            :headers {"Content-Type" "application/problem+json"},
            :body {"errors"
                   [{"detail" "No matching content-type",
                     "pointer" "/paths/~1items/post/requestBody"}],
                   "title" "Invalid content type for request",
                   "type" "#/http-problem-types/request-invalid-content-type"}}
           (read-body-as-edn
            (h {:request-method :post
                :headers {"content-type" "application/boom"}
                :uri "/items"
                :body (input-stream "{\"name\": \"asdf\", \"value\":1}")}))))

    (is (= {:status 400,
            :headers {"Content-Type" "application/problem+json"},
            :body {"title" "Missing Required Query Parameter",
                   "type" "#/http-problem-types/request-missing-query-parameter"
                   "errors" [{"detail" "required query parameter missing",
                              "pointer" "/paths/~1search/get/parameters/0"}]}}
           (read-body-as-edn
            (h {:request-method :get
                :uri "/search"}))))
    (is (= 200 (:status (h {:request-method :get
                            :uri "/search"
                            :query-string "term=yolo"}))))))

(deftest path-params-test
  (let [h (make-handler {:schema-path "classpath://test_path_params.json"})]
    (is (= 200
           (:status (h {:request-method :get
                        :path-params {:itemId item-id}
                        :uri (str "/item/" item-id)}))))
    (is (= {:status 400,
            :headers {"Content-Type" "application/problem+json"},
            :body
            "{\"type\":\"#/http-problem-types/request-invalid-path-parameters\",\"errors\":[{\"path\":\"$.format\",\"pointer\":\"#/paths/~1item~1{itemId}/parameters/0/schema/format\",\"location\":\"$\",\"detail\":\"does not match the uuid pattern must be a valid RFC 4122 UUID\"}],\"title\":\"Invalid Path Parameters\"}"}
           (h {:request-method :get
               :path-params {:itemId "yolo"}
               :uri "/item/yolo"})
           (h {:request-method :post
               :path-params {:itemId "yolo"}
               :uri "/item/yolo"})))))

(deftest response-body-test
  (let [h (make-handler {:post-items-response {:body {:name "yolo"
                                                      :id item-id
                                                      :value ""}
                                               :status 201}}
                        {})
        {:as _r :keys [status body]}
        (read-body-as-edn
         (h {:request-method :post
             :headers {"content-type" "application/json"}
             :uri "/items"
             :body (input-stream "{\"name\": \"asdf\", \"value\":1.0}")}))]
    (is (= status 500))

    (is (= {"errors"
            [{"detail" "string found, number expected",
              "location" "$.value",
              "path" "$.properties.value.type",
              "pointer" "#/paths/~1items/post/responses/201/content/application~1json/schema/properties/value/type"}],
            "title" "Invalid Response Body",
            "type" "#/http-problem-types/response-invalid-body"}
           body))))

(deftest response-test
  (let [h (make-handler {:post-items-response {}}
                        {})
        {:as _r :keys [status body]}
        (read-body-as-edn
         (h {:request-method :post
             :headers {"content-type" "application/json"}
             :uri "/items"
             :body (input-stream "{\"name\": \"asdf\", \"value\":1}")}))]
    (is (= status 500))

    (is (= {"title" "Invalid response format for status",
            "type" "#/http-problem-types/response-invalid-format-for-status"}
           body)))

  (let [h (make-handler {:post-items-response {:headers {"content-type" "application/json"}
                                               :status 201}}
                        {})
        {:as _r :keys [status body]}
        (read-body-as-edn
         (h {:request-method :post
             :headers {"content-type" "application/json"}
             :uri "/items"
             :body (input-stream "{\"name\": \"asdf\", \"value\":1}")}))]
    (is (= status 500))
    (is (= {"errors"
            [{"detail" "null found, object expected",
              "path" "$.type",
              "pointer" "#/paths/~1items/post/responses/201/content/application~1json/schema/type"
              "location" "$"}],
            "title" "Invalid Response Body",
            "type" "#/http-problem-types/response-invalid-body"}
           body)))

  (let [h (make-handler {:post-items-response {:headers {"content-type" "application/xx"}
                                               :status 201}}
                        {})
        {:as _r :keys [status body]}
        (read-body-as-edn
         (h {:request-method :post
             :headers {"content-type" "application/json"}
             :uri "/items"
             :body (input-stream "{\"name\": \"asdf\", \"value\":1}")}))]
    (is (= 500 status))
    (is (= {"title" "Invalid response content-type",
            "type" "#/http-problem-types/response-invalid-content-type"}
           body)))

  (let [h (make-handler {:post-items-response {:headers {"content-type" "application/xx"}
                                               :status 201}}
                        {:include-error-schema true})
        {:as _r :keys [status body]}
        (read-body-as-edn
         (h {:request-method :post
             :headers {"content-type" "application/json"}
             :uri "/items"
             :body (input-stream "{\"name\": \"asdf\", \"value\":1}")}))]
    (is (= 500 status))
    (is (= {"schema"
            {"content"
             {"application/json"
              {"schema"
               {"properties"
                {"id" {"type" "string", "format" "uuid"},
                 "name" {"type" "string"},
                 "value" {"type" "number"}},
                "type" "object"}}},
             "description" "Item created successfully."},
            "title" "Invalid response content-type",
            "type" "#/http-problem-types/response-invalid-content-type"}
           body)) "test schema is included in output"))

(deftest json-pointer-test
  ;; Taken from https://datatracker.ietf.org/doc/html/rfc6901
  (let [doc {"foo" ["bar" "baz"]
             "" 0
             "a/b" 1
             "c%d" 2
             "e^f" 3
             "g|h" 4
             "i\\j" 5
             "k\"l" 6
             " " 7
             "m~n" 8}
        values
        {"" doc
         "/foo" ["bar", "baz"]
         "/foo/0" "bar"
         "/" 0
         "/a~1b" 1
         "/c%d" 2
         "/e^f" 3
         "/g|h" 4
         "/i\\j" 5
         "/k\"l" 6
         "/ " 7
         "/m~0n" 8}]
    (doseq [[q r] values]
      (is (= (jp/query doc q) r)))))

(deftest json-marshaling-test
  (let [d {:a 1 :b [true [nil 1.0]]}]
    (is (= d
           (json/json-node->clj
            (json/str->json-node "{\"a\":1,\"b\":[true,[null,1.0]]}"))))

    (is (= {"a" 1 "b" [true [nil 1.0]]}
           (json/json-node->clj
            (json/str->json-node "{\"a\":1,\"b\":[true,[null,1.0]]}")
            {:key-fn identity})))

    (is (= d (json/json-node->clj (json/clj->json-node {:a 1 :b [true [nil 1.0]]}))))

    ;; numbers beyond long/double precision
    (is (= 18446744073709551615N
           (json/json-node->clj (json/str->json-node "18446744073709551615"))))
    (is (= 1.5M (json/json-node->clj (json/clj->json-node 1.5M))))))

(deftest json-content-type-test
  (is (json/json-content-type? "application/json"))
  (is (json/json-content-type? "charset=utf8;application/json"))
  (is (json/json-content-type? "application/json;charset=utf8;"))
  (is (not (json/json-content-type? "application/jsonp")))
  (is (json/json-content-type? "application/problem+json"))
  (is (json/json-content-type? "application/vnd.api+json; charset=utf-8"))
  (is (not (json/json-content-type? "application/json:")))
  (is (not (json/json-content-type? "application/problem+jsonp")))
  (is (not (json/json-content-type? nil))))

(deftest mime-type-matching-test
  (is (mime-type/match-mime-type? "*" "foo/bar"))
  (is (mime-type/match-mime-type? "*/*" "foo/bar"))
  (is (mime-type/match-mime-type? "*/bar" "foo/bar"))
  (is (mime-type/match-mime-type? "foo/*" "foo/bar"))
  (is (mime-type/match-mime-type? "foo/bar" "foo/bar"))
  (is (not (mime-type/match-mime-type? "*/bar" "foo/baz")))
  (is (not (mime-type/match-mime-type? "foo/*" "foox/bar")))
  (is (not (mime-type/match-mime-type? "foo/bar" "fo/br")))
  (is (not (mime-type/match-mime-type? "foo/bar" "fooo/barr")))
  (is (not (mime-type/match-mime-type? "foo/*" nil))))

(deftest read-schema-str-test
  (let [json-str (slurp (clojure.java.io/resource "schema/oas/3.1/store.json"))
        yaml-str (slurp (clojure.java.io/resource "schema/oas/3.1/store.yaml"))
        json-ref (oas/read-schema "classpath://schema/oas/3.1/store.json")
        yaml-ref (oas/read-schema "classpath://schema/oas/3.1/store.yaml")]
    (let [s (oas/read-schema-str json-str)]
      (is (map? s))
      (is (string? (:schema-uri s)))
      (is (= (get-in json-ref [:openapi-schema "openapi"])
             (get-in s [:openapi-schema "openapi"])))
      (is (= (set (keys (oas/schema->routes-schema json-ref)))
             (set (keys (oas/schema->routes-schema s))))))
    (let [s (oas/read-schema-str yaml-str :format :yaml)]
      (is (= (get-in yaml-ref [:openapi-schema "openapi"])
             (get-in s [:openapi-schema "openapi"])))
      (is (= (set (keys (oas/schema->routes-schema yaml-ref)))
             (set (keys (oas/schema->routes-schema s))))))
    (let [s (oas/read-schema-str json-str :schema-uri "urn:my-app:openapi")
          routes-schema (oas/schema->routes-schema s)
          body-schema (get-in routes-schema [[:post "/items"] "requestBody" "content" "application/json" "schema"])]
      (is (= "urn:my-app:openapi" (:schema-uri s)))
      (is (nil? (oas/validate s body-schema (input-stream "{\"name\":\"x\",\"value\":1.0}"))))
      (is (seq (oas/validate s body-schema (input-stream "{\"name\":\"x\"}")))))))

(deftest broken-schema-load-test
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Schema invalid"
                        (oas/read-schema "classpath://test-broken.json"))))

(deftest validate-inputstream-test
  (let [schema (oas/read-schema "classpath://schema/oas/3.1/store.json")
        routes-schema (oas/schema->routes-schema schema)
        body-schema (get-in routes-schema [[:post "/items"] "requestBody" "content" "application/json" "schema"])]
    (is (nil? (oas/validate schema body-schema
                            (input-stream "{\"name\":\"foo\",\"value\":1.0}"))))
    (is (seq (oas/validate schema body-schema
                           (input-stream "{\"name\":\"foo\"}"))))))

(deftest multipart-body-test
  (let [h (make-handler {})]
    (is (= 201
           (:status (h {:request-method :post
                        :headers {"content-type" "multipart/form-data"}
                        :uri "/upload"
                        :multipart-params {"name" "foo" "value" 1.5}}))))
    (is (= 400
           (:status (h {:request-method :post
                        :headers {"content-type" "multipart/form-data"}
                        :uri "/upload"
                        :multipart-params {"name" "foo"}}))))
    (is (= 400
           (:status (h {:request-method :post
                        :headers {"content-type" "multipart/form-data"}
                        :uri "/upload"
                        :multipart-params {"name" 42 "value" 1.5}}))))))

(deftest missing-required-body-test
  (let [h (make-handler {})]
    (is (= {:status 400
            :headers {"Content-Type" "application/problem+json"}
            :body {"title" "Missing Required Request Body"
                   "type" "#/http-problem-types/request-missing-body"
                   "errors" [{"detail" "required request body missing"
                              "pointer" "/paths/~1upload/post/requestBody"}]}}
           (read-body-as-edn
            (h {:request-method :post
                :headers {"content-type" "multipart/form-data"}
                :uri "/upload"}))))))

(deftest optional-body-test
  (let [h (make-handler {})]
    (is (= 204 (:status (h {:request-method :post
                            :uri "/notes"}))))
    (is (= 204 (:status (h {:request-method :post
                            :headers {"content-type" "application/json"}
                            :uri "/notes"
                            :body (input-stream "{\"text\":\"hello\"}")}))))
    (is (= 400 (:status (h {:request-method :post
                            :headers {"content-type" "application/json"}
                            :uri "/notes"
                            :body (input-stream "{}")}))))))

(deftest no-content-response-test
  (let [h (make-handler {})]
    (is (= 204 (:status (h {:request-method :post
                            :uri "/notes"}))))))

(deftest path-properties-test
  (let [routes {[:get "/{id}"] (fn [_] {:status 200
                                        :body {:status "OK"}})
                [:put "/{id}"] (fn [_] {:status 200
                                        :body {:status "OK"}})
                [:post "/{id}"] (fn [_] {:status 201
                                         :body {:status "Created"}})
                [:patch "/{id}"] (fn [_] {:status 200
                                          :body {:status "OK"}})
                [:delete "/{id}"] (fn [_] {:status 204})
                [:head "/{id}"] (fn [_] {:status 200})
                [:options "/{id}"] (fn [_] {:status 204
                                            :headers {"Allow" ["GET" "PUT" "POST"
                                                               "PATCH" "DELETE" "HEAD"
                                                               "OPTIONS" "TRACE"]}})
                [:trace "/{id}"] (fn [_] {:status 405})}]
    (is (fn? (l/routing-handler routes "classpath://schema/oas/3.1/all-path-properties-and-methods.yaml")))))

(deftest response-headers-test
  (let [req {:request-method :get :uri "/headers-test"}]
    ;; required header present + optional header absent -> passes
    (let [h (make-handler {} {})]
      (is (= 200 (:status (h req)))))

    ;; required header absent -> 500
    (let [h (make-handler {:headers-test-response
                           {:status 200
                            :headers {"content-type" "application/json"}
                            :body {:ok true}}}
                          {})
          {:keys [status body]} (read-body-as-edn (h req))]
      (is (= 500 status))
      (is (= "#/http-problem-types/response-invalid-header" (get body "type"))))

    ;; optional header absent -> passes (no required flag)
    (let [h (make-handler {:headers-test-response
                           {:status 200
                            :headers {"content-type" "application/json"
                                      "X-Required-Header" "present"}
                            :body {:ok true}}}
                          {})
          {:keys [status]} (h req)]
      (is (= 200 status)))

    ;; required header present but invalid type -> 500
    (let [h (make-handler {:headers-test-response
                           {:status 200
                            :headers {"content-type" "application/json"
                                      "X-Required-Header" 42}
                            :body {:ok true}}}
                          {})
          {:keys [status]} (h req)]
      (is (= 500 status)))))

(deftest ref-resolution-test
  (let [response (atom {:status 200
                        :headers {"content-type" "application/json"
                                  "X-Rate-Limit" "10"}
                        :body {:name "foo"}})
        h (l/routing-handler {[:post "/things/{thingId}"] (fn [_] @response)}
                             "classpath://schema/oas/3.1/refs.json"
                             {:validate-response response/validate})
        req (fn [& {:keys [thing-id query-string body]
                    :or {thing-id item-id
                         query-string "limit=1"
                         body "{\"name\":\"foo\"}"}}]
              (cond-> {:request-method :post
                       :uri (str "/things/" thing-id)
                       :query-string query-string
                       :headers {"content-type" "application/json"}}
                body (assoc :body (input-stream body))))
        problem-type (fn [r] (get-in (read-body-as-edn r) [:body "type"]))]
    (is (= 200 (:status (h (req)))) "valid request against $ref'd objects")
    (is (= "#/http-problem-types/request-invalid-path-parameters"
           (problem-type (h (req :thing-id "not-a-uuid"))))
        "path-level parameter $ref")
    (is (= "#/http-problem-types/request-missing-query-parameter"
           (problem-type (h (req :query-string nil))))
        "operation-level parameter $ref")
    (is (= "#/http-problem-types/request-invalid-body"
           (problem-type (h (req :body "{}"))))
        "chained requestBody $ref, body schema $ref")
    (is (= "#/http-problem-types/request-missing-body"
           (problem-type (h (req :body nil))))
        "required flag read from $ref'd requestBody")
    (reset! response {:status 200
                      :headers {"content-type" "application/json"
                                "X-Rate-Limit" "10"}
                      :body {}})
    (is (= "#/http-problem-types/response-invalid-body"
           (problem-type (h (req))))
        "response $ref")
    (reset! response {:status 200
                      :headers {"content-type" "application/json"}
                      :body {:name "foo"}})
    (is (= "#/http-problem-types/response-invalid-header"
           (problem-type (h (req))))
        "response header $ref")))

(deftest resolve-ref-test
  (let [doc (jp/annotate-tree
             {"components" {"parameters" {"A" {"name" "a"}
                                          "B" {"$ref" "#/components/parameters/A"}
                                          "a b" {"name" "ab"}
                                          "Loop" {"$ref" "#/components/parameters/Loop"}}}})]
    (is (= {"name" "x"} (oas/resolve-ref doc {"name" "x"})) "non ref is returned as is")
    (is (= {"name" "a"} (oas/resolve-ref doc {"$ref" "#/components/parameters/B"})) "chained ref")
    (is (= "/components/parameters/A"
           (:json-pointer (meta (oas/resolve-ref doc {"$ref" "#/components/parameters/A"}))))
        "resolved node keeps its own json-pointer")
    (is (= {"name" "ab"} (oas/resolve-ref doc {"$ref" "#/components/parameters/a%20b"}))
        "percent-encoded fragment")
    (doseq [ref ["#/components/parameters/Nope"
                 "#/components/parameters/Loop"
                 "other.json#/components/parameters/A"]]
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Cannot resolve \$ref"
                            (oas/resolve-ref doc {"$ref" ref}))
          ref))))

(deftest malformed-json-body-test
  (let [h (make-handler {})
        {:keys [status body]} (read-body-as-edn
                               (h {:request-method :post
                                   :headers {"content-type" "application/json"}
                                   :uri "/items"
                                   :body (input-stream "{nope")}))]
    (is (= 400 status))
    (is (= "#/http-problem-types/request-invalid-body" (get body "type")))
    (is (= "/paths/~1items/post/requestBody/content/application~1json/schema"
           (get-in body ["errors" 0 "pointer"])))))

(deftest missing-content-type-test
  (let [h (make-handler {})
        {:keys [status body]} (read-body-as-edn
                               (h {:request-method :post
                                   :uri "/items"
                                   :body (input-stream "{\"name\":\"a\",\"value\":1}")}))]
    (is (= 400 status))
    (is (= "#/http-problem-types/request-invalid-content-type" (get body "type")))))

(deftest query-param-values-test
  (let [h (test-routing-handler {[:get "/search"] (fn [_] {:status 200})}
                             "classpath://schema/oas/3.1/params.json")
        status (fn [qs] (:status (h {:request-method :get :uri "/search" :query-string qs})))]
    (is (= 200 (status "tags=a&tags=b")) "repeated param as array")
    (is (= 200 (status "tags=a")) "single value for array param")
    (is (= 200 (status "limit=5")))
    (is (= 400 (status "limit=abc")))
    (is (= 200 (status "q=a%22b%5Cc")) "quote and backslash")
    (is (= 200 (status "q=%01")) "control character")))

(defn bodies-handler
  [& {:as opts}]
  (let [seen (atom nil)
        record (fn [request] (reset! seen request) {:status 204})]
    {:seen seen
     :handler (test-routing-handler {[:post "/text"] record
                                  [:post "/json"] record
                                  [:post "/form"] record
                                  [:post "/files"] record
                                  [:post "/nobody"] record
                                  [:get "/health"] (fn [request] ((:health-response opts) request))
                                  [:get "/ranged"] (fn [request] ((:ranged-response opts) request))
                                  [:post "/binary"] (fn [_] {:status 200
                                                             :headers {"content-type" "text/plain"}
                                                             :body "ok"})}
                                 "classpath://schema/oas/3.1/bodies.json"
                                 (merge {:validate-response response/validate} opts))}))

(deftest non-json-request-body-test
  (let [{:keys [seen handler]} (bodies-handler)]
    (is (= 204 (:status (handler {:request-method :post
                                  :uri "/text"
                                  :headers {"content-type" "text/plain"}
                                  :body (input-stream "hello world")}))))
    (is (= "hello world" (slurp (:body @seen)))
        "body is passed through untouched")))

(deftest unread-json-request-body-test
  (let [{:keys [seen handler]} (bodies-handler :read-request-json-body false)]
    (is (= 204 (:status (handler {:request-method :post
                                  :uri "/json"
                                  :headers {"content-type" "application/json"}
                                  :body (input-stream "{\"a\":\"é\"}")}))))
    (is (= "{\"a\":\"é\"}" (slurp (:body @seen)))
        "handler can read the original body")))

(deftest form-urlencoded-request-body-test
  (let [{:keys [seen handler]} (bodies-handler)
        post (fn [body]
               (read-body-as-edn
                (handler {:request-method :post
                          :uri "/form"
                          :headers {"content-type" "application/x-www-form-urlencoded"}
                          :body (input-stream body)})))]
    (is (= 204 (:status (post "a=1"))))
    (is (= {"a" "1"} (:form-params @seen)))
    (is (= "#/http-problem-types/request-invalid-body"
           (get-in (post "a=x") [:body "type"])))
    (is (= "#/http-problem-types/request-invalid-body"
           (get-in (post "b=1") [:body "type"])))))

(deftest non-json-response-body-test
  (let [health (fn [body]
                 ((:handler (bodies-handler
                             :health-response (fn [_] {:status 200
                                                       :headers {"Content-Type" "text/plain"}
                                                       :body body})))
                  {:request-method :get :uri "/health"}))]
    (is (= {:status 200 :body "OK"} (select-keys (health "OK") [:status :body]))
        "string body validated as a string")
    (is (= {:status 500 :type "#/http-problem-types/response-invalid-body"}
           (let [{:keys [status body]} (read-body-as-edn (health "TOO LONG"))]
             {:status status :type (get body "type")})))
    (is (= "streamed" (slurp (:body (health (input-stream "streamed")))))
        "non string bodies are passed through untouched")))

(deftest validate-response-option-test
  (let [invalid-response {:status 201 :body {:name "yolo" :id item-id :value ""}}
        routes {[:post "/items"] (fn [_] invalid-response)}
        req (fn [] {:request-method :post
                    :headers {"content-type" "application/json"}
                    :uri "/items"
                    :body (input-stream "{\"name\": \"asdf\", \"value\":1.0}")})
        schema-path "classpath://schema/oas/3.1/store.json"]
    (is (= {:status 201 :body {"name" "yolo" "id" item-id "value" ""}}
           (read-body-as-edn ((test-routing-handler routes schema-path) (req))))
        "responses are not validated by default, json body is still encoded")
    (let [calls (atom [])
          h (test-routing-handler routes
                               schema-path
                               {:validate-response
                                (fn [response schema sub-schema opts]
                                  (swap! calls conj [response
                                                     (:schema-uri schema)
                                                     (:json-pointer (meta sub-schema))
                                                     (fn? (:validate-response opts))])
                                  (assoc response :status 299))})]
      (is (= 299 (:status (h (req)))) "validate-response fn return value is the response")
      (is (= [[invalid-response schema-path "/paths/~1items/post" true]] @calls)))))

(deftest response-status-range-test
  (let [ranged (fn [status body]
                 (let [{:keys [status body]}
                       (read-body-as-edn
                        ((:handler (bodies-handler
                                    :ranged-response (fn [_] {:status status :body body})))
                         {:request-method :get :uri "/ranged"}))]
                   [status (get body "type" body)]))]
    (is (= [201 {"a" 1}] (ranged 201 {:a 1})) "exact status wins over range")
    (is (= [202 {"b" 1}] (ranged 202 {:b 1})) "range status")
    (is (= [500 "#/http-problem-types/response-invalid-body"] (ranged 202 {:a 1}))
        "range schema is applied")
    (is (= [404 {"c" 1}] (ranged 404 {:c 1})) "default when no exact or range status")))

(deftest header-params-test
  (let [h (test-routing-handler {[:get "/search"] (fn [_] {:status 200})
                              [:get "/headers"] (fn [_] {:status 200})}
                             "classpath://schema/oas/3.1/params.json")
        call (fn [headers]
               (let [{:keys [status body]} (read-body-as-edn
                                            (h {:request-method :get :uri "/headers" :headers headers}))]
                 [status (get body "type")]))]
    (is (= [200 nil] (call {"x-request-id" item-id})) "Accept header param is ignored")
    (is (= [200 nil] (call {"x-request-id" item-id "x-count" "3"})))
    (is (= [400 "#/http-problem-types/request-missing-header-parameter"] (call {})))
    (is (= [400 "#/http-problem-types/request-invalid-header-parameters"]
           (call {"x-request-id" "nope"})))
    (is (= [400 "#/http-problem-types/request-invalid-header-parameters"]
           (call {"x-request-id" item-id "x-count" "x"})))))

(deftest cookie-params-test
  (let [seen (atom nil)
        h (test-routing-handler {[:get "/search"] (fn [_] {:status 200})
                              [:get "/headers"] (fn [_] {:status 200})
                              [:get "/cookies"] (fn [request] (reset! seen request) {:status 200})}
                             "classpath://schema/oas/3.1/params.json")
        call (fn [request]
               (let [{:keys [status body]} (read-body-as-edn
                                            (h (merge {:request-method :get :uri "/cookies"} request)))]
                 [status (get body "type")]))]
    (is (= [200 nil] (call {:headers {"cookie" "session=abcd"}})))
    (is (= {"session" {:value "abcd"}} (:cookies @seen)) "handler receives parsed cookies")
    (is (= [200 nil] (call {:cookies {"session" {:value "abcd"}}})) "already parsed cookies")
    (is (= [400 "#/http-problem-types/request-missing-cookie-parameter"] (call {})))
    (is (= [400 "#/http-problem-types/request-invalid-cookie-parameters"]
           (call {:headers {"cookie" "session=ab"}})))))

(deftest routing-handler*-default-options-test
  (let [h (l/routing-handler* {[:get "/item/{itemId}"] (fn [request]
                                                         {:status 200
                                                          :body (:path-params request)})
                               [:post "/item/{itemId}"] (fn [_] {:status 200})}
                              "classpath://test_path_params.json")]
    (is (= {:status 200 :body {"itemId" item-id}}
           (read-body-as-edn (h {:request-method :get :uri (str "/item/" item-id)}))))))

(deftest response-headers-case-insensitive-test
  (let [h (make-handler {:headers-test-response
                         {:status 200
                          :headers {"content-type" "application/json"
                                    "x-required-header" "present"
                                    "X-OPTIONAL-HEADER" 42}
                          :body {:ok true}}}
                        {})
        {:keys [status body]} (read-body-as-edn (h {:request-method :get :uri "/headers-test"}))]
    (is (= 500 status) "headers are matched regardless of case")
    (is (= "Invalid Response Header: X-Optional-Header" (get body "title")))))

(deftest path-level-params-test
  (let [h (test-routing-handler {[:get "/search"] (fn [_] {:status 200})
                              [:get "/headers"] (fn [_] {:status 200})
                              [:get "/cookies"] (fn [_] {:status 200})
                              [:get "/levels/{id}"] (fn [_] {:status 200})}
                             "classpath://schema/oas/3.1/params.json")
        call (fn [id qs]
               (let [{:keys [status body]} (read-body-as-edn
                                            (h {:request-method :get
                                                :uri (str "/levels/" id)
                                                :query-string qs}))]
                 [status (get body "type")]))]
    (is (= [200 nil] (call item-id "q=1")) "operation param overrides path-level required")
    (is (= [200 nil] (call item-id "q=1&mode=b")))
    (is (= [400 "#/http-problem-types/request-invalid-query-parameters"] (call item-id "q=1&mode=a"))
        "operation param schema overrides path-level one")
    (is (= [400 "#/http-problem-types/request-missing-query-parameter"] (call item-id nil))
        "path-level query param")
    (is (= [400 "#/http-problem-types/request-invalid-path-parameters"] (call "nope" "q=1"))
        "path-level path param")))

(deftest content-params-test
  (let [h (test-routing-handler {[:get "/content-params"] (fn [_] {:status 200})}
                             "classpath://schema/oas/3.1/params.json")
        call (fn [qs]
               (let [{:keys [status body]} (read-body-as-edn
                                            (h {:request-method :get
                                                :uri "/content-params"
                                                :query-string qs}))]
                 [status (get body "type")]))
        invalid [400 "#/http-problem-types/request-invalid-query-parameters"]]
    (is (= [200 nil] (call "filter=%7B%22a%22%3A1%7D")) "json content param")
    (is (= invalid (call "filter=%7B%7D")))
    (is (= invalid (call "filter=nope")) "malformed json content param")
    (is (= [200 nil] (call "raw=ab")) "non json content param validated as a string")
    (is (= invalid (call "raw=abc")))))

(deftest mime-type-specificity-test
  (let [content {"content" {"*/*" {"schema" :any}
                            "application/*" {"schema" :application}
                            "application/json" {"schema" :json}}}]
    (is (= :json (mime-type/match-schema-mime-type content "application/json")))
    (is (= :json (mime-type/match-schema-mime-type content "application/json; charset=utf-8")))
    (is (= :application (mime-type/match-schema-mime-type content "application/xml")))
    (is (= :any (mime-type/match-schema-mime-type content "text/plain"))))
  (is (mime-type/match-mime-type? "application/json" "Application/JSON"))
  (is (mime-type/match-mime-type? "Application/*" "application/xml")))

(deftest media-type-without-schema-test
  (let [{:keys [handler]} (bodies-handler)]
    (is (= {:status 200 :body "ok"}
           (select-keys (handler {:request-method :post
                                  :uri "/binary"
                                  :headers {"content-type" "application/octet-stream"}
                                  :body (input-stream "bytes")})
                        [:status :body])))))

(deftest empty-body-stream-test
  (let [h (make-handler {})]
    (is (= "#/http-problem-types/request-missing-body"
           (get-in (read-body-as-edn
                    (h {:request-method :post
                        :headers {"content-type" "application/json"}
                        :uri "/items"
                        :body (input-stream "")}))
                   [:body "type"]))
        "required body with empty stream is missing")
    (is (= 204 (:status (h {:request-method :post
                            :headers {"content-type" "application/json"}
                            :uri "/notes"
                            :body (input-stream "")})))
        "optional body with empty stream is accepted")))

(deftest json-pointer-empty-tokens-test
  (is (= ["a" ""] (vec (jp/parse-json-pointer "/a/"))))
  (is (= ["" ""] (vec (jp/parse-json-pointer "//"))))
  (is (= 1 (jp/query {"a" {"" 1}} "/a/"))))

(deftest json-pointer-invalid-test
  (is (= :s-exp.legba.json-pointer/invalid-pointer
         (try (jp/parse-json-pointer "nope")
              (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))))

(deftest route-coverage-test
  (let [schema "classpath://schema/oas/3.1/refs.json"]
    (is (thrown-with-msg? clojure.lang.ExceptionInfo
                          #"Missing handlers for \[\"/things/\{thingId\}\" :post\]"
                          (l/routing-handler {} schema)))
    (is (fn? (l/routing-handler {[:post "/things/{thingId}"] (fn [_] {:status 200})} schema)))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo
                          #"Missing handlers"
                          (l/ensure-route-coverage! {} (oas/read-schema schema))))))

(deftest json-response-body-encoding-test
  (let [call (fn [response & {:as opts}]
               ((:handler (apply bodies-handler
                                 :ranged-response (fn [_] response)
                                 (mapcat identity opts)))
                {:request-method :get :uri "/ranged"}))
        no-validation {:validate-response (fn [response _ _ _] response)}
        json {"content-type" "application/json"}
        body-of (fn [{:keys [body]}] (if (string? body) body (slurp body)))]
    (is (= "{\"a\":1}" (body-of (call {:status 201 :headers json :body (input-stream "{\"a\":1}")})))
        "stream bodies are sent untouched")
    (is (= "{\"a\":1}" (body-of (call {:status 201 :headers json :body "{\"a\":1}"} no-validation)))
        "string bodies are sent untouched")
    (is (= "{\"title\":\"nope\"}"
           (body-of (call {:status 404
                           :headers {"content-type" "application/problem+json"}
                           :body "{\"title\":\"nope\"}"}
                          no-validation))))
    (is (= {:status 201 :body "{\"a\":1}"}
           (select-keys (call {:status 201 :headers json :body "{\"a\":1}"}) [:status :body]))
        "string bodies are validated as json")
    (is (= [500 "#/http-problem-types/response-invalid-body"]
           (let [{:keys [status body]} (read-body-as-edn (call {:status 201 :headers json :body "{}"}))]
             [status (get body "type")])))
    (is (= [500 "#/http-problem-types/response-invalid-body"]
           (let [{:keys [status body]} (read-body-as-edn (call {:status 201 :headers json :body "{nope"}))]
             [status (get body "type")]))
        "malformed json string body")
    (is (= "{\"a\":1}" (body-of (call {:status 201 :headers json :body {:a 1}})))
        "collections are encoded")))

(deftest multipart-file-fields-test
  (let [{:keys [seen handler]} (bodies-handler)
        file {:filename "a.bin"
              :content-type "application/octet-stream"
              :tempfile (doto (java.io.File/createTempFile "legba" ".bin") .deleteOnExit)
              :size 0}
        post (fn [params]
               (let [{:keys [status body]} (read-body-as-edn
                                            (handler {:request-method :post
                                                      :uri "/files"
                                                      :headers {"content-type" "multipart/form-data; boundary=x"}
                                                      :multipart-params params}))]
                 [status (get body "type")]))]
    (is (= [204 nil] (post {"file" file "name" "n"})))
    (is (= file (get-in @seen [:multipart-params "file"])) "handler receives the file")
    (is (= [204 nil] (post {"file" (-> file (dissoc :tempfile) (assoc :bytes (byte-array 0))) "attachments" [file file]}))
        "multiple files and byte-array store files")
    (is (= [400 "#/http-problem-types/request-invalid-body"] (post {"name" "n"})))))

(deftest multipart-parsing-test
  (let [{:keys [seen handler]} (bodies-handler)
        body (str "--x\r\n"
                  "Content-Disposition: form-data; name=\"file\"; filename=\"a.bin\"\r\n"
                  "Content-Type: application/octet-stream\r\n\r\n"
                  "data\r\n"
                  "--x\r\n"
                  "Content-Disposition: form-data; name=\"name\"\r\n\r\n"
                  "n\r\n"
                  "--x--\r\n")
        response (handler {:request-method :post
                           :uri "/files"
                           :headers {"content-type" "multipart/form-data; boundary=x"
                                     "content-length" (str (count body))}
                           :body (input-stream body)})]
    (is (= 204 (:status response)))
    (is (= "n" (get-in @seen [:multipart-params "name"])))
    (is (= "a.bin" (get-in @seen [:multipart-params "file" :filename])))
    (is (= {"name" "already parsed"}
           (do (handler {:request-method :post
                         :uri "/files"
                         :headers {"content-type" "multipart/form-data; boundary=x"}
                         :multipart-params {"name" "already parsed" "file" {:filename "b.bin"}}})
               (select-keys (:multipart-params @seen) ["name"])))
        "already parsed multipart params are kept")))

(deftest malformed-multipart-test
  (let [{:keys [handler]} (bodies-handler)
        {:keys [status body]} (read-body-as-edn
                               (handler {:request-method :post
                                         :uri "/files"
                                         :headers {"content-type" "multipart/form-data"}
                                         :body (input-stream "garbage")}))]
    (is (= [400 "#/http-problem-types/request-invalid-body"] [status (get body "type")]))))

(deftest array-params-test
  (let [h (test-routing-handler {} "classpath://schema/oas/3.1/params.json")
        status (fn [qs & [headers]]
                 (:status (h {:request-method :get :uri "/arrays" :query-string qs :headers (or headers {})})))]
    (is (= 200 (status "nums=1&nums=2")))
    (is (= 200 (status "nums=5")) "single value of exploded array")
    (is (= 400 (status "nums=abc")) "single value items are validated")
    (is (= 200 (status "ids=1,2,3")) "explode false splits on comma")
    (is (= 400 (status "ids=1,x")))
    (is (= 400 (status "ids=abc")))
    (is (= 200 (status "piped=1|2")))
    (is (= 400 (status "piped=1|x")))
    (is (= 200 (status nil {"x-ids" "1,2"})) "simple style header array")
    (is (= 400 (status nil {"x-ids" "1,x"})))))

(deftest path-params-decoding-test
  (let [seen (atom nil)
        h (test-routing-handler {[:get "/decoded/{id}"] (fn [request] (reset! seen request) {:status 200})}
                                "classpath://schema/oas/3.1/params.json")]
    (is (= 200 (:status (h {:request-method :get :uri "/decoded/a%20b"}))))
    (is (= "a b" (get-in @seen [:path-params :id])))
    (is (= 200 (:status (h {:request-method :get :uri "/decoded/a+b"}))))
    (is (= "a+b" (get-in @seen [:path-params :id])) "+ is not a space in paths")))

(deftest param-names-test
  (let [h (test-routing-handler {} "classpath://schema/oas/3.1/params.json")
        status (fn [qs] (:status (h {:request-method :get :uri "/names" :query-string qs})))]
    (is (= 200 (status "page%2Fsize=10")))
    (is (= 400 (status "page%2Fsize=x")) "names containing / are looked up as is")))

(deftest multipart-content-type-test
  (is (json/multipart-content-type? "multipart/form-data; boundary=x"))
  (is (json/multipart-content-type? "multipart/form-data ; boundary=x"))
  (is (json/form-urlencoded-content-type? "application/x-www-form-urlencoded ; charset=utf-8"))
  (is (not (json/multipart-content-type? "multipart/form-datax"))))

(deftest resolve-ref-errors-test
  (let [doc (jp/annotate-tree {"components" {"list" [{"name" "a"}] "s" "x"}})]
    (doseq [ref ["#/components/list/9"
                 "#/components/s/x"
                 "#/components/%zz"]]
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Cannot resolve \$ref"
                            (oas/resolve-ref doc {"$ref" ref}))
          ref))))

(deftest multi-valued-response-header-test
  (let [h (make-handler {:headers-test-response
                         {:status 200
                          :headers {"content-type" "application/json"
                                    "X-Required-Header" ["a" "b"]}
                          :body {:ok true}}}
                        {})]
    (is (= 200 (:status (h {:request-method :get :uri "/headers-test"}))))))

(deftest multipart-not-parsed-without-multipart-body-test
  (let [{:keys [seen handler]} (bodies-handler)
        body (str "--x\r\n"
                  "Content-Disposition: form-data; name=\"f\"; filename=\"a.bin\"\r\n\r\n"
                  "data\r\n"
                  "--x--\r\n")]
    (is (= 204 (:status (handler {:request-method :post
                                  :uri "/nobody"
                                  :headers {"content-type" "multipart/form-data; boundary=x"
                                            "content-length" (str (count body))}
                                  :body (input-stream body)}))))
    (is (not (contains? @seen :multipart-params))
        "multipart bodies are only parsed for operations accepting them")))

(deftest json-trailing-tokens-test
  (let [{:keys [handler]} (bodies-handler)
        {:keys [status body]} (read-body-as-edn
                               (handler {:request-method :post
                                         :uri "/json"
                                         :headers {"content-type" "application/json"}
                                         :body (input-stream "{\"a\":1} garbage")}))]
    (is (= [400 "#/http-problem-types/request-invalid-body"] [status (get body "type")]))))

(deftest object-params-test
  (let [h (test-routing-handler {} "classpath://schema/oas/3.1/params.json")
        call (fn [qs]
               (let [{:keys [status body]} (read-body-as-edn
                                            (h {:request-method :get :uri "/objects" :query-string qs}))]
                 [status (get body "type")]))
        invalid [400 "#/http-problem-types/request-invalid-query-parameters"]]
    (is (= [200 nil] (call "R=1&G=2")) "form exploded object from its properties")
    (is (= invalid (call "R=x")))
    (is (= [400 "#/http-problem-types/request-missing-query-parameter"] (call "other=1")))
    (is (= [200 nil] (call "R=1&filter%5Ba%5D=1&filter%5Bb%5D=s")) "deepObject")
    (is (= invalid (call "R=1&filter%5Ba%5D=x")))
    (is (= [200 nil] (call "R=1&pt=x,1,y,2")) "form object with explode false")
    (is (= invalid (call "R=1&pt=x,a")))
    (is (= invalid (call "R=1&pt=x")) "odd number of key/values")))

(deftest unsupported-params-test
  (let [spec (fn [param]
               (jsonista/write-value-as-string
                {"openapi" "3.1.0"
                 "info" {"title" "t" "version" "1"}
                 "paths" {"/x/{p}" {"get" {"parameters" [{"name" "p" "in" "path" "required" true
                                                          "schema" {"type" "string"}}
                                                         param]
                                           "responses" {"200" {"description" "ok"}}}}}}))
        build (fn [param]
                (l/routing-handler {[:get "/x/{p}"] (fn [_] {:status 200})}
                                   (spec param)
                                   {:schema-src-type :string}))
        object {"type" "object" "properties" {"a" {"type" "string"}}}]
    (doseq [param [{"name" "p" "in" "path" "required" true "style" "label" "schema" {"type" "string"}}
                   {"name" "p" "in" "path" "required" true "style" "matrix" "schema" {"type" "string"}}
                   {"name" "q" "in" "query" "style" "deepObject" "schema" {"type" "string"}}
                   {"name" "q" "in" "query" "style" "pipeDelimited" "schema" object}
                   {"name" "h" "in" "header" "schema" object}
                   {"name" "q" "in" "query" "schema" {"type" "object"}}]]
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Unsupported parameter"
                            (build param))
          (pr-str param)))
    (is (fn? (build {"name" "q" "in" "query" "style" "deepObject" "schema" object})))
    (is (fn? (build {"name" "q" "in" "query" "explode" false "schema" {"type" "object"}}))
        "non exploded free-form objects are supported")))

(deftest path-item-ref-test
  (let [spec (jsonista/write-value-as-string
              {"openapi" "3.1.0"
               "info" {"title" "t" "version" "1"}
               "components" {"pathItems" {"Pinged" {"get" {"parameters" [{"name" "limit" "in" "query"
                                                                          "required" true
                                                                          "schema" {"type" "integer"}}]
                                                           "responses" {"200" {"description" "ok"}}}}}}
               "paths" {"/ping" {"$ref" "#/components/pathItems/Pinged"}}})
        ;; the bundled OpenAPI 3.1 schema does not allow path item $refs
        opts {:schema-src-type :string :validate-schema false}
        h (l/routing-handler {[:get "/ping"] (fn [_] {:status 200})} spec opts)
        call (fn [qs]
               (let [{:keys [status body]} (read-body-as-edn
                                            (h {:request-method :get :uri "/ping" :query-string qs}))]
                 [status (get body "type")]))]
    (is (= [200 nil] (call "limit=1")))
    (is (= [400 "#/http-problem-types/request-missing-query-parameter"] (call nil)))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Missing handlers"
                          (l/routing-handler {} spec opts))
        "path item $ref operations are covered")))

(deftest invalid-response-ex-data-test
  (let [h (l/routing-handler* (assoc (into {}
                                           (map (fn [coords] [coords (fn [_] {:status 200})]))
                                           (keys (oas/schema->routes-schema
                                                  (oas/read-schema "classpath://schema/oas/3.1/bodies.json"))))
                                     [:get "/ranged"] (fn [_] {:status 201 :body {:b 1}}))
                              "classpath://schema/oas/3.1/bodies.json"
                              {:validate-response response/validate})
        data (try (h {:request-method :get :uri "/ranged"})
                  (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :s-exp.legba.response/invalid-body (:type data)))
    (is (= "{\"b\":1}" (get-in data [:response :body]))
        "the response in the error is encoded, ready to be sent")))

(deftest strict-json-body-types-test
  (let [response (atom nil)
        h (test-routing-handler {[:get "/items"] (fn [_] @response)}
                                "classpath://schema/oas/3.1/store.json"
                                {:validate-response response/validate})
        item {:id item-id :name "foo" :value 1.0}]
    (is (= 400 (:status (h {:request-method :post
                            :uri "/items"
                            :headers {"content-type" "application/json"}
                            :body (input-stream "{\"name\":\"x\",\"value\":\"1.5\"}")})))
        "a json string is not a number")
    (reset! response {:status 200 :body [item]})
    (is (= 200 (:status (h {:request-method :get :uri "/items"}))))
    (reset! response {:status 200 :body item})
    (is (= 500 (:status (h {:request-method :get :uri "/items"})))
        "an object is not an array")))

(deftest single-values-and-header-lists-test
  (let [spec (jsonista/write-value-as-string
              {"openapi" "3.1.0"
               "info" {"title" "t" "version" "1"}
               "paths" {"/form" {"post" {"requestBody" {"content" {"application/x-www-form-urlencoded"
                                                                    {"schema" {"type" "object"
                                                                               "properties" {"tags" {"type" "array" "items" {"type" "string"}}}}}
                                                                    "multipart/form-data"
                                                                    {"schema" {"type" "object"
                                                                               "properties" {"files" {"type" "array"
                                                                                                      "items" {"type" "string" "format" "binary"}}}}}}}
                                         "responses" {"204" {"description" "ok"}}}}
                        "/headers" {"get" {"parameters" [{"name" "X-Ids" "in" "header"
                                                          "schema" {"type" "array" "items" {"type" "integer"}}}]
                                           "responses" {"200" {"description" "ok"
                                                               "headers" {"X-Codes" {"schema" {"type" "array"
                                                                                               "items" {"type" "integer"}}}}}}}}}})
        response (atom {:status 200})
        h (l/routing-handler {[:post "/form"] (fn [_] {:status 204})
                              [:get "/headers"] (fn [_] @response)}
                             spec
                             {:schema-src-type :string :validate-response response/validate})
        headers-status (fn [request-headers]
                         (:status (h {:request-method :get :uri "/headers" :headers request-headers})))]
    (is (= 204 (:status (h {:request-method :post
                            :uri "/form"
                            :headers {"content-type" "application/x-www-form-urlencoded"}
                            :body (input-stream "tags=a")})))
        "single form value for an array property")
    (is (= 204 (:status (h {:request-method :post
                            :uri "/form"
                            :headers {"content-type" "multipart/form-data; boundary=x"}
                            :multipart-params {"files" {:filename "a.bin"}}})))
        "single file for an array property")
    (is (= 200 (headers-status {"x-ids" "1, 2"})) "header lists with whitespace")
    (reset! response {:status 200 :headers {"X-Codes" "1, 2"}})
    (is (= 200 (headers-status {})) "response header lists with whitespace")
    (reset! response {:status 200 :headers {"X-Codes" 42}})
    (is (= 200 (headers-status {})) "non string response header value")))
