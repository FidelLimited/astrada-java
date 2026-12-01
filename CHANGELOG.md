# Changelog

## 3.0.3 (2026-12-01)

- `transactionmessage.created` webhooks are read again. They arrive without `_links`, and 3.0.2 refused every one.
- Strict mode reads real transaction messages without `_links`.
- Webhook type checks follow what Astrada sends: bank transaction events no longer need `bankAccountId`, and a created match is recognised by `matches`.
- A signed webhook body that isn't JSON throws `WebhookPayloadException` with `isNotJson()`. An `otherwise` listener still receives it, as in 3.0.2.
- An empty date-time reads as null. `strict(true)` refuses one on a required field, and names the field.
- README: "Upgrading from 2.x" moved to the end, and long sections split into lists and tables.

## 3.0.2 (2026-12-01)

First public 3.x release (earlier 3.x versions were not published).

- fix: first-release changelog note, Central re-check, caller ids

### Breaking changes

What to change is in [Upgrading from 2.x](https://github.com/FidelLimited/astrada-java/blob/v3.0.2/README.md#upgrading-from-2x). In short:

- One client with namespaces
- Request builders, no positional nulls
- One page shape
- Errors by class
- Required values are checked before sending
- The 2.x classes check too
- Money is `BigDecimal`
- Lists the API left out stay null
- A missing required field reads as null
- Retries
- Changed model types
- The 2.x webhook check refuses more
- Webhooks
- Webhook listeners throw no checked exceptions
- A new User-Agent

## 2.0.1 (2026-11-30)

**Breaking:** `Astrada.builder().build()` now throws `IllegalStateException` unless you call `environment(...)` or
`baseUrl(...)`. 2.0.0 quietly built a production client when neither was set, so a sandbox integration could reach
production by mistake. Upgrade: add `.environment(Environment.SANDBOX)` or `.environment(Environment.PRODUCTION)`.
This ships in a patch on purpose: the SDK was released days ago and a silent production default is the bigger risk.

- fix: `environment(...)` is required when no `baseUrl(...)` is set (see above).
- fix: read real API responses: links sent as a bare path are read as a link, and a transaction message's
  `_links.self` is read whether it is a string or `{"href": ...}`.
- fix: an unknown value of a nullable enum reads as `UNKNOWN_DEFAULT_OPEN_API`, as the README says, not as null.
- fix: `toJson()` keeps a null the API sent for a nullable field.
- fix: `ApiException` carries the HTTP status of a failed login.
- docs: the Javadoc, markdown pages and llms.txt are published with the reference site; llms-full is split into
  parts under 100 KB by area.
- docs: where sandbox and production credentials come from; Visa refunds carry the day Astrada received them.

## 2.0.0 (2026-11-25)

- feat!: Java SDK 2.0.0, one client with sandbox guard, retries and mocks
