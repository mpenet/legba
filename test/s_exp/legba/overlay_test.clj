(ns s-exp.legba.overlay-test
  (:require [clojure.test :refer [deftest is testing]]
            [jsonista.core :as json]
            [s-exp.legba.overlay :as overlay]))

(def base-schema
  ;; Minimal OpenAPI schema as JSON string
  "{\"openapi\": \"3.1.0\",
    \"info\": {\"title\": \"Test API\", \"version\": \"1.0.0\"},
    \"paths\": {\"/item\": {\"get\": {\"x-private\": \"secret-data\"}}}}")

(def overlay-rm-x-private
  "{\"actions\": [
      {\"target\": \"$..['x-private']\", \"remove\": true}
    ]}")

(def overlay-update-title
  "{\"actions\": [
      {\"target\": \"$.info.title\", \"update\": \"Overlayed Title\"}
    ]}")

(deftest apply-overlay-remove-test
  (testing "removes x-private from schema"
    (let [out-json (overlay/apply base-schema overlay-rm-x-private)
          out-map (json/read-value out-json)]
      (is (nil? (get-in out-map ["paths" "/item" "get" "x-private"]))))))

(deftest apply-overlay-update-test
  (testing "updates info.title in schema"
    (let [out-json (overlay/apply base-schema overlay-update-title)
          out-map (json/read-value out-json)]
      (is (= "Overlayed Title" (get-in out-map ["info" "title"]))))))

(deftest apply-overlay-combined-test
  (testing "removes x-private and updates info.title"
    (let [overlay-combined
          "{\"actions\": [
                {\"target\": \"$.info.title\", \"update\": \"Overlayed Title\"},
                {\"target\": \"$..['x-private']\", \"remove\": true}
            ]}"
          out-json (overlay/apply base-schema overlay-combined)
          out-map (json/read-value out-json)]
      (is (= "Overlayed Title" (get-in out-map ["info" "title"])))
      (is (nil? (get-in out-map ["paths" "/item" "get" "x-private"]))))))

(def base-schema-with-tags
  (json/write-value-as-string
   {"openapi" "3.1.0"
    "info" {"title" "Test API" "version" "1.0.0" "contact" {"email" "a@b.c"}}
    "tags" [{"name" "a"}]
    "paths" {}}))

(defn- apply-actions
  [schema actions]
  (json/read-value (overlay/apply schema (json/write-value-as-string {"actions" actions}))))

(deftest apply-overlay-update-merge-test
  (testing "update is merged into target objects"
    (is (= {"title" "Test API"
            "version" "1.0.0"
            "x-a" 1
            "contact" {"email" "a@b.c" "name" "n"}}
           (get (apply-actions base-schema-with-tags
                               [{"target" "$.info"
                                 "update" {"x-a" 1 "contact" {"name" "n"}}}])
                "info")))))

(deftest apply-overlay-update-append-test
  (testing "update is appended to target arrays"
    (is (= [{"name" "a"} {"name" "b"}]
           (get (apply-actions base-schema-with-tags
                               [{"target" "$.tags" "update" {"name" "b"}}])
                "tags")))))

(deftest apply-overlay-remove-ignores-update-test
  (testing "update has no impact when remove is true"
    (is (nil? (get-in (apply-actions base-schema-with-tags
                                     [{"target" "$.info.contact"
                                       "remove" true
                                       "update" {"name" "n"}}])
                      ["info" "contact"])))))

(deftest apply-overlay-missing-target-test
  (testing "actions with targets matching nothing are no-ops"
    (is (= (json/read-value base-schema-with-tags)
           (apply-actions base-schema-with-tags
                          [{"target" "$.nope" "update" {"x" 1}}
                           {"target" "$.nope" "remove" true}])))))

(deftest apply-overlay-update-values-mutable-test
  (testing "values inserted by update can be changed by later actions"
    (is (= {"title" "Test API" "version" "1.0.0" "contact" {"email" "a@b.c"} "x-a" {"c" 2}}
           (get (apply-actions base-schema-with-tags
                               [{"target" "$.info" "update" {"x-a" {"b" 1 "c" 2}}}
                                {"target" "$.info.x-a.b" "remove" true}])
                "info"))))
  (testing "values inserted at several targets are independent"
    (is (= [{"name" "a" "x" {"y" 1 "z" 2}} {"name" "b" "x" {"y" 1}}]
           (get (apply-actions (json/write-value-as-string {"tags" [{"name" "a"} {"name" "b"}]})
                               [{"target" "$.tags[*]" "update" {"x" {"y" 1}}}
                                {"target" "$.tags[0].x" "update" {"z" 2}}])
                "tags")))))
