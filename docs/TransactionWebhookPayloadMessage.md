

# TransactionWebhookPayloadMessage

One message of the transaction, as `transaction.created` and `transaction.updated` carry it in `_embedded.messages`: a subset of the Transaction Message resource plus `superseded`. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**links** | [**SelfLinks**](SelfLinks.md) |  |  |
|**embedded** | [**TransactionWebhookPayloadMessageEmbedded**](TransactionWebhookPayloadMessageEmbedded.md) |  |  [optional] |
|**approvalCode** | **String** | Unique code that authorizes a transaction message, sent by the card issuer/issuer-processor when approving a transaction. &#x60;UNKNOWN&#x60; when the network sent no usable code. Always absent on bank-only messages; no card authorization occurred (its absence, together with the &#x60;bank_&#x60;-prefixed transactionReference, is the marker of a bank-only message). |  |
|**bankData** | [**TransactionMessageBankData**](TransactionMessageBankData.md) |  |  |
|**cardholderBillingAmount** | **BigDecimal** | The amount in the currency of the country of issuance. The transactionAmount and cardholderBillingAmount values may differ in case of international transactions. A decimal amount in the currency&#39;s main unit (for example &#x60;45.00&#x60; USD), not cents. |  |
|**cardholderBillingCurrency** | **String** | The currency of the country of issuance following ISO 4217 alpha-3 format. |  |
|**dateTime** | **String** | The timestamp of the transaction message (e.g. authorization, movement of funds, etc) following ISO 8601 format. The timezone depends on the card network: - **Visa/Amex**: UTC (suffixed with &#x60;Z&#x60;) - **Mastercard**: Local time zone of the merchant/acquirer (no &#x60;Z&#x60; suffix, timezone offset not included)  The presence or absence of the &#x60;Z&#x60; suffix indicates whether the value is UTC or local time.  Some messages carry an end-of-day value rather than the moment they happened: - **Mastercard clearings** (&#x60;FINL_ADVC&#x60;): the settlement date at &#x60;23:59:59&#x60; (no &#x60;Z&#x60;). - **Visa clearings** (&#x60;FINL_ADVC&#x60;): the settlement date at &#x60;23:59:59Z&#x60;. - **Visa refunds** (&#x60;FINL_ADVC&#x60; with a negative &#x60;transactionAmount&#x60;): &#x60;23:59:59Z&#x60; on the UTC day Astrada received them. - **Amex clearings**: the business date at &#x60;23:59:59Z&#x60;.  Visa reversals (&#x60;AUTH_ADVC&#x60; with a negative &#x60;transactionAmount&#x60;) and Visa &#x60;FINL_REQU&#x60; messages carry the time they happened.  For the date of the purchase itself, use the transaction&#39;s &#x60;transactionOccurrenceDate&#x60;.  |  |
|**id** | **UUID** | The unique identifier of this transaction message entity. |  |
|**messageType** | [**MessageTypeEnum**](#MessageTypeEnum) (as [**MessageType**](MessageType.md): `messageType()`) | The type of operation this transaction message represents. [Learn More](https://docs.astrada.co/docs/transaction-message) |  |
|**network** | [**NetworkEnum**](#NetworkEnum) (as [**TransactionNetwork**](TransactionNetwork.md): `network()`) | The rail that processed this payment. &#x60;OPEN_BANKING&#x60; marks a message built from a bank posting whose card network isn&#39;t known (the concrete provider is in &#x60;bankData.provider&#x60;). Not every bank-built message carries it; see [Bank-only transactions](https://docs.astrada.co/docs/bank-linking-webhooks-and-events#bank-only-transactions). |  |
|**result** | [**ResultEnum**](#ResultEnum) (as [**TransactionMessageResult**](TransactionMessageResult.md): `result()`) | The issuer&#39;s decision on whether the transaction message is authorized. |  |
|**superseded** | **Boolean** | True when the message&#39;s amount no longer counts toward the transaction&#39;s settled amounts; its id is then in &#x60;supersededMessageIds&#x60;. |  |
|**traceId** | **String** | The American Express trace identifier for this transaction message. Populated only when &#x60;network&#x60; is &#x60;AMEX&#x60;, where it is the reconciliation handle used to match against Amex settlement data. Amex real-time authorizations are not observed to carry an &#x60;approvalCode&#x60;, so &#x60;traceId&#x60; is the identifier to reconcile on. The value is a numeric string and leading zeros are significant, so treat it as an opaque string and never parse it as a number; its width can vary by Amex feed, so do not assume a fixed length. Null on every other network; Visa and Mastercard authorizations correlate on &#x60;transactionReference&#x60; / &#x60;approvalCode&#x60; instead. Treat null as normal, not as an error. |  |
|**transactionAmount** | **BigDecimal** | The amount of the transaction message in the currency it was charged in. In the case of international transactions, the transactionAmount and cardholderBillingAmount may differ due to being in different currencies. A decimal amount in the currency&#39;s main unit (for example &#x60;45.00&#x60; USD), not cents. |  |
|**transactionCurrency** | **String** | The currency in which the transaction took place following ISO 4217 alpha-3 format. |  |
|**transactionReference** | **String** | Identification of the Transaction that has to be unique for a time period. |  |



## Enum: MessageTypeEnum

| Name | Value |
|---- | -----|
| AUTH_ADVC | &quot;AUTH_ADVC&quot; |
| AUTH_REQU | &quot;AUTH_REQU&quot; |
| FINL_ADVC | &quot;FINL_ADVC&quot; |
| FINL_REQU | &quot;FINL_REQU&quot; |
| CBCK_ADVC | &quot;CBCK_ADVC&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: NetworkEnum

| Name | Value |
|---- | -----|
| VISA | &quot;VISA&quot; |
| MASTERCARD | &quot;MASTERCARD&quot; |
| AMEX | &quot;AMEX&quot; |
| OPEN_BANKING | &quot;OPEN_BANKING&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: ResultEnum

| Name | Value |
|---- | -----|
| APPROVED | &quot;APPROVED&quot; |
| DECLINED | &quot;DECLINED&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



