---
title: Event Types
slug: event-types
category:
  uri: Webhooks
metadata:
  description: "Every webhook event type, what triggers it and what it carries, with sample payloads for transactions, card subscriptions, bank linking and bulk feeds."
content:
  excerpt: "Every webhook event type, what triggers it and what it carries, with sample payloads for transactions, card subscriptions, bank linking and bulk feeds."
---

# Available Events

| Event Name                   | Trigger                                                                | Content                                                               | Sample Payload                                        |    |
| :--------------------------- | :--------------------------------------------------------------------- | :-------------------------------------------------------------------- | :---------------------------------------------------- | :- |
| transactionmessage.created   | Whenever a new Transaction Message is registered in the Astrada system | A complete understanding of the created Transaction Message object     | [See here](#transactionmessagecreated)                |    |
| transaction.created          | Whenever a new Transaction is created in the Astrada system            | References to the transaction object and its related entities         | [See here](#transactioncreated)                       |    |
| transaction.updated          | Whenever a Transaction is updated in the Astrada system                | References to the updated transaction object and its related entities | [See here](#transactionupdated)                       |    |
| banklink.completed           | Whenever a bank-link enrollment completes                              | The completed bank link and the bank accounts discovered under it     | [See here](#banklinkcompleted)                        |    |
| bankaccount.state_changed    | Whenever a linked bank account's connection state changes              | The bank account with its new and previous state, and any re-auth reason | [See here](#bankaccountstate_changed)              |    |
| banktransaction.created      | Whenever a bank transaction is synced from a linked bank account       | The created bank transaction                                          | [See here](#banktransactioncreated)                   |    |
| banktransaction.deleted      | Whenever a previously announced bank transaction is removed            | The removed bank transaction's id and the reason                      | [See here](#banktransactiondeleted)                   |    |
| transaction.match.created    | Whenever a bank transaction is matched to a card transaction           | The match with its confidence, scoring reasons, and both matched sides | [See here](#transactionmatchcreated)                 |    |
| cardsubscription.created     | Whenever a Card Subscription is created in the Astrada system          | Reference to the created card subscription                            | [See here](#cardsubscriptioncreated)                  |    |
| cardsubscription.updated     | Whenever a Card Subscription is updated in the Astrada system          | Reference to the updated card subscription                            | [See here](#cardsubscriptionupdated)                  |    |
| cardholder.updated           | Whenever a card's cardholder details change (from the card network or via the API) | The card's current cardholder details, plus links to the cardholder and the card | [See here](#cardholderupdated)                        |    |
| networkbulkfeed.statechanged | Whenever a Network Bulk Feed changes state                             | Reference to the network bulk feed and the new and old states         | [See here](https://docs.astrada.co/reference/event-types#networkbulkfeedstatechanged) |    |
| enrichment.merchant.created  | Whenever a Transaction Message is enriched with Merchant data          | A complete understanding of the created Merchant Enrichment           | [See here](https://docs.astrada.co/reference/event-types#enrichmentmerchantcreated)   | 🧪 |

🧪 Experimental Feature: behavior may change.

# Sample Payloads

Alongside the payload that is sent in HTTP request body (in JSON format), an HTTP header (`webhook-event-type`) is also present that allows to infer the event type. The payload carries the same value as a top-level `eventType` field, which the signature covers (the `webhook-event-type` header is not signed).

## transactionmessage.created

Payload carries the same fields as the [GET Transaction Message](https://docs.astrada.co/reference/gettransactionmessage) endpoint, without `_links`: the webhook body has no `_links` key. To read the message later, call `GET /transaction-messages/{id}` with its `id`.

```json
{
  "acceptor": {
    "acquirerId": null,
    "city": "SEATTLE",
    "country": "USA",
    "id": "95259461",
    "mcc": "5814",
    "name": "NORTHWIND CAFE",
    "state": ""
  },
  "accountId": "11111111-1111-4111-8111-111111111111",
  "approvalCode": "GCQGOA",
  "bankData": null,
  "cardId": "00000000-0000-4000-8000-000000000000",
  "cardType": null,
  "cardholderBillingAmount": 45,
  "cardholderBillingCurrency": "USD",
  "createdDateTime": "2026-12-01T10:47:57.107Z",
  "dateTime": "2026-12-01T10:47:54.000Z",
  "discountAmount": null,
  "id": "00000000-0000-4000-8000-000000000008",
  "messageType": "AUTH_REQU",
  "network": "VISA",
  "result": "APPROVED",
  "subaccountId": "11111111-1111-4111-8111-111111111111",
  "traceId": null,
  "transactionAmount": 45,
  "transactionCurrency": "USD",
  "transactionReference": "078525630743913",
  "transactionType": "DEBIT_01",
  "transmissionDateTime": "2026-12-01T10:47:54.973Z",
  "eventType": "transactionmessage.created"
}
```

### Amex reconciliation — `traceId`

American Express real-time authorizations do not carry an `approvalCode` (observed behaviour, not an issuer guarantee). Their reconciliation handle is the Amex **Trace ID**, published as `traceId`. Use it to match an Astrada Transaction Message to the corresponding row in your Amex settlement data.

The rules for `traceId`:

- `traceId` is optional and nullable: it is populated only when `network` is `AMEX`, and null on every other network, including messages that carry an internal correlation identifier of their own (Visa and Mastercard authorizations correlate on `transactionReference` / `approvalCode` instead).
- The value is a numeric string and leading zeros are significant, so treat it as an opaque string and never parse it as a number.
- Its width can vary by Amex feed, so do not assume a fixed length.
- For Amex, `traceId` is the field to reconcile on: `transactionReference` is not a meaningful Amex identifier and should not be used as a reconciliation or trace handle.
- Existing integrations need no change: no other field's type, value or presence has changed.

Where `traceId` appears:

- on the `transactionmessage.created` event;
- on [GET Transaction Message](https://docs.astrada.co/reference/gettransactionmessage);
- on the `_embedded.messages[]` projection inside `transaction.created` / `transaction.updated`, where it carries the same value as on `transactionmessage.created` (Amex-only, null on every other network).

The example below is **abridged**: it shows only the fields relevant to Amex reconciliation. A real payload carries the full set of Transaction Message fields; see the [GET Transaction Message](https://docs.astrada.co/reference/gettransactionmessage) reference for the complete schema.

```json
{
  "accountId": "a49fdf13-62ce-4704-80bf-82f317cc215e",
  "approvalCode": null,
  "cardId": "bf4d1e23-0f5a-42a7-81f2-bc66f392a98c",
  "id": "9c1f4b8e-2d63-4a17-b5c0-7e83a2f6d411",
  "messageType": "AUTH_REQU",
  "network": "AMEX",
  "result": "APPROVED",
  "subaccountId": "cb4d801e-a10a-4f42-b9de-1c51685ffd8a",
  "traceId": "000123456789",
  "transactionAmount": 42.5,
  "transactionCurrency": "USD",
  "eventType": "transactionmessage.created"
}
```

## transaction.created

Payload consists of the created transaction aggregate, links to its related entities, and a projection of all correlated transaction messages inside the `_embedded` field.

```json
{
  "_embedded": {
    "messages": [
      {
        "_links": {
          "self": {
            "href": "/transaction-messages/f4b24a0a-6a37-4ce3-8845-ddf0b604a9b4"
          }
        },
        "approvalCode": "537254",
        "bankData": null,
        "cardholderBillingAmount": 0.81,
        "cardholderBillingCurrency": "GBP",
        "dateTime": "2024-04-25T23:59:59",
        "id": "f4b24a0a-6a37-4ce3-8845-ddf0b604a9b4",
        "messageType": "FINL_ADVC",
        "network": "MASTERCARD",
        "result": "APPROVED",
        "superseded": false,
        "traceId": null,
        "transactionAmount": 1,
        "transactionCurrency": "USD",
        "transactionReference": "IWVQ22_2024-04-24"
      }
    ]
  },
  "_links": {
    "self": {
      "href": "/transactions/884820d4-1b11-4dfd-ab83-988f754712da"
    },
    "subaccount": {
      "href": "/subaccounts/c6d5e036-361e-4773-a514-b9496cf2d2b5"
    },
    "card": {
      "href": "/cards/4d1ff59f-4286-4209-9662-92e174193562"
    },
    "messages": [
      {
        "href": "/transaction-messages/f4b24a0a-6a37-4ce3-8845-ddf0b604a9b4"
      }
    ]
  },
  "acceptor": {
    "city": "LONDON",
    "country": "GBR",
    "mcc": "5734",
    "state": "LND"
  },
  "cardId": "4d1ff59f-4286-4209-9662-92e174193562",
  "cardholderBillingCurrency": "GBP",
  "cardholderBillingHoldAmount": 0,
  "cardholderBillingSettledAmount": 0.81,
  "createdAt": "2024-05-01T06:41:43.810Z",
  "descriptor": "Uber",
  "id": "884820d4-1b11-4dfd-ab83-988f754712da",
  "network": "MASTERCARD",
  "status": "SETTLED",
  "subaccountId": "c6d5e036-361e-4773-a514-b9496cf2d2b5",
  "supersededMessageIds": [],
  "transactionCurrency": "USD",
  "transactionHoldAmount": 0,
  "transactionOccurrenceDate": "2024-04-25",
  "transactionSettledAmount": 1,
  "transactionType": "DEBIT_01",
  "updatedAt": "2024-05-02T08:41:43.810Z",
  "eventType": "transaction.created"
}
```

The `_embedded.messages[]` projection is included by default: one entry per correlated message, carrying its financial fields plus a per-message `superseded` marker (see the *Superseded messages* section below). If your integration cannot accept the `_embedded` projection, reach out to your Astrada Account Manager or [support@astrada.co](mailto:support@astrada.co) to have it disabled. Some accounts set up before July 2026 receive `transaction.created` and `transaction.updated` without `_embedded.messages[]`; ask your Astrada contact whether yours is one.

## transaction.updated

Payload consists of the updated transaction aggregate, links to its related entities, and a projection of all correlated transaction messages inside the `_embedded` field.

```json
{
  "_embedded": {
    "messages": [
      {
        "_links": {
          "self": {
            "href": "/transaction-messages/f4b24a0a-6a37-4ce3-8845-ddf0b604a9b4"
          }
        },
        "approvalCode": "537254",
        "bankData": null,
        "cardholderBillingAmount": 0.81,
        "cardholderBillingCurrency": "GBP",
        "dateTime": "2024-04-24T13:39:45",
        "id": "f4b24a0a-6a37-4ce3-8845-ddf0b604a9b4",
        "messageType": "AUTH_REQU",
        "network": "MASTERCARD",
        "result": "APPROVED",
        "superseded": false,
        "traceId": null,
        "transactionAmount": 1,
        "transactionCurrency": "USD",
        "transactionReference": "IWVQ22_2024-04-24"
      },
      {
        "_links": {
          "self": {
            "href": "/transaction-messages/934f8701-53e3-4a2b-a000-6bb52195d2ea"
          }
        },
        "approvalCode": "537254",
        "bankData": null,
        "cardholderBillingAmount": 0.81,
        "cardholderBillingCurrency": "GBP",
        "dateTime": "2024-04-25T23:59:59",
        "id": "934f8701-53e3-4a2b-a000-6bb52195d2ea",
        "messageType": "FINL_ADVC",
        "network": "MASTERCARD",
        "result": "APPROVED",
        "superseded": false,
        "traceId": null,
        "transactionAmount": 1,
        "transactionCurrency": "USD",
        "transactionReference": "IWVQ22_2024-04-24"
      }
    ]
  },
  "_links": {
    "self": {
      "href": "/transactions/884820d4-1b11-4dfd-ab83-988f754712da"
    },
    "subaccount": {
      "href": "/subaccounts/c6d5e036-361e-4773-a514-b9496cf2d2b5"
    },
    "card": {
      "href": "/cards/4d1ff59f-4286-4209-9662-92e174193562"
    },
    "messages": [
      {
        "href": "/transaction-messages/f4b24a0a-6a37-4ce3-8845-ddf0b604a9b4"
      },
      {
        "href": "/transaction-messages/934f8701-53e3-4a2b-a000-6bb52195d2ea"
      }
    ]
  },
  "acceptor": {
    "city": "LONDON",
    "country": "GBR",
    "mcc": "5734",
    "state": "LND"
  },
  "cardId": "4d1ff59f-4286-4209-9662-92e174193562",
  "cardholderBillingCurrency": "GBP",
  "cardholderBillingHoldAmount": 0,
  "cardholderBillingSettledAmount": 0.81,
  "createdAt": "2024-05-01T06:41:43.810Z",
  "descriptor": "Uber",
  "id": "884820d4-1b11-4dfd-ab83-988f754712da",
  "network": "MASTERCARD",
  "status": "SETTLED",
  "subaccountId": "c6d5e036-361e-4773-a514-b9496cf2d2b5",
  "supersededMessageIds": [],
  "transactionCurrency": "USD",
  "transactionHoldAmount": 0,
  "transactionOccurrenceDate": "2024-04-25",
  "transactionSettledAmount": 1,
  "transactionType": "DEBIT_01",
  "updatedAt": "2024-05-02T08:41:43.810Z",
  "eventType": "transaction.updated"
}
```

The `_embedded.messages[]` projection is included by default: one entry per correlated message, carrying its financial fields plus a per-message `superseded` marker (see the *Superseded messages* section below). If your integration cannot accept the `_embedded` projection, reach out to your Astrada Account Manager or [support@astrada.co](mailto:support@astrada.co) to have it disabled. Some accounts set up before July 2026 receive `transaction.created` and `transaction.updated` without `_embedded.messages[]`; ask your Astrada contact whether yours is one.

### Card subscription in transaction webhooks: `_embedded.cardSubscription`

On request, `transaction.created` and `transaction.updated` can also carry the transaction's card subscription under `_embedded.cardSubscription`, the same object [GET Transaction](https://docs.astrada.co/reference/gettransaction) returns with `expand=cardSubscription`. It is off by default and enabled per account: reach out to your Astrada Account Manager or [support@astrada.co](mailto:support@astrada.co) to turn it on. Accounts that have not enabled it receive exactly the payload described above.

The embedded body is identical to [GET Card Subscription](https://docs.astrada.co/reference/getcardsubscription) (not itself expanded).

- It is the card's subscription in the transaction's sub-account: the one from the transaction's network bulk feed when the transaction has a `networkBulkFeedId`, otherwise the card's current subscription, otherwise its most recent one.
- The key is absent, never null, when there is no such subscription (for example a bank-sourced transaction with no card).
- It shows the subscription's **current** values at the time the webhook is sent, not the values it had when the transaction happened.

This setting is independent of the `_embedded.messages[]` projection. The card and cardholder embeds (below) are enabled separately. If your account has the message projection disabled, enabling the card subscription delivers `_embedded` with `cardSubscription` only:

- Card subscription enabled, message projection on: `_embedded` carries `messages` and `cardSubscription`.
- Card subscription enabled, message projection disabled: `_embedded` carries `cardSubscription` only.
- Card subscription not enabled: no change. The payload is as described above.

The example below is **abridged** to the `_embedded` object:

```json
{
  "_embedded": {
    "messages": [{ "...": "as in the transaction.updated sample above" }],
    "cardSubscription": {
      "_links": {
        "self": {
          "href": "/card-subscriptions/75ea3c99-6bf5-4b16-8f68-0cdc43d75806"
        },
        "card": { "href": "/cards/4d1ff59f-4286-4209-9662-92e174193562" },
        "networkBulkFeed": {
          "href": "/network-bulk-feeds/2fd4d402-b759-479c-87a6-58d85e345356"
        }
      },
      "id": "75ea3c99-6bf5-4b16-8f68-0cdc43d75806",
      "subaccountId": "c6d5e036-361e-4773-a514-b9496cf2d2b5",
      "cardId": "4d1ff59f-4286-4209-9662-92e174193562",
      "customerReferenceId": null,
      "networkBulkFeedId": "2fd4d402-b759-479c-87a6-58d85e345356",
      "bankAccountId": null,
      "enrollmentType": "network-bulk",
      "state": "active",
      "effectiveDate": "2024-04-01T00:00:00Z",
      "expirationDate": "2027-04-01T00:00:00Z",
      "createdAt": "2024-03-31T14:45:00Z",
      "updatedAt": "2024-03-31T14:45:00Z"
    }
  }
}
```

### Card and cardholder in transaction webhooks: `_embedded.card` and `_embedded.cardholder`

On request, `transaction.created` and `transaction.updated` can also carry the transaction's card under `_embedded.card` and its cardholder under `_embedded.cardholder`. These are the same objects [GET Transaction](https://docs.astrada.co/reference/gettransaction) returns with `expand=card,cardholder`.

Turning them on:

- Each is off by default and enabled **separately** per account: reach out to your Astrada Account Manager or [support@astrada.co](mailto:support@astrada.co) to turn on either or both.
- Because cardholder details are personal data, you can enable the card (and the card subscription) without the cardholder.
- Accounts that have enabled neither receive exactly the payload described above.

What each one is:

- `_embedded.card` is identical to [GET Card](https://docs.astrada.co/reference/getcard) and is not itself expanded, so it never carries its own `_embedded.cardholder`.
- `_embedded.cardholder` is the object [GET Cardholder](https://docs.astrada.co/reference/getcardholder) returns, except that `corporate` is resolved as of the transaction (below).

When the keys are absent:

- Both keys are absent, never null, when the transaction has no card (for example a bank-sourced transaction with no linked card).
- `cardholder` is also absent when the card has no cardholder data.
- Both are also absent when the card is no longer returned by [GET Card](https://docs.astrada.co/reference/getcard) (it responds `404`, for example because all of its card subscriptions were deleted).
- Whether `cardholder` is present is decided on the card and cardholder as they are now.

Which values they show:

- `card` shows its **current** values at the time the webhook is sent, not the values it had when the transaction happened.
- So does `cardholder`, except for `cardholder.corporate`: its `id`, `employeeId`, `alternativeEmployeeId` and `legalEntity` are the values in effect on the transaction's `transactionOccurrenceDate` (through the end of that UTC day), or at the transaction's `createdAt` when that is null, exactly as [GET Transaction](https://docs.astrada.co/reference/gettransaction) with `expand=cardholder` returns them.

The card, cardholder and card subscription settings are independent of each other and of the `_embedded.messages[]` projection. `_embedded` carries `messages` (unless your account has the message projection disabled), plus each of `cardSubscription`, `card` and `cardholder` that your account has enabled and that exists for the transaction. If none of these applies, `_embedded` is absent, as today.

The example below is **abridged** to the `_embedded` object, for an account with all three enabled:

```json
{
  "_embedded": {
    "messages": [{ "...": "as in the transaction.updated sample above" }],
    "cardSubscription": { "...": "as in the card subscription sample above" },
    "card": {
      "_links": {
        "self": { "href": "/cards/4d1ff59f-4286-4209-9662-92e174193562" },
        "cardholder": {
          "href": "/cards/4d1ff59f-4286-4209-9662-92e174193562/cardholder"
        }
      },
      "id": "4d1ff59f-4286-4209-9662-92e174193562",
      "subaccountId": "c6d5e036-361e-4773-a514-b9496cf2d2b5",
      "expiryMonth": 11,
      "expiryYear": 2028,
      "network": "mastercard",
      "country": "GBR",
      "first6digits": "434343",
      "last4digits": "4343",
      "createdAt": "2024-03-31T14:40:00Z",
      "updatedAt": "2024-03-31T14:40:00Z"
    },
    "cardholder": {
      "_links": {
        "self": {
          "href": "/cards/4d1ff59f-4286-4209-9662-92e174193562/cardholder"
        }
      },
      "firstName": "John",
      "lastName": "Doe",
      "email": "john.doe@example.com",
      "postalCode": "SW1A 1AA",
      "corporate": {
        "id": "ABC123456789",
        "employeeId": "bb1afe4eb840",
        "alternativeEmployeeId": "ALT-EMP-12345",
        "legalEntity": {
          "id": "FR01",
          "name": "Example Company France SAS"
        }
      },
      "createdAt": "2024-03-31T14:45:00Z",
      "updatedAt": "2024-03-31T14:45:00Z"
    }
  }
}
```

### Superseded messages: reconciling the message list against settled amounts

Card networks sometimes deliver the **same clearing more than once** (a real-time advice and a bulk-file clearing, or two feeds covering the same card), and a provisional bank-sourced settlement is replaced when the network's own clearing arrives. Aggregation counts each such movement **once**: the duplicate's financial contribution is superseded, but its message stays listed in `_links.messages` (and in the `_embedded.messages[]` projection) as an audit trail.

Two fields make that visible:

- `supersededMessageIds` on the transaction payload (and on `GET /transactions/{transactionId}`): the ids whose amounts do **not** count toward the settled totals. Always a subset of `_links.messages`. Every event carries the full current set (a snapshot, not a delta), so mirroring it is an idempotent replace, and the same `transaction.updated` that announces a duplicate message also marks it superseded; there is no window where it looks like real spend.
- `superseded` (boolean) on each `_embedded.messages[]` item: the same fact, precomputed per message for renderers.

**If you derive amounts from individual messages, exclude the superseded ones.** Two clearings of 99.00 (one a duplicate feed delivery) plus a refund of −108.16 sum to 89.84 if you count everything, but the transaction's true `transactionSettledAmount` is −9.16, which is exactly what the active messages (99.00 − 108.16) sum to. The transaction below is abridged to the fields this example needs:

```json Transaction (abridged)
{
  "id": "884820d4-1b11-4dfd-ab83-988f754712da",
  "transactionSettledAmount": -9.16,
  "supersededMessageIds": ["934f8701-53e3-4a2b-a000-6bb52195d2ea"],
  "_links": {
    "messages": [
      { "href": "/transaction-messages/f4b24a0a-6a37-4ce3-8845-ddf0b604a9b4" },
      { "href": "/transaction-messages/934f8701-53e3-4a2b-a000-6bb52195d2ea" },
      { "href": "/transaction-messages/1c9e2a77-0d41-4b02-9a35-5f8fd21f406b" }
    ]
  }
}
```

For most integrations the simpler rule stands: **use `transactionSettledAmount` / `cardholderBillingSettledAmount` directly**. The aggregate's own totals already exclude superseded contributions.

Notes:

- A superseded message is still a real, fetchable resource. Do not delete it from your records; treat it as non-financial context. Supersession is a fact about the message *within this transaction's aggregation*, so it is exposed on the transaction, not on the standalone message resource.
- Transactions last updated before this field existed report `supersededMessageIds: []` until their next update recomputes it.

## Bank-sourced activity (bank linking)

When a bank account is linked, bank-observed money movement rides the SAME events documented above. There are no new event types or payload shapes to integrate. Three things are worth knowing:

**1. Bank-only transactions.** A bank movement with no card counterpart (payroll, transfers, fees, FX markup, and, on an account with no linked or created cards, everything) arrives as a `transactionmessage.created` carrying a synthetic `FINL_ADVC`, followed by a `transaction.created` for the new SETTLED aggregate.

- The universal markers are: no `approvalCode`, a `bank_`-prefixed `transactionReference`, and a `bankData` block.
- Which `network` and which `cardId` it carries depends on the account: see [Bank-only transactions](https://docs.astrada.co/docs/bank-linking-webhooks-and-events#bank-only-transactions). Do not use `network` to tell a bank-only movement from a card clearing.

**2. Earlier settlement.** When a bank posting matches one of your card transactions with high confidence, the transaction settles early: a bank-sourced `FINL_ADVC` (inheriting the auth's `transactionReference`, `approvalCode`, and `network`) and a `transaction.updated` flipping PENDING→SETTLED, typically hours after the swipe instead of days. The full behavior is in [Earlier settlement](https://docs.astrada.co/docs/bank-linking-webhooks-and-events#earlier-settlement).

**3. Bank-first, card-later.** If the bank movement arrived first as a standalone transaction and card data shows up later, the movement is re-settled onto the card transaction and the standalone's `transaction.updated` revises its settled amounts to `0` (status stays SETTLED). The full behavior is in [Bank-first, card-later](https://docs.astrada.co/docs/bank-linking-webhooks-and-events#bank-first-card-later).

**Linking the surfaces.** `bankData.bankTransactionId` (on bank-sourced `transactionmessage.created` payloads and the `_embedded.messages[]` projection) equals `banktransaction.created.id` and `transaction.match.created.matches[].id`, and resolves via `GET /bank-transactions/{subaccountId}/{id}`: one join key across every bank-data surface, no extra REST calls needed to correlate push events.

A bank-sourced embedded message carries the join key in its `bankData` block:

- The block is deliberately slim: the bank's merchant string, dates and amounts already map into the message's canonical fields; `personalFinanceCategory` is the one bank-only datum with no card-side equivalent.
- `provider` names the open-banking rail the movement arrived on (`plaid` or `mastercard-open-finance`), and new values may be added as rails are added, so treat it as informational rather than switching on an exhaustive list.
- Every other `bankData` field means the same thing on every rail:

```json
{
  "bankData": {
    "provider": "plaid",
    "bankTransactionId": "7f2a9c4e-3b1d-4e8f-a5c7-6d0e2f9b8a3c",
    "personalFinanceCategory": {
      "primary": "FOOD_AND_DRINK",
      "detailed": "FOOD_AND_DRINK_RESTAURANT"
    }
  }
}
```

That `bankTransactionId` is the `id` of the corresponding `banktransaction.created` event (and `matches[].id` on `transaction.match.created`), so you can stitch the bank-feed events and this unified transaction into one record with no extra call.

**Dedicated bank events.** Beyond the `transaction.*` feed above, the banking service emits the five events below directly, and they can be subscribed to independently: the bank-linking lifecycle (`banklink.completed`, `bankaccount.state_changed`) and the bank-side records (`banktransaction.created`, `banktransaction.deleted`, `transaction.match.created`). They share the bank-transaction id join key described above.

## banklink.completed

Sent when a bank-link enrollment finishes, via the manual `PATCH /bank-links/{bankLinkId}` completion or the hosted-link flow (Plaid `SESSION_FINISHED` plus the polling fallback). A completion emits one `banklink.completed`, carrying the completed `bankLinkId` and **all** the bank accounts discovered under it in that single delivery, so a push-only consumer can react to a new connection without polling `GET /bank-links`.

Each account row carries its `mask` (for `credit` accounts: the card number's last 4), normalized `type`, and the cards attached to it at completion: `cardIds` lists every linked card (including already-enrolled cards matched by last 4), and `cards[]` appears for credit accounts where completion **created** a `bank-feed` enrollment. Each entry pairs the new `cardId` with its subscription. A `cardsubscription.created` event (below) fires separately for every created card.

```json
{
  "bankLinkId": "enrollment_amex_7f2c",
  "bankAccounts": [
    {
      "id": "059d5e6a-cfb1-46e6-ab84-6586582b6b58",
      "name": "Platinum Card",
      "mask": "1005",
      "type": "credit",
      "cardIds": ["9e107d9d-372b-4d1a-9f4a-654321abcdef"],
      "cards": [
        {
          "id": "9e107d9d-372b-4d1a-9f4a-654321abcdef",
          "subscriptionId": "1b671a64-40d5-491e-99b0-da01ff1f3341",
          "last4digits": "1005",
          "network": "amex",
          "enrollmentType": "bank-feed"
        }
      ]
    }
  ],
  "eventType": "banklink.completed"
}
```

## bankaccount.state_changed

Sent whenever a linked bank account's connection state actually changes: to `auth_required` (with a `reason` and, when known, an `expiresAt`), to `disconnected`, or back to `active` on recovery. Integrators can prompt the end user to re-authenticate (and stop prompting) without polling `GET /bank-accounts`. `state` is one of `active`, `auth_required`, or `disconnected`; `reason` and `expiresAt` are `null` unless applicable.

```json
{
  "bankAccountId": "3a8f2c1d-5e7b-4d9a-b6c8-9f0e1d2a3b4c",
  "state": "auth_required",
  "previousState": "active",
  "reason": "consent_expiring",
  "expiresAt": "2026-07-09T00:00:00.000Z",
  "eventType": "bankaccount.state_changed"
}
```

## banktransaction.created

Sent when a bank transaction is synced from a linked account (whichever open-banking provider backs the link). Its `id` is the bank-transaction identifier that threads through every bank-data surface: it equals `transaction.match.created.matches[].id` and the `bankData.bankTransactionId` on the card feed, and resolves via `GET /bank-transactions/{subaccountId}/{id}`. `amount` is always positive. Direction is carried by `transactionType` (`debit` or `credit`). `category` is the primary personal-finance category (or `null`). The REST `GET /bank-transactions` resource exposes `category` as an array of provider categories instead; `merchantName` may be `null`.

```json
{
  "id": "7f2a9c4e-3b1d-4e8f-a5c7-6d0e2f9b8a3c",
  "bankAccountId": "3a8f2c1d-5e7b-4d9a-b6c8-9f0e1d2a3b4c",
  "bankAccountName": "Checking",
  "date": "2025-10-15",
  "amount": 42.5,
  "currency": "USD",
  "description": "UBER TRIP",
  "merchantName": "Uber",
  "category": "Travel",
  "pending": false,
  "transactionType": "debit",
  "eventType": "banktransaction.created"
}
```

## banktransaction.deleted

Sent when a previously announced bank transaction is removed: the provider retracted it (e.g. Plaid `REMOVED`), or it was a duplicate of another bank transaction. `id` is the same bank-transaction identifier the original `banktransaction.created` carried, so a push-only consumer can drop the record without polling. Deletions from before this event existed were not announced. Reconcile older state via `GET /bank-transactions`.

```json
{
  "id": "7f2a9c4e-3b1d-4e8f-a5c7-6d0e2f9b8a3c",
  "bankAccountId": "3a8f2c1d-5e7b-4d9a-b6c8-9f0e1d2a3b4c",
  "deletedAt": "2026-07-11T04:52:10.000Z",
  "reason": "provider_removed",
  "eventType": "banktransaction.deleted"
}
```

`reason` is one of `provider_removed`, `duplicate_retired`.

## transaction.match.created

Sent when the matching engine links a bank transaction to one of your card transactions. The payload includes:

- the match's own `matchId` (address it at `GET /transaction-matches/{subaccountId}/{matchId}`; the REST resource exposes the same value as its top-level `id`);
- the `confidence` (`HIGH` ≥ 0.70, `MEDIUM` ≥ 0.50, `LOW` ≥ 0.20; Astrada has not sent new `LOW` matches since June 2026, though a `LOW` match stored before then can still be sent again) and numeric `score`;
- the per-factor `reasons` behind the score;
- a summary of the matched card transaction;
- and the matched bank transaction(s) under `matches[]`. Each `matches[].id` is the bank-transaction id, the shared join key across the bank-data surfaces.

A purchase that cleared in parts can produce one match event per clearing leg (each bank debit pairing with its own card message under the same reference). Expect multiple `transaction.match.created` events per purchase in that case, each with a distinct `cardTransaction.id`.

```json
{
  "matchId": "b1c2d3e4-f5a6-7b8c-9d0e-1f2a3b4c5d6e",
  "confidence": "HIGH",
  "score": 0.88,
  "cardTransaction": {
    "id": "9c8b7a6d-5e4f-3c2b-1a0d-9e8f7c6b5a4d",
    "cardId": "5dec2c49-0aa5-4683-a317-427eb5d115f3",
    "date": "2025-10-15",
    "amount": 42.5,
    "currency": "USD",
    "descriptor": "UBER   *TRIP",
    "source": "Card"
  },
  "reasons": [
    {
      "type": "Amount",
      "score": 1,
      "cardValue": 42.5,
      "bankValue": 42.5,
      "diff": 0,
      "message": "Exact match"
    },
    {
      "type": "Date",
      "score": 1,
      "cardValue": "2025-10-15",
      "bankValue": "2025-10-15",
      "diff": 0,
      "message": "Exact match"
    },
    {
      "type": "Merchant",
      "score": 0.88,
      "cardValue": "UBER   *TRIP",
      "bankValue": "Uber",
      "diff": 12,
      "message": "88% similarity"
    }
  ],
  "matches": [
    {
      "id": "7f2a9c4e-3b1d-4e8f-a5c7-6d0e2f9b8a3c",
      "bankAccountId": "3a8f2c1d-5e7b-4d9a-b6c8-9f0e1d2a3b4c",
      "bankAccountName": "Checking",
      "date": "2025-10-15",
      "amount": 42.5,
      "currency": "USD",
      "source": "Plaid",
      "description": "UBER TRIP"
    }
  ],
  "eventType": "transaction.match.created"
}
```

## cardsubscription.created

Payload consists of links to the created subscription.

For `cardholder-single` enrollments, `networkBulkFeedId` is `null` and the `networkBulkFeed` link is not present:

```json
{
  "_links": {
    "card": {
      "href": "/cards/94b9b0ce-5775-470d-855e-0c0d0e72b0ea"
    },
    "self": {
      "href": "/card-subscriptions/aadf6c89-0356-4d94-8fa8-b5465077a0fb"
    }
  },
  "bankAccountId": null,
  "cardId": "94b9b0ce-5775-470d-855e-0c0d0e72b0ea",
  "createdAt": "2024-09-02T09:42:39.678Z",
  "customerReferenceId": null,
  "effectiveDate": "2024-09-02T09:42:39.677Z",
  "enrollmentType": "cardholder-single",
  "expirationDate": "2025-09-02T09:42:43.270Z",
  "id": "aadf6c89-0356-4d94-8fa8-b5465077a0fb",
  "networkBulkFeedId": null,
  "state": "reqSCA",
  "subaccountId": "6103874b-248d-4825-af88-a0d24dd9b123",
  "updatedAt": "2024-09-02T09:42:43.576Z",
  "eventType": "cardsubscription.created"
}
```

For `network-bulk` enrollments, `networkBulkFeedId` and the `networkBulkFeed` link are included:

```json
{
  "_links": {
    "card": {
      "href": "/cards/94b9b0ce-5775-470d-855e-0c0d0e72b0ea"
    },
    "networkBulkFeed": {
      "href": "/network-bulk-feeds/5ccc9922-e763-4492-b693-b6a922d96049"
    },
    "self": {
      "href": "/card-subscriptions/aadf6c89-0356-4d94-8fa8-b5465077a0fb"
    }
  },
  "bankAccountId": null,
  "cardId": "94b9b0ce-5775-470d-855e-0c0d0e72b0ea",
  "createdAt": "2024-09-02T09:42:39.678Z",
  "customerReferenceId": null,
  "effectiveDate": "2024-09-02T09:42:39.677Z",
  "enrollmentType": "network-bulk",
  "expirationDate": "2025-09-02T09:42:43.270Z",
  "id": "aadf6c89-0356-4d94-8fa8-b5465077a0fb",
  "networkBulkFeedId": "5ccc9922-e763-4492-b693-b6a922d96049",
  "state": "active",
  "subaccountId": "6103874b-248d-4825-af88-a0d24dd9b123",
  "updatedAt": "2024-09-02T09:42:43.576Z",
  "eventType": "cardsubscription.created"
}
```

For `bank-feed` enrollments (a card created from a connected bank account at bank-link completion), `bankAccountId` back-references the source bank account and a `bankAccount` link is present. There is no separate event type for bank-derived cards. `cardsubscription.created` with `enrollmentType: "bank-feed"` IS the enrollment signal on this transport:

```json
{
  "_links": {
    "card": {
      "href": "/cards/9e107d9d-372b-4d1a-9f4a-654321abcdef"
    },
    "bankAccount": {
      "href": "/bank-accounts/059d5e6a-cfb1-46e6-ab84-6586582b6b58"
    },
    "self": {
      "href": "/card-subscriptions/1b671a64-40d5-491e-99b0-da01ff1f3341"
    }
  },
  "cardId": "9e107d9d-372b-4d1a-9f4a-654321abcdef",
  "createdAt": "2026-07-14T12:00:00.000Z",
  "customerReferenceId": null,
  "effectiveDate": "2026-07-14T12:00:00.000Z",
  "enrollmentType": "bank-feed",
  "expirationDate": "2099-12-31T23:59:59.999Z",
  "id": "1b671a64-40d5-491e-99b0-da01ff1f3341",
  "networkBulkFeedId": null,
  "bankAccountId": "059d5e6a-cfb1-46e6-ab84-6586582b6b58",
  "state": "active",
  "subaccountId": "6103874b-248d-4825-af88-a0d24dd9b123",
  "updatedAt": "2026-07-14T12:00:00.000Z",
  "eventType": "cardsubscription.created"
}
```

## cardsubscription.updated

Payload consists of links to the updated subscription.

**When it fires: the enrollment vocabulary.** A subscription's identity is established once by `cardsubscription.created` (the *first* source: a card enrollment, a network-bulk feed, or a bank-feed mint). `cardsubscription.updated` fires whenever that subscription changes afterwards, in particular when a **second source is layered onto it**:

- **Card, then bank**: a `cardholder-single` (or `network-bulk`) subscription whose card is later linked to a connected bank account gains `bankAccountId` (and a `bankAccount` link). `enrollmentType` is unchanged.
- **Bank, then card**: a `bank-feed` subscription (created from a connected bank account) whose real card is later enrolled by PAN is upgraded in place:
  - its `enrollmentType` transitions **`bank-feed` → `cardholder-single`**, it keeps its `bankAccountId`, and the same `id` is retained;
  - the card enrollment does **not** emit a second `cardsubscription.created`;
  - the subscription also moves **`active` → `reqSCA`**: the PAN you just added is a new card enrollment and, like any card enrollment, it has to clear SCA before the card is monitored. A later `cardsubscription.updated` reports `reqSCA` → `active` once it does.

**A `reqSCA` subscription's bank link keeps working.** `state` describes the **card** side of a subscription (whether its PAN has cleared SCA) and does not gate the bank side. While a subscription sits in `reqSCA`:

- its connected bank account stays linked;
- its bank transactions keep syncing, matching, and emitting `banktransaction.created` and `transaction.match.created` exactly as before.

So upgrading a `bank-feed` subscription by enrolling its PAN never costs you bank-feed coverage while it waits for SCA: you gain the card side once SCA clears, and lose nothing in the meantime, including if the cardholder abandons SCA and the subscription stays in `reqSCA`.

Plus the usual lifecycle transitions (e.g. `reqSCA` → `active` after SCA, `active` → `deactivated`).

For `cardholder-single` enrollments:

```json
{
  "_links": {
    "card": {
      "href": "/cards/94b9b0ce-5775-470d-855e-0c0d0e72b0ea"
    },
    "self": {
      "href": "/card-subscriptions/aadf6c89-0356-4d94-8fa8-b5465077a0fb"
    }
  },
  "bankAccountId": null,
  "cardId": "94b9b0ce-5775-470d-855e-0c0d0e72b0ea",
  "createdAt": "2024-09-02T09:42:39.678Z",
  "customerReferenceId": null,
  "effectiveDate": "2024-09-02T09:42:39.677Z",
  "enrollmentType": "cardholder-single",
  "expirationDate": "2025-09-02T09:42:43.270Z",
  "id": "aadf6c89-0356-4d94-8fa8-b5465077a0fb",
  "networkBulkFeedId": null,
  "state": "active",
  "subaccountId": "6103874b-248d-4825-af88-a0d24dd9b123",
  "updatedAt": "2024-09-02T10:01:44.176Z",
  "eventType": "cardsubscription.updated"
}
```

When a `cardholder-single` subscription has been linked to a bank account (card-then-bank), the payload additionally carries `bankAccountId` and a `bankAccount` link, the same shape as the `bank-feed` payload below.

For `network-bulk` enrollments:

```json
{
  "_links": {
    "card": {
      "href": "/cards/94b9b0ce-5775-470d-855e-0c0d0e72b0ea"
    },
    "networkBulkFeed": {
      "href": "/network-bulk-feeds/5ccc9922-e763-4492-b693-b6a922d96049"
    },
    "self": {
      "href": "/card-subscriptions/aadf6c89-0356-4d94-8fa8-b5465077a0fb"
    }
  },
  "bankAccountId": null,
  "cardId": "94b9b0ce-5775-470d-855e-0c0d0e72b0ea",
  "createdAt": "2024-09-02T09:42:39.678Z",
  "customerReferenceId": null,
  "effectiveDate": "2024-09-02T09:42:39.677Z",
  "enrollmentType": "network-bulk",
  "expirationDate": "2025-09-02T09:42:43.270Z",
  "id": "aadf6c89-0356-4d94-8fa8-b5465077a0fb",
  "networkBulkFeedId": "5ccc9922-e763-4492-b693-b6a922d96049",
  "state": "active",
  "subaccountId": "6103874b-248d-4825-af88-a0d24dd9b123",
  "updatedAt": "2024-09-02T10:01:44.176Z",
  "eventType": "cardsubscription.updated"
}
```

For `bank-feed` enrollments, the payload mirrors the `bank-feed` `cardsubscription.created` shape shown above: `bankAccountId` is populated and the `bankAccount` link is present. When the cardholder later enrolls that card's real PAN (bank-then-card), the subscription is upgraded in place and this event fires with `enrollmentType` transitioned to `cardholder-single`; `bankAccountId` and the `bankAccount` link are retained, and no second `cardsubscription.created` is emitted.

## cardholder.updated

Sent when a card's cardholder details change, either because the card network delivered updated details, or because you updated them through the API. The payload carries the card's current cardholder details together with the `accountId`, `subaccountId` and `cardId` they belong to, and links to the cardholder resource and the card.

The event does **not** fire when a card's cardholder is first created, and it does **not** fire when an update leaves the details unchanged (for example, a card network re-sending the same data). It is opt-in: you receive it only on webhooks subscribed to `cardholder.updated`, and delivery is best-effort. To read the full cardholder resource at any time, call [GET /cards/{cardId}/cardholder](https://docs.astrada.co/reference/getcardholder).

The cardholder's details (`firstName`, `lastName`, `email`, `postalCode`, and the `corporate` identifiers `id`, `employeeId` and `alternativeEmployeeId`) may be `null` when the card network has not provided a value, so parse them defensively. `accountId`, `subaccountId`, `cardId`, `corporate`, `createdAt`, `updatedAt` and `_links` are always present.

For tokenized American Express cards, `corporate` also carries `networkToken`, the same network token that [GET /cards/{cardId}/cardholder](https://docs.astrada.co/reference/getcardholder) returns, so you can match the cardholder to your own records without a follow-up call. For other cards the field is absent rather than `null`.

```json
{
  "accountId": "a49fdf13-62ce-4704-80bf-82f317cc215e",
  "subaccountId": "cb4d801e-a10a-4f42-b9de-1c51685ffd8a",
  "cardId": "bf4d1e23-0f5a-42a7-81f2-bc66f392a98c",
  "corporate": {
    "id": null,
    "employeeId": "9516",
    "alternativeEmployeeId": null,
    "networkToken": "AXTK-EXAMPLE-NETWORK-TOKEN"
  },
  "email": "jane@example.com",
  "firstName": "Jane",
  "lastName": "Doe",
  "postalCode": "94107",
  "createdAt": "2026-09-01T10:00:00.000Z",
  "updatedAt": "2026-09-29T08:00:00.000Z",
  "_links": {
    "self": {
      "href": "/cards/bf4d1e23-0f5a-42a7-81f2-bc66f392a98c/cardholder"
    },
    "card": {
      "href": "/cards/bf4d1e23-0f5a-42a7-81f2-bc66f392a98c"
    }
  },
  "eventType": "cardholder.updated"
}
```

## networkbulkfeed.statechanged
<br />

Webhook payload consists of a link to the related entity and the new and old states. `type` is the feed's rail (`SMARTDATA`, `GL`, `VBDS` or `VCF`), or `null` while a Visa feed created without a type is still finding its rail.

```json
{
  "_links": {
    "self": {
      "href": "/network-bulk-feeds/884820d4-1b11-4dfd-ab83-988f754712da"
    }
  },
  "createdAt": "2024-05-01T06:41:43.810Z",
  "id": "884820d4-1b11-4dfd-ab83-988f754712da",
  "network": "MASTERCARD",
  "networkReference": "G234621",
  "newState": "active",
  "oldState": "submitted",
  "subaccountId": "c6d5e036-361e-4773-a514-b9496cf2d2b5",
  "type": "SMARTDATA",
  "updatedAt": "2024-05-02T08:41:43.810Z",
  "eventType": "networkbulkfeed.statechanged"
}
```

When a bulk feed transitions to the `failed` state, an `errorReason` field is included in the payload. This currently only applies to VISA bulk feeds.

```json
{
  "_links": {
    "self": {
      "href": "/network-bulk-feeds/a23bb1e5-2bb9-4472-be8b-a500e21c8a42"
    }
  },
  "createdAt": "2026-04-08T22:54:32.111Z",
  "errorReason": "A bad request error occurred while requesting starter data: \"789452INVALID: Your Company ID is not a numeric value. Please provide a valid company ID!; No records found for the given inputs. Please provide valid inputs!\"",
  "id": "a23bb1e5-2bb9-4472-be8b-a500e21c8a42",
  "network": "VISA",
  "networkReference": "1_1_9999_789452INVALID",
  "newState": "failed",
  "oldState": "submitted",
  "subaccountId": "2f394ae7-5eef-4dfa-b3c3-0e973ae2ec51",
  "type": "VBDS",
  "updatedAt": "2026-04-08T22:54:32.111Z",
  "eventType": "networkbulkfeed.statechanged"
}
```

When a bulk feed was created with `expectedCardCount`, the value is included on every webhook payload for that feed. Absent when the feed was created without it.

```json
{
  "_links": {
    "self": {
      "href": "/network-bulk-feeds/884820d4-1b11-4dfd-ab83-988f754712da"
    }
  },
  "createdAt": "2024-05-01T06:41:43.810Z",
  "id": "884820d4-1b11-4dfd-ab83-988f754712da",
  "network": "MASTERCARD",
  "networkReference": "G234621",
  "newState": "active",
  "expectedCardCount": 5000,
  "oldState": "submitted",
  "subaccountId": "c6d5e036-361e-4773-a514-b9496cf2d2b5",
  "type": "SMARTDATA",
  "updatedAt": "2024-05-02T08:41:43.810Z",
  "eventType": "networkbulkfeed.statechanged"
}
```

## enrichment.merchant.created

```json
{
  "_links": {
    "message": {
      "href": "/transaction-messages/884820d4-1b11-4dfd-ab83-988f754712da"
    },
    "merchant": {
      "href": "https://www.amazon.com",
      "title": "Amazon"
    },
    "merchant-logo": {
      "href": "https://static.v2.spadeapi.com/logos/5f35110e8de74f9cadc6b28bf87dd5b6/light.png",
      "type": "image/png",
      "title": "Amazon logo"
    }
  },
  "id": "6fb8303a-3a91-41d1-a56d-5056cc7e84a9",
  "createdAt": "2025-10-20T17:38:31.700Z",
  "merchant": {
    "name": "Amazon",
    "category": "Online Marketplace"
  },
  "location": {
    "address": "1234 W 5th Ave Suite 100",
    "city": "New York",
    "state": "NY",
    "country": "USA",
    "postalCode": "10001",
    "phoneNumber": "+18664862360"
  },
  "eventType": "enrichment.merchant.created"
}
```
