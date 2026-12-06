

# TransactionMatchCreatedWebhookPayload

Body of `transaction.match.created`, sent when a bank transaction is matched to a card transaction.

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**matchId** | **UUID** | The match id, the &#x60;id&#x60; of &#x60;GET /transaction-matches/{subaccountId}/{matchId}&#x60;. |  |
|**confidence** | [**ConfidenceEnum**](#ConfidenceEnum) (as [**TransactionMatchConfidence**](TransactionMatchConfidence.md): `confidence()`) |  |  |
|**score** | **BigDecimal** |  |  |
|**cardTransaction** | [**TransactionMatchCreatedWebhookPayloadCardTransaction**](TransactionMatchCreatedWebhookPayloadCardTransaction.md) |  |  |
|**reasons** | [**List&lt;TransactionMatchReason&gt;**](TransactionMatchReason.md) |  |  |
|**matches** | [**List&lt;TransactionMatchCreatedWebhookPayloadMatch&gt;**](TransactionMatchCreatedWebhookPayloadMatch.md) | The matched bank transaction. One entry today. |  |



## Enum: ConfidenceEnum

| Name | Value |
|---- | -----|
| HIGH | &quot;HIGH&quot; |
| MEDIUM | &quot;MEDIUM&quot; |
| LOW | &quot;LOW&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



