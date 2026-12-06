

# BankTransactionDeletedWebhookPayload

Body of `banktransaction.deleted`, sent when a bank transaction announced by `banktransaction.created` is removed.

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**id** | **UUID** | The bank transaction id, as in &#x60;banktransaction.created&#x60;. |  |
|**bankAccountId** | **UUID** | The bank account the transaction belonged to. |  [optional] |
|**deletedAt** | **OffsetDateTime** | When the deletion was sent. |  |
|**reason** | [**ReasonEnum**](#ReasonEnum) (as [**BankTransactionDeletedReason**](BankTransactionDeletedReason.md): `reason()`) |  |  |



## Enum: ReasonEnum

| Name | Value |
|---- | -----|
| PROVIDER_REMOVED | &quot;provider_removed&quot; |
| DUPLICATE_RETIRED | &quot;duplicate_retired&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



