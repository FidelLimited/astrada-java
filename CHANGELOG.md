# Changelog

## 3.6.1 (2026-12-16)

- fix(auth): samples list card-subscriptions:create only

## 3.6.0 (2026-12-16)

- feat(links): `returnUrl` on an enrollment link gives the hosted page's last screen a button back to your app
- feat(links): `startingPoint` on an enrollment link: `bank-setup` connects a company's bank, `card-and-bank` connects a card and then its bank
- fix(links): `getBankLinkIds()` on a link's outcome returns `List<String>`, because a bank link id looks like `sdk_<uuid>` and reading one failed. If your code reads them as `UUID`, change it to `String`
- docs(auth): an SDK client enrolls cards with `card-subscriptions:create`, which can't deactivate a card or change a bank account
- docs(banking): `PATCH /bank-accounts/{bankAccountId}` needs `card-subscriptions:write` as well as `banking:write`

## 3.5.5 (2026-12-16)

- Maintenance release.

## 3.5.4 (2026-12-11)

- fix(retry): add up to 25% random wait on top of Retry-After

## 3.5.3 (2026-12-11)

- Maintenance release.

## 3.5.2 (2026-12-11)

- Maintenance release.

## 3.5.1 (2026-12-11)

- Maintenance release.

## 3.5.0 (2026-12-08)

- feat: read messages and expanded resources without _embedded

## 3.4.0 (2026-12-06)

- feat: type every webhook event's payload

## 3.3.2 (2026-12-06)

- fix: update SDK from api-spec 2f61cd127e8d

## 3.3.1 (2026-12-06)

- fix: read data without regular expressions

## 3.3.0 (2026-12-06)

- feat: update SDK from api-spec e7992b5fcf2e

## 3.2.3 (2026-12-06)

- Maintenance release.

## 3.2.2 (2026-12-05)

- Maintenance release.

## 3.2.1 (2026-12-05)

- Maintenance release.

## 3.2.0 (2026-12-03)

- feat: retry 7 creates under one Idempotency-Key; new 400/409 body types

## 3.1.1 (2026-12-02)

- Maintenance release.

## 3.1.0 (2026-12-02)

- feat: shared enum types, idempotency keys (3.1.0)

## 3.0.4 (2026-12-01)

- fix: carry 3.0.3 into 3.0.4; a malformed stored id is a payload error
- fix: read real webhook shapes; non-JSON body is a payload error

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
