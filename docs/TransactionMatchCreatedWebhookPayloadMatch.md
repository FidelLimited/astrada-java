

# TransactionMatchCreatedWebhookPayloadMatch


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**id** | **UUID** | The bank transaction id, as in &#x60;banktransaction.created&#x60;. |  |
|**bankAccountId** | **UUID** |  |  |
|**bankAccountName** | **String** |  |  |
|**date** | **LocalDate** |  |  |
|**amount** | **BigDecimal** |  |  |
|**currency** | **String** |  |  |
|**source** | [**SourceEnum**](#SourceEnum) (as [**TransactionMatchSource**](TransactionMatchSource.md): `source()`) | The bank data provider the transaction came from. |  |
|**description** | **String** | The bank&#39;s description, or an empty string. |  |



## Enum: SourceEnum

| Name | Value |
|---- | -----|
| PLAID | &quot;Plaid&quot; |
| UPLOAD | &quot;Upload&quot; |
| MASTERCARD_US | &quot;MastercardUs&quot; |
| MASTERCARD_EU | &quot;MastercardEu&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



