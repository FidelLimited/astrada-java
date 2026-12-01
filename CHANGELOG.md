# Changelog

## 3.0.0 (2026-12-01)

- feat!: Java SDK 3.0, one client with request builders
- fix: accept a pattern-described local dateTime from the spec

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
