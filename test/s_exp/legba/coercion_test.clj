(ns s-exp.legba.coercion-test
  (:require [clojure.test :refer [deftest is]]
            [s-exp.legba.coercion :as coercion]
            [s-exp.legba.json-pointer :as jp]))

(def openapi-schema
  (jp/annotate-tree
   {"components" {"schemas" {"Int" {"type" "integer"}}}}))

(defn- coerce [value-schema v]
  (coercion/coerce openapi-schema value-schema v))

(deftest coerce-scalars-test
  (is (= 5 (coerce {"type" "integer"} "5")))
  (is (= 123456789012345678901234567890N
         (bigint (coerce {"type" "integer"} "123456789012345678901234567890"))))
  (is (= 1.5M (coerce {"type" "number"} "1.5")))
  (is (= true (coerce {"type" "boolean"} "true")))
  (is (= false (coerce {"type" "boolean"} "false")))
  (is (= "5" (coerce {"type" "string"} "5")))
  (is (= "5" (coerce {"type" ["string" "integer"]} "5")) "strings are kept when allowed")
  (is (= 5 (coerce {"type" ["null" "integer"]} "5")))
  (is (= 5 (coerce {"oneOf" [{"type" "integer"} {"type" "boolean"}]} "5")))
  (is (= 5 (coerce {"$ref" "#/components/schemas/Int"} "5")))
  (is (= "5" (coerce {} "5")) "untyped schemas keep strings"))

(deftest coerce-invalid-values-test
  (is (= "abc" (coerce {"type" "integer"} "abc")))
  (is (= "1.5" (coerce {"type" "integer"} "1.5")))
  (is (= "yes" (coerce {"type" "boolean"} "yes")))
  (is (= 42 (coerce {"type" "string"} 42)) "non strings are left as is"))

(deftest coerce-collections-test
  (is (= [1 2] (coerce {"type" "array" "items" {"$ref" "#/components/schemas/Int"}} ["1" "2"])))
  (is (= [5] (coerce {"type" "array" "items" {"type" "integer"}} "5")) "single values are one element arrays")
  (is (= "5" (coerce {"type" ["string" "array"]} "5")) "strings are kept when allowed")
  (is (= {"a" 1 "b" "x" "c" true}
         (coerce {"type" "object"
                  "properties" {"a" {"type" "integer"} "b" {"type" "string"}}
                  "additionalProperties" {"type" "boolean"}}
                 {"a" "1" "b" "x" "c" "true"}))))
