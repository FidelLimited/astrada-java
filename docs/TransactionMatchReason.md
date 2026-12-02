

# TransactionMatchReason

One scoring factor of a match and what it added to the score. `cardValue` and `bankValue` are the values compared, from the card transaction and from the bank transaction.

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**type** | [**TypeEnum**](#TypeEnum) (as [**TransactionMatchReasonType**](TransactionMatchReasonType.md): `type()`) | The matching factor type. |  [optional] |
|**score** | **BigDecimal** | The individual score for this factor. |  [optional] |
|**cardValue** | **Object** | A number for &#x60;Amount&#x60; and &#x60;PreAuth&#x60; (the absolute amount), a string for &#x60;Date&#x60;, &#x60;Merchant&#x60; and &#x60;ReferenceId&#x60;; null when that side had no value. |  [optional] |
|**bankValue** | **Object** | A number for &#x60;Amount&#x60; and &#x60;PreAuth&#x60; (the absolute amount), a string for &#x60;Date&#x60;, &#x60;Merchant&#x60; and &#x60;ReferenceId&#x60;; null when that side had no value. |  [optional] |
|**diff** | **BigDecimal** | The numeric difference between the card and bank values. |  [optional] |
|**message** | **String** | Human-readable explanation of the score for this factor. |  [optional] |



## Enum: TypeEnum

| Name | Value |
|---- | -----|
| AMOUNT | &quot;Amount&quot; |
| DATE | &quot;Date&quot; |
| MERCHANT | &quot;Merchant&quot; |
| REFERENCE_ID | &quot;ReferenceId&quot; |
| PRE_AUTH | &quot;PreAuth&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



