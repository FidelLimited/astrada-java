

# CardholderWebhookPayload

Body of `cardholder.updated`: the card's current cardholder details, with the ids they belong to. Fields the producer adds later are passed through, so ignore unknown keys. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**links** | [**CardholderWebhookPayloadLinks**](CardholderWebhookPayloadLinks.md) |  |  |
|**accountId** | **UUID** | The account the card belongs to. |  |
|**subaccountId** | **UUID** | The subaccount the card belongs to. |  |
|**cardId** | **UUID** | The card whose cardholder changed. |  |
|**corporate** | [**CardholderWebhookPayloadCorporate**](CardholderWebhookPayloadCorporate.md) |  |  |
|**firstName** | **String** |  |  |
|**lastName** | **String** |  |  |
|**email** | **String** |  |  |
|**postalCode** | **String** |  |  |
|**createdAt** | **OffsetDateTime** | Date and time when the cardholder was created, in UTC, following ISO 8601 format. |  |
|**updatedAt** | **OffsetDateTime** | Date and time when the cardholder was last updated, in UTC, following ISO 8601 format. |  |



