

# CardSubscriptionWebhookPayload

Body of `cardsubscription.created` and `cardsubscription.updated`: the card subscription as the event recorded it. Unlike `GET /card-subscriptions/{subscriptionId}`, it never carries `deactivationReason` or `_embedded`, and `_links` has no `verifications`. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**links** | [**CardSubscriptionWebhookPayloadLinks**](CardSubscriptionWebhookPayloadLinks.md) |  |  |
|**id** | **UUID** | The unique identifier of this subscription entity. |  |
|**subaccountId** | **UUID** | The unique identifier of the subaccount related to this entity. |  |
|**cardId** | **UUID** | The unique identifier of the card related to this entity. |  |
|**customerReferenceId** | **String** | The id the customer passed to associate a context with the subscription, or &#x60;null&#x60;. |  |
|**state** | **String** | State of the subscription, one of the &#x60;state&#x60; values of the Card Subscription resource. Passed through from the event, so treat an unknown value as not enrolled.  |  |
|**effectiveDate** | **OffsetDateTime** | Date and time when this card subscription will be activated and start receiving data, in UTC, following ISO 8601 format. |  |
|**expirationDate** | **OffsetDateTime** | The card&#39;s expiry (the end of its expiry month), in UTC, following ISO 8601 format. A &#x60;pending&#x60; subscription moves to &#x60;expired&#x60; when it passes; an &#x60;active&#x60; one keeps receiving data. On a deactivated subscription it is the time of deactivation. |  |
|**networkBulkFeedId** | **String** | The network bulk feed of a &#x60;network-bulk&#x60; subscription, &#x60;null&#x60; otherwise. |  |
|**bankAccountId** | **UUID** | The bank account the card was linked to or created from, &#x60;null&#x60; when there is none. |  |
|**enrollmentType** | [**EnrollmentTypeEnum**](#EnrollmentTypeEnum) (as [**EnrollmentType**](EnrollmentType.md): `enrollmentType()`) | The flow that led to the creation of the card subscription. &#x60;cardholder-single&#x60; refers to enrollments where cardholders themselves are responsible for inputting card data and where a single card is attempted at a time. &#x60;network-bulk&#x60; refers to enrollments where card data will be captured by Astrada using network data sources (eg Mastercard Smart Data) and where many cards may be attempted at once. &#x60;bank-feed&#x60; refers to cards materialized from a bank connection (e.g. American Express via the hosted bank-linking flow); the bank-side analog of &#x60;network-bulk&#x60;, with &#x60;bankAccountId&#x60; as the back-reference. A &#x60;cardholder-single&#x60; Visa or Mastercard subscription becomes &#x60;network-bulk&#x60;, keeping its id, when the same card later arrives in a network bulk feed on its subaccount; it can then no longer be deactivated with &#x60;PATCH&#x60;. |  |
|**createdAt** | **OffsetDateTime** | Date and time when this resource was created, in UTC, following ISO 8601 format. |  |
|**updatedAt** | **OffsetDateTime** | Date and time when this resource was last updated, in UTC, following ISO 8601 format. |  |



## Enum: EnrollmentTypeEnum

| Name | Value |
|---- | -----|
| CARDHOLDER_SINGLE | &quot;cardholder-single&quot; |
| NETWORK_BULK | &quot;network-bulk&quot; |
| BANK_FEED | &quot;bank-feed&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



