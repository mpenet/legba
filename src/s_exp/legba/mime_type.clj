(ns s-exp.legba.mime-type
  "Matching of content-types against OpenAPI \"content\" media type keys,
  including wildcards"
  (:require [clojure.string :as str]))

(defn- parse-mime-type
  [s]
  (some->> s
           (re-find #"(?i)([a-z0-9\+\-\.\*]+)\/([a-z0-9\+\-\.\*]+)")
           next
           (map str/lower-case)))

(def ^:private memo-parse-mime-type
  (memoize parse-mime-type))

(defn match-mime-type?
  [mime-type-ptn mime-type]
  (or (= mime-type-ptn mime-type)
      (= mime-type-ptn "*")
      (= mime-type-ptn "*/*")
      (let [[ptn-mime-ns ptn-mime-val] (memo-parse-mime-type mime-type-ptn)
            [mime-ns mime-val] (parse-mime-type mime-type)]
        (and (or (= "*" ptn-mime-ns)
                 (= mime-ns ptn-mime-ns))
             (or (= "*" ptn-mime-val)
                 (= mime-val ptn-mime-val))))))

(defn- specificity
  "Ranks `mime-type-ptn`: media types first, then subtype wildcards (ex:
  `application/*`), then full wildcards"
  [mime-type-ptn]
  (let [[ptn-mime-ns ptn-mime-val] (memo-parse-mime-type mime-type-ptn)]
    (cond
      (or (nil? ptn-mime-ns) (= "*" ptn-mime-ns)) 0
      (= "*" ptn-mime-val) 1
      :else 2)))

(defn match-media-type
  "Matches `content-type` with `schema` \"content\", returns the matching Media
  Type Object. The most specific matching media type wins"
  [schema content-type]
  (when-let [matches (seq (filter (fn [[schema-mime-type-key _]]
                                    (match-mime-type? schema-mime-type-key content-type))
                                  (get schema "content")))]
    (val (apply max-key (comp specificity key) matches))))

(defn match-schema-mime-type
  "Matches `content-type` with `schema`, return resulting `sub-schema`. The most
  specific matching media type wins"
  [schema content-type]
  (get (match-media-type schema content-type) "schema"))
