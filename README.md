# tenavu-errors

Error handling for Mule 4, part of the tenavu family: a Mule extension (Java SDK) with one global
error handler that answers every failure with an RFC 9457 problem and writes one `error` event,
following section 3 of the
[tenavu contract](https://github.com/tenavu/tenavu-contract/blob/7aef2d8/docs/contract.md)
(commit `7aef2d8`, the pin of the files copied here). That section owns the status, the problem's
members, the default tables and the lookup order; this page says how to use them.

**Status: nothing is published.** Build it from source. What it does not do, and what was not
verified, is in [docs/limits.md](docs/limits.md).

## Installing

Needs Mule 4.9 or later and Java 17. After `mvn clean install` here, add to the application's
`pom.xml`:

```xml
<dependency>
  <groupId>com.tenavu</groupId>
  <artifactId>tenavu-errors-connector</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <classifier>mule-plugin</classifier>
</dependency>
```

Then import the shipped file and name its handler as the default one:

```xml
<import file="tenavu/errors.xml"/>
<configuration defaultErrorHandler-ref="tenavu-errors"/>
```

If the application already has a `<configuration>`, add `defaultErrorHandler-ref` to it. Set
`tenavu.environment.name` in a properties file or as a system property: without it the application
does not deploy.

## With tenavu-logger

An application that has [`tenavu-logger`](https://github.com/tenavu/tenavu-logger) imports the other
file instead. Nothing else changes: the names and the variables are the same.

```xml
<import file="tenavu/errors-with-logger.xml"/>
<configuration defaultErrorHandler-ref="tenavu-errors"/>
```

The application declares the logger in its `pom.xml`; this plugin does not depend on it, and without
it the application does not build or deploy. Importing `tenavu/errors.xml` with the logger present, or setting
`loggerWritesEvent="true"` without it, deploys with a warning.

The logger then writes the one `error` event of each failure, with the problem, the real error
message, causes and the called system's body, under its own masking and limits (its README). If the
call to the logger fails, the answer does not change and one warning is written.

## The result of handle

For a handler of your own, `tenavu-errors:handle` returns `status`, `body`, `headers`,
`answersHttp` (the execution came in through an HTTP source) and `firstHandling` (this handling is
the one that writes the failure's event). A configuration with `loggerWritesEvent="true"` writes no
event: log it yourself when `firstHandling` is true.

## Salesforce composite responses

A Salesforce `/composite` request answers 200 while sub-requests fail, so no error is raised. Read
the response after the call:

```xml
<tenavu-errors:read-composite config-ref="tenavu-errors-config" target="composite"/>
<choice>
<when expression="#[vars.composite.outcome == 'partial']">
<set-variable variableName="tenavuOutcome" value="partial"/>
<set-variable variableName="tenavuFailedStatuses" value="#[vars.composite.failedStatuses]"/>
</when>
</choice>
```

The result has `outcome` (`success`, or `partial` when any sub-request failed, also when all did),
`causes` (at most 20), `causesOmitted` and `failedStatuses`. A cause has what your error table
decides for the sub-request's status, its `referenceId` and `upstreamCode`, Salesforce's
`errorCode` when it looks like a code. A sub-request has no Mule error type, so only status rows
(`400`) and `ANY` of your table apply, never a row keyed by a type. Nothing else of a sub-request is taken: `message` stays in
your payload. The operation raises nothing for failed sub-requests and writes no log; whether to
raise is yours. The two variables give `tenavu-logger` the `partial` end.

`response` is the payload by default, parsed or JSON. For a response inside another object, pass
that part: `response="#[payload.payload]"`. A value that is not a composite response fails with
`TENAVU-ERRORS:INVALID_COMPOSITE`.

## The listener block

The handler propagates the error and leaves three variables: `vars.tenavuErrorStatus`,
`vars.tenavuErrorBody` (`application/problem+json`) and `vars.tenavuErrorHeaders`. A listener sends
them only if its `http:error-response` says so. Give every listener this block:

```xml
<http:error-response statusCode="#[vars.tenavuErrorStatus default 500]">
  <http:body><![CDATA[#[output application/problem+json --- vars.tenavuErrorBody default {"type": "urn:tenavu:problem:internal", title: "Internal error", status: 500, detail: "The application could not complete the request. Report it with the correlationId.", correlationId: correlationId}]]]></http:body>
  <http:headers><![CDATA[#[vars.tenavuErrorHeaders default {}]]]></http:headers>
</http:error-response>
```

The defaults matter: without them a failure that did not pass through the handler would answer with
the runtime's body, which holds the error's description.

## A flow with its own handler

A flow with an `error-handler` does not use the default one. Make the shipped `on-error` its last
item:

```xml
<error-handler>
  <on-error-propagate type="ORDERS:NOT_FOUND">
    <!-- your own handling: it also has to set what the listener reads -->
  </on-error-propagate>
  <on-error ref="tenavu-errors-on-error"/>
</error-handler>
```

Do not log the same failure at `error` level yourself beside the shipped handler: it already writes
the event.

## APIkit

Remove the handlers APIkit generates from the main flow (or end them with
`<on-error ref="tenavu-errors-on-error"/>`) and give its listener the block above in place of the
generated responses. The router's errors (`APIKIT:BAD_REQUEST`, `APIKIT:NOT_FOUND` and the others)
have rows in the default table.

## Properties

| Property | Meaning |
|---|---|
| `tenavu.environment.name` | required; the event's `deployment.environment.name` |
| `tenavu.service.version` | the event's `service.version` |
| `tenavu.api.layer` | `experience`, `process` or `system` |
| `tenavu.errors.type_base` | the base of a problem's `type`; an absolute URI; default `urn:tenavu:problem:` |
| `tenavu.errors.trusted_type_bases` | comma-separated bases, each ending in `/` or `:`, whose problems may pass up from a called system |

A wrong value stops the deployment with a message that names the property.

**A bare scheme as a trusted base (`https:`, `urn:`) trusts the problem of any system** whose `type`
uses it, and its text then reaches your callers. Name the whole base of the systems you trust.

## Your table

`src/main/resources/tenavu/errors.yaml` is optional. A row is keyed by an error type
(`ORDERS:NOT_FOUND`, `*:TIMEOUT`), a status or `ANY`:

```yaml
tenavu_errors: 1
extends: [acme-errors]
rows:
  ORDERS:NOT_FOUND:
    status: 404
    slug: order-not-found
    title: Order not found
    code: ORD-404
```

`status` and `slug` are required; `title`, `detail` and `code` are optional. A company catalog is a
file `tenavu/errors/<name>.yaml` of the same shape in a jar the application depends on, named in
`extends`; the application's rows win over it. A missing or invalid file stops the deployment and
names it.

## The errors member

A flow may fill the problem's `errors` before it fails:

```xml
<set-variable variableName="tenavuErrorList"
    value='#[[{detail: "quantity must be positive", pointer: "/quantity"}]]'/>
```

Each item needs a text `detail` and may have a text `pointer`, `parameter` or `header`; anything
else is left out.

## Variables after on-error-continue

All four variables (`tenavuErrorStatus`, `tenavuErrorBody`, `tenavuErrorHeaders` and your
`tenavuErrorList`) stay set after an `on-error-continue`. Remove them if the flow goes on and a later
failure, or the listener, should not see them.

## What the caller can see

Nothing of an error's description, of a called system's body or of a database's message, with two
exceptions of the contract: a problem from a trusted base, and the description of your own
`raise-error`, on which the contract's floor detectors run first. Write those descriptions for the
caller.

## The error event

Without the logger (`tenavu/errors.xml`): one line of JSON for each failure, on the logger `tenavu.logger.error`, at ERROR for a status of 500
or more and WARN below. It carries the error type, where it failed, the problem's type and code and
the status, never a description, a body or a stack trace. Route it as any log4j2 logger:

```xml
<Logger name="tenavu.logger" level="INFO">
  <AppenderRef ref="Events"/>
</Logger>
```

## Dependencies

The connector brings two libraries into your application, and they have no Maven dependencies of
their own:

| Library | Version | Licence | Used for |
|---|---|---|---|
| [`com.fasterxml.jackson.core:jackson-core`](https://central.sonatype.com/artifact/com.fasterxml.jackson.core/jackson-core) | 2.23.0 | Apache-2.0 | reading and writing JSON |
| [`org.snakeyaml:snakeyaml-engine`](https://central.sonatype.com/artifact/org.snakeyaml/snakeyaml-engine) | 3.2 | Apache-2.0 | reading the error tables |

The `jackson-core` jar also carries code from other projects, under their own licences: a copy of
FastDoubleParser (MIT, with parts under the Boost Software License 1.0) and of Schubfach (MIT). Its
licence files are in the jar's `META-INF/`.

A test of the build fails when this table differs from what Maven resolves for the connector. The
Mule runtime provides the rest (the Mule and SDK APIs, `mule-core`, SLF4J).

## Building

`mvn clean verify` (Java 17, Maven 3.9) runs the unit tests and the MUnit suites on Mule CE, with no
credential. Whole applications that use the connector are tested on demand in
[`tenavu-tests`](https://github.com/tenavu/tenavu-tests).

## License

Apache License 2.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE).
