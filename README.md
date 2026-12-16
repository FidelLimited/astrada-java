# Astrada Java SDK

[![Maven Central](https://img.shields.io/maven-central/v/co.astrada/astrada-java)](https://central.sonatype.com/artifact/co.astrada/astrada-java)
[![Javadoc](https://javadoc.io/badge2/co.astrada/astrada-java/javadoc.svg)](https://javadoc.io/doc/co.astrada/astrada-java)

The Java client for the [Astrada API](https://docs.astrada.co): subaccounts, cards, card
subscriptions and verifications, transactions, webhooks, and the Banking API (bank links, bank
accounts, bank transactions and transaction matches), all from one client. Requires Java 11 or
later; it is built and tested on Java 11, 17, 21 and 25.

The SDKs have no card-enrollment methods. Card enrollment happens in the browser with the Unified
Enrollment SDK v2 or an enrollment link. If you are an approved direct-API partner and send card
data through the generic request method, it passes through your server and your PCI scope applies.

**Start here:** [sign up for a sandbox](https://astrada.co/sandbox) ·
[Getting Started](https://docs.astrada.co/docs/getting-started) ·
[Authentication](https://docs.astrada.co/docs/authentication) ·
[API reference](https://docs.astrada.co/reference)

Questions: support@astrada.co. Bugs and feature requests: [GitHub issues](https://github.com/FidelLimited/astrada-java/issues).
Security problems: report them privately as [SECURITY.md](https://github.com/FidelLimited/astrada-java/blob/main/SECURITY.md) explains.

The reference for every class and method is on the [reference site](https://fidellimited.github.io/astrada-java/)
(Javadoc, the same pages as markdown, and [llms.txt](https://fidellimited.github.io/astrada-java/llms.txt) for AI
agents) and on [javadoc.io](https://javadoc.io/doc/co.astrada/astrada-java). "Client methods" below lists
every call; the request and response models have a page each in [docs/](docs/).
Every code sample in this README and in docs/ is compiled against the SDK on each change.

## Install

Maven (use the version on the badge above):

```xml
<dependency>
  <groupId>co.astrada</groupId>
  <artifactId>astrada-java</artifactId>
  <version>VERSION</version>
</dependency>
```

Gradle:

```groovy
implementation "co.astrada:astrada-java:VERSION"
```

Runtime dependencies: OkHttp (with Okio and the Kotlin standard library it needs), Gson, gson-fire
and the jsr305 annotations.

## First call

With the sandbox credentials from your sign-up in the environment, list your subaccounts:

```java
import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.resources.ListSubaccountsRequest;

public class FirstCall {
    public static void main(String[] args) {
        ApiClient client = Astrada.builder().environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();
        client.subaccounts().list(ListSubaccountsRequest.builder().limit(5).build()).getItems()
            .forEach(subaccount -> System.out.println(subaccount.getName()));
    }
}
```

## Log in

You need an account id, a client id and a client secret. Sandbox credentials are shown when you sign up at
[astrada.co/sandbox](https://astrada.co/sandbox); Astrada gives you production credentials during onboarding (see
[Authentication](https://docs.astrada.co/docs/authentication)). Sandbox and production have separate credentials.

```java
import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;

ApiClient client = Astrada.builder()
    .environment(Environment.SANDBOX) // Environment.PRODUCTION for live cards
    .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
        System.getenv("ASTRADA_CLIENT_SECRET"))
    .build();
```

`environment(...)` is required: `build()` throws `IllegalStateException` without it (or a base URL), and without
the three credentials. A client given only `baseUrl(...)` counts as production, so the sandbox-only calls stay
refused on it (use `sandboxBaseUrl(...)` for a sandbox stand-in).

The client requests an OAuth2 token on the first call, reuses it until shortly before it expires,
and logs in again after a 401. Build one `ApiClient` and share it: it is safe to use from many
threads, and every API class, the Banking API ones included, takes the same client.

## Mint a token for the browser enrollment SDK

The Unified Enrollment SDK v2 in your page asks your backend for a token (its `getAccessToken` option). Mint it
with your **SDK client**: the separate client id and secret Astrada gives you for the browser.

**Never hand the browser a token of your backend client.** It would carry every scope the backend holds, writes
and `banking:admin` included, so `mintSdkAccessToken` refuses the backend client's own id unless that client
calls the sandbox API.

**Choosing `allowedScopes`.** The token carries every scope the SDK client holds; the login does not narrow a
token on request. List in `allowedScopes` only the scopes the browser calls need, from the [SDK credentials
table](https://docs.astrada.co/docs/authentication#sdk-credentials):

- the ones in the sample. `card-subscriptions:create` enrolls cards and cannot deactivate one; a new SDK
  client holds it. `card-subscriptions:write` can also deactivate cards: take it off the list once Astrada
  has switched your SDK client and cards enroll with the new token;
- `cards:read` if you want the card lookup;
- `network-bulk-feeds:write` if your SDK client holds it in place of `network-bulk-enrollments:write`, for
  bulk enrollment requests on admin pages.

Never list `banking:admin` or `webhooks:write`, and if your SDK client holds any scope the browser does not need,
ask Astrada to remove it. If you do not offer bank sign-in, leave out the two banking scopes and have them
removed too.

**What `allowedScopes` checks.** With `allowedScopes`, the call throws `UnexpectedScopesException` instead of
returning a token that carries any scope outside the list (the check covers the scopes the login states in its
answer). A token missing a listed scope is still returned.

**What the token reaches.** The token is not tied to one subaccount. For its five minutes it works on every
subaccount of your account:

- for card enrollment and card lookups;
- with the banking scopes, for bank links and bank data;
- with the bulk enrollment scopes, for bulk enrollment requests.

Your server decides who gets a token, not what the token reaches. So check that the signed-in user may use the
subaccount the page opens, and remember that a user who copies the token can call the API with it until it
expires.

Sandbox self sign-up only, never in production: that account has one client for both uses, so its token carries
every backend scope. There, leave `allowedScopes` out (pass null).

`mintSdkAccessToken` declares the checked `java.io.IOException` (see "Errors"), so call it in a `try` or from a
method that declares it:

```java
try {
  String token = client.mintSdkAccessToken(
      System.getenv("ASTRADA_SDK_CLIENT_ID"),
      System.getenv("ASTRADA_SDK_CLIENT_SECRET"),
      java.util.Arrays.asList("subaccounts:read", "card-subscriptions:read", "card-subscriptions:create",
          "card-subscriptions:write", // only until Astrada has switched your SDK client to :create
          "card-verifications:read", "card-verifications:write", "enrollment-methods:write",
          "network-bulk-enrollments:write", "banking:read", "banking:write")); // Example: replace with the scopes the browser calls need
  // return token from your backend's token route
} catch (java.io.IOException e) {
  // the login failed or carried a scope outside the list: answer your page with an error
}
```

## Subaccounts and pages

A subaccount groups cards (for example one per end customer). Every list call returns a `Page`: its items, whether
there is another page, and the cursor for it, read from the response so you never parse a URL. `listAll` walks
every page, requesting each one as the loop reaches it.

```java
import co.astrada.client.resources.ListSubaccountsRequest;
import co.astrada.client.resources.Page;
import co.astrada.client.model.Subaccount;
import co.astrada.client.model.CreateSubaccountConfigurations;
import co.astrada.client.model.SubaccountCreateParams;
import java.util.UUID;

Page<Subaccount> page = client.subaccounts().list(ListSubaccountsRequest.builder().limit(10).build());
for (Subaccount s : page.getItems()) {
  System.out.println(s.getId() + " " + s.getName());
}
if (page.hasMore()) {
  Page<Subaccount> next = client.subaccounts().list(
      ListSubaccountsRequest.builder().limit(10).cursor(page.getNextCursor()).build());
  System.out.println(next.getItems().size() + " more");
}

for (Subaccount s : client.subaccounts().listAll(ListSubaccountsRequest.builder().limit(100).build())) {
  System.out.println(s.getId());
}

Subaccount shop = client.subaccounts().create(new SubaccountCreateParams()
    .name("Example Shop")
    .configurations(new CreateSubaccountConfigurations())); // network settings: see Create subaccount
UUID subaccountId = shop.getId();
```

How calls take their arguments:

- **Query parameters** go in a request class named after the operation (`ListSubaccountsRequest`,
  `ListCardsRequest`, `GetCardSubscriptionRequest` and so on), with one builder setter per parameter. `build()`
  throws `NullPointerException` when a required one is missing.
- **Ids and request bodies** are passed directly (`client.subaccounts().get(id)`). No method takes a nullable
  argument by position.
- **A call with an id and query parameters** has both forms: `client.transactionMatches().list(subaccountId)`,
  or a request that carries the id with the rest
  (`ListTransactionMatchesRequest.builder().subaccountId(subaccountId).limit(50).build()`).
- **A list with no required parameter** also has `list()` and `listAll()` with no argument.

"Client methods" below shows every form.

One rule for every list: pass `page.getNextCursor()` to the next request's `cursor(...)`; it is null on the last
page. The card, card subscription and network bulk feed lists page by offset, so their cursor is the next offset
as text (`getNextOffset()` gives it as a number), and their request builders take it the same way.

`listAll` does this for you. `page.getBody()` is the list body as the API sent it.

## Expanded resources

`expand` asks a get or list call to return related resources with each item, so you need no call per item:

| Resource | What `expand` can add |
|---|---|
| transaction | `card`, `cardSubscription`, `cardholder` |
| card subscription | `card`, `cardholder` |
| card | `cardholder` |

`Expanded.of(resource)` gives them as `Optional` getters, so you never read `_embedded`.

```java
import co.astrada.client.model.Card;
import co.astrada.client.model.CardSubscription;
import co.astrada.client.resources.Expanded;
import co.astrada.client.resources.ListCardSubscriptionsRequest;

for (CardSubscription subscription : client.cardSubscriptions().listAll(
    ListCardSubscriptionsRequest.builder().subaccountId(subaccountId).expand("card").limit(100).build())) {
  String last4 = Expanded.of(subscription).getCard().map(Card::getLast4digits).orElse("(no card)");
  System.out.println(subscription.getId() + " " + subscription.state() + " " + last4);
}
```

- A getter is empty when its key was not in `expand`, or when the related resource no longer exists (for
  example a card whose subscriptions were all deleted).
- Each expanded resource needs its own read scope: `cards:read` for a card, `card-subscriptions:read` for a
  card subscription, `cardholder:read` for a cardholder. A call that expands a resource your credentials
  cannot read is refused with 403.
- The resource's `getEmbedded()` still gives the raw `_embedded`.

## Enroll a card

Card numbers never pass through this SDK or your servers. Your backend creates an enrollment link
for a subaccount and sends the cardholder its `url`; the hosted page (or the browser
[Unified Enrollment SDK](https://docs.astrada.co/docs/unified-enrollment-sdk-v2)) collects the card
and runs the issuer's verification. See [Create enrollment link](https://docs.astrada.co/reference/createenrollmentlink).

```java
import co.astrada.client.model.EnrollmentLinkCreateParams;
import co.astrada.client.model.EnrollmentLinkCreateResult;

EnrollmentLinkCreateResult link = client.enrollmentLinks().create(new EnrollmentLinkCreateParams()
    .subaccountId(subaccountId)
    .kind(EnrollmentLinkCreateParams.KindEnum.CARDHOLDER));
System.out.println("Send the cardholder to " + link.getUrl());
```

When the card is enrolled you get a `cardsubscription.created` webhook (see below).

## Why a card failed

A card whose subscription stays in `reqSCA` has not passed the issuer's verification (3DS). The
card's verifications say why: `failureReason.category` is stable to branch on, `description` is
safe to show the cardholder, and `retryable` says whether trying again can work.

```java
import co.astrada.client.resources.ListCardVerificationsRequest;
import co.astrada.client.model.CardVerification;
import co.astrada.client.model.FailureReason;

UUID cardId = UUID.fromString(System.getenv("ASTRADA_CARD_ID"));
for (CardVerification v : client.cardVerifications().list(
    ListCardVerificationsRequest.builder().cardId(cardId).state("failed").build()).getItems()) {
  FailureReason reason = v.getFailureReason();
  System.out.println(reason.getCategory() + ": " + reason.getDescription()
      + (Boolean.TRUE.equals(reason.getRetryable()) ? " (can retry)" : ""));
}
```

The categories are listed in [Error states and remediation](https://docs.astrada.co/docs/error-states-and-remediation).

## Errors

Every error a call to the API ends in (an error status, no response, or a response the SDK cannot read) is an
`AstradaException` (unchecked). Catch the class of the case you handle:

| Class | When |
|---|---|
| `BadRequestException` | 400: `getItems()` names each invalid field |
| `UnauthorizedException` | 401 after the SDK logged in again once |
| `ForbiddenException` | 403 (`ScopeRequiredException` names a missing scope) |
| `NotFoundException` | 404 |
| `ConflictException` | 409 |
| `UnprocessableEntityException` | 422 |
| `RateLimitException` | 429 after the retries; `getRetryAfter()` says how long to wait |
| `ServerException` | 5xx after the retries |
| `AstradaConnectionException` | no response: the connection failed or dropped |
| `AstradaTimeoutException` | no response in time. It is an `AstradaConnectionException`, so catch it first to handle it apart |

All of them are `ApiException`s. Some cases have no row of their own:

- **A refused login** (a wrong secret or account) throws the class of the login's own status:
  `UnauthorizedException` for a 401, `BadRequestException` for a 400, `ForbiddenException` for a 403.
- **A status with no class of its own** (a 408 after the retries, for example) is a plain `ApiException`.
- **A response the SDK cannot read** (or, with `strict(true)`, one that lacks a required field) is a plain
  `ApiException`, with the reason in `getCause()`.
- **`SandboxOnlyException`** is an `ApiException` with status 0.

These are not `AstradaException`s:

- Mistakes found before anything is sent: `NullPointerException` for a missing required argument or
  request-builder field, and `IllegalArgumentException` for a body missing a required top-level field or a
  path `client.request` refuses. Each names what is wrong.
- `Astrada.builder().build()` without an environment (or base URL) or without credentials:
  `IllegalStateException`.
- `mintSdkAccessToken` declares the checked `java.io.IOException`: `ClientCredentials.AuthenticationException`
  when the login refuses the SDK client, `UnexpectedScopesException` for a scope outside `allowedScopes`, and
  any other `IOException` for a network failure. An empty id or secret, or your backend client's own id outside
  the sandbox, is an `IllegalArgumentException`.
- Webhooks: `WebhookVerificationException` (checked) when a delivery fails the check, and
  `WebhookEvent.WebhookPayloadException` (unchecked) for a signed body this SDK cannot read (see "Webhooks").
  What your listener throws reaches you unchanged.

Every one has the same getters: `getStatus()` (the HTTP status, 0 without a response), `getCode()` (the error's
code to branch on, from the body's `code` or `errorCode`), `getTitle()`, `getDetail()` (the text for people),
`getItems()` (the validation items), `getRaw()` (the body as received) and `getRetryAfter()`.

```java
import co.astrada.client.AstradaException;
import co.astrada.client.BadRequestException;
import co.astrada.client.NotFoundException;
import co.astrada.client.model.ValidationProblemItem;

try {
  client.subaccounts().get(UUID.randomUUID());
} catch (NotFoundException e) {
  System.out.println("no such subaccount: " + e.getDetail());
} catch (BadRequestException e) {
  for (ValidationProblemItem item : e.getItems()) {
    System.out.println(item.getInstance() + ": " + item.getDetail());
  }
} catch (AstradaException e) {
  System.out.println(e.getStatus() + " " + e.getCode() + " " + e.getMessage());
}
```

### Contacting support

Quote the request id when you ask Astrada about a failed call: `e.getRequestId()` (the API's `x-amzn-requestid`),
with `e.getCorrelationId()`. When either is known, the error's message ends with both ("Request id: ...
(correlation id ...)", with `none` for one that is missing).

Each call sends a new `x-correlation-id`, the same on its retries. To send your own (a trace id, for example),
set `.correlationId("...")` on the request builder, or wrap the call in `CorrelationId.with("...", () -> ...)`.

## Money

Every amount is a `BigDecimal` with the exact value the API sent, in the currency's main unit: `12.34` USD is
twelve dollars and thirty-four cents. Add amounts with `add`, never through `double`. The sandbox simulations
are the one exception: their `amount` is an integer in minor units (`1500` is 15.00).

```java
import co.astrada.client.model.Transaction;
import java.math.BigDecimal;

UUID transactionId = UUID.fromString(System.getenv("ASTRADA_TRANSACTION_ID"));
Transaction transaction = client.transactions().get(transactionId);
BigDecimal settled = transaction.getTransactionSettledAmount();
System.out.println(settled.toPlainString() + " " + transaction.getTransactionCurrency());
```

## Sandbox simulation

In the sandbox you enroll the published test cards (see [Sandbox testing](https://docs.astrada.co/docs/sandbox-environment))
and then make transactions happen with the simulation calls of the
[Sandbox API](https://docs.astrada.co/docs/sandbox-api), under `client.sandbox()`. The
credentials need the `simulation:write` scope.

```java
import co.astrada.client.model.SimulateTransactionScenarioRequest;

client.sandbox().simulateTransactionScenario(new SimulateTransactionScenarioRequest()
    .scenario(SimulateTransactionScenarioRequest.ScenarioEnum.SIMPLE_PURCHASE)
    .cardId(cardId) // an enrolled sandbox test card
    .subaccountId(subaccountId)
    .amount(1500) // minor units: 15.00
    .currency("USD")); // accepted; the transactions arrive as webhooks
```

A sandbox call never reaches production: each one throws `SandboxOnlyException` before sending anything unless the
client was built with `Environment.SANDBOX` and points at `https://api.sandbox.astrada.co`. A proxy or local mock
in front of the sandbox must be named as one with `Astrada.builder().sandboxBaseUrl(url)`.

### Bulk enrollment in the sandbox

A network bulk feed enrolls a company's cards from a file the card network delivers. In the
sandbox, `simulateBulkFeedFile` delivers such a file for one of your feeds, made from the sandbox
test cards; its cards are then enrolled as for a real file, and `cardsubscription.created`
webhooks follow.

```java
import co.astrada.client.resources.ListCardsRequest;
import co.astrada.client.model.Card;
import co.astrada.client.model.NetworkBulkFeeds;
import co.astrada.client.model.SimulateBulkFeedFileParams;
import co.astrada.client.sandbox.BulkFeedType;

UUID feedId = UUID.fromString(System.getenv("ASTRADA_BULK_FEED_ID")); // a feed you created
NetworkBulkFeeds feed = client.networkBulkFeeds().get(feedId);
// A Visa feed created without a type has none until its first file: pass the type you chose then.
BulkFeedType type = feed.getType() != null ? BulkFeedType.valueOf(feed.getType().getValue()) : BulkFeedType.VBDS;
client.sandbox().simulateBulkFeedFile(type, new SimulateBulkFeedFileParams()
    .networkReference(feed.getNetworkReference())
    .cardCount(5)              // cards from the start of the sandbox test card pool
    .transactionsPerCard(2));  // simulated transactions for each card

// Later (the file is processed asynchronously): the feed's cards.
for (Card card : client.cards().listAll(ListCardsRequest.builder().networkBulkFeedId(feedId).limit(100).build())) {
  System.out.println(card.getId() + " ends in " + card.getLast4digits());
}
```

`BulkFeedType` is the feed's `type`: `GL` (American Express), `SMARTDATA` (Mastercard), `VBDS` or
`VCF` (Visa). See [Sandbox bulk enrollment](https://docs.astrada.co/docs/sandbox-bulk-enrollment).

## Clear test data in the sandbox

`client.sandbox()` also has the sandbox-only deletes, for clearing test data between runs. They cannot be undone.

- `deleteSubaccount`: the subaccount and everything under it (bank links, card subscriptions, cards,
  transactions, bulk feeds and webhooks).
- `deleteCardSubscription`.
- `deleteNetworkBulkFeed`.

**Result.** Each returns when the delete has finished, or throws a `ServerException` (status 502) when a step
failed. Calling it again after a failure is safe, because finished steps are skipped.

**No retries, with two exceptions.** The SDK never retries them itself, since a second call while the first is
still running is not safe. The exceptions are answers that show the delete never ran:

- after a 401 it is sent once more with a new token;
- after an HTTP/2 refused stream or a connection shut down before the stream was accepted, it is sent again,
  three sends at most.

**After a 504.** The sandbox API's gateway answers 504 after 29 seconds while a longer delete keeps running:

1. Read the resource (`getSubaccount`, `getCardSubscription`, `getNetworkBulkFeed`) every few seconds; a
   `NotFoundException` means the delete finished.
2. A delete runs for at most about 5 minutes, so if the resource still answers after 6 minutes, the first delete
   stopped part-way, and calling it again is safe (finished steps are skipped).

**Timeout.** It waits up to 5 minutes for the answer (`SandboxGuard.DELETE_TIMEOUT`, or your read timeout when it
is longer or off).

Production has no delete calls, and these throw `SandboxOnlyException` outside the sandbox.

```java
client.sandbox().deleteSubaccount(subaccountId);
```

## A transaction's messages

A transaction's messages are what the card network sent: the authorization, then the clearing, a reversal or a
refund. The transaction lists them as links in `_links.messages`.

- `client.transactions().messages(transaction)` reads each one, one call at a time (which stays clear of rate
  limits), and returns them oldest first by `getCreatedDateTime()`, when Astrada recorded each. A message
  with no `createdDateTime` goes last, and messages with the same time keep their link order. A link with no
  readable id is skipped, so the list can hold fewer messages than `_links.messages` has links. An error from a
  read is thrown as it is. It needs the `transaction-messages:read` scope.
- `Transactions.messageIds(transaction)` gives the ids alone, in link order, for when you read the messages
  yourself. Each id is the last segment of the link's path, from a full URL or a bare path; a link with no
  id is skipped.

```java
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionMessage;
import co.astrada.client.resources.ListTransactionsRequest;
import co.astrada.client.resources.Transactions;

for (Transaction tx : client.transactions().list(
    ListTransactionsRequest.builder().subaccountId(subaccountId).limit(5).build()).getItems()) {
  System.out.println(tx.getId() + ": " + Transactions.messageIds(tx).size() + " messages");
  for (TransactionMessage message : client.transactions().messages(tx)) {
    System.out.println("  " + message.getMessageType() + " recorded " + message.getCreatedDateTime());
  }
}
```

## Reading transaction times

A transaction message's `getDateTime()` is a `TransactionDateTime`, because what it holds depends on the card
network:

- Visa and Amex send UTC (`...Z`): an exact moment. `getOffset()` is `UTC`, and `toInstant()` and
  `toOffsetDateTime()` return it.
- Mastercard sends the merchant's local date and time with no offset: the wall-clock time where the card was
  used. Astrada does not receive that merchant's time zone, so it is not an exact moment: `getOffset()`,
  `toInstant()` and `toOffsetDateTime()` are empty. Show `getLocalDateTime()` as the merchant's local time, or
  use `atOffset(offset)` if you know the merchant's offset.
- Some messages carry an end-of-day value rather than the moment they happened. Use the transaction's
  `getTransactionOccurrenceDate()` for the purchase date.

  | Message | Value |
  |---|---|
  | Visa clearings (`FINL_ADVC`) | the settlement date at `23:59:59Z` |
  | Visa refunds | `23:59:59Z` on the day Astrada received them |
  | Mastercard clearings | the settlement date at `23:59:59` with no offset |
  | Amex clearings | the business date at `23:59:59Z` |
  | Visa reversals | the time they happened |
- For other networks (such as `OPEN_BANKING`) the definition does not say which zone applies: a value with an
  offset is exact, one without is a wall time of unknown zone.

To order messages across networks, use `getCreatedDateTime()` (when Astrada recorded the message, UTC). A
`transaction.created` or `transaction.updated` webhook carries a short form of each message in
`_embedded.messages`. The webhook event's `getMessages()` reads every field of them as
`TransactionWebhookPayloadMessage` (its `getDateTime()` is the text as sent), and `getTransactionMessages()`
gives a shorter form whose `getDateTime()` is read the same way as here.

`getRaw()` and the JSON give back exactly what the API sent.

```java
import co.astrada.client.model.TransactionDateTime;
import co.astrada.client.model.TransactionMessage;

TransactionMessage message = client.transactionMessages()
    .get(UUID.fromString("3f2b8c1e-6a4d-4e2f-9b7a-1c5d8e9f0a2b"));
TransactionDateTime when = message.getDateTime();
System.out.println(when.toInstant()
    .map(instant -> "UTC " + instant)
    .orElse(when.getLocalDateTime() + " (merchant local time)"));
System.out.println("recorded " + message.getCreatedDateTime());
```

## Webhooks

`WebhookHandler` checks each delivery's signature and calls the listener for its event type with the body already
read as its model. Pass it:

- the raw request body, exactly as received, before any JSON parsing (when your framework gives you the bytes,
  pass the `byte[]`, since the signature covers the bytes as sent);
- the request headers;
- the webhook's `secret` (returned once when you create the webhook).

What to answer:

| Outcome | What it means | Answer |
|---|---|---|
| `handle` returns | the listener ran (or no listener takes the type) | 2xx as soon as `handle` returns |
| `WebhookVerificationException` | the signature does not match, the delivery's timestamp is more than five minutes from the current time (older or ahead), or the webhook headers are missing | 400 |
| `WebhookEventTypeMismatchException` (a `WebhookVerificationException`) | the body does not fit its event type (below) | keep the delivery, alert on it, and answer 2xx without handling it |
| `WebhookEvent.WebhookPayloadException` with `isNotJson()` | signed, so it came from Astrada, but not JSON, and a typed listener or no listener would take it; a retry cannot fix it | keep the delivery, alert on it, and answer 2xx |
| `WebhookEvent.WebhookPayloadException` for a JSON body | signed, but this SDK cannot read it for its type | store it and answer 500; 2xx once stored and failed `MAX_UNREADABLE_DELIVERIES` times |

**Answering.** Keep listeners short: record or queue the event, then return. Answer 2xx as soon as handling
returns, and do slow work afterwards.

**Why keep a mismatched delivery.** A retry would send the same delivery, and after the 2xx Astrada does not send
the event again, so the kept copy is the only one left. When an API change outruns this SDK's shape check, every
delivery of that type lands here, and you replay the kept ones after upgrading the SDK.

**Repeats.** Use `event.getId()` to skip a delivery you have already handled (a failed delivery is sent again).

```java
import co.astrada.client.webhooks.EventType;
import co.astrada.client.webhooks.WebhookEvent;
import co.astrada.client.webhooks.WebhookHandler;
import co.astrada.client.webhooks.WebhookVerifier;
import java.util.Map;
import java.util.logging.Logger;

public class AstradaWebhooks {
  private static final Logger LOG = Logger.getLogger(AstradaWebhooks.class.getName());

  // After this many unreadable deliveries of one event, answer 2xx and rely on the stored copy.
  static final int MAX_UNREADABLE_DELIVERIES = 3;

  private final WebhookHandler webhooks = new WebhookHandler(System.getenv("ASTRADA_WEBHOOK_SECRET"))
      .on(EventType.TRANSACTION_CREATED, (transaction, event) ->
          System.out.println(transaction.getId() + " " + transaction.status() + " sent " + event.getTimestamp()))
      .on(EventType.TRANSACTION_UPDATED, (transaction, event) ->
          System.out.println(transaction.getId() + " " + transaction.getTransactionSettledAmount()
              + " " + event.getMessages().size() + " messages"))
      .on(EventType.CARD_SUBSCRIPTION_CREATED, (subscription, event) ->
          System.out.println(subscription.getCardId() + " " + subscription.state()))
      .on(EventType.CARDHOLDER_UPDATED, (cardholder, event) ->
          System.out.println(cardholder.getLastName() + " " + cardholder.getUpdatedAt()))
      .on(EventType.BANK_TRANSACTION_CREATED_TYPED, (bankTransaction, event) ->
          System.out.println(bankTransaction.getId() + " " + bankTransaction.getAmount()));

  /**
   * Replace with your own store (a table keyed by the delivery id). Save the id, type, raw body,
   * headers, the reason and the time of the check, and return how many times this id has been saved,
   * counting this one. Until you replace it, it throws, so the handler answers 500 and Astrada
   * delivers the event again.
   */
  int storeUnreadable(String rawBody, Map<String, String> headers, String reason) {
    throw new IllegalStateException("storeUnreadable is not set up");
  }

  /** {@code value} without CR or LF, for a log line. */
  static String oneLine(String value) {
    return value == null ? null : value.replaceAll("[\\r\\n]", "_");
  }

  /** Returns the HTTP status to answer with. */
  public int handle(String rawBody, Map<String, String> headers) {
    try {
      webhooks.handle(rawBody, headers); // false when no listener takes this event type
      // Record the delivery's webhook-id as handled in your store, so a repeated delivery can skip it.
      return 200;
    } catch (WebhookVerifier.WebhookEventTypeMismatchException e) {
      // Signed, but the body does not fit the type the header names. Not handled; a retry would send the
      // same delivery. After a 2xx Astrada does not send this event again, so keep it first (if this
      // SDK's check is behind an API change, replay it after updating), then log it and answer 2xx.
      try {
        storeUnreadable(rawBody, headers, e.getMessage());
      } catch (RuntimeException storeError) {
        return 500; // not kept: Astrada must deliver it again
      }
      // The header values are not signed: strip line breaks so they cannot forge a log line.
      LOG.warning("webhook " + oneLine(headers.get("webhook-id")) + ": header type " + oneLine(e.getType())
          + ", body type " + (e.getBodyType() != null ? oneLine(e.getBodyType()) : "(none; its shape does not fit)")
          + (headers.get("x-correlation-id") != null ? ", correlation id " + oneLine(headers.get("x-correlation-id")) : "")
          + "; kept, and Astrada will not send this event again. Alert on this: the SDK may need an upgrade.");
      return 200;
    } catch (WebhookVerifier.WebhookVerificationException e) {
      return 400; // not from Astrada, or too old: refuse it
    } catch (WebhookEvent.WebhookPayloadException e) {
      if (e.isNotJson()) {
        // Signed by Astrada but not JSON: a retry cannot fix it. Keep it, alert on it, answer 2xx.
        try {
          storeUnreadable(rawBody, headers, e.getMessage());
        } catch (RuntimeException storeError) {
          return 500; // not kept: Astrada must deliver it again
        }
        LOG.warning("webhook " + oneLine(headers.get("webhook-id")) + ": the signed body is not JSON; kept, and"
            + " Astrada will not send this event again.");
        return 200;
      }
      // Signed by Astrada, but not the shape this SDK knows for its type (e.getFieldPath() names the
      // field), often because the SDK is older than the event. Store it first; answer 2xx only once stored.
      int failures;
      try {
        failures = storeUnreadable(rawBody, headers, e.getMessage());
      } catch (RuntimeException storeError) {
        return 500; // not stored: Astrada must deliver it again
      }
      return failures >= MAX_UNREADABLE_DELIVERIES ? 204 : 500;
    }
  }
}
```

Answer 400 only for a bad signature, a stale timestamp or missing webhook headers (a
`WebhookVerificationException` other than `WebhookEventTypeMismatchException`).

**A signed body that is not JSON.** It came from Astrada and a retry cannot fix it. What `handle` does depends on
who would take it:

| Who would take the type | What `handle` does |
|---|---|
| a typed listener (`on(...)`) | throws `WebhookPayloadException` with `isNotJson()` true |
| no typed listener, but an `otherwise` listener | calls `otherwise` with the event, as in 3.0.2 (`event.getPayload()` is the text as received) |
| no listener at all | throws `WebhookPayloadException` with `isNotJson()` true |

It is never a `WebhookVerificationException`, so you can tell it from a bad signature. When it is thrown, keep the
delivery, alert on it and answer 2xx, as for a type mismatch. `verifyAndParse` itself returns the event, as in
3.0.2.

**Unreadable bodies.** For a JSON body, a `WebhookPayloadException` means the delivery is signed but this SDK
cannot read it, and `getFieldPath()` names the field. A required field the body lacks (for example `transactionOccurrenceDate`) does
not cause one: it reads as null, so the event is kept; with `webhooks.strict(true)` it does, naming the field.
Then:

1. Store it, and answer 500 so Astrada delivers it again.
2. Answer 2xx once it is stored and has failed `MAX_UNREADABLE_DELIVERIES` times (3 here; choose your own).

**Replaying stored deliveries.** After updating the SDK, read each stored delivery with
`WebhookEvent.parseStored(id, type, body)` and pass it to `webhooks.dispatch(event)`. Replay with care:

- It checks no signature, so give it only deliveries you stored after the check passed.
- Skip a stored delivery whose id you already handled.
- The stored body is a snapshot: for a transaction, apply it only if its `getUpdatedAt()` is newer than your
  copy's; for other resources, fetch the current state first.

`event.getTimestamp()` is when the delivery was sent (its `webhook-timestamp`), so a late retry carries a newer
one; do not use it to order events.

The listener's first argument is typed by its `EventType`:

| Event type | First argument |
|---|---|
| `transaction.created`, `transaction.updated` | `Transaction` (`event.getMessages()` gives the messages in its `_embedded.messages` as `TransactionWebhookPayloadMessage`, an empty list when there are none; `event.getTransactionMessages()` gives a shorter form with a typed `getDateTime()`) |
| `transactionmessage.created` | `TransactionMessage` |
| `cardsubscription.created`, `cardsubscription.updated` | `CardSubscription` |
| `cardholder.updated` | `Cardholder` (also `event.getCardholder()`) |
| `banklink.completed` | `BankLinkCompletedWebhookPayload` (`EventType.BANK_LINK_COMPLETED_TYPED`) |
| `bankaccount.state_changed` | `BankAccountStateChangedWebhookPayload` (`EventType.BANK_ACCOUNT_STATE_CHANGED_TYPED`) |
| `banktransaction.created` | `BankTransactionCreatedWebhookPayload` (`EventType.BANK_TRANSACTION_CREATED_TYPED`) |
| `banktransaction.deleted` | `BankTransactionDeletedWebhookPayload` (`EventType.BANK_TRANSACTION_DELETED_TYPED`) |
| `transaction.match.created` | `TransactionMatchCreatedWebhookPayload` (`EventType.TRANSACTION_MATCH_CREATED_TYPED`) |
| `transaction.match.deleted` | `TransactionMatchDeletedWebhookPayload` (`EventType.TRANSACTION_MATCH_DELETED_TYPED`) |
| `networkbulkfeed.statechanged` | `NetworkBulkFeedWebhookPayload` (`EventType.NETWORK_BULK_FEED_STATE_CHANGED_TYPED`) |
| `enrichment.merchant.created` | `MerchantEnrichmentWebhookPayload` (`EventType.ENRICHMENT_MERCHANT_CREATED_TYPED`) |

The bank, match, bulk feed and enrichment events also keep their older constants without `_TYPED` (for example
`EventType.BANK_LINK_COMPLETED`), which give the listener a Gson `JsonObject`. They are deprecated: move to the
`_TYPED` constants. `EventType.of(name)` and `EventType.values()` still return the older ones. While migrating:

- An older constant and its `_TYPED` one are equal (by name), so registering both for the same event replaces
  the earlier listener.
- In strict mode, a `_TYPED` listener enforces the required fields of the event's payload schema, which the
  `JsonObject` one did not check.

`otherwise(listener)` takes the deliveries of event types with no listener.

**How the type is checked.** The signature covers the delivery id, timestamp and body but not the
`webhook-event-type` header, so the SDK checks the header against the signed body:

- When the body has a top-level `eventType` (signed with it), the SDK uses that type and refuses a delivery whose
  header names another.
- A body without one (the resource itself) must have the shape of the type the header names: its `_links.self`
  resource (relative or absolute; the path is compared), or the fields that bank, match and enrichment events must
  have.
- A `transactionmessage.created` body is recognised by its `id` and `messageType` (both set) and a `cardId` key,
  which may be null (real deliveries have no `_links`); if it has a self link, the link must name a transaction
  message. `strict(true)` checks every other field of it but does not require the `_links` the API resource has.
- The check only looks for what tells the events apart, so a field the SDK does not know never fails it, with two
  exceptions that stop a deleted delivery passing as its created sibling: `banktransaction.created` refuses a body
  with a non-null `deletedAt`, and `transaction.match.created` refuses a body with a non-null top-level `reason`
  (a created match has `reasons`).
- An event type newer than the SDK passes whatever its body.

Either refusal is a `WebhookEventTypeMismatchException` (a `WebhookVerificationException`; `getType()` is the
header's type and `getBodyType()` the body's `eventType`, or null when the shape did not fit), handled as described
above. Replay a kept one with `WebhookEvent.parseStored` once a newer SDK reads it.

**One limit.** A resource's `.created` and `.updated` events have the same body, so the header still chooses
between those two when the body has no `eventType`. A captured delivery can be sent again within the five-minute
window under its sibling type; the SDK does not detect that, so de-duplicate on the delivery id (`event.getId()`,
the `webhook-id` header).

The events and their bodies are listed in [Event types](https://docs.astrada.co/reference/event-types); every
sample there is parsed by this SDK's tests.

### Testing your webhook endpoint

`WebhookTestSigner.sign(secret, body)` returns the headers Astrada would send with `body`, signed with
`secret`, so a test can call your endpoint or handler without a real delivery. Give your endpoint a test
secret in the test (here read from `ASTRADA_WEBHOOK_SECRET`), never the production one.

```java
import co.astrada.client.webhooks.EventType;
import co.astrada.client.webhooks.WebhookHandler;
import co.astrada.client.webhooks.WebhookTestSigner;
import java.util.Map;

String testSecret = System.getenv("ASTRADA_WEBHOOK_SECRET"); // the secret your test endpoint uses
String body = "{\"bankAccountId\":\"3a8f2c1d-5e7b-4d9a-b6c8-9f0e1d2a3b4c\",\"state\":\"active\","
    + "\"previousState\":\"auth_required\",\"reason\":null,\"expiresAt\":null}";
Map<String, String> headers = WebhookTestSigner.sign(testSecret, body);
headers.put("webhook-event-type", "bankaccount.state_changed");
boolean handled = new WebhookHandler(testSecret)
    .on(EventType.BANK_ACCOUNT_STATE_CHANGED_TYPED, (account, event) -> System.out.println(account.getState()))
    .handle(body, headers); // true: the listener printed "active"
```

The body must have the shape of the type you name (here the fields every `bankaccount.state_changed` event has),
or `handle` refuses it as above. The samples on [Event types](https://docs.astrada.co/reference/event-types) are
complete bodies to start from.

## Synchronous calls

Every call blocks until the answer arrives. To run calls in parallel, run them on your own executor:

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture<Subaccount> later = CompletableFuture.supplyAsync(() -> client.subaccounts().get(subaccountId));
System.out.println(later.join().getName());
```

The callback methods of the 2.x API classes (`getSubaccountAsync(id, callback)` and the like) are deprecated with
those classes.

## New fields and values

The SDK reads responses leniently, so an API addition does not break a deployed client:

- **A field the SDK does not know yet** is kept in `getAdditionalProperties()`.
- **An enum value it does not know yet** reads as the enum's `UNKNOWN` (never null, never an exception), and the
  field's `get<Field>RawValue()` returns the value as sent. For a list of enum values, `get<Field>RawValues()`
  returns every value as sent, in order.
- **An empty date-time string** (`""`, which some Mastercard clearings carry) reads as null. With `strict(true)`
  (`Astrada.builder().strict(true)` or `WebhookHandler.strict(true)`), an empty string on a required date-time is
  refused instead, naming the field, as a missing required field is.
- **`toJson()`** writes the values back as sent until you set known ones.

A few enums have an API value named `UNKNOWN` of their own; in those, `UNKNOWN_DEFAULT_OPEN_API` marks a value the
SDK does not know.

```java
import co.astrada.client.model.TransactionStatus;

if (transaction.status() == TransactionStatus.UNKNOWN_DEFAULT_OPEN_API) {
  System.out.println("a status this SDK does not know yet: " + transaction.getStatusRawValue());
}
```

**Enum types.** Each set of values the API uses is one enum in `co.astrada.client.model`, shared by every field
that takes it: `MessageType`, `TransactionStatus`, `TransactionType`, `CardSubscriptionState`, `NetworkCode` and
the rest. The model docs name each field's type.

- **Reads:** the accessor named after the field returns that type. `message.messageType()` returns a
  `MessageType`; `getMessageType()` still returns the model's own `TransactionMessage.MessageTypeEnum`, with the
  same constants.
- **Conversion:** each nested enum has a `to<Type>()` method (`toMessageType()`).
- **Writes:** setters still take the nested enum.
- **Event types** are `co.astrada.client.webhooks.EventType`; a webhook's `eventTypes()` returns them as a list.

`toJson()` writes a null back where the API sent one for a field the definition marks nullable (for example
`CardSubscription.bankAccountId`), so a model read and written again keeps `null` apart from absent; a list the
API left out stays absent. A model you build in code writes no nulls for the fields you leave unset.

## Calling an endpoint the SDK doesn't wrap

If the API has an endpoint this version of the SDK has no method for, call it with `client.request(method,
path, query, body)`. It returns the parsed JSON body as a Gson `JsonElement`, or null for an empty one.

- **Login and errors.** It uses the client's login, environment and timeouts, and throws the same exceptions (with
  `getStatus()`, `getCode()` and the problem body) for any status outside 200 to 299.
- **Retries.** It retries a GET, PUT or DELETE on the same rules as the rest of the SDK and never sends a POST or
  PATCH twice (except once more after a 401, with a new token, as every call does).
- **Sandbox check.** Every sandbox-only operation (listed from the sandbox API definition when the SDK is built,
  such as `DELETE /subaccounts/{id}`) and any `/simulate` path get the same sandbox check as `client.sandbox()`,
  and the sandbox-only deletes are never retried.
- **Path.** The path is normalised once (`.` and `..` resolved, repeated slashes dropped; a raw `?`, `#`, `\`,
  space or control character, or an encoded `/`, `\`, `.`, `?`, `#` or control character, refused, see
  `ApiClient.normaliseRequestPath`), and the checks run on the path that is sent.

```java
com.google.gson.JsonElement cardPage = client.request("GET", "/cards", java.util.Map.of("limit", 5), null);
System.out.println(cardPage.getAsJsonObject().getAsJsonObject("_embedded").getAsJsonArray("cards").size());
```

## Testing your code

Two ways to run your tests without the network.

**WireMock**, with the `astrada-java-testing` artifact (test scope; it brings WireMock):

```xml
<dependency>
  <groupId>co.astrada</groupId>
  <artifactId>astrada-java-testing</artifactId>
  <version>VERSION</version>
  <scope>test</scope>
</dependency>
```

It holds one WireMock stub per operation, answering the example from the API reference, and a
login that accepts any credentials. Override an operation by its name (the method name with a
capital first letter):

```java
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

import co.astrada.client.testing.AstradaMock;
import com.github.tomakehurst.wiremock.WireMockServer;

WireMockServer mock = new WireMockServer(options().dynamicPort());
mock.start();
AstradaMock.register(mock);
ApiClient mockClient = AstradaMock.client(mock.baseUrl()); // marked as a sandbox; no retries

mockClient.subaccounts().list(); // the reference example

AstradaMock.override(mock, "GetSubaccount", aResponse().withStatus(404)
    .withHeader("Content-Type", "application/problem+json")
    .withBody("{\"title\":\"Not Found\",\"detail\":\"Subaccount not found\"}"));
mock.stop();
```

A stub you add yourself with WireMock's default priority also wins over the shipped ones.

**Prism**, a mock server made from the API definition (Node.js needed), which also checks your
requests against it:

```shell
npx @stoplight/prism-cli@5.16.0 mock -p 4010 \
  https://raw.githubusercontent.com/FidelLimited/astrada-java/main/mock/astrada-api.json
```

Then build the client with `Astrada.builder().sandboxBaseUrl("http://127.0.0.1:4010")` and any
credentials. The same definition is in the testing jar as `co/astrada/client/testing/astrada-api.json`.

## Operations that need banking:admin

Some Banking API methods need the `banking:admin` scope. Their entries in [docs/](docs/) and their
Javadoc start with "Needs banking:admin".

If your API client does not have the scope, the API answers 403 and the SDK throws a `ScopeRequiredException`, a
`ForbiddenException` (status 403) that names the scope. Ask Astrada to enable it if you need one of these
operations. As with any 403, the resource may also not be your account's, so the message names the scope as the
likely cause.

```java
import co.astrada.client.ScopeRequiredException;

try {
  client.bankLinks().sync("bank-link-id");
} catch (ScopeRequiredException e) {
  System.out.println(e.getOperationId() + " needs " + e.getRequiredScope()); // banking:admin
}
```

Catch `AstradaException` to handle it with every other error.

## Retries and timeouts

| Request | Retried? |
|---|---|
| GET, HEAD, PUT, DELETE or OPTIONS that gets a 408, a 429 or a 5xx response, or cannot connect | twice, with exponential backoff and jitter |
| any request after a 401 | once: the SDK logs in again and sends the request again |
| a refused login (wrong secret or account) | no |
| a read timeout | no |
| a POST or PATCH | no (apart from the resend after a 401), except the creates that take the `Idempotency-Key` header: `client.subaccounts().create`, `client.enrollmentLinks().create`, `client.enrollmentLinks().createTeamLink`, `client.networkBulkEnrollments().create`, `client.networkBulkEnrollments().createConfirmation`, `client.networkBulkFeeds().create` and `client.webhooks().create`. Those are retried like a GET (see "After a failed create") |
| the sandbox deletes | no (see "Clear test data in the sandbox") |

**Waits.** A `Retry-After` header sets the wait instead of the backoff:

- The wait is that long plus up to 25% more at random, so parallel calls told to wait the same time spread out
  (`Retry-After: 1` waits between 1 and 1.25 seconds).
- A `Retry-After` up to 60 seconds is waited, checked against the value the API sent; a longer one is returned to
  you as the error. So a 60 second `Retry-After` can wait up to 75 seconds.
- With the default of 2 retries (`RetryInterceptor.DEFAULT_MAX_RETRIES`), the waits for one call add up to at most
  150 seconds (two 60 second `Retry-After` values, each plus 25%), on top of the time the three requests take.
  Allow for that in a timeout budget.

**After a failed create.** These operations take the `Idempotency-Key` header:

- `client.subaccounts().create`
- `client.enrollmentLinks().create`
- `client.enrollmentLinks().createTeamLink`
- `client.networkBulkEnrollments().create`
- `client.networkBulkEnrollments().createConfirmation`
- `client.networkBulkFeeds().create`
- `client.webhooks().create`

The SDK sends a new random key on each call to one of them and the same key on every retry of that call, so they
are retried like a GET, and also after a 409 with code `IDEMPOTENCY_KEY_IN_FLIGHT`. Pass your own key with
`.idempotencyKey(...)` on the call's request builder.

For 24 hours, a request repeated with the same key gets the first request's status and body, with the
`Idempotent-Replayed: true` header. The call's `...WithResponse` form returns a `Response` whose
`isIdempotentReplayed()` says so.

Do not wrap these creates in a retry loop of your own that sends a new key on each attempt: the SDK already retries
them, and each new key is a new create to the API, so a create that already ran can be made a second time. If you
retry them yourself, pass `.idempotencyKey(...)` and keep the same key across your retries.

A `ConflictException` whose `getCode()` is `IDEMPOTENCY_KEY_IN_FLIGHT` after the SDK's retries means the first
attempt with that key may still be running: after an attempt that got no answer, the API holds the key for up to 60
seconds. Catch it and try again later with the same key:

```java
import co.astrada.client.ConflictException;
import co.astrada.client.model.WebhookCreateParams;
import co.astrada.client.resources.CreateWebhookRequest;
import java.net.URI;
import java.util.UUID;

// One key per create: keep it with your own record of the create, so a later try sends it again.
String webhookKey = UUID.randomUUID().toString();
try {
    client.webhooks().create(CreateWebhookRequest.builder()
        .body(new WebhookCreateParams()
            .url(URI.create("https://example.com/astrada/webhooks"))
            .addEventTypesItem(WebhookCreateParams.EventTypesEnum.TRANSACTION_CREATED)
            .subaccountId(subaccountId))
        .idempotencyKey(webhookKey)
        .build());
} catch (ConflictException inFlight) {
    if (!"IDEMPOTENCY_KEY_IN_FLIGHT".equals(inFlight.getCode())) {
        throw inFlight;
    }
    // Still running: call create again later with webhookKey, not a new key.
}
```

Any other POST or PATCH is sent once, so a create is never made twice: after a timeout or a 5xx on one, read the
resource (or list it) before you send the create again. With a client from `Astrada.builder()`, OkHttp itself does
not resend a POST or PATCH either, and does not follow a 307 or 308 for one.

**Timeouts** default to 10 seconds to connect and 30 seconds to read or write.

```java
import java.time.Duration;

ApiClient patientClient = Astrada.builder()
    .environment(Environment.SANDBOX)
    .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
        System.getenv("ASTRADA_CLIENT_SECRET"))
    .maxRetries(4)                         // 0 turns retries off
    .connectTimeout(Duration.ofSeconds(5))
    .readTimeout(Duration.ofSeconds(60))
    .build();
```

`httpClient(okHttpClient)` starts from your own OkHttp client (proxy, TLS, interceptors). The login
uses the same client and timeouts, without OkHttp logging interceptors. Every request carries the User-Agent
`astrada-java/<version>`.

## Logging

`client.setDebugging(true)` logs each request and response line with its headers through OkHttp's
logging interceptor. The `Authorization` header (the bearer token) is always replaced by `██`, and
the login request is never logged. `client.setDebugging(HttpLoggingInterceptor.Level.BODY)` adds
bodies, which can hold cardholder data: use it in the sandbox only.

## Upgrading from 2.x

3.0 is a new way to call the API, built on the same generated models. Code written for 2.x needs these changes:

- **`getCode()` returns the error code, not the HTTP status.** It now returns a `String` such as `RATE_LIMITED`;
  the HTTP status is `getStatus()`.
  - `e.getCode() == 404` no longer compiles: write `e.getStatus() == 404`, or catch `NotFoundException`.
  - Code that turns it into text still compiles and now gets the error code, not the status:
    `"status=" + e.getCode()` or `String.valueOf(e.getCode())` gives a code such as `RATE_LIMITED`, not `429`, so
    search for `getCode()` and use `getStatus()` where you meant the status.
- **One client with namespaces.** `Astrada.builder()...build()` still returns the `ApiClient`; call the API
  through its namespaces, one per area: `client.subaccounts()`, `client.cards()`, `client.cardSubscriptions()`,
  `client.cardVerifications()`, `client.enrollmentLinks()`, `client.enrollmentMethods()`,
  `client.binLookup()`, `client.networkBulkEnrollments()`, `client.networkBulkFeeds()`,
  `client.transactions()`, `client.transactionMessages()`, `client.transactionMatches()`,
  `client.webhooks()`, `client.bankLinks()`, `client.bankAccounts()`, `client.bankSubscriptions()`,
  `client.bankTransactions()` and `client.sandbox()`. The `XxxApi` classes (`new SubaccountsApi(client)`) still
  work in 3.x and are deprecated.
- **Request builders, no positional nulls.** A call with query parameters takes a request:
  `new CardApi(client).listCards(null, null, null, null, feedId, null, 100, offset)` is
  `client.cards().list(ListCardsRequest.builder().networkBulkFeedId(feedId).limit(100).build())`, and
  `getCardSubscription(id, null)` is `client.cardSubscriptions().get(id)`. Ids and bodies stay positional.
- **One page shape.** Every list returns `Page<T>` with `getItems()`, `hasMore()` and `getNextCursor()`
  (for the card, card subscription and network bulk feed lists the cursor is the offset as text) instead of
  `getEmbedded().getSubaccounts()` and its six other forms; `listAll(request)` replaces `Pages.iterate`.
- **Errors by class.** `ApiException` is now one of `BadRequestException`, `UnauthorizedException`,
  `ForbiddenException`, `NotFoundException`, `ConflictException`, `UnprocessableEntityException`,
  `RateLimitException`, `ServerException`, `AstradaConnectionException` or `AstradaTimeoutException`, all under
  `AstradaException`.
  - `getErrorCode()` is deprecated (same as `getCode()`). `getResponseBody()` is deprecated: use `getRaw()`, which
    returns the same text.
  - `getMessage()` now ends with the request and correlation ids when either is known (see "Contacting
    support"), so code that compares messages must allow for them.
- **Required values are checked before sending.** A missing required argument or request-builder field throws
  `NullPointerException`, and a body missing a required top-level field throws `IllegalArgumentException`
  (`CreateWebhook: body field "eventTypes" is required`), each naming it, with nothing sent. 2.x sent the
  request and got a 400. These local errors, and `SandboxOnlyException`, carry no request or correlation id.
- **The 2.x classes check too.** The deprecated `XxxApi` classes, their `*Async` methods included, now throw
  `IllegalArgumentException` for a body missing a required field (and the existing `ApiException` for a missing
  required parameter) before sending, where 2.x sent the request and got a 400. An `*Async` method throws it
  synchronously, from the call itself, not through `ApiCallback.onFailure`.
- **Money is `BigDecimal`.** `Transaction.getTransactionHoldAmount()`, `getTransactionSettledAmount()`,
  `getCardholderBillingHoldAmount()` and `getCardholderBillingSettledAmount()` return `BigDecimal` (they returned
  `Double`), like every other amount.
- **Lists the API left out stay null.** A list field absent from a response reads as `null`, not an empty list.
- **A missing required field reads as null.** 2.x refused a response or webhook that lacked a field the API
  definition requires; 3.0 keeps it and reads the field as null.
  - `Astrada.builder().strict(true)` refuses such a response instead, with an `ApiException` whose `getCause()` is
    a `FieldPathException` naming the field.
  - `WebhookHandler.strict(true)` refuses such a body with a `WebhookPayloadException` whose `getFieldPath()`
    names it.
- **Retries.** A 408 is retried like a 429 or a 5xx.
- **Changed model types.** `TransactionMatchReason.getCardValue()` and `getBankValue()` (and their setters)
  are `Object`, not `String`, because the API sends a number or a text there depending on the reason.
- **The 2.x webhook check refuses more.** `WebhookVerifier.verifyAndParse` (and so `WebhookHandler.handle`) now
  throws `WebhookEventTypeMismatchException`, a `WebhookVerificationException`, when the body does not fit the
  type the `webhook-event-type` header names (see "Webhooks"), where 2.x passed it on under the header's type.
  - A mismatched delivery is answered 2xx: catch `WebhookEventTypeMismatchException` before
    `WebhookVerificationException`, keep the delivery (Astrada does not send it again after a 2xx), log it and
    answer 2xx without handling it.
  - An endpoint written for 2.x that answers 400 to every `WebhookVerificationException` would make Astrada send
    the same delivery again.
  - A signed body that is not JSON throws `WebhookEvent.WebhookPayloadException` (its `isNotJson()` is true) when a
    typed listener or no listener would take it; an `otherwise` listener still receives it. Keep it and answer
    2xx.
- **Webhooks.** `WebhookHandler.on(EventType.X, listener)` calls a listener per event type with the body typed;
  `WebhookEvent.getTimestamp()` and `getCardholder()` are new; `WebhookTestSigner.sign` signs a test delivery.
- **Webhook listeners throw no checked exceptions.** `WebhookListener.onEvent` declares none, and
  `WebhookHandler.handle` throws only `WebhookVerificationException`; a listener that does JDBC or other I/O
  wraps its checked exceptions (in `UncheckedIOException`, for example), which `handle` passes on unchanged.
- **A new User-Agent.** Requests send `astrada-java/<version>`.

## Upgrading from 1.x

- The artifact moved: 1.x was `co.astrada:java-astrada-sdk` on GitHub Packages; 2.0.0 is `co.astrada:astrada-java`
  on Maven Central, published from [FidelLimited/astrada-java](https://github.com/FidelLimited/astrada-java).
  GitHub Packages gets no new versions, so change the dependency and remove that repository from your build. Java
  11 or later is required.
- Build the client with `Astrada.builder().environment(...).credentials(...)`; the `co.astrada.client.auth` OAuth
  classes are gone.
- Methods: `CardApi.getCard` takes an `expand` list as a second argument, and `listCards` has a new argument list
  (see `docs/CardApi.md`) and returns `CardList`. `cardVerificationList` is `listCardVerifications` and
  `cardVerificationAttemptLockoutUnlock` is `unlockCardVerificationAttempts`, whose result has `getCleared()` in
  place of `getVaultCardFingerprint()`.
- Models: `EnrollmentPolicy.getSpinwheelEnabled()` and `getProgramBins()` are gone, and models are named for what
  they hold, not for the status code: `GetSubaccounts200Response` is `SubaccountList`, `ListCards200Response` is
  `CardList`, `CreateSubaccountRequest` is `SubaccountCreateParams` and `CreateWebhookRequest` is
  `WebhookCreateParams`.
- `ApiException` is unchecked and reads the problem body, and `TransactionMessage.getDateTime()` returns a
  `TransactionDateTime`, not a `String` (see "Reading transaction times").

Every change is listed in the [releases](https://github.com/FidelLimited/astrada-java/releases) and
`CHANGELOG.md`.

## Client methods

Every call of the client, by namespace, with each form it takes: ids and bodies are passed directly, and a
request class is built with its `builder()`. Each POST or PATCH call also has a `...WithResponse` form that
returns the status and headers with the result.

<!-- layer:methods -->
Client method | HTTP request | Description
------------- | ------------- | -------------
`client.subaccounts().list()`<br>`list(ListSubaccountsRequest)`<br>`listAll(ListSubaccountsRequest)`<br>`listAll()` | **GET** /subaccounts | List subaccounts
`client.subaccounts().get(UUID subaccountId)` | **GET** /subaccounts/{subaccountId} | Retrieve subaccount
`client.subaccounts().create(SubaccountCreateParams)`<br>`create(CreateSubaccountRequest)` | **POST** /subaccounts | Create subaccount
`client.subaccounts().update(UUID subaccountId, SubaccountUpdateParams)` | **PATCH** /subaccounts/{subaccountId} | Update subaccount configurations
`client.cards().list()`<br>`list(ListCardsRequest)`<br>`listAll(ListCardsRequest)`<br>`listAll()` | **GET** /cards | List cards
`client.cards().get(UUID cardId)`<br>`get(GetCardRequest)` | **GET** /cards/{cardId} | Retrieve card
`client.cards().getCardholder(UUID cardId)` | **GET** /cards/{cardId}/cardholder | Retrieve cardholder information
`client.cards().updateCardholder(UUID cardId, CardholderUpdateParams)` | **PATCH** /cards/{cardId}/cardholder | Update cardholder information
`client.cardSubscriptions().list()`<br>`list(ListCardSubscriptionsRequest)`<br>`listAll(ListCardSubscriptionsRequest)`<br>`listAll()` | **GET** /card-subscriptions | List card subscriptions
`client.cardSubscriptions().get(UUID subscriptionId)`<br>`get(GetCardSubscriptionRequest)` | **GET** /card-subscriptions/{subscriptionId} | Retrieve card subscription
`client.cardSubscriptions().update(UUID subscriptionId, CardSubscriptionUpdateParams)` | **PATCH** /card-subscriptions/{subscriptionId} | Update card subscription
`client.cardVerifications().list(ListCardVerificationsRequest)`<br>`listAll(ListCardVerificationsRequest)` | **GET** /card-verifications/3ds | List a card's 3DS verifications
`client.cardVerifications().get(UUID verificationId)` | **GET** /card-verifications/3ds/{verificationId} | Retrieve 3DS verification
`client.cardVerifications().unlock(CardVerificationUnlockParams)` | **POST** /card-verifications/unlock | Unlock a card's verification attempt lockout
`client.enrollmentLinks().list(ListEnrollmentLinksRequest)`<br>`listAll(ListEnrollmentLinksRequest)` | **GET** /enrollment-links | List enrollment links
`client.enrollmentLinks().get(UUID linkId)` | **GET** /enrollment-links/{linkId} | Retrieve enrollment link
`client.enrollmentLinks().create(EnrollmentLinkCreateParams)`<br>`create(CreateEnrollmentLinkRequest)` | **POST** /enrollment-links | Create enrollment link
`client.enrollmentLinks().revoke(UUID linkId)` | **POST** /enrollment-links/{linkId}/revoke | Revoke enrollment link
`client.enrollmentLinks().createTeamLink(UUID subaccountId)`<br>`createTeamLink(CreateTeamLinkRequest)` | **POST** /subaccounts/{subaccountId}/team-link | Create team link
`client.enrollmentMethods().get(EnrollmentMethodsParams)` | **POST** /enrollment-methods | List the available enrollment methods given a card BIN
`client.binLookup().lookup(String bin)` | **GET** /bin-lookup | Lookup card information by BIN
`client.networkBulkEnrollments().create(NetworkBulkEnrollmentCreateParams)`<br>`create(CreateNetworkBulkEnrollmentRequest)` | **POST** /network-bulk-enrollments | Create network bulk enrollment
`client.networkBulkEnrollments().get(UUID networkBulkEnrollmentId)` | **GET** /network-bulk-enrollments/{networkBulkEnrollmentId} | Retrieve a network bulk enrollment
`client.networkBulkEnrollments().getOpen(GetOpenNetworkBulkEnrollmentRequest)` | **GET** /network-bulk-enrollments/open | Check for an open network bulk enrollment
`client.networkBulkEnrollments().createConfirmation(NetworkBulkConfirmationCreateParams)`<br>`createConfirmation(CreateNetworkBulkConfirmationRequest)` | **POST** /network-bulk-confirmations | Create network bulk confirmation
`client.networkBulkFeeds().list()`<br>`list(ListNetworkBulkFeedsRequest)`<br>`listAll(ListNetworkBulkFeedsRequest)`<br>`listAll()` | **GET** /network-bulk-feeds | List network bulk feed
`client.networkBulkFeeds().get(UUID networkBulkFeedId)` | **GET** /network-bulk-feeds/{networkBulkFeedId} | Retrieve a network bulk feed
`client.networkBulkFeeds().create(NetworkBulkFeedCreateAmex)`<br>`create(NetworkBulkFeedCreateMastercard)`<br>`create(NetworkBulkFeedCreateVisa)`<br>`create(CreateNetworkBulkFeedRequest)` | **POST** /network-bulk-feeds | Create network bulk feed
`client.networkBulkFeeds().update(UUID networkBulkFeedId, NetworkBulkFeedUpdateParams)` | **PATCH** /network-bulk-feeds/{networkBulkFeedId} | Update a network bulk feed
`client.transactions().list()`<br>`list(ListTransactionsRequest)`<br>`listAll(ListTransactionsRequest)`<br>`listAll()` | **GET** /transactions | List transactions
`client.transactions().get(UUID transactionId)`<br>`get(GetTransactionRequest)` | **GET** /transactions/{transactionId} | Retrieve transaction
`client.transactions().messages(Transaction transaction)` | **GET** /transaction-messages/{transactionMessageId}, once per message | Read a transaction's messages
`client.transactionMessages().get(UUID transactionMessageId)` | **GET** /transaction-messages/{transactionMessageId} | Retrieve transaction message
`client.transactionMessages().getRaw(UUID transactionMessageId)` | **GET** /transaction-messages/{transactionMessageId}/raw | Retrieve the raw transaction message
`client.transactionMatches().list(UUID subaccountId)`<br>`list(ListTransactionMatchesRequest)`<br>`listAll(ListTransactionMatchesRequest)` | **GET** /transaction-matches/{subaccountId} | List transaction matches
`client.transactionMatches().get(UUID subaccountId, UUID transactionMatchId)` | **GET** /transaction-matches/{subaccountId}/{transactionMatchId} | Retrieve transaction match
`client.webhooks().list()`<br>`list(ListWebhooksRequest)`<br>`listAll(ListWebhooksRequest)`<br>`listAll()` | **GET** /webhooks | List webhooks
`client.webhooks().get(UUID webhookId)` | **GET** /webhooks/{webhookId} | Retrieve webhook
`client.webhooks().create(WebhookCreateParams)`<br>`create(CreateWebhookRequest)` | **POST** /webhooks | Create webhook
`client.webhooks().update(UUID webhookId, WebhookUpdateParams)` | **PATCH** /webhooks/{webhookId} | Update webhook
`client.webhooks().delete(UUID webhookId)` | **DELETE** /webhooks/{webhookId} | Delete webhook
`client.bankLinks().list()`<br>`list(ListBankLinksRequest)`<br>`listAll(ListBankLinksRequest)`<br>`listAll()` | **GET** /bank-links | List bank links
`client.bankLinks().get(String bankLinkId)` | **GET** /bank-links/{bankLinkId} | Retrieve bank link
`client.bankLinks().create(BankLinkCreateParams)` | **POST** /bank-links | Create bank link
`client.bankLinks().update(String bankLinkId, BankLinkUpdateParams)` | **PATCH** /bank-links/{bankLinkId} | Complete bank link
`client.bankLinks().delete(String bankLinkId)` | **DELETE** /bank-links/{bankLinkId} | **Needs banking:admin.** Delete bank link
`client.bankLinks().sync(String bankLinkId, BankLinkSyncParams)`<br>`sync(String bankLinkId)` | **POST** /bank-links/{bankLinkId}/sync | **Needs banking:admin.** Sync bank link
`client.bankAccounts().list()`<br>`list(ListBankAccountsRequest)`<br>`listAll(ListBankAccountsRequest)`<br>`listAll()` | **GET** /bank-accounts | List bank accounts
`client.bankAccounts().get(UUID bankAccountId)` | **GET** /bank-accounts/{bankAccountId} | Retrieve bank account
`client.bankAccounts().update(UUID bankAccountId, BankAccountCardsUpdate)`<br>`update(UUID bankAccountId, BankAccountDisconnect)` | **PATCH** /bank-accounts/{bankAccountId} | Update bank account
`client.bankAccounts().delete(UUID bankAccountId)` | **DELETE** /bank-accounts/{bankAccountId} | **Needs banking:admin.** Delete bank account
`client.bankAccounts().refresh(UUID bankAccountId)` | **POST** /bank-accounts/{bankAccountId}/refresh | Refresh bank account
`client.bankAccounts().refreshTransactions(UUID bankAccountId)` | **POST** /bank-accounts/{bankAccountId}/transactions/refresh | **Needs banking:admin.** Refresh transactions
`client.bankAccounts().backfill(UUID bankAccountId, BankAccountBackfillParams)` | **POST** /bank-accounts/{bankAccountId}/backfill | **Needs banking:admin.** Backfill bank account history
`client.bankAccounts().linkEnrolledCards(BankAccountLinkCardsParams)` | **POST** /bank-accounts/link-enrolled-cards | Link enrolled cards to bank accounts (admin backfill)
`client.bankAccounts().runMaintenance(BankAccountMaintenanceParams)` | **POST** /bank-accounts/maintenance | **Needs banking:admin.** Bank account maintenance for a subaccount
`client.bankSubscriptions().list()`<br>`list(ListBankSubscriptionsRequest)`<br>`listAll(ListBankSubscriptionsRequest)`<br>`listAll()` | **GET** /bank-subscriptions | **Needs banking:admin.** List bank subscriptions
`client.bankSubscriptions().get(UUID bankSubscriptionId)` | **GET** /bank-subscriptions/{bankSubscriptionId} | **Needs banking:admin.** Retrieve bank subscription
`client.bankSubscriptions().getByConnection(String connectionId)` | **GET** /bank-subscriptions/by-connection/{connectionId} | **Needs banking:admin.** Retrieve bank subscription by connection
`client.bankTransactions().list(UUID subaccountId)`<br>`list(ListBankTransactionsRequest)`<br>`listAll(ListBankTransactionsRequest)` | **GET** /bank-transactions/{subaccountId} | List bank transactions
`client.bankTransactions().get(UUID subaccountId, UUID transactionId)` | **GET** /bank-transactions/{subaccountId}/{transactionId} | Retrieve bank transaction
`client.bankTransactions().triggerWebhooks(UUID subaccountId, BankTransactionWebhooksParams)` | **POST** /bank-transactions/{subaccountId}/webhooks | **Needs banking:admin.** Trigger bank transaction webhooks
`client.sandbox()...` | | The sandbox-only simulations and deletes (see Sandbox simulation)
<!-- /layer:methods -->

## API endpoints (2.x classes, deprecated)

The generated API classes behind the client methods, kept in 3.x for code written against 2.x. All paths are relative to `https://api.astrada.co` (production) or `https://api.sandbox.astrada.co`
(sandbox).

Class | Method | HTTP request | Description
------------ | ------------- | ------------- | -------------
*BankAccountsApi* | [**backfillBankAccount**](docs/BankAccountsApi.md#backfillBankAccount) | **POST** /bank-accounts/{bankAccountId}/backfill | **Needs banking:admin.** Backfill bank account history
*BankAccountsApi* | [**deleteBankAccount**](docs/BankAccountsApi.md#deleteBankAccount) | **DELETE** /bank-accounts/{bankAccountId} | **Needs banking:admin.** Delete bank account
*BankAccountsApi* | [**getBankAccount**](docs/BankAccountsApi.md#getBankAccount) | **GET** /bank-accounts/{bankAccountId} | Retrieve bank account
*BankAccountsApi* | [**linkEnrolledCards**](docs/BankAccountsApi.md#linkEnrolledCards) | **POST** /bank-accounts/link-enrolled-cards | Link enrolled cards to bank accounts (admin backfill)
*BankAccountsApi* | [**listBankAccounts**](docs/BankAccountsApi.md#listBankAccounts) | **GET** /bank-accounts | List bank accounts
*BankAccountsApi* | [**refreshBankAccount**](docs/BankAccountsApi.md#refreshBankAccount) | **POST** /bank-accounts/{bankAccountId}/refresh | Refresh bank account
*BankAccountsApi* | [**refreshBankAccountTransactions**](docs/BankAccountsApi.md#refreshBankAccountTransactions) | **POST** /bank-accounts/{bankAccountId}/transactions/refresh | **Needs banking:admin.** Refresh transactions
*BankAccountsApi* | [**runBankAccountMaintenance**](docs/BankAccountsApi.md#runBankAccountMaintenance) | **POST** /bank-accounts/maintenance | **Needs banking:admin.** Bank account maintenance for a subaccount
*BankAccountsApi* | [**updateBankAccount**](docs/BankAccountsApi.md#updateBankAccount) | **PATCH** /bank-accounts/{bankAccountId} | Update bank account
*BankLinksApi* | [**createBankLink**](docs/BankLinksApi.md#createBankLink) | **POST** /bank-links | Create bank link
*BankLinksApi* | [**deleteBankLink**](docs/BankLinksApi.md#deleteBankLink) | **DELETE** /bank-links/{bankLinkId} | **Needs banking:admin.** Delete bank link
*BankLinksApi* | [**getBankLink**](docs/BankLinksApi.md#getBankLink) | **GET** /bank-links/{bankLinkId} | Retrieve bank link
*BankLinksApi* | [**listBankLinks**](docs/BankLinksApi.md#listBankLinks) | **GET** /bank-links | List bank links
*BankLinksApi* | [**syncBankLink**](docs/BankLinksApi.md#syncBankLink) | **POST** /bank-links/{bankLinkId}/sync | **Needs banking:admin.** Sync bank link
*BankLinksApi* | [**updateBankLink**](docs/BankLinksApi.md#updateBankLink) | **PATCH** /bank-links/{bankLinkId} | Complete bank link
*BankSubscriptionsApi* | [**getBankSubscription**](docs/BankSubscriptionsApi.md#getBankSubscription) | **GET** /bank-subscriptions/{bankSubscriptionId} | **Needs banking:admin.** Retrieve bank subscription
*BankSubscriptionsApi* | [**getBankSubscriptionByConnection**](docs/BankSubscriptionsApi.md#getBankSubscriptionByConnection) | **GET** /bank-subscriptions/by-connection/{connectionId} | **Needs banking:admin.** Retrieve bank subscription by connection
*BankSubscriptionsApi* | [**listBankSubscriptions**](docs/BankSubscriptionsApi.md#listBankSubscriptions) | **GET** /bank-subscriptions | **Needs banking:admin.** List bank subscriptions
*BankTransactionsApi* | [**getBankTransaction**](docs/BankTransactionsApi.md#getBankTransaction) | **GET** /bank-transactions/{subaccountId}/{transactionId} | Retrieve bank transaction
*BankTransactionsApi* | [**listBankTransactions**](docs/BankTransactionsApi.md#listBankTransactions) | **GET** /bank-transactions/{subaccountId} | List bank transactions
*BankTransactionsApi* | [**triggerBankTransactionWebhooks**](docs/BankTransactionsApi.md#triggerBankTransactionWebhooks) | **POST** /bank-transactions/{subaccountId}/webhooks | **Needs banking:admin.** Trigger bank transaction webhooks
*BinLookupApi* | [**lookupBin**](docs/BinLookupApi.md#lookupBin) | **GET** /bin-lookup | Lookup card information by BIN
*CardApi* | [**getCard**](docs/CardApi.md#getCard) | **GET** /cards/{cardId} | Retrieve card
*CardApi* | [**getCardholder**](docs/CardApi.md#getCardholder) | **GET** /cards/{cardId}/cardholder | Retrieve cardholder information
*CardApi* | [**listCards**](docs/CardApi.md#listCards) | **GET** /cards | List cards
*CardApi* | [**updateCardholder**](docs/CardApi.md#updateCardholder) | **PATCH** /cards/{cardId}/cardholder | Update cardholder information
*CardSubscriptionApi* | [**getCardSubscription**](docs/CardSubscriptionApi.md#getCardSubscription) | **GET** /card-subscriptions/{subscriptionId} | Retrieve card subscription
*CardSubscriptionApi* | [**listCardSubscriptions**](docs/CardSubscriptionApi.md#listCardSubscriptions) | **GET** /card-subscriptions | List card subscriptions
*CardSubscriptionApi* | [**updateCardSubscription**](docs/CardSubscriptionApi.md#updateCardSubscription) | **PATCH** /card-subscriptions/{subscriptionId} | Update card subscription
*CardVerificationApi* | [**getCardVerification**](docs/CardVerificationApi.md#getCardVerification) | **GET** /card-verifications/3ds/{verificationId} | Retrieve 3DS verification
*CardVerificationApi* | [**listCardVerifications**](docs/CardVerificationApi.md#listCardVerifications) | **GET** /card-verifications/3ds | List a card&#39;s 3DS verifications
*CardVerificationApi* | [**unlockCardVerificationAttempts**](docs/CardVerificationApi.md#unlockCardVerificationAttempts) | **POST** /card-verifications/unlock | Unlock a card&#39;s verification attempt lockout
*EnrollmentLinksApi* | [**createEnrollmentLink**](docs/EnrollmentLinksApi.md#createEnrollmentLink) | **POST** /enrollment-links | Create enrollment link
*EnrollmentLinksApi* | [**createTeamLink**](docs/EnrollmentLinksApi.md#createTeamLink) | **POST** /subaccounts/{subaccountId}/team-link | Create team link
*EnrollmentLinksApi* | [**getEnrollmentLink**](docs/EnrollmentLinksApi.md#getEnrollmentLink) | **GET** /enrollment-links/{linkId} | Retrieve enrollment link
*EnrollmentLinksApi* | [**listEnrollmentLinks**](docs/EnrollmentLinksApi.md#listEnrollmentLinks) | **GET** /enrollment-links | List enrollment links
*EnrollmentLinksApi* | [**revokeEnrollmentLink**](docs/EnrollmentLinksApi.md#revokeEnrollmentLink) | **POST** /enrollment-links/{linkId}/revoke | Revoke enrollment link
*EnrollmentMethodsApi* | [**getEnrollmentMethods**](docs/EnrollmentMethodsApi.md#getEnrollmentMethods) | **POST** /enrollment-methods | List the available enrollment methods given a card BIN
*NetworkBulkEnrollmentsApi* | [**createNetworkBulkConfirmation**](docs/NetworkBulkEnrollmentsApi.md#createNetworkBulkConfirmation) | **POST** /network-bulk-confirmations | Create network bulk confirmation
*NetworkBulkEnrollmentsApi* | [**createNetworkBulkEnrollment**](docs/NetworkBulkEnrollmentsApi.md#createNetworkBulkEnrollment) | **POST** /network-bulk-enrollments | Create network bulk enrollment
*NetworkBulkEnrollmentsApi* | [**getNetworkBulkEnrollment**](docs/NetworkBulkEnrollmentsApi.md#getNetworkBulkEnrollment) | **GET** /network-bulk-enrollments/{networkBulkEnrollmentId} | Retrieve a network bulk enrollment
*NetworkBulkEnrollmentsApi* | [**getOpenNetworkBulkEnrollment**](docs/NetworkBulkEnrollmentsApi.md#getOpenNetworkBulkEnrollment) | **GET** /network-bulk-enrollments/open | Check for an open network bulk enrollment
*NetworkBulkFeedsApi* | [**createNetworkBulkFeed**](docs/NetworkBulkFeedsApi.md#createNetworkBulkFeed) | **POST** /network-bulk-feeds | Create network bulk feed
*NetworkBulkFeedsApi* | [**getNetworkBulkFeed**](docs/NetworkBulkFeedsApi.md#getNetworkBulkFeed) | **GET** /network-bulk-feeds/{networkBulkFeedId} | Retrieve a network bulk feed
*NetworkBulkFeedsApi* | [**listNetworkBulkFeeds**](docs/NetworkBulkFeedsApi.md#listNetworkBulkFeeds) | **GET** /network-bulk-feeds | List network bulk feed
*NetworkBulkFeedsApi* | [**updateNetworkBulkFeed**](docs/NetworkBulkFeedsApi.md#updateNetworkBulkFeed) | **PATCH** /network-bulk-feeds/{networkBulkFeedId} | Update a network bulk feed
*SandboxApi* | [**deleteCardSubscription**](docs/SandboxApi.md#deleteCardSubscription) | **DELETE** /card-subscriptions/{subscriptionId} | Delete card subscription (sandbox only)
*SandboxApi* | [**deleteNetworkBulkFeed**](docs/SandboxApi.md#deleteNetworkBulkFeed) | **DELETE** /network-bulk-feeds/{networkBulkFeedId} | Delete network bulk feed (sandbox only)
*SandboxApi* | [**deleteSubaccount**](docs/SandboxApi.md#deleteSubaccount) | **DELETE** /subaccounts/{subaccountId} | Delete subaccount (sandbox only)
*SandboxApi* | [**simulateBulkFeedFileGl**](docs/SandboxApi.md#simulateBulkFeedFileGl) | **POST** /simulate/ingestion/amex-gl | Simulate an American Express bulk file (sandbox only)
*SandboxApi* | [**simulateBulkFeedFileSmartdata**](docs/SandboxApi.md#simulateBulkFeedFileSmartdata) | **POST** /simulate/ingestion/smartdata | Simulate a Mastercard bulk file (sandbox only)
*SandboxApi* | [**simulateBulkFeedFileVbds**](docs/SandboxApi.md#simulateBulkFeedFileVbds) | **POST** /simulate/ingestion/vbds | Simulate a pulled Visa bulk feed delivery (sandbox only)
*SandboxApi* | [**simulateBulkFeedFileVcf**](docs/SandboxApi.md#simulateBulkFeedFileVcf) | **POST** /simulate/ingestion/vcf | Simulate a Visa bulk file (sandbox only)
*SandboxApi* | [**simulateTransaction**](docs/SandboxApi.md#simulateTransaction) | **POST** /simulate/transactions | Simulate a transaction (sandbox only)
*SandboxApi* | [**simulateTransactionMessage**](docs/SandboxApi.md#simulateTransactionMessage) | **POST** /simulate/transactions/{transactionId} | Simulate a transaction message (sandbox only)
*SandboxApi* | [**simulateTransactionScenario**](docs/SandboxApi.md#simulateTransactionScenario) | **POST** /simulate/transaction/scenario | Simulate a transaction scenario (sandbox only)
*SubaccountsApi* | [**createSubaccount**](docs/SubaccountsApi.md#createSubaccount) | **POST** /subaccounts | Create subaccount
*SubaccountsApi* | [**getSubaccount**](docs/SubaccountsApi.md#getSubaccount) | **GET** /subaccounts/{subaccountId} | Retrieve subaccount
*SubaccountsApi* | [**listSubaccounts**](docs/SubaccountsApi.md#listSubaccounts) | **GET** /subaccounts | List subaccounts
*SubaccountsApi* | [**updateSubaccount**](docs/SubaccountsApi.md#updateSubaccount) | **PATCH** /subaccounts/{subaccountId} | Update subaccount configurations
*TransactionMatchesApi* | [**getTransactionMatch**](docs/TransactionMatchesApi.md#getTransactionMatch) | **GET** /transaction-matches/{subaccountId}/{transactionMatchId} | Retrieve transaction match
*TransactionMatchesApi* | [**listTransactionMatches**](docs/TransactionMatchesApi.md#listTransactionMatches) | **GET** /transaction-matches/{subaccountId} | List transaction matches
*TransactionMessagesApi* | [**getRawTransactionMessage**](docs/TransactionMessagesApi.md#getRawTransactionMessage) | **GET** /transaction-messages/{transactionMessageId}/raw | Retrieve the raw transaction message
*TransactionMessagesApi* | [**getTransactionMessage**](docs/TransactionMessagesApi.md#getTransactionMessage) | **GET** /transaction-messages/{transactionMessageId} | Retrieve transaction message
*TransactionsApi* | [**getTransaction**](docs/TransactionsApi.md#getTransaction) | **GET** /transactions/{transactionId} | Retrieve transaction
*TransactionsApi* | [**listTransactions**](docs/TransactionsApi.md#listTransactions) | **GET** /transactions | List transactions
*WebhooksApi* | [**createWebhook**](docs/WebhooksApi.md#createWebhook) | **POST** /webhooks | Create webhook
*WebhooksApi* | [**deleteWebhook**](docs/WebhooksApi.md#deleteWebhook) | **DELETE** /webhooks/{webhookId} | Delete webhook
*WebhooksApi* | [**getWebhook**](docs/WebhooksApi.md#getWebhook) | **GET** /webhooks/{webhookId} | Retrieve webhook
*WebhooksApi* | [**listWebhooks**](docs/WebhooksApi.md#listWebhooks) | **GET** /webhooks | List webhooks
*WebhooksApi* | [**updateWebhook**](docs/WebhooksApi.md#updateWebhook) | **PATCH** /webhooks/{webhookId} | Update webhook


## Models

 - [BankAccount](docs/BankAccount.md)
 - [BankAccountBackfillParams](docs/BankAccountBackfillParams.md)
 - [BankAccountBackfillResult](docs/BankAccountBackfillResult.md)
 - [BankAccountCardsUpdate](docs/BankAccountCardsUpdate.md)
 - [BankAccountCardsUpdateBackfill](docs/BankAccountCardsUpdateBackfill.md)
 - [BankAccountDisconnect](docs/BankAccountDisconnect.md)
 - [BankAccountLinkCardsParams](docs/BankAccountLinkCardsParams.md)
 - [BankAccountLinkCardsResult](docs/BankAccountLinkCardsResult.md)
 - [BankAccountLinks](docs/BankAccountLinks.md)
 - [BankAccountList](docs/BankAccountList.md)
 - [BankAccountMaintenanceParams](docs/BankAccountMaintenanceParams.md)
 - [BankAccountMaintenanceResult](docs/BankAccountMaintenanceResult.md)
 - [BankAccountMaintenanceResultCardholderCards](docs/BankAccountMaintenanceResultCardholderCards.md)
 - [BankAccountMaintenanceResultJunctionLast4](docs/BankAccountMaintenanceResultJunctionLast4.md)
 - [BankAccountMaintenanceResultMintedValue](docs/BankAccountMaintenanceResultMintedValue.md)
 - [BankAccountNoLinkReason](docs/BankAccountNoLinkReason.md)
 - [BankAccountRefreshResult](docs/BankAccountRefreshResult.md)
 - [BankAccountState](docs/BankAccountState.md)
 - [BankAccountStateChangedWebhookPayload](docs/BankAccountStateChangedWebhookPayload.md)
 - [BankAccountTransactionsRefreshResult](docs/BankAccountTransactionsRefreshResult.md)
 - [BankAccountType](docs/BankAccountType.md)
 - [BankAccountUpdateParams](docs/BankAccountUpdateParams.md)
 - [BankAccountUpdateResult](docs/BankAccountUpdateResult.md)
 - [BankAccountUpdateResultBackfill](docs/BankAccountUpdateResultBackfill.md)
 - [BankFeedCard](docs/BankFeedCard.md)
 - [BankInstitutionIncident](docs/BankInstitutionIncident.md)
 - [BankLink](docs/BankLink.md)
 - [BankLinkAccountType](docs/BankLinkAccountType.md)
 - [BankLinkBankAccount](docs/BankLinkBankAccount.md)
 - [BankLinkCompletedWebhookPayload](docs/BankLinkCompletedWebhookPayload.md)
 - [BankLinkCompletedWebhookPayloadBankAccount](docs/BankLinkCompletedWebhookPayloadBankAccount.md)
 - [BankLinkCompletedWebhookPayloadBankAccountCard](docs/BankLinkCompletedWebhookPayloadBankAccountCard.md)
 - [BankLinkConsent](docs/BankLinkConsent.md)
 - [BankLinkCreateParams](docs/BankLinkCreateParams.md)
 - [BankLinkCreateParamsFilters](docs/BankLinkCreateParamsFilters.md)
 - [BankLinkFilters](docs/BankLinkFilters.md)
 - [BankLinkLastMintFailure](docs/BankLinkLastMintFailure.md)
 - [BankLinkLastRejection](docs/BankLinkLastRejection.md)
 - [BankLinkLinks](docs/BankLinkLinks.md)
 - [BankLinkList](docs/BankLinkList.md)
 - [BankLinkMintFailureKind](docs/BankLinkMintFailureKind.md)
 - [BankLinkPersona](docs/BankLinkPersona.md)
 - [BankLinkProvider](docs/BankLinkProvider.md)
 - [BankLinkState](docs/BankLinkState.md)
 - [BankLinkSyncParams](docs/BankLinkSyncParams.md)
 - [BankLinkSyncResult](docs/BankLinkSyncResult.md)
 - [BankLinkUpdateParams](docs/BankLinkUpdateParams.md)
 - [BankLinkingPolicy](docs/BankLinkingPolicy.md)
 - [BankSubscription](docs/BankSubscription.md)
 - [BankSubscriptionInstitutionHealth](docs/BankSubscriptionInstitutionHealth.md)
 - [BankSubscriptionList](docs/BankSubscriptionList.md)
 - [BankSubscriptionProvider](docs/BankSubscriptionProvider.md)
 - [BankSubscriptionState](docs/BankSubscriptionState.md)
 - [BankSubscriptionWebhook](docs/BankSubscriptionWebhook.md)
 - [BankSubscriptionWebhookStatus](docs/BankSubscriptionWebhookStatus.md)
 - [BankTransaction](docs/BankTransaction.md)
 - [BankTransactionCreatedWebhookPayload](docs/BankTransactionCreatedWebhookPayload.md)
 - [BankTransactionDeletedReason](docs/BankTransactionDeletedReason.md)
 - [BankTransactionDeletedWebhookPayload](docs/BankTransactionDeletedWebhookPayload.md)
 - [BankTransactionEmissionType](docs/BankTransactionEmissionType.md)
 - [BankTransactionLinks](docs/BankTransactionLinks.md)
 - [BankTransactionList](docs/BankTransactionList.md)
 - [BankTransactionSettlement](docs/BankTransactionSettlement.md)
 - [BankTransactionSettlementState](docs/BankTransactionSettlementState.md)
 - [BankTransactionSource](docs/BankTransactionSource.md)
 - [BankTransactionStatus](docs/BankTransactionStatus.md)
 - [BankTransactionType](docs/BankTransactionType.md)
 - [BankTransactionWebhookFailure](docs/BankTransactionWebhookFailure.md)
 - [BankTransactionWebhooksParams](docs/BankTransactionWebhooksParams.md)
 - [BankTransactionWebhooksResult](docs/BankTransactionWebhooksResult.md)
 - [BankingError](docs/BankingError.md)
 - [BinLookup](docs/BinLookup.md)
 - [BinLookupValidationProblem](docs/BinLookupValidationProblem.md)
 - [BinLookupValidationProblemItem](docs/BinLookupValidationProblemItem.md)
 - [BinLookupWarning](docs/BinLookupWarning.md)
 - [BulkLikelihood](docs/BulkLikelihood.md)
 - [Card](docs/Card.md)
 - [CardCategory](docs/CardCategory.md)
 - [CardCountBand](docs/CardCountBand.md)
 - [CardEmbedded](docs/CardEmbedded.md)
 - [CardExpand](docs/CardExpand.md)
 - [CardFundingType](docs/CardFundingType.md)
 - [CardLinks](docs/CardLinks.md)
 - [CardList](docs/CardList.md)
 - [CardSubscription](docs/CardSubscription.md)
 - [CardSubscriptionDeactivationReason](docs/CardSubscriptionDeactivationReason.md)
 - [CardSubscriptionEmbedded](docs/CardSubscriptionEmbedded.md)
 - [CardSubscriptionExpand](docs/CardSubscriptionExpand.md)
 - [CardSubscriptionLinks](docs/CardSubscriptionLinks.md)
 - [CardSubscriptionList](docs/CardSubscriptionList.md)
 - [CardSubscriptionState](docs/CardSubscriptionState.md)
 - [CardSubscriptionUpdateParams](docs/CardSubscriptionUpdateParams.md)
 - [CardSubscriptionWebhookPayload](docs/CardSubscriptionWebhookPayload.md)
 - [CardSubscriptionWebhookPayloadLinks](docs/CardSubscriptionWebhookPayloadLinks.md)
 - [CardType](docs/CardType.md)
 - [CardVerification](docs/CardVerification.md)
 - [CardVerificationAuthenticationFlow](docs/CardVerificationAuthenticationFlow.md)
 - [CardVerificationLinks](docs/CardVerificationLinks.md)
 - [CardVerificationList](docs/CardVerificationList.md)
 - [CardVerificationState](docs/CardVerificationState.md)
 - [CardVerificationStepId](docs/CardVerificationStepId.md)
 - [CardVerificationType](docs/CardVerificationType.md)
 - [CardVerificationUnlockParams](docs/CardVerificationUnlockParams.md)
 - [CardVerificationUnlockResult](docs/CardVerificationUnlockResult.md)
 - [Cardholder](docs/Cardholder.md)
 - [CardholderCorporate](docs/CardholderCorporate.md)
 - [CardholderCorporateLegalEntity](docs/CardholderCorporateLegalEntity.md)
 - [CardholderUpdateParams](docs/CardholderUpdateParams.md)
 - [CardholderUpdateParamsCorporate](docs/CardholderUpdateParamsCorporate.md)
 - [CardholderWebhookPayload](docs/CardholderWebhookPayload.md)
 - [CardholderWebhookPayloadCorporate](docs/CardholderWebhookPayloadCorporate.md)
 - [CardholderWebhookPayloadLinks](docs/CardholderWebhookPayloadLinks.md)
 - [Conflict](docs/Conflict.md)
 - [ConsentChannel](docs/ConsentChannel.md)
 - [ConsentPolicy](docs/ConsentPolicy.md)
 - [ConsentPolicyMode](docs/ConsentPolicyMode.md)
 - [Country](docs/Country.md)
 - [CreateConflictProblem](docs/CreateConflictProblem.md)
 - [CreateSubaccountConfigurations](docs/CreateSubaccountConfigurations.md)
 - [CreateSubaccountConfigurationsAMEX](docs/CreateSubaccountConfigurationsAMEX.md)
 - [CreateSubaccountConfigurationsAMEXBulkEnrollment](docs/CreateSubaccountConfigurationsAMEXBulkEnrollment.md)
 - [CreateSubaccountConfigurationsAMEXSingleEnrollment](docs/CreateSubaccountConfigurationsAMEXSingleEnrollment.md)
 - [CreateSubaccountConfigurationsMASTERCARD](docs/CreateSubaccountConfigurationsMASTERCARD.md)
 - [CreateSubaccountConfigurationsMASTERCARDBulkEnrollment](docs/CreateSubaccountConfigurationsMASTERCARDBulkEnrollment.md)
 - [CreateSubaccountConfigurationsMASTERCARDSingleEnrollment](docs/CreateSubaccountConfigurationsMASTERCARDSingleEnrollment.md)
 - [CreateSubaccountConfigurationsVISA](docs/CreateSubaccountConfigurationsVISA.md)
 - [CreateSubaccountConfigurationsVISABulkEnrollment](docs/CreateSubaccountConfigurationsVISABulkEnrollment.md)
 - [CreateSubaccountConfigurationsVISASingleEnrollment](docs/CreateSubaccountConfigurationsVISASingleEnrollment.md)
 - [CursorPagination](docs/CursorPagination.md)
 - [CustomerEnrollmentPolicy](docs/CustomerEnrollmentPolicy.md)
 - [EnrollmentLink](docs/EnrollmentLink.md)
 - [EnrollmentLinkConflictCode](docs/EnrollmentLinkConflictCode.md)
 - [EnrollmentLinkConflictProblem](docs/EnrollmentLinkConflictProblem.md)
 - [EnrollmentLinkCreateParams](docs/EnrollmentLinkCreateParams.md)
 - [EnrollmentLinkCreateResult](docs/EnrollmentLinkCreateResult.md)
 - [EnrollmentLinkCreateValidationProblem](docs/EnrollmentLinkCreateValidationProblem.md)
 - [EnrollmentLinkCreateValidationProblemCode](docs/EnrollmentLinkCreateValidationProblemCode.md)
 - [EnrollmentLinkCreatedBy](docs/EnrollmentLinkCreatedBy.md)
 - [EnrollmentLinkCreatedVia](docs/EnrollmentLinkCreatedVia.md)
 - [EnrollmentLinkDetail](docs/EnrollmentLinkDetail.md)
 - [EnrollmentLinkForbiddenProblem](docs/EnrollmentLinkForbiddenProblem.md)
 - [EnrollmentLinkKind](docs/EnrollmentLinkKind.md)
 - [EnrollmentLinkList](docs/EnrollmentLinkList.md)
 - [EnrollmentLinkListValidationProblem](docs/EnrollmentLinkListValidationProblem.md)
 - [EnrollmentLinkNotFoundProblem](docs/EnrollmentLinkNotFoundProblem.md)
 - [EnrollmentLinkRateLimitedProblem](docs/EnrollmentLinkRateLimitedProblem.md)
 - [EnrollmentLinkSession](docs/EnrollmentLinkSession.md)
 - [EnrollmentLinkSessionOutcome](docs/EnrollmentLinkSessionOutcome.md)
 - [EnrollmentLinkSessionState](docs/EnrollmentLinkSessionState.md)
 - [EnrollmentLinkStartingPoint](docs/EnrollmentLinkStartingPoint.md)
 - [EnrollmentLinkState](docs/EnrollmentLinkState.md)
 - [EnrollmentLinkSubaccountNotFoundProblem](docs/EnrollmentLinkSubaccountNotFoundProblem.md)
 - [EnrollmentMethodsParams](docs/EnrollmentMethodsParams.md)
 - [EnrollmentMethodsProblem](docs/EnrollmentMethodsProblem.md)
 - [EnrollmentMethodsResult](docs/EnrollmentMethodsResult.md)
 - [EnrollmentMethodsResultBinInfo](docs/EnrollmentMethodsResultBinInfo.md)
 - [EnrollmentMethodsResultSingleDecision](docs/EnrollmentMethodsResultSingleDecision.md)
 - [EnrollmentMethodsResultSingleDecisionReason](docs/EnrollmentMethodsResultSingleDecisionReason.md)
 - [EnrollmentPolicy](docs/EnrollmentPolicy.md)
 - [EnrollmentPolicyBankEnrollment](docs/EnrollmentPolicyBankEnrollment.md)
 - [EnrollmentPolicyBulkEnrollment](docs/EnrollmentPolicyBulkEnrollment.md)
 - [EnrollmentType](docs/EnrollmentType.md)
 - [FailureReason](docs/FailureReason.md)
 - [FailureReasonAcsReferences](docs/FailureReasonAcsReferences.md)
 - [FailureReasonCategory](docs/FailureReasonCategory.md)
 - [FineGrainedError](docs/FineGrainedError.md)
 - [FundingType](docs/FundingType.md)
 - [IdempotencyProblem](docs/IdempotencyProblem.md)
 - [IdempotencyProblemCode](docs/IdempotencyProblemCode.md)
 - [IdempotentCreateValidationProblem](docs/IdempotentCreateValidationProblem.md)
 - [InstitutionRefreshInterval](docs/InstitutionRefreshInterval.md)
 - [IssuerRegion](docs/IssuerRegion.md)
 - [Link](docs/Link.md)
 - [MerchantEnrichmentWebhookPayload](docs/MerchantEnrichmentWebhookPayload.md)
 - [MerchantEnrichmentWebhookPayloadLinks](docs/MerchantEnrichmentWebhookPayloadLinks.md)
 - [MerchantEnrichmentWebhookPayloadLinksMerchant](docs/MerchantEnrichmentWebhookPayloadLinksMerchant.md)
 - [MerchantEnrichmentWebhookPayloadLinksMerchantLogo](docs/MerchantEnrichmentWebhookPayloadLinksMerchantLogo.md)
 - [MerchantEnrichmentWebhookPayloadLocation](docs/MerchantEnrichmentWebhookPayloadLocation.md)
 - [MerchantEnrichmentWebhookPayloadMerchant](docs/MerchantEnrichmentWebhookPayloadMerchant.md)
 - [MessageType](docs/MessageType.md)
 - [Network](docs/Network.md)
 - [NetworkBlockedCardRule](docs/NetworkBlockedCardRule.md)
 - [NetworkBulkBankContact](docs/NetworkBulkBankContact.md)
 - [NetworkBulkBankContactParams](docs/NetworkBulkBankContactParams.md)
 - [NetworkBulkCompanyParams](docs/NetworkBulkCompanyParams.md)
 - [NetworkBulkConfirmation](docs/NetworkBulkConfirmation.md)
 - [NetworkBulkConfirmationBinInfo](docs/NetworkBulkConfirmationBinInfo.md)
 - [NetworkBulkConfirmationCardAdmin](docs/NetworkBulkConfirmationCardAdmin.md)
 - [NetworkBulkConfirmationCompany](docs/NetworkBulkConfirmationCompany.md)
 - [NetworkBulkConfirmationCreateParams](docs/NetworkBulkConfirmationCreateParams.md)
 - [NetworkBulkConfirmationCreateParamsBinInfo](docs/NetworkBulkConfirmationCreateParamsBinInfo.md)
 - [NetworkBulkConfirmationCreateParamsCardAdmin](docs/NetworkBulkConfirmationCreateParamsCardAdmin.md)
 - [NetworkBulkConfirmationCreateResult](docs/NetworkBulkConfirmationCreateResult.md)
 - [NetworkBulkConfirmationSummary](docs/NetworkBulkConfirmationSummary.md)
 - [NetworkBulkEnrollment](docs/NetworkBulkEnrollment.md)
 - [NetworkBulkEnrollmentBinInfo](docs/NetworkBulkEnrollmentBinInfo.md)
 - [NetworkBulkEnrollmentCardAdmin](docs/NetworkBulkEnrollmentCardAdmin.md)
 - [NetworkBulkEnrollmentCompany](docs/NetworkBulkEnrollmentCompany.md)
 - [NetworkBulkEnrollmentConsent](docs/NetworkBulkEnrollmentConsent.md)
 - [NetworkBulkEnrollmentCreateParams](docs/NetworkBulkEnrollmentCreateParams.md)
 - [NetworkBulkEnrollmentCreateParamsBinInfo](docs/NetworkBulkEnrollmentCreateParamsBinInfo.md)
 - [NetworkBulkEnrollmentCreateParamsCardAdmin](docs/NetworkBulkEnrollmentCreateParamsCardAdmin.md)
 - [NetworkBulkEnrollmentCreateParamsConsent](docs/NetworkBulkEnrollmentCreateParamsConsent.md)
 - [NetworkBulkEnrollmentCreateResult](docs/NetworkBulkEnrollmentCreateResult.md)
 - [NetworkBulkEnrollmentLinks](docs/NetworkBulkEnrollmentLinks.md)
 - [NetworkBulkEnrollmentOpen](docs/NetworkBulkEnrollmentOpen.md)
 - [NetworkBulkEnrollmentOutreach](docs/NetworkBulkEnrollmentOutreach.md)
 - [NetworkBulkEnrollmentState](docs/NetworkBulkEnrollmentState.md)
 - [NetworkBulkEnrollmentSummary](docs/NetworkBulkEnrollmentSummary.md)
 - [NetworkBulkEnrollmentSummaryLinks](docs/NetworkBulkEnrollmentSummaryLinks.md)
 - [NetworkBulkFeedCreateAmex](docs/NetworkBulkFeedCreateAmex.md)
 - [NetworkBulkFeedCreateCommon](docs/NetworkBulkFeedCreateCommon.md)
 - [NetworkBulkFeedCreateMastercard](docs/NetworkBulkFeedCreateMastercard.md)
 - [NetworkBulkFeedCreateParams](docs/NetworkBulkFeedCreateParams.md)
 - [NetworkBulkFeedCreateVisa](docs/NetworkBulkFeedCreateVisa.md)
 - [NetworkBulkFeedList](docs/NetworkBulkFeedList.md)
 - [NetworkBulkFeedState](docs/NetworkBulkFeedState.md)
 - [NetworkBulkFeedType](docs/NetworkBulkFeedType.md)
 - [NetworkBulkFeedUpdateParams](docs/NetworkBulkFeedUpdateParams.md)
 - [NetworkBulkFeedWebhookPayload](docs/NetworkBulkFeedWebhookPayload.md)
 - [NetworkBulkFeeds](docs/NetworkBulkFeeds.md)
 - [NetworkCode](docs/NetworkCode.md)
 - [OffsetPageLinks](docs/OffsetPageLinks.md)
 - [PageLinks](docs/PageLinks.md)
 - [PanFormat](docs/PanFormat.md)
 - [PlaidEndCustomer](docs/PlaidEndCustomer.md)
 - [Problem](docs/Problem.md)
 - [RawTransactionMessage](docs/RawTransactionMessage.md)
 - [RawTransactionMessageLinks](docs/RawTransactionMessageLinks.md)
 - [SelfLinks](docs/SelfLinks.md)
 - [SimulateBulkFeedFileParams](docs/SimulateBulkFeedFileParams.md)
 - [SimulateTransactionAccepted](docs/SimulateTransactionAccepted.md)
 - [SimulateTransactionMessageRequest](docs/SimulateTransactionMessageRequest.md)
 - [SimulateTransactionRequest](docs/SimulateTransactionRequest.md)
 - [SimulateTransactionRequestMerchant](docs/SimulateTransactionRequestMerchant.md)
 - [SimulateTransactionScenarioAccepted](docs/SimulateTransactionScenarioAccepted.md)
 - [SimulateTransactionScenarioRequest](docs/SimulateTransactionScenarioRequest.md)
 - [SimulateTransactionScenarioTransaction](docs/SimulateTransactionScenarioTransaction.md)
 - [SimulationMessageType](docs/SimulationMessageType.md)
 - [SimulationNetworkSource](docs/SimulationNetworkSource.md)
 - [SimulationScenario](docs/SimulationScenario.md)
 - [SimulationSource](docs/SimulationSource.md)
 - [SimulationTransactionType](docs/SimulationTransactionType.md)
 - [SortOrder](docs/SortOrder.md)
 - [Subaccount](docs/Subaccount.md)
 - [SubaccountAmexProduct](docs/SubaccountAmexProduct.md)
 - [SubaccountAmexProductClearing](docs/SubaccountAmexProductClearing.md)
 - [SubaccountAmexProductRealTimeAuth](docs/SubaccountAmexProductRealTimeAuth.md)
 - [SubaccountConfiguration](docs/SubaccountConfiguration.md)
 - [SubaccountConfigurationAMEX](docs/SubaccountConfigurationAMEX.md)
 - [SubaccountConfigurationAMEXBulkEnrollment](docs/SubaccountConfigurationAMEXBulkEnrollment.md)
 - [SubaccountConfigurationAMEXSingleEnrollment](docs/SubaccountConfigurationAMEXSingleEnrollment.md)
 - [SubaccountConfigurationMASTERCARD](docs/SubaccountConfigurationMASTERCARD.md)
 - [SubaccountConfigurationMASTERCARDBulkEnrollment](docs/SubaccountConfigurationMASTERCARDBulkEnrollment.md)
 - [SubaccountConfigurationMASTERCARDSingleEnrollment](docs/SubaccountConfigurationMASTERCARDSingleEnrollment.md)
 - [SubaccountConfigurationVISA](docs/SubaccountConfigurationVISA.md)
 - [SubaccountConfigurationVISABulkEnrollment](docs/SubaccountConfigurationVISABulkEnrollment.md)
 - [SubaccountConfigurationVISASingleEnrollment](docs/SubaccountConfigurationVISASingleEnrollment.md)
 - [SubaccountCreateParams](docs/SubaccountCreateParams.md)
 - [SubaccountEnrollmentPolicy](docs/SubaccountEnrollmentPolicy.md)
 - [SubaccountLinks](docs/SubaccountLinks.md)
 - [SubaccountList](docs/SubaccountList.md)
 - [SubaccountNetworkBlockedCardsValue](docs/SubaccountNetworkBlockedCardsValue.md)
 - [SubaccountUpdateParams](docs/SubaccountUpdateParams.md)
 - [SubaccountUpdateResult](docs/SubaccountUpdateResult.md)
 - [TeamLink](docs/TeamLink.md)
 - [Transaction](docs/Transaction.md)
 - [TransactionAcceptor](docs/TransactionAcceptor.md)
 - [TransactionEmbedded](docs/TransactionEmbedded.md)
 - [TransactionExpand](docs/TransactionExpand.md)
 - [TransactionLinks](docs/TransactionLinks.md)
 - [TransactionList](docs/TransactionList.md)
 - [TransactionMatch](docs/TransactionMatch.md)
 - [TransactionMatchBankTransaction](docs/TransactionMatchBankTransaction.md)
 - [TransactionMatchCardTransaction](docs/TransactionMatchCardTransaction.md)
 - [TransactionMatchConfidence](docs/TransactionMatchConfidence.md)
 - [TransactionMatchCreatedWebhookPayload](docs/TransactionMatchCreatedWebhookPayload.md)
 - [TransactionMatchCreatedWebhookPayloadCardTransaction](docs/TransactionMatchCreatedWebhookPayloadCardTransaction.md)
 - [TransactionMatchCreatedWebhookPayloadMatch](docs/TransactionMatchCreatedWebhookPayloadMatch.md)
 - [TransactionMatchDeletedReason](docs/TransactionMatchDeletedReason.md)
 - [TransactionMatchDeletedWebhookPayload](docs/TransactionMatchDeletedWebhookPayload.md)
 - [TransactionMatchLinks](docs/TransactionMatchLinks.md)
 - [TransactionMatchList](docs/TransactionMatchList.md)
 - [TransactionMatchReason](docs/TransactionMatchReason.md)
 - [TransactionMatchReasonType](docs/TransactionMatchReasonType.md)
 - [TransactionMatchSource](docs/TransactionMatchSource.md)
 - [TransactionMessage](docs/TransactionMessage.md)
 - [TransactionMessageAcceptor](docs/TransactionMessageAcceptor.md)
 - [TransactionMessageBankData](docs/TransactionMessageBankData.md)
 - [TransactionMessageBankDataPersonalFinanceCategory](docs/TransactionMessageBankDataPersonalFinanceCategory.md)
 - [TransactionMessageBankDataProvider](docs/TransactionMessageBankDataProvider.md)
 - [TransactionMessageLinks](docs/TransactionMessageLinks.md)
 - [TransactionMessageResult](docs/TransactionMessageResult.md)
 - [TransactionMessageWebhookPayload](docs/TransactionMessageWebhookPayload.md)
 - [TransactionNetwork](docs/TransactionNetwork.md)
 - [TransactionStatus](docs/TransactionStatus.md)
 - [TransactionType](docs/TransactionType.md)
 - [TransactionWebhookPayload](docs/TransactionWebhookPayload.md)
 - [TransactionWebhookPayloadEmbedded](docs/TransactionWebhookPayloadEmbedded.md)
 - [TransactionWebhookPayloadMessage](docs/TransactionWebhookPayloadMessage.md)
 - [TransactionWebhookPayloadMessageEmbedded](docs/TransactionWebhookPayloadMessageEmbedded.md)
 - [UnprocessableEntity](docs/UnprocessableEntity.md)
 - [ValidationProblem](docs/ValidationProblem.md)
 - [ValidationProblemItem](docs/ValidationProblemItem.md)
 - [VerificationPolicy](docs/VerificationPolicy.md)
 - [VerificationPolicyStripeValidationLevel](docs/VerificationPolicyStripeValidationLevel.md)
 - [Webhook](docs/Webhook.md)
 - [WebhookCreateParams](docs/WebhookCreateParams.md)
 - [WebhookCreateResult](docs/WebhookCreateResult.md)
 - [WebhookList](docs/WebhookList.md)
 - [WebhookListLinks](docs/WebhookListLinks.md)
 - [WebhookUpdateParams](docs/WebhookUpdateParams.md)


## Licence

MIT; see [LICENSE](LICENSE).
