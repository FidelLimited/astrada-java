

# TransactionWebhookPayload

Body of `transaction.created` and `transaction.updated`: the Transaction resource, with `supersededMessageIds` and the `self`, `subaccount` and `messages` links always present. `_embedded` is present when there is something to embed: `messages` when the transaction has messages, and `cardSubscription`, `card` and `cardholder` only for accounts opted in to them. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**links** | **Object** |  |  |
|**embedded** | [**TransactionWebhookPayloadEmbedded**](TransactionWebhookPayloadEmbedded.md) |  |  [optional] |
|**acceptor** | [**TransactionAcceptor**](TransactionAcceptor.md) |  |  |
|**cardId** | **UUID** | The unique identifier of the card related to this entity. Null only for bank-sourced transactions on a bank account with no linked cards (the card-less unified feed); the &#x60;_links.card&#x60; link is omitted in that case. |  |
|**cardholderBillingCurrency** | **String** | The currency of the country of issuance following ISO 4217 alpha-3 format. |  |
|**cardholderBillingHoldAmount** | **BigDecimal** | This amount models the hold on the cardholder account, in the card&#39;s issued currency, that occurs after an authorization and before a financial message. This amount will change as both authorization and financial messages are added to the Transaction in order to reflect the remaining hold amount. A pending refund (an approved credit authorization) reflects its signed amount here as a negative hold while pending, released back to zero once the clearing financial message settles it. A decimal amount in the currency&#39;s main unit (for example &#x60;45.00&#x60; USD), not cents. |  |
|**cardholderBillingSettledAmount** | **BigDecimal** | The settled amount models the bottom line impact to the customer&#39;s bank statement in the card&#39;s issued currency. This amount will change as financial messages are added to the Transaction. A decimal amount in the currency&#39;s main unit (for example &#x60;45.00&#x60; USD), not cents. |  |
|**controlAccountNumber** | **String** | The American Express Basic Control Account number associated with the card, as provided by the Amex real-time authorization (RTA) and General Ledger (GL) feeds. Treat it as an opaque string and keep it exactly as returned: it is numeric today and may contain leading zeros, so never parse it as a number. Present only on American Express transactions where the feed supplies it; absent for all other networks and for transactions ingested before this field was introduced. It is never returned as null or an empty string. This is an account identifier, not a card number. |  [optional] |
|**descriptor** | **String** | The merchant name as the transaction&#39;s messages carry it, unchanged (the first non-empty acceptor name among them). For a bank-only movement it is the bank&#39;s merchant name, or the bank&#39;s description when there is none. |  |
|**id** | **UUID** | The unique identifier of this transaction entity. |  |
|**network** | **String** | The card network that processed this payment, in upper case (unlike &#x60;network&#x60; on a card), one of &#x60;VISA&#x60;, &#x60;MASTERCARD&#x60;, &#x60;AMEX&#x60; or &#x60;OPEN_BANKING&#x60; for a transaction built from a bank posting whose card network isn&#39;t known. |  |
|**networkBulkFeedId** | **UUID** | The network bulk feed that delivered this transaction&#39;s first feed-carrying message (SmartData for Mastercard, VBDS for Visa clearing). Present only on transactions sourced from a network bulk feed; absent otherwise. Transactions delivered before the producers began emitting this field, or never delivered via a bulk feed, omit it entirely. It is never returned as null or an empty string. |  [optional] |
|**subaccountId** | **UUID** | The unique identifier of the subaccount related to this entity. |  |
|**supersededMessageIds** | **List&lt;UUID&gt;** | Message ids from &#x60;_links.messages&#x60; whose financial contribution was superseded during aggregation; typically duplicate deliveries of the same clearing across network feeds, or a provisional bank-sourced settlement replaced by the network clearing. Superseded messages stay listed in &#x60;_links.messages&#x60; for audit but do not count toward the settled amounts, so exclude them when deriving totals from individual messages (or better, use &#x60;transactionSettledAmount&#x60; / &#x60;cardholderBillingSettledAmount&#x60; directly). Always a subset of &#x60;_links.messages&#x60;. Each payload carries the full current set (a snapshot, not a delta). Transactions last updated before this field was introduced report &#x60;[]&#x60; until their next update. |  |
|**status** | [**StatusEnum**](#StatusEnum) (as [**TransactionStatus**](TransactionStatus.md): `status()`) | A semantic understanding of the state of the transaction within the transaction lifecycle. &#x60;VOIDED&#x60; is not final: a clearing can still arrive after a full reversal, and the transaction then moves to &#x60;SETTLED&#x60; at the cleared amount. [Learn More](https://docs.astrada.co/docs/transaction) |  |
|**transactionCurrency** | **String** | The currency in which the transaction took place following ISO 4217 alpha-3 format. |  |
|**transactionHoldAmount** | **BigDecimal** | This amount models the hold on the cardholder account, in the currency the transaction was conducted in, that occurs after an authorization and before a financial message. This amount will change as both authorization and financial messages are added to the Transaction in order to reflect the remaining hold amount. A pending refund (an approved credit authorization) reflects its signed amount here as a negative hold while pending, released back to zero once the clearing financial message settles it. A decimal amount in the currency&#39;s main unit (for example &#x60;45.00&#x60; USD), not cents. |  |
|**transactionOccurrenceDate** | **LocalDate** | The date of the transaction as the card network reports it, following ISO 8601 format (YYYY-MM-DD), with no time or time zone. For Mastercard this is the network&#39;s settlement date, which can be a day after the purchase. |  |
|**transactionSettledAmount** | **BigDecimal** | The settled amount models the bottom line impact to the customer&#39;s bank statement in the currency the transaction was conducted in. This amount will change as financial messages are added to the Transaction. A decimal amount in the currency&#39;s main unit (for example &#x60;45.00&#x60; USD), not cents. |  |
|**transactionType** | [**TransactionTypeEnum**](#TransactionTypeEnum) (as [**TransactionType**](TransactionType.md): `transactionType()`) | The &#x60;transactionType&#x60; of the transaction&#39;s first message (see the transaction message). Absent when that message had none. |  [optional] |
|**createdAt** | **OffsetDateTime** | Date and time when this resource was created, in UTC, following ISO 8601 format. |  |
|**updatedAt** | **OffsetDateTime** | Date and time when this resource was last updated, in UTC, following ISO 8601 format. |  |



## Enum: StatusEnum

| Name | Value |
|---- | -----|
| PENDING | &quot;PENDING&quot; |
| VOIDED | &quot;VOIDED&quot; |
| DECLINED | &quot;DECLINED&quot; |
| SETTLED | &quot;SETTLED&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: TransactionTypeEnum

| Name | Value |
|---- | -----|
| DEBIT_01 | &quot;DEBIT_01&quot; |
| DEBIT_02 | &quot;DEBIT_02&quot; |
| DEBIT_19 | &quot;DEBIT_19&quot; |
| CREDIT_01 | &quot;CREDIT_01&quot; |
| CREDIT_02 | &quot;CREDIT_02&quot; |
| CREDIT_08 | &quot;CREDIT_08&quot; |
| INQUIRY_01 | &quot;INQUIRY_01&quot; |
| TRANSFER_01 | &quot;TRANSFER_01&quot; |
| ADMIN_01 | &quot;ADMIN_01&quot; |
| ADMIN_02 | &quot;ADMIN_02&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



