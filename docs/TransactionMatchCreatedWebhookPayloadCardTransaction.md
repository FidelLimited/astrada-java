

# TransactionMatchCreatedWebhookPayloadCardTransaction


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**id** | **UUID** | The card transaction id. |  |
|**cardId** | **UUID** |  |  |
|**date** | **String** | The card transaction date (YYYY-MM-DD), or an empty string when unknown. |  |
|**amount** | **BigDecimal** | The amount, &#x60;0&#x60; when unknown. |  |
|**currency** | **String** | ISO 4217 alpha-3 currency code, or an empty string when unknown. |  |
|**descriptor** | **String** | The merchant name on the card transaction, or an empty string when unknown. |  |
|**source** | [**SourceEnum**](#SourceEnum) |  |  |



## Enum: SourceEnum

| Name | Value |
|---- | -----|
| CARD | &quot;Card&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



