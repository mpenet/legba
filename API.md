# Table of contents
-  [`s-exp.legba`](#s-exp.legba)  - Builds ring handlers and middlewares validating requests and responses against an OpenAPI 3.1 schema, routing requests to the matching handler.
    -  [`default-options`](#s-exp.legba/default-options) - Default options used by openapi-handler.
    -  [`ensure-route-coverage!`](#s-exp.legba/ensure-route-coverage!) - Checks that a map of openapi-handlers covers all paths defined by the schema.
    -  [`handlers`](#s-exp.legba/handlers) - From a map of [method path] -> ring handler returns a map of [method path] -> openapi-wrapped-handler.
    -  [`middlewares`](#s-exp.legba/middlewares) - From a sequence of [method path] tuples returns a map of [method path] -> openapi validation middlewares.
    -  [`routing-handler`](#s-exp.legba/routing-handler) - Same as <code>routing-handler*</code> but wraps with <code>s-exp.legba.middleware/wrap-error-response</code> middleware turning exceptions into nicely formatted error responses.
    -  [`routing-handler*`](#s-exp.legba/routing-handler*) - Takes a map of routes as [method path] -> ring-handler, turns them into a map of routes to openapi handlers then creates a handler that will dispatch on the appropriate openapi handler from a potential router match.
-  [`s-exp.legba.coercion`](#s-exp.legba.coercion)  - Conversion of string values, such as parameters, headers or form fields, to the json types of their schemas before validation.
    -  [`coerce`](#s-exp.legba.coercion/coerce) - Returns <code>v</code> converted with <code>(coercer openapi-schema value-schema)</code>.
    -  [`coercer`](#s-exp.legba.coercion/coercer) - Returns a fn converting the strings of a value to the json types of <code>value-schema</code> where possible.
    -  [`resolve-schema`](#s-exp.legba.coercion/resolve-schema) - Returns <code>value-schema</code>, following a local top level $ref.
    -  [`schema-types`](#s-exp.legba.coercion/schema-types) - Returns the set of json types allowed by <code>value-schema</code>, including the ones of its oneOf/anyOf/allOf schemas.
-  [`s-exp.legba.json`](#s-exp.legba.json)  - Simple utils to convert to and from jsonNode.
    -  [`-json-node->clj`](#s-exp.legba.json/-json-node->clj)
    -  [`JsonNodeToClj`](#s-exp.legba.json/JsonNodeToClj)
    -  [`bytes->json-node`](#s-exp.legba.json/bytes->json-node) - Takes JSON bytes and returns a Jackson JsonNode.
    -  [`clj->json-node`](#s-exp.legba.json/clj->json-node) - Takes a clj value and converts it to a Jackson JsonNode.
    -  [`clj->json-str`](#s-exp.legba.json/clj->json-str) - Takes a clj value and returns its JSON String representation.
    -  [`form-urlencoded-content-type?`](#s-exp.legba.json/form-urlencoded-content-type?) - Returns true if <code>content-type</code> is <code>application/x-www-form-urlencoded</code>.
    -  [`json-content-type?`](#s-exp.legba.json/json-content-type?) - Returns true if <code>content-type</code> is <code>application/json</code> or a <code>+json</code> structured syntax suffix type (ex: <code>application/problem+json</code>).
    -  [`json-mapper-default`](#s-exp.legba.json/json-mapper-default)
    -  [`json-node->clj`](#s-exp.legba.json/json-node->clj) - Takes a Jackson JsonNode returns an equivalent clj datastructure.
    -  [`json-node->str`](#s-exp.legba.json/json-node->str) - Takes a Jackson JsonNode and returns an equivalent String value.
    -  [`multipart-content-type?`](#s-exp.legba.json/multipart-content-type?) - Returns true if <code>content-type</code> is <code>multipart/form-data</code>.
    -  [`set-mapper-defaults!`](#s-exp.legba.json/set-mapper-defaults!) - Sets sane defaults on jsonista, without this jsonista will do mad stuff such as serializing POJO fields as json attributes or ignoring trailing content after a json value.
    -  [`str->json-node`](#s-exp.legba.json/str->json-node) - Takes a json-str String and returns a Jackson JsonNode.
    -  [`yaml-mapper`](#s-exp.legba.json/yaml-mapper)
    -  [`yaml-str->json-str`](#s-exp.legba.json/yaml-str->json-str) - Converts a YAML string to a JSON string.
-  [`s-exp.legba.json-pointer`](#s-exp.legba.json-pointer)  - Implementation of https://datatracker.ietf.org/doc/html/rfc6901 parser and resolver.
    -  [`add-pointer`](#s-exp.legba.json-pointer/add-pointer) - Adds :json-pointer metadata to <code>node</code>.
    -  [`annotate-tree`](#s-exp.legba.json-pointer/annotate-tree) - Walks tree and add <code>:json-pointer</code> metadata to every node.
    -  [`decode-token`](#s-exp.legba.json-pointer/decode-token) - Decodes a single reference token according to RFC 6901.
    -  [`encode-token`](#s-exp.legba.json-pointer/encode-token) - Encodes a single reference token according to RFC 6901.
    -  [`parse-json-pointer`](#s-exp.legba.json-pointer/parse-json-pointer) - Parses a JSON Pointer string into a sequence of reference tokens.
    -  [`pointer-append`](#s-exp.legba.json-pointer/pointer-append) - Adds value to existing json-pointer and returns a new one.
    -  [`query`](#s-exp.legba.json-pointer/query) - Resolves a JSON Pointer against a given JSON data structure.
-  [`s-exp.legba.json-schema`](#s-exp.legba.json-schema)  - JSON Schema validation utilities.
    -  [`read-schema`](#s-exp.legba.json-schema/read-schema) - Loads and builds a JSON Schema validator instance from a URI or file path.
    -  [`read-schema-str`](#s-exp.legba.json-schema/read-schema-str) - Loads and builds a JSON Schema validator from a raw JSON string <code>s</code>.
    -  [`schema`](#s-exp.legba.json-schema/schema) - Alias for <code>read-schema</code>.
    -  [`schema-registry-config`](#s-exp.legba.json-schema/schema-registry-config) - Default reusable <code>SchemaRegistryConfig</code> instance.
    -  [`validate`](#s-exp.legba.json-schema/validate) - Validates a value against a previously loaded or constructed schema.
    -  [`validate!`](#s-exp.legba.json-schema/validate!) - Validates a value against a given JSON Schema and throws if invalid.
    -  [`validate-schema!`](#s-exp.legba.json-schema/validate-schema!) - Validates a loaded JSON Schema against the JSON Schema draft 2020-12 meta-schema.
    -  [`validation-result`](#s-exp.legba.json-schema/validation-result) - Extracts and formats schema validation errors from a ValidationResult object.
-  [`s-exp.legba.middleware`](#s-exp.legba.middleware)  - Ring middlewares performing OpenAPI validation of a single operation and turning validation errors into rfc9457 problem responses.
    -  [`ex->response`](#s-exp.legba.middleware/ex->response)
    -  [`ex->rfc9457-type`](#s-exp.legba.middleware/ex->rfc9457-type)
    -  [`wrap-error-response`](#s-exp.legba.middleware/wrap-error-response) - Wraps handler with error checking middleware that will transform validation Exceptions to equivalent http response, as infered per <code>ex-&gt;response</code>.
    -  [`wrap-error-response-fn`](#s-exp.legba.middleware/wrap-error-response-fn)
    -  [`wrap-validation`](#s-exp.legba.middleware/wrap-validation) - Middleware that wraps a standard RING handler with OpenAPI request and response validation.
-  [`s-exp.legba.mime-type`](#s-exp.legba.mime-type)  - Matching of content-types against OpenAPI "content" media type keys, including wildcards.
    -  [`match-media-type`](#s-exp.legba.mime-type/match-media-type) - Matches <code>content-type</code> with <code>schema</code> "content", returns the matching Media Type Object.
    -  [`match-mime-type?`](#s-exp.legba.mime-type/match-mime-type?)
    -  [`match-schema-mime-type`](#s-exp.legba.mime-type/match-schema-mime-type) - Matches <code>content-type</code> with <code>schema</code>, return resulting <code>sub-schema</code>.
-  [`s-exp.legba.openapi-schema`](#s-exp.legba.openapi-schema)  - Loading, $ref resolution and validation of OpenAPI 3.1 schemas and of values against their sub-schemas.
    -  [`get-schema`](#s-exp.legba.openapi-schema/get-schema) - Returns json-schema from schema-registry at <code>schema-uri</code>/<code>json-pointer</code>.
    -  [`merge-path-parameters`](#s-exp.legba.openapi-schema/merge-path-parameters) - Adds path item level <code>path-parameters</code> to <code>operation</code> parameters.
    -  [`path-item`](#s-exp.legba.openapi-schema/path-item) - Returns the Path Item Object of <code>path</code> in <code>openapi-schema</code>, following a local $ref.
    -  [`read-schema`](#s-exp.legba.openapi-schema/read-schema) - Loads JSON or YAML schema from <code>schema-uri</code> and returns map (of :openapi-schema, :schema-uri, :schema-registry and :schemas, a cache of resolved schemas) that contains all the necessary information to perform <code>validate!</code> calls later (minus a JSON pointer).
    -  [`read-schema-str`](#s-exp.legba.openapi-schema/read-schema-str) - Loads a JSON or YAML OpenAPI schema from a raw string <code>s</code>.
    -  [`resolve-operation-refs`](#s-exp.legba.openapi-schema/resolve-operation-refs) - Resolves the Reference Objects of an operation <code>sub-schema</code>: parameters, requestBody, responses and response headers.
    -  [`resolve-ref`](#s-exp.legba.openapi-schema/resolve-ref) - Follows local <code>$ref</code>s (<code>#/...</code>) from <code>node</code> to the referenced node within <code>openapi-schema</code>.
    -  [`schema->routes-schema`](#s-exp.legba.openapi-schema/schema->routes-schema)
    -  [`schema-registry-config`](#s-exp.legba.openapi-schema/schema-registry-config) - Default reusable <code>SchemaRegistryConfig</code> instance.
    -  [`validate`](#s-exp.legba.openapi-schema/validate) - Validates a <code>val</code> against <code>schema</code>.
    -  [`validate-schema!`](#s-exp.legba.openapi-schema/validate-schema!) - Validates a user-provided JSON schema against the OpenAPI 3.1 base schema.
-  [`s-exp.legba.overlay`](#s-exp.legba.overlay)  - Provides overlay manipulation utilities for OpenAPI schemas, enabling dynamic updates or removals on schema documents using OpenAPI Overlay instructions.
    -  [`apply`](#s-exp.legba.overlay/apply) - Apply overlay actions (update/remove) to the given OpenAPI schema string.
-  [`s-exp.legba.request`](#s-exp.legba.request)  - Validation of ring requests parameters and body against an OpenAPI operation.
    -  [`cookie-params-schema`](#s-exp.legba.request/cookie-params-schema) - Matches <code>param-type</code> for "cookie".
    -  [`ensure-params-supported!`](#s-exp.legba.request/ensure-params-supported!) - Throws if a parameter of operation <code>sub-schema</code> uses a serialization that cannot be validated.
    -  [`header-params-schema`](#s-exp.legba.request/header-params-schema) - Matches <code>param-type</code> for "header".
    -  [`path-params-schema`](#s-exp.legba.request/path-params-schema) - Matches <code>param-type</code> for "path".
    -  [`query-params-schema`](#s-exp.legba.request/query-params-schema) - Matches <code>param-type</code> for "query".
    -  [`validate`](#s-exp.legba.request/validate) - Performs validation of RING request map.
    -  [`validate-body`](#s-exp.legba.request/validate-body) - Performs eventual validation of request <code>:body</code>.
    -  [`validate-cookie-params`](#s-exp.legba.request/validate-cookie-params) - Performs eventual validation of "parameters" of type "cookie".
    -  [`validate-header-params`](#s-exp.legba.request/validate-header-params) - Performs eventual validation of "parameters" of type "header".
    -  [`validate-path-params`](#s-exp.legba.request/validate-path-params) - Performs eventual validation of "parameters" of type "path".
    -  [`validate-query-params`](#s-exp.legba.request/validate-query-params) - Performs eventual validation of "parameters" of type "query".
    -  [`validator`](#s-exp.legba.request/validator) - Returns a fn validating ring requests against operation <code>sub-schema</code>, returning the validated request.
-  [`s-exp.legba.response`](#s-exp.legba.response)  - Validation of ring responses headers and body against an OpenAPI operation, and JSON encoding of response bodies.
    -  [`encode-body`](#s-exp.legba.response/encode-body) - Encodes <code>response</code> collection body to a JSON string when its content-type is json.
    -  [`validate`](#s-exp.legba.response/validate) - Performs validation of RING response map.
    -  [`validate-response-body`](#s-exp.legba.response/validate-response-body) - Performs eventual validation of response body.
    -  [`validate-response-headers`](#s-exp.legba.response/validate-response-headers) - Performs validation of response headers.
-  [`s-exp.legba.router`](#s-exp.legba.router)  - Routing of ring requests to handlers by method and OpenAPI path template.
    -  [`match`](#s-exp.legba.router/match)
    -  [`router`](#s-exp.legba.router/router) - Creates a router that matches by method/path for a given <code>schema</code>.

-----
# <a name="s-exp.legba">s-exp.legba</a>


Builds ring handlers and middlewares validating requests and responses
  against an OpenAPI 3.1 schema, routing requests to the matching handler




## <a name="s-exp.legba/default-options">`default-options`</a><a name="s-exp.legba/default-options"></a>




Default options used by openapi-handler
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba.clj#L13-L22">Source</a></sub></p>

## <a name="s-exp.legba/ensure-route-coverage!">`ensure-route-coverage!`</a><a name="s-exp.legba/ensure-route-coverage!"></a>
``` clojure

(ensure-route-coverage! routes schema)
```

Checks that a map of openapi-handlers covers all paths defined by the schema
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba.clj#L32-L35">Source</a></sub></p>

## <a name="s-exp.legba/handlers">`handlers`</a><a name="s-exp.legba/handlers"></a>
``` clojure

(handlers routes schema-src & {:as opts})
```

From a map of [method path] -> ring handler returns a map of [method path] ->
  openapi-wrapped-handler.

  Options:

  * `:key-fn` - Control map keys decoding when turning jackson JsonNodes to clj
    data for the handler - default to `keyword`

  * `:query-string-params-key` - where to find the decoded query-string
     parameters - defaults to `:query-params`

  * `:read-request-json-body` - when true (default), json request bodies are
  decoded to clj data for the handler, otherwise the handler receives them as an
  InputStream

  * `:write-response-json-body` - when true (default), collection response
  bodies with a json content-type are encoded to JSON strings

  * `:validation-result` - function that controls how to turn
  `com.networknt.schema.ValidationResult` into a clj -> json response. Defaults
  to `s-exp.legba.openapi-schema/validation-result`

  * `:include-schema`: - adds the path-relevant schema portion to the
  request-map under `:s-exp.legba/schema` (`false` by default)

  * `:validate-response` - function of `response`, `schema`, `sub-schema` and
  `opts` returning the response to send. Defaults to a function returning the
  response unvalidated, [`s-exp.legba.response/validate`](#s-exp.legba.response/validate) validates the response
  and throws on invalid responses
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba.clj#L91-L130">Source</a></sub></p>

## <a name="s-exp.legba/middlewares">`middlewares`</a><a name="s-exp.legba/middlewares"></a>
``` clojure

(middlewares schema-src & {:as opts})
```

From a sequence of [method path] tuples returns a map of [method path] ->
  openapi validation middlewares.

  Options:

  * `:key-fn` - Control map keys decoding when turning jackson JsonNodes to clj
    data for the handler - default to `keyword`

  * `:query-string-params-key` - where to find the decoded query-string
     parameters - defaults to `:query-params`

  * `:read-request-json-body` - when true (default), json request bodies are
  decoded to clj data for the handler, otherwise the handler receives them as an
  InputStream

  * `:write-response-json-body` - when true (default), collection response
  bodies with a json content-type are encoded to JSON strings

  * `:validation-result` - function that controls how to turn
  `com.networknt.schema.ValidationResult` into a clj -> json response. Defaults
  to `s-exp.legba.openapi-schema/validation-result`

  * `:include-schema`: - adds the path-relevant schema portion to the
  request-map under `:s-exp.legba/schema` (`false` by default)

  * `:schema-src-type` - `:path` (default) to load from a URI/path via
  `read-schema`, or `:string` to load from a raw JSON/YAML string via
  `read-schema-str`

  * `:validate-response` - function of `response`, `schema`, `sub-schema` and
  `opts` returning the response to send. Defaults to a function returning the
  response unvalidated, [`s-exp.legba.response/validate`](#s-exp.legba.response/validate) validates the response
  and throws on invalid responses
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba.clj#L37-L89">Source</a></sub></p>

## <a name="s-exp.legba/routing-handler">`routing-handler`</a><a name="s-exp.legba/routing-handler"></a>
``` clojure

(routing-handler routes schema-src & {:as opts})
```

Same as [`routing-handler*`](#s-exp.legba/routing-handler*) but wraps with
  [`s-exp.legba.middleware/wrap-error-response`](#s-exp.legba.middleware/wrap-error-response) middleware turning exceptions
  into nicely formatted error responses
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba.clj#L178-L187">Source</a></sub></p>

## <a name="s-exp.legba/routing-handler*">`routing-handler*`</a><a name="s-exp.legba/routing-handler*"></a>
``` clojure

(routing-handler* routes schema-src & {:as opts})
```

Takes a map of routes as [method path] -> ring-handler, turns them into a map
  of routes to openapi handlers then creates a handler that will dispatch on the
  appropriate openapi handler from a potential router match. If no match is
  found, returns `not-found-response`.

  Options:

  * `:not-found-response` - defaults to `{:status 404 :body " Not found "}`

  * `:key-fn` - Control map keys decoding when turning jackson JsonNodes to clj
    data for the handler - default to `keyword`

  * `:query-string-params-key` - where to find the decoded query-string
     parameters - defaults to `:query-params`

  * `:read-request-json-body` - when true (default), json request bodies are
  decoded to clj data for the handler, otherwise the handler receives them as an
  InputStream

  * `:write-response-json-body` - when true (default), collection response
  bodies with a json content-type are encoded to JSON strings

  * `:validation-result` - function that controls how to turn
    `com.networknt.schema.ValidationResult` into a clj -> json response. Defaults
    to `s-exp.legba.openapi-schema/validation-result`

  * `:extra-routes` - extra routes to be passed to the underlying router

  * `:validate-response` - function of `response`, `schema`, `sub-schema` and
  `opts` returning the response to send. Defaults to a function returning the
  response unvalidated, [`s-exp.legba.response/validate`](#s-exp.legba.response/validate) validates the response
  and throws on invalid responses
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba.clj#L132-L176">Source</a></sub></p>

-----
# <a name="s-exp.legba.coercion">s-exp.legba.coercion</a>


Conversion of string values, such as parameters, headers or form fields, to
  the json types of their schemas before validation




## <a name="s-exp.legba.coercion/coerce">`coerce`</a><a name="s-exp.legba.coercion/coerce"></a>
``` clojure

(coerce openapi-schema value-schema v)
```

Returns `v` converted with `(coercer openapi-schema value-schema)`
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/coercion.clj#L82-L85">Source</a></sub></p>

## <a name="s-exp.legba.coercion/coercer">`coercer`</a><a name="s-exp.legba.coercion/coercer"></a>
``` clojure

(coercer openapi-schema value-schema)
```

Returns a fn converting the strings of a value to the json types of
  `value-schema` where possible. Values that cannot be converted are left as
  is, for validation to report them
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/coercion.clj#L48-L80">Source</a></sub></p>

## <a name="s-exp.legba.coercion/resolve-schema">`resolve-schema`</a><a name="s-exp.legba.coercion/resolve-schema"></a>
``` clojure

(resolve-schema openapi-schema value-schema)
```

Returns `value-schema`, following a local top level $ref
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/coercion.clj#L6-L12">Source</a></sub></p>

## <a name="s-exp.legba.coercion/schema-types">`schema-types`</a><a name="s-exp.legba.coercion/schema-types"></a>
``` clojure

(schema-types openapi-schema value-schema)
```

Returns the set of json types allowed by `value-schema`, including the ones
  of its oneOf/anyOf/allOf schemas
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/coercion.clj#L23-L31">Source</a></sub></p>

-----
# <a name="s-exp.legba.json">s-exp.legba.json</a>


Simple utils to convert to and from jsonNode




## <a name="s-exp.legba.json/-json-node->clj">`-json-node->clj`</a><a name="s-exp.legba.json/-json-node->clj"></a>
``` clojure

(-json-node->clj node opts)
```
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L67-L67">Source</a></sub></p>

## <a name="s-exp.legba.json/JsonNodeToClj">`JsonNodeToClj`</a><a name="s-exp.legba.json/JsonNodeToClj"></a>



<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L66-L67">Source</a></sub></p>

## <a name="s-exp.legba.json/bytes->json-node">`bytes->json-node`</a><a name="s-exp.legba.json/bytes->json-node"></a>
``` clojure

(bytes->json-node json-bytes)
```

Takes JSON bytes and returns a Jackson JsonNode
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L151-L154">Source</a></sub></p>

## <a name="s-exp.legba.json/clj->json-node">`clj->json-node`</a><a name="s-exp.legba.json/clj->json-node"></a>
``` clojure

(clj->json-node x)
```

Takes a clj value and converts it to a Jackson JsonNode
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L166-L169">Source</a></sub></p>

## <a name="s-exp.legba.json/clj->json-str">`clj->json-str`</a><a name="s-exp.legba.json/clj->json-str"></a>
``` clojure

(clj->json-str x)
```

Takes a clj value and returns its JSON String representation
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L161-L164">Source</a></sub></p>

## <a name="s-exp.legba.json/form-urlencoded-content-type?">`form-urlencoded-content-type?`</a><a name="s-exp.legba.json/form-urlencoded-content-type?"></a>
``` clojure

(form-urlencoded-content-type? content-type)
```

Returns true if `content-type` is `application/x-www-form-urlencoded`
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L188-L192">Source</a></sub></p>

## <a name="s-exp.legba.json/json-content-type?">`json-content-type?`</a><a name="s-exp.legba.json/json-content-type?"></a>
``` clojure

(json-content-type? content-type)
```

Returns true if `content-type` is `application/json` or a `+json`
  structured syntax suffix type (ex: `application/problem+json`)
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L171-L176">Source</a></sub></p>

## <a name="s-exp.legba.json/json-mapper-default">`json-mapper-default`</a><a name="s-exp.legba.json/json-mapper-default"></a>



<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L41-L43">Source</a></sub></p>

## <a name="s-exp.legba.json/json-node->clj">`json-node->clj`</a><a name="s-exp.legba.json/json-node->clj"></a>
``` clojure

(json-node->clj node)
(json-node->clj node opts)
```

Takes a Jackson JsonNode returns an equivalent clj datastructure.
  `:key-fn` controls how map-entries keys are decoded, defaulting to `keyword`
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L137-L143">Source</a></sub></p>

## <a name="s-exp.legba.json/json-node->str">`json-node->str`</a><a name="s-exp.legba.json/json-node->str"></a>
``` clojure

(json-node->str json-node)
```

Takes a Jackson JsonNode and returns an equivalent String value
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L156-L159">Source</a></sub></p>

## <a name="s-exp.legba.json/multipart-content-type?">`multipart-content-type?`</a><a name="s-exp.legba.json/multipart-content-type?"></a>
``` clojure

(multipart-content-type? content-type)
```

Returns true if `content-type` is `multipart/form-data`
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L194-L198">Source</a></sub></p>

## <a name="s-exp.legba.json/set-mapper-defaults!">`set-mapper-defaults!`</a><a name="s-exp.legba.json/set-mapper-defaults!"></a>
``` clojure

(set-mapper-defaults! object-mapper)
```

Sets sane defaults on jsonista, without this jsonista will do mad stuff such as
  serializing POJO fields as json attributes or ignoring trailing content after
  a json value
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L27-L39">Source</a></sub></p>

## <a name="s-exp.legba.json/str->json-node">`str->json-node`</a><a name="s-exp.legba.json/str->json-node"></a>
``` clojure

(str->json-node json-str)
```

Takes a json-str String and returns a Jackson JsonNode
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L145-L149">Source</a></sub></p>

## <a name="s-exp.legba.json/yaml-mapper">`yaml-mapper`</a><a name="s-exp.legba.json/yaml-mapper"></a>



<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L178-L179">Source</a></sub></p>

## <a name="s-exp.legba.json/yaml-str->json-str">`yaml-str->json-str`</a><a name="s-exp.legba.json/yaml-str->json-str"></a>
``` clojure

(yaml-str->json-str yaml-str)
```

Converts a YAML string to a JSON string
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json.clj#L181-L186">Source</a></sub></p>

-----
# <a name="s-exp.legba.json-pointer">s-exp.legba.json-pointer</a>


Implementation of https://datatracker.ietf.org/doc/html/rfc6901 parser and
  resolver




## <a name="s-exp.legba.json-pointer/add-pointer">`add-pointer`</a><a name="s-exp.legba.json-pointer/add-pointer"></a>
``` clojure

(add-pointer node pointer)
```

Adds :json-pointer metadata to `node`
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_pointer.clj#L53-L56">Source</a></sub></p>

## <a name="s-exp.legba.json-pointer/annotate-tree">`annotate-tree`</a><a name="s-exp.legba.json-pointer/annotate-tree"></a>
``` clojure

(annotate-tree node)
(annotate-tree node pointer)
```

Walks tree and add `:json-pointer` metadata to every node
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_pointer.clj#L58-L81">Source</a></sub></p>

## <a name="s-exp.legba.json-pointer/decode-token">`decode-token`</a><a name="s-exp.legba.json-pointer/decode-token"></a>
``` clojure

(decode-token token)
```

Decodes a single reference token according to RFC 6901.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_pointer.clj#L6-L11">Source</a></sub></p>

## <a name="s-exp.legba.json-pointer/encode-token">`encode-token`</a><a name="s-exp.legba.json-pointer/encode-token"></a>
``` clojure

(encode-token token)
```

Encodes a single reference token according to RFC 6901.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_pointer.clj#L13-L18">Source</a></sub></p>

## <a name="s-exp.legba.json-pointer/parse-json-pointer">`parse-json-pointer`</a><a name="s-exp.legba.json-pointer/parse-json-pointer"></a>
``` clojure

(parse-json-pointer pointer)
```

Parses a JSON Pointer string into a sequence of reference tokens.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_pointer.clj#L25-L35">Source</a></sub></p>

## <a name="s-exp.legba.json-pointer/pointer-append">`pointer-append`</a><a name="s-exp.legba.json-pointer/pointer-append"></a>
``` clojure

(pointer-append pointer val)
```

Adds value to existing json-pointer and returns a new one
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_pointer.clj#L20-L23">Source</a></sub></p>

## <a name="s-exp.legba.json-pointer/query">`query`</a><a name="s-exp.legba.json-pointer/query"></a>
``` clojure

(query json-data pointer)
```

Resolves a JSON Pointer against a given JSON data structure.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_pointer.clj#L37-L51">Source</a></sub></p>

-----
# <a name="s-exp.legba.json-schema">s-exp.legba.json-schema</a>


JSON Schema validation utilities.
   Provides helpers to load, cache, and validate JSON Schemas




## <a name="s-exp.legba.json-schema/read-schema">`read-schema`</a><a name="s-exp.legba.json-schema/read-schema"></a>
``` clojure

(read-schema
 schema-uri
 &
 {:as _opts,
  :keys [schema-registry-config validate-schema],
  :or {schema-registry-config schema-registry-config, validate-schema true}})
```

Loads and builds a JSON Schema validator instance from a URI or file path.

  Arguments:
    - `schema-uri` (string): Location of the JSON Schema (file:/..., http:/...,
  classpath:/..., etc)

    - `:schema-registry-config` (optional): Custom
  `SchemaRegistryConfig` (default: this namespace's [`schema-registry-config`](#s-exp.legba.json-schema/schema-registry-config)).

    - `:validate-schema` (optional, default true): When true, validates the
  loaded schema against the JSON Schema draft 2020-12 meta-schema and throws if
  it does not conform.

  Returns:

    An instance of the JSON Schema validator (`com.networknt.schema.Schema`).
    This object can be reused to validate multiple values or payloads.

  Example:
    (read-schema "classpath:///tmp/foo.schema.json")
    (read-schema "file:///data/schema/bar.json")
    (read-schema "https://schemas.org/example.schema.json")
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_schema.clj#L104-L133">Source</a></sub></p>

## <a name="s-exp.legba.json-schema/read-schema-str">`read-schema-str`</a><a name="s-exp.legba.json-schema/read-schema-str"></a>
``` clojure

(read-schema-str
 s
 &
 {:as _opts,
  :keys [schema-uri schema-registry-config validate-schema],
  :or {schema-registry-config schema-registry-config, validate-schema true}})
```

Loads and builds a JSON Schema validator from a raw JSON string `s`.

  An optional `:schema-uri` can be provided to anchor `$ref` resolution; if
  omitted a random `urn:legba:<uuid>` URI is generated.

  Options mirror [`read-schema`](#s-exp.legba.json-schema/read-schema): `:schema-registry-config`, `:validate-schema`
  (default true).

  Returns a `com.networknt.schema.Schema` instance.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_schema.clj#L139-L156">Source</a></sub></p>

## <a name="s-exp.legba.json-schema/schema">`schema`</a><a name="s-exp.legba.json-schema/schema"></a>




Alias for [`read-schema`](#s-exp.legba.json-schema/read-schema). Loads and builds a JSON Schema validator from a URI.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_schema.clj#L135-L137">Source</a></sub></p>

## <a name="s-exp.legba.json-schema/schema-registry-config">`schema-registry-config`</a><a name="s-exp.legba.json-schema/schema-registry-config"></a>




Default reusable `SchemaRegistryConfig` instance.

  This configures the validator to:
  - Enable JSON Schema reference preloading and caching
  - Enable format assertions (per the JSON Schema spec)
  - Use `JSON_PATH` for error paths in validation results

  This config can be reused for schema load/validation for performance and consistency.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_schema.clj#L20-L35">Source</a></sub></p>

## <a name="s-exp.legba.json-schema/validate">`validate`</a><a name="s-exp.legba.json-schema/validate"></a>
``` clojure

(validate schema val & {:as _opts, :keys [validation-result], :or {validation-result validation-result}})
```

Validates a value against a previously loaded or constructed schema.

  Arguments:
    - [`schema`](#s-exp.legba.json-schema/schema): The schema object returned from [`read-schema`](#s-exp.legba.json-schema/read-schema)
    - `val`: The input to validate. Can be a JsonNode, a JSON string, an
  InputStream of JSON or clojure collections.
    - `:validation-result` (optional): Override for the function used to extract
  validation errors (defaults to this namespace's [[`validation-result`](#s-exp.legba.json-schema/validation-result)](#s-exp.legba.json-schema/validation-result)).

  Returns:
    A sequence of error maps (see [[`validation-result`](#s-exp.legba.json-schema/validation-result)](#s-exp.legba.json-schema/validation-result)), or nil if valid.

  Example:
    (validate myschema "{"foo":42}")
    (validate myschema my-jackson-json-node)
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_schema.clj#L158-L196">Source</a></sub></p>

## <a name="s-exp.legba.json-schema/validate!">`validate!`</a><a name="s-exp.legba.json-schema/validate!"></a>
``` clojure

(validate! schema val & {:as opts})
```

Validates a value against a given JSON Schema and throws if invalid.

  Arguments:
    - [`schema`](#s-exp.legba.json-schema/schema) (Schema): A schema instance created by [`read-schema`](#s-exp.legba.json-schema/read-schema).
    - `val`: The data to validate (see [`validate`](#s-exp.legba.json-schema/validate)).
    - Optional keyword arguments:
        - `:validation-result`: Custom function to extract validation errors
          (defaults to this namespace's [[`validation-result`](#s-exp.legba.json-schema/validation-result)](#s-exp.legba.json-schema/validation-result)).

  Behavior:
    - If validation succeeds (no errors), returns nil.
    - If validation fails, throws an ex-info exception with:
        :type   --> :s-exp.legba.json-schema/failed-validation
        :errors --> Sequence of error maps (see [[`validation-result`](#s-exp.legba.json-schema/validation-result)](#s-exp.legba.json-schema/validation-result)).
        :val    --> The input value that failed validation.

  Example:
    (validate! myschema "{"name":42}") ; throws if invalid
    (validate! myschema my-jackson-json-node)

  Useful for workflows where validation failure should abort or be handled via exception.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_schema.clj#L198-L225">Source</a></sub></p>

## <a name="s-exp.legba.json-schema/validate-schema!">`validate-schema!`</a><a name="s-exp.legba.json-schema/validate-schema!"></a>
``` clojure

(validate-schema! user-schema)
```

Validates a loaded JSON Schema against the JSON Schema draft 2020-12
  meta-schema. Throws an ex-info with `:type
  :s-exp.legba.json-schema/invalid-schema` and `:errors` if the schema does not
  conform.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_schema.clj#L65-L80">Source</a></sub></p>

## <a name="s-exp.legba.json-schema/validation-result">`validation-result`</a><a name="s-exp.legba.json-schema/validation-result"></a>
``` clojure

(validation-result r)
```

Extracts and formats schema validation errors from a ValidationResult object.

  Takes a NetworkNT ValidationResult and returns a vector of error maps,
  where each map contains:
    - :path     (string)   JSON path of the error location
    - :pointer  (string)   JSON pointer to the schema fragment
    - :location (string)   Instance location in the JSON document
    - :detail   (string)   Validation error message/detail

  Returns nil if there are no errors. Useful for turning validator output into
  a more consumable shape for clients, APIs, or error reporting.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/json_schema.clj#L37-L59">Source</a></sub></p>

-----
# <a name="s-exp.legba.middleware">s-exp.legba.middleware</a>


Ring middlewares performing OpenAPI validation of a single operation and
  turning validation errors into rfc9457 problem responses




## <a name="s-exp.legba.middleware/ex->response">`ex->response`</a><a name="s-exp.legba.middleware/ex->response"></a>



<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/middleware.clj#L62-L64">Source</a></sub></p>

## <a name="s-exp.legba.middleware/ex->rfc9457-type">`ex->rfc9457-type`</a><a name="s-exp.legba.middleware/ex->rfc9457-type"></a>



<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/middleware.clj#L47-L48">Source</a></sub></p>

## <a name="s-exp.legba.middleware/wrap-error-response">`wrap-error-response`</a><a name="s-exp.legba.middleware/wrap-error-response"></a>
``` clojure

(wrap-error-response handler opts)
```

Wraps handler with error checking middleware that will transform validation
  Exceptions to equivalent http response, as infered per [`ex->response`](#s-exp.legba.middleware/ex->response)
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/middleware.clj#L104-L109">Source</a></sub></p>

## <a name="s-exp.legba.middleware/wrap-error-response-fn">`wrap-error-response-fn`</a><a name="s-exp.legba.middleware/wrap-error-response-fn"></a>
``` clojure

(wrap-error-response-fn handler req opts)
```
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/middleware.clj#L95-L102">Source</a></sub></p>

## <a name="s-exp.legba.middleware/wrap-validation">`wrap-validation`</a><a name="s-exp.legba.middleware/wrap-validation"></a>
``` clojure

(wrap-validation handler schema method path {:as opts, :keys [include-schema]})
```

Middleware that wraps a standard RING handler with OpenAPI request and response validation.
  Validates both the incoming request and outgoing response according to the
  provided `schema`, for the specified HTTP `method` and `path`. Additional
  options, such as including the validation schema with each
  request (`include-schema`).
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/middleware.clj#L11-L45">Source</a></sub></p>

-----
# <a name="s-exp.legba.mime-type">s-exp.legba.mime-type</a>


Matching of content-types against OpenAPI "content" media type keys,
  including wildcards




## <a name="s-exp.legba.mime-type/match-media-type">`match-media-type`</a><a name="s-exp.legba.mime-type/match-media-type"></a>
``` clojure

(match-media-type schema content-type)
```

Matches `content-type` with `schema` "content", returns the matching Media
  Type Object. The most specific matching media type wins
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/mime_type.clj#L38-L45">Source</a></sub></p>

## <a name="s-exp.legba.mime-type/match-mime-type?">`match-mime-type?`</a><a name="s-exp.legba.mime-type/match-mime-type?"></a>
``` clojure

(match-mime-type? mime-type-ptn mime-type)
```
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/mime_type.clj#L16-L26">Source</a></sub></p>

## <a name="s-exp.legba.mime-type/match-schema-mime-type">`match-schema-mime-type`</a><a name="s-exp.legba.mime-type/match-schema-mime-type"></a>
``` clojure

(match-schema-mime-type schema content-type)
```

Matches `content-type` with `schema`, return resulting `sub-schema`. The most
  specific matching media type wins
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/mime_type.clj#L47-L51">Source</a></sub></p>

-----
# <a name="s-exp.legba.openapi-schema">s-exp.legba.openapi-schema</a>


Loading, $ref resolution and validation of OpenAPI 3.1 schemas and of
  values against their sub-schemas




## <a name="s-exp.legba.openapi-schema/get-schema">`get-schema`</a><a name="s-exp.legba.openapi-schema/get-schema"></a>
``` clojure

(get-schema schema-registry schema-uri json-pointer)
```

Returns json-schema from schema-registry at `schema-uri`/`json-pointer`
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L156-L162">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/merge-path-parameters">`merge-path-parameters`</a><a name="s-exp.legba.openapi-schema/merge-path-parameters"></a>
``` clojure

(merge-path-parameters operation path-parameters)
```

Adds path item level `path-parameters` to `operation` parameters. Operation
  level parameters override path item level ones with the same name and
  location
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L89-L102">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/path-item">`path-item`</a><a name="s-exp.legba.openapi-schema/path-item"></a>
``` clojure

(path-item openapi-schema path)
```

Returns the Path Item Object of `path` in `openapi-schema`, following a local
  $ref
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L52-L56">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/read-schema">`read-schema`</a><a name="s-exp.legba.openapi-schema/read-schema"></a>
``` clojure

(read-schema schema-uri & {:as _opts, :keys [validate-schema], :or {validate-schema true}})
```

Loads JSON or YAML schema from `schema-uri` and returns
  map (of :openapi-schema, :schema-uri, :schema-registry and :schemas, a cache
  of resolved schemas) that contains all the
  necessary information to perform `validate!` calls later (minus a JSON
  pointer).
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L192-L200">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/read-schema-str">`read-schema-str`</a><a name="s-exp.legba.openapi-schema/read-schema-str"></a>
``` clojure

(read-schema-str s & {:as _opts, :keys [schema-uri format validate-schema], :or {validate-schema true}})
```

Loads a JSON or YAML OpenAPI schema from a raw string `s`.

  An optional `:schema-uri` can be provided to anchor `$ref` resolution; if
  omitted a random `urn:legba:<uuid>` URI is generated. YAML strings are
  detected by the `:yaml` format option (`:format :yaml`), otherwise JSON is
  assumed.

  Returns the same map as [`read-schema`](#s-exp.legba.openapi-schema/read-schema): `{:openapi-schema … :schema-uri …
  :schema-registry …}`.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L202-L218">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/resolve-operation-refs">`resolve-operation-refs`</a><a name="s-exp.legba.openapi-schema/resolve-operation-refs"></a>
``` clojure

(resolve-operation-refs openapi-schema sub-schema)
```

Resolves the Reference Objects of an operation `sub-schema`: parameters,
  requestBody, responses and response headers
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L72-L87">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/resolve-ref">`resolve-ref`</a><a name="s-exp.legba.openapi-schema/resolve-ref"></a>
``` clojure

(resolve-ref openapi-schema node)
```

Follows local `$ref`s (`#/...`) from `node` to the referenced node within
  `openapi-schema`. Returns `node` as is when it is not a Reference Object.
  Throws on non local, unresolvable or circular references.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L27-L50">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/schema->routes-schema">`schema->routes-schema`</a><a name="s-exp.legba.openapi-schema/schema->routes-schema"></a>
``` clojure

(schema->routes-schema {:as _schema, :keys [openapi-schema]})
```
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L58-L64">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/schema-registry-config">`schema-registry-config`</a><a name="s-exp.legba.openapi-schema/schema-registry-config"></a>




Default reusable `SchemaRegistryConfig` instance.

  This configures the validator to:
  - Enable JSON Schema reference preloading and caching
  - Enable format assertions (per the JSON Schema spec)
  - Use `JSON_PATH` for error paths in validation results

  This config can be reused for schema load/validation for performance and consistency.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L104-L119">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/validate">`validate`</a><a name="s-exp.legba.openapi-schema/validate"></a>
``` clojure

(validate schema sub-schema val & {:as opts})
```

Validates a `val` against `schema`
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L234-L239">Source</a></sub></p>

## <a name="s-exp.legba.openapi-schema/validate-schema!">`validate-schema!`</a><a name="s-exp.legba.openapi-schema/validate-schema!"></a>
``` clojure

(validate-schema! schema-registry schema-uri)
```

Validates a user-provided JSON schema against the OpenAPI 3.1 base schema.

  Parameters:
  - schema-registry: An instance of SchemaRegistry containing preloaded schemas.
  - schema-uri: URI identifying the schema to validate (String).

  Throws:
  - ex-incorrect! if the provided schema does not conform to the OpenAPI specification.
  - The exception contains a map of validation errors in :errors.

  This function uses the OpenAPI 3.1 base schema loaded from the local classpath
  to validate the user schema and reports any problems found in a structured way.
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/openapi_schema.clj#L121-L154">Source</a></sub></p>

-----
# <a name="s-exp.legba.overlay">s-exp.legba.overlay</a>


Provides overlay manipulation utilities for OpenAPI schemas, enabling dynamic
  updates or removals on schema documents using OpenAPI Overlay instructions.
https://spec.openapis.org/overlay/latest.html  




## <a name="s-exp.legba.overlay/apply">`apply`</a><a name="s-exp.legba.overlay/apply"></a>
``` clojure

(apply openapi-string overlay-string)
```

Apply overlay actions (update/remove) to the given OpenAPI schema string.

  Parameters:
  - openapi-string: String, JSON representation of the OpenAPI schema
  - overlay-string: String, JSON representation of the overlay instructions

  Returns the OpenAPI schema with all overlay actions applied as String
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/overlay.clj#L82-L101">Source</a></sub></p>

-----
# <a name="s-exp.legba.request">s-exp.legba.request</a>


Validation of ring requests parameters and body against an OpenAPI
  operation




## <a name="s-exp.legba.request/cookie-params-schema">`cookie-params-schema`</a><a name="s-exp.legba.request/cookie-params-schema"></a>




Matches `param-type` for "cookie"
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L34-L36">Source</a></sub></p>

## <a name="s-exp.legba.request/ensure-params-supported!">`ensure-params-supported!`</a><a name="s-exp.legba.request/ensure-params-supported!"></a>
``` clojure

(ensure-params-supported! openapi-schema sub-schema)
```

Throws if a parameter of operation `sub-schema` uses a serialization that
  cannot be validated
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L147-L158">Source</a></sub></p>

## <a name="s-exp.legba.request/header-params-schema">`header-params-schema`</a><a name="s-exp.legba.request/header-params-schema"></a>




Matches `param-type` for "header"
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L38-L40">Source</a></sub></p>

## <a name="s-exp.legba.request/path-params-schema">`path-params-schema`</a><a name="s-exp.legba.request/path-params-schema"></a>




Matches `param-type` for "path"
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L30-L32">Source</a></sub></p>

## <a name="s-exp.legba.request/query-params-schema">`query-params-schema`</a><a name="s-exp.legba.request/query-params-schema"></a>




Matches `param-type` for "query"
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L26-L28">Source</a></sub></p>

## <a name="s-exp.legba.request/validate">`validate`</a><a name="s-exp.legba.request/validate"></a>
``` clojure

(validate request schema sub-schema opts)
```

Performs validation of RING request map
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L472-L475">Source</a></sub></p>

## <a name="s-exp.legba.request/validate-body">`validate-body`</a><a name="s-exp.legba.request/validate-body"></a>
``` clojure

(validate-body {:as request, :keys [body headers]} schema sub-schema opts)
```

Performs eventual validation of request `:body`
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L377-L453">Source</a></sub></p>

## <a name="s-exp.legba.request/validate-cookie-params">`validate-cookie-params`</a><a name="s-exp.legba.request/validate-cookie-params"></a>
``` clojure

(validate-cookie-params request schema sub-schema opts)
```

Performs eventual validation of "parameters" of type "cookie"
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L268-L271">Source</a></sub></p>

## <a name="s-exp.legba.request/validate-header-params">`validate-header-params`</a><a name="s-exp.legba.request/validate-header-params"></a>
``` clojure

(validate-header-params request schema sub-schema opts)
```

Performs eventual validation of "parameters" of type "header"
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L292-L295">Source</a></sub></p>

## <a name="s-exp.legba.request/validate-path-params">`validate-path-params`</a><a name="s-exp.legba.request/validate-path-params"></a>
``` clojure

(validate-path-params request schema sub-schema opts)
```

Performs eventual validation of "parameters" of type "path"
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L307-L310">Source</a></sub></p>

## <a name="s-exp.legba.request/validate-query-params">`validate-query-params`</a><a name="s-exp.legba.request/validate-query-params"></a>
``` clojure

(validate-query-params request schema sub-schema opts)
```

Performs eventual validation of "parameters" of type "query"
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L252-L255">Source</a></sub></p>

## <a name="s-exp.legba.request/validator">`validator`</a><a name="s-exp.legba.request/validator"></a>
``` clojure

(validator schema sub-schema opts)
```

Returns a fn validating ring requests against operation `sub-schema`,
  returning the validated request. Parameters are looked up once, when creating
  the validator
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/request.clj#L455-L470">Source</a></sub></p>

-----
# <a name="s-exp.legba.response">s-exp.legba.response</a>


Validation of ring responses headers and body against an OpenAPI
  operation, and JSON encoding of response bodies




## <a name="s-exp.legba.response/encode-body">`encode-body`</a><a name="s-exp.legba.response/encode-body"></a>
``` clojure

(encode-body {:as response, :keys [body headers]})
```

Encodes `response` collection body to a JSON string when its content-type is
  json. Other bodies (strings, streams, files) are left untouched
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/response.clj#L28-L34">Source</a></sub></p>

## <a name="s-exp.legba.response/validate">`validate`</a><a name="s-exp.legba.response/validate"></a>
``` clojure

(validate response schema sub-schema opts)
```

Performs validation of RING response map
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/response.clj#L150-L155">Source</a></sub></p>

## <a name="s-exp.legba.response/validate-response-body">`validate-response-body`</a><a name="s-exp.legba.response/validate-response-body"></a>
``` clojure

(validate-response-body {:as response, :keys [status body headers], :or {status 200}} schema sub-schema opts)
```

Performs eventual validation of response body
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/response.clj#L63-L103">Source</a></sub></p>

## <a name="s-exp.legba.response/validate-response-headers">`validate-response-headers`</a><a name="s-exp.legba.response/validate-response-headers"></a>
``` clojure

(validate-response-headers {:as response, :keys [status headers], :or {status 200}} schema sub-schema opts)
```

Performs validation of response headers
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/response.clj#L120-L148">Source</a></sub></p>

-----
# <a name="s-exp.legba.router">s-exp.legba.router</a>


Routing of ring requests to handlers by method and OpenAPI path template




## <a name="s-exp.legba.router/match">`match`</a><a name="s-exp.legba.router/match"></a>



<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/router.clj#L5-L5">Source</a></sub></p>

## <a name="s-exp.legba.router/router">`router`</a><a name="s-exp.legba.router/router"></a>
``` clojure

(router handlers & {:as _opts, :keys [extra-routes], :or {extra-routes {}}})
```

Creates a router that matches by method/path for a given `schema`.
  `extra-routes` can be passed to add non openapi centric routes to the routing
  table
<p><sub><a href="https://github.com/mpenet/legba/blob/main/src/s_exp/legba/router.clj#L7-L13">Source</a></sub></p>
