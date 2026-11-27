# Legba 
<img src="https://github.com/user-attachments/assets/56ce1920-445a-4376-932d-f2115f6e4f5c" width="200" height="200" style="float:left;"/>
<br/>
<br/>

> He who controls access between the two, deciding who and what can pass through

<br/>

*Legba* is a library designed for building **fully OpenAPI 3.1 compliant**
services in Clojure.

Legba streamlines the creation of OpenAPI based servers by emphasizing the
**OpenAPI schema file as the foundation of your service definition**. Unlike
other libraries that generate the schema from routes & validation defined in a
separate DSL, Legba takes a different approach: **it uses your OpenAPI schema to
create the necessary routes and wraps your supplied handlers with OpenAPI
validation**.

Legba ensures that the final OpenAPI file exposed to your users remains
**unrestricted, reviewable, and editable**.

## Legba goals

* Provide **rock solid**, **full coverage** of OpenAPI 3.1 spec

* Support all the bells & whistles such as `$refs`, conditionals, etc

* **[Great
  performance](https://www.creekservice.org/json-schema-validation-comparison/performance)**,
  being built on
  [networknt/json-schema-validator](https://github.com/networknt/json-schema-validator),
  which consistently ranks on the top of the java based json-schema validators
  for both performance and correctness.

* Be server adapter agnostic, it should be **usable with any RING compliant
  server adapter** (jetty, http-kit, aleph, hirundo, etc...)
  
* Provide building blocks to **build on top of your preferred routing libraries**
  or **plug onto any existing router**
  
* But **can also provide a default, easy to use single handler entry point**
  with routing for a given schema, built on the aforementioned primitives

* Provide **detailed**, informative and **customizable error messages**

* Defaults to https://datatracker.ietf.org/doc/html/rfc9457 for error formatting

* Works with both **JSON and YAML OpenAPI schemas**


Note: 

/!\ While already good enough for production I reserve myself the right to break
backward compatibly until I strip the alpha tag from the released version. 

## How does it work

You can either:

* Either use `s-exp.legba/handlers`: taking an OpenAPI file and a map of
  `[method path]` -> `handler`, it will return a new map of `[method path]` ->
  `handler`, with all handlers wrapped with an OpenAPI validation
  middleware. From this map you can then plug the OpenAPI handlers in any
  routing solution and compose as you prefer.

* Or use `s-exp.legba/routing-handler`: taking an OpenAPI file and a map of
  `[method path]` -> `handler` that matches the routes of the OpenAPI schema,
  returns a single handler that will manage routing and perform validation and
  marshaling of the data according to the schema (via
  networknt/json-schema-validator). This handler can simply be plugged to a RING
  server adapter and you're good to go.

Both throw if the map of handlers does not cover every operation of the
OpenAPI schema.
  
## Route Syntax

**Examples:**
```clojure
[:get "/items"]
[:get "/item/{itemId}"]     ;; Path parameter
[:post "/items"]
[:delete "/user/{userId}/role/{roleId}"] ;; Multiple params
[:get "/assets/*"] ;; Prefix matching
```

**Route Syntax Rules:**
- `http-method` is a keyword: e.g. `:get`, `:put`, `:patch`, etc.
- `path` is a string using `{param}` for path parameters—matching OpenAPI.
- All path parameters will be extracted and made available in the request under `:path-params` (default, configurable).
- You can define routes with multiple or nested parameters: `/foo/{id}/bar/{otherId}`
- You can define routes with prefixes such as `/foo/bar/*`, in which case any
  request starting with `/foo/bar/` will be accepted.
- Additional static or catch-all routes can be added via the `:extra-routes`
  option (for custom needs outside of the OpenAPI schema).

## Installation

[![Clojars Project](https://img.shields.io/clojars/v/com.s-exp/legba.svg)](https://clojars.org/com.s-exp/legba)

Or via git deps:

```clj 
com.s-exp/legba {:git/url "https://github.com/mpenet/legba.git" :git/sha "..."}
```

## Documentation

[API docs](API.md)

## Usage 

/!\ 

Please note that this is still an alpha release. While it is fairly stable and I
make an effort to maintain API contracts, some aspects are still under
development. I reserve the right to make changes until the alpha tag is removed.

``` clj
(require '[s-exp.legba :as l])

(l/routing-handler {[:get "/item/{itemId}"]
                    (fn [_request]
                      {...})
                    [:get "/items"]
                    (fn [_request]
                      {...})
                    [:get "/search"]
                    (fn [_request]
                      {...})
                    [:post "/items"]
                    (fn [_request]
                      {..})}
                   "classpath://schema/oas/3.1/catalog.json"
                   ;; {...} ; options
                   )
```

There's also an extra argument with options:

* `:not-found-response` - defaults to `{:status 404 :body "Not found"}`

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
  to `s-exp.legba.schema/validation-result`
  
* `:extra-routes` - extra routes to be passed to the underlying router

* `:path-params-key` - where to locate the routing extracted path parameters -
  Defaults to `:path-params`
  
* `:rfc9457-type-fn` - defaults to `s-exp.legba.middleware/ex->rfc9457-type` -
  return rfc9457 error type to be used in json+problem payloads from an exception.

* `:include-schema` - if true includes path relevant schema portion to request map

* `:include-error-schema` - if true includes relevant schema portion with error response

* `:schema-src-type` - `:path` (default) treats the `schema-src` argument as a
  URI/file path and loads it via `read-schema`; `:string` treats it as a raw
  JSON or YAML string and loads it via `read-schema-str`

* `:validate-response` - function of `response`, `schema`, `sub-schema` and
  `opts` returning the response to send. Defaults to a function returning the
  response unvalidated. Pass `s-exp.legba.response/validate` to validate
  responses and error out on invalid ones, or wrap it to log errors and still
  send the original response:

```clojure
{:validate-response
 (fn [response schema sub-schema opts]
   (try
     (s-exp.legba.response/validate response schema sub-schema opts)
     (catch clojure.lang.ExceptionInfo e
       (log/warn e "Invalid response")
       response)))}
```

### Notes

* You don't have to do any JSON marshaling, if the content-type is of
*application/json* type we will read data as such, same goes for writing. Given
the validation library needs the data to be parsed, we preserve this work and
re-use the parsed content. Only response bodies that are clojure collections are
encoded to JSON, strings, streams and files are sent as is.

* `ring.middleware.params/wrap-params` is applied to the incoming request as to
allow path params matching for validation.

* Cookies of requests with a Cookie header are parsed with
`ring.middleware.cookies/cookies-request` (unless
`:cookies` is already present on the request) to allow cookie params
validation.

* Parameter, response header and form field values are strings, they are
converted to the json types of their schemas (ex: `"5"` to `5` for an integer
schema) for validation, handlers still receive the original values. JSON
bodies are validated strictly, as is.

* Parameters serialization styles supported are `simple` (path and header),
`form` (query and cookie), `spaceDelimited` and `pipeDelimited` (query arrays)
and `deepObject` (query objects). Object parameters are only supported in query,
exploded `form` ones need declared `properties`. Parameters using other
serializations are rejected when creating handlers.

* Multipart requests to operations accepting multipart bodies are parsed with
`ring.middleware.multipart-params/multipart-params-request` (unless
`:multipart-params` is already present on the request, ex: parsed by your own
`wrap-multipart-params` with custom options) to allow multipart body
validation. Uploaded files are validated as their filename.


### Standalone Json-Schema validation

Using s-exp.legba.json-schema you can also perform standalone json-schema validation.

#### Example

Define a simple JSON schema file `json-schema.json`

```json
  {"type" "object"
   "properties" {"name" {"type" "string"}
                 "age"  {"type" "integer"}}
   "required" ["name" "age"]
   "additionalProperties" false}
```

```clojure
(require '[s-exp.legba.json-schema :as json-schema])

;; Load from a URI and validate
(-> (json-schema/read-schema "classpath://json-schema.json")
    (json-schema/validate! "{\"name\":\"Alice\",\"age\":30}"))

;; Load from a raw JSON string and validate
(-> (json-schema/read-schema-str "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"},\"age\":{\"type\":\"integer\"}},\"required\":[\"name\",\"age\"],\"additionalProperties\":false}")
    (json-schema/validate! "{\"name\":\"Alice\",\"age\":30}"))
```

## OpenAPI Overlay Support

Legba provides utilities for [OpenAPI Overlay](https://spec.openapis.org/overlay/latest.html) via `s-exp.legba.overlay`.

This allows you to dynamically update or remove parts of your OpenAPI schema
using overlay instructions, making it easy to tailor or extend schemas
programmatically.

### Main Functionality

- The core function is `s-exp.legba.overlay/apply`:
  - Takes an OpenAPI schema (as a JSON string) and overlay instructions (as a JSON string).
  - Applies update/remove actions as per the overlay specification, returning the modified schema.

### Example

```clojure
(require '[s-exp.legba.overlay :as overlay])

(def openapi-schema
  (slurp "path/to/openapi.json"))
(def overlay-json
  "{\"actions\": [
      {\"target\": \"$..['x-private']\", \"remove\": true}
    ]}")

;; Returns updated schema JSON string with actions applied
(overlay/apply openapi-schema overlay-json)
```

This can be useful for customizing schemas for different consumers, removing
internal fields, or overlaying additional information as needed.


## License

Copyright © 2024-2025 Max Penet

Distributed under the Eclipse Public License version 1.0.
