# Where things are

Two operations: `tenavu-errors:handle`, which an error handler calls and which never fails, and
`tenavu-errors:read-composite`, for a Salesforce composite answered with 200. How to use them is on
[tenavu.com](https://tenavu.com/docs/errors/); what they must do is in [`openspec/specs/`](../openspec/specs)
and in section 3 of the [contract](https://github.com/tenavu/tenavu-contract/blob/main/docs/contract.md).

## From the failure to the answer

1. `MuleFailures` reads the Mule error into a `Failure`, a plain Java record. Nothing after it needs a
   Mule runtime.
2. `Decision` chooses the answer with the rows of `ErrorTable`: the application's first, then the catalogs
   it extends, then the default ones.
3. `ErrorHandling` gives the answer, and writes the event once for each failure. If anything goes wrong on
   the way, the answer is a 500 and the log gets a warning.
4. The handler, which is XML, puts the answer in three variables, and the listener sends them.

## The classes

`src/main/java/com/tenavu/errors/`:

| File | What it does |
|---|---|
| `TenavuErrorsExtension` | the public names of the extension |
| `TenavuErrorsConfig` | the global element: at the deployment it loads the properties and the tables, and prepares the first failure |
| `Settings` | reads and checks the `tenavu.*` properties |
| `ErrorOperations` | the two operations and their parameters |
| `ErrorHandling` | one handling of one failure |
| `MuleFailures`, `Failure` | the only place that reads a Mule error, and what it gives |
| `Decision` | the rules of the answer: retries, composite errors, the problem of another API, `Retry-After` |
| `ErrorTable`, `Row`, `Statuses` | `tenavu/errors.yaml`, the catalogs, the default table and its texts |
| `RetryAfter` | whether a received `Retry-After` can go to the client |
| `ApplicationErrors` | the items of `tenavuErrorList` |
| `ErrorEvent` | the error event, when tenavu-logger does not write it |
| `HandledFailures` | which failures already have their event |
| `HttpSources` | which executions started in an HTTP listener |
| `HandledError`, `CompositeResult` | what the operations return. Their names are public |
| `CompositeResponse`, `CompositeErrorType`, `CompositeErrorTypes` | the reading of a Salesforce composite, and its error type |
| `Json` | reads and writes JSON |
| `internal/mask/` | finds secrets, cards and personal data in a text |

`src/main/resources/tenavu/` has the two handlers that an application can import: `errors.xml`, and
`errors-with-logger.xml`, which also calls tenavu-logger. A change in one almost always goes in the other.

**The masking is a copy.** The detectors came from tenavu-logger (`internal/policy/` there), without its
data policy, and tenavu-audit has the same files as here. There is no shared library: a rule that changes for
the family changes in the contract first, with its vectors, and then in each of the three connectors.

## The contract

`src/test/resources/contract/` has copies of the contract's schemas and vectors, from the commit in its file
`commit`. The tests run against these copies and do not fetch the contract. They are not in the connector's
jar.

A merge in the contract changes nothing here until the commit moves, in a pull request of this repository:

1. Put the new commit in `src/test/resources/contract/commit`. It must be on the contract's `main`: the CI
   refuses another one.
2. Run `scripts/contract-files.sh update <folder of tenavu-contract>`. Do not edit the copies by hand.
3. Read what changed in the contract's `docs/contract.md` between the two commits: section 3, and what it takes
   from sections 1 (the fields of an event) and 2 (masking).
4. If a rule changed, change the code, with its test and the spec in `openspec/`. Two specs name the commit:
   `error-response` and `composite-response`.
5. Run `mvn clean verify`.

A green build shows the rules that have vectors, and not a rule that changed only in the text. The default
table is in the code too, in `ErrorTable`: a new row in the contract is a change of code here.

The version that each event carries, `tenavu.contract.version`, is written in `ErrorEvent`.

## The tests

| Where | What it shows |
|---|---|
| `src/test/java` | the decision, the tables, the event, the vectors of the contract, and that the two shipped handlers match |
| `src/test/munit` | the shipped handler in a Mule runtime, with real errors of HTTP, Database and APIkit |
| [tenavu-tests](https://github.com/tenavu/tenavu-tests) | whole applications, on demand: the handler with tenavu-logger, and applications that must not deploy |

`mvn clean verify -Punit` runs only the first row, for a quick answer.
