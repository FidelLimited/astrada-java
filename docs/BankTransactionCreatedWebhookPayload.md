

# BankTransactionCreatedWebhookPayload

Body of `banktransaction.created`, sent when a posted bank transaction is synced from a linked account.

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**id** | **UUID** | The bank transaction id, the join key across the bank-data events and &#x60;GET /bank-transactions/{subaccountId}/{id}&#x60;. |  |
|**bankAccountId** | **UUID** | The bank account the transaction belongs to. |  [optional] |
|**bankAccountName** | **String** | The bank account&#39;s name, or &#x60;null&#x60;. |  |
|**date** | **LocalDate** | The booking date (YYYY-MM-DD). |  |
|**amount** | **BigDecimal** | The amount, always positive. The direction is in &#x60;transactionType&#x60;. |  |
|**currency** | **String** | ISO 4217 alpha-3 currency code. |  |
|**description** | **String** | The bank&#39;s description of the transaction. |  |
|**merchantName** | **String** |  |  |
|**category** | **String** | The primary category, or &#x60;null&#x60;. |  |
|**pending** | **Boolean** | Always &#x60;false&#x60;; pending bank transactions are not sent. |  |
|**transactionType** | [**TransactionTypeEnum**](#TransactionTypeEnum) (as [**BankTransactionType**](BankTransactionType.md): `transactionType()`) |  |  |



## Enum: TransactionTypeEnum

| Name | Value |
|---- | -----|
| DEBIT | &quot;debit&quot; |
| CREDIT | &quot;credit&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



