# tenavu-errors

A connector for Mule 4 that turns any failure into one clear answer for the client, an
[RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html) problem, and one error event in the log. It is part
of [tenavu](https://tenavu.com) and needs no other connector of the family.

**How to use it: [tenavu.com/docs/errors](https://tenavu.com/docs/errors/)**, also
[in Portuguese](https://tenavu.com/pt/docs/errors/).

Until 1.0.0 is on Maven Central (`com.tenavu:tenavu-errors-connector`), what exists is `1.0.0-SNAPSHOT`,
to try, and it can change.

## In your application

It needs Mule 4.9 or later and Java 17.
[Add it to an existing application](https://tenavu.com/docs/errors/existing-application/) has the dependency,
the repository of the snapshots and the property that the deployment requires. Then your error handler
calls the connector:

```xml
<tenavu-errors:config name="tenavu-errors-config"/>
<configuration defaultErrorHandler-ref="tenavu-errors"/>

<error-handler name="tenavu-errors">
  <on-error-propagate logException="false">
    <tenavu-errors:handle config-ref="tenavu-errors-config" target="tenavuErrorResult"/>
    <set-variable variableName="tenavuErrorStatus" value="#[vars.tenavuErrorResult.status]"/>
    <set-variable variableName="tenavuErrorBody" value="#[vars.tenavuErrorResult.body]" mimeType="application/problem+json"/>
    <set-variable variableName="tenavuErrorHeaders" value="#[vars.tenavuErrorResult.headers]"/>
    <remove-variable variableName="tenavuErrorResult"/>
  </on-error-propagate>
</error-handler>
```

The `<mule>` element of that file needs the namespace:

```text
xmlns:tenavu-errors="http://tenavu.com/schema/mule/tenavu-errors"
```

And the `xsi:schemaLocation` that it already has needs this pair:

```text
http://tenavu.com/schema/mule/tenavu-errors http://tenavu.com/schema/mule/tenavu-errors/current/mule-tenavu-errors.xsd
```

And each listener sends what the handler left. Without this block Mule sends its own error text:

```xml
<http:error-response statusCode="#[vars.tenavuErrorStatus default 500]">
  <http:body><![CDATA[#[output application/problem+json --- vars.tenavuErrorBody default {"type": "urn:tenavu:problem:internal", title: "Internal error", status: 500, detail: "The application could not complete the request. Report it with the correlationId.", correlationId: correlationId}]]]></http:body>
  <http:headers><![CDATA[#[vars.tenavuErrorHeaders default {}]]]></http:headers>
</http:error-response>
```

With tenavu-logger in the application, [the handler has one more step](https://tenavu.com/docs/errors/with-logger/).

## Change the connector

`mvn clean verify` (Java 17, Maven 3.9) runs the unit tests and the MUnit suites on Mule CE, with no
credential.

- [Where things are](docs/architecture.md): the classes, the files it ships, the tests and the contract.
- [Limits](docs/limits.md): what it does not do, where it ran and what was not verified.
- [The contract](https://github.com/tenavu/tenavu-contract/blob/main/docs/contract.md), shared by the three
  connectors, owns in its section 3 the status, the answer, the default table and the event. A change to them
  starts there.
- [tenavu-tests](https://github.com/tenavu/tenavu-tests) runs whole applications against the connector.
- [How to contribute](https://github.com/tenavu/.github/blob/main/CONTRIBUTING.md).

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

## License

Apache License 2.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE).
