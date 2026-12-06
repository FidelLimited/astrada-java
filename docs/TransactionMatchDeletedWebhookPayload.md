

# TransactionMatchDeletedWebhookPayload

Body of `transaction.match.deleted`, sent when a match announced by `transaction.match.created` is removed.

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**matchId** | **UUID** |  |  |
|**bankTransactionId** | **UUID** |  |  |
|**cardTransactionId** | **UUID** |  |  |
|**reason** | [**ReasonEnum**](#ReasonEnum) (as [**TransactionMatchDeletedReason**](TransactionMatchDeletedReason.md): `reason()`) |  |  |



## Enum: ReasonEnum

| Name | Value |
|---- | -----|
| BANK_TRANSACTION_RETIRED | &quot;bank_transaction_retired&quot; |
| REMATCH_SUPERSEDED | &quot;rematch_superseded&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



