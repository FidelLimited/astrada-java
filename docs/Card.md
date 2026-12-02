

# Card


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**links** | [**CardLinks**](CardLinks.md) |  |  |
|**embedded** | [**CardEmbedded**](CardEmbedded.md) |  |  [optional] |
|**id** | **UUID** | The unique identifier of this card entity. |  |
|**accountId** | **UUID** | The unique identifier of the account related to this entity. |  [optional] |
|**subaccountId** | **UUID** | The unique identifier of the subaccount related to this entity. |  |
|**expiryMonth** | **Integer** | The month the card expires, 1 to 12. A card from a bank sign-in shows 12/2099 until the card is entered by number. When the issuer sends no expiry, Astrada sets a date 24 months after it first received the card. |  |
|**expiryYear** | **Integer** | The year the card expires, in YYYY format. See &#x60;expiryMonth&#x60; for the values that stand in for a missing expiry. |  |
|**first6digits** | **String** | The first 6 digits of the card number (PAN). Nullable for bank-derived cards (created from a bank connection, where the full PAN is never seen); populated when known (e.g. the SDK captured the BIN before pivoting to the bank flow) and attached when the card is later PAN-enrolled (upgrade-in-place keeps the same card id).  |  [optional] |
|**last4digits** | **String** | The last 4 digits of the card number (PAN). |  |
|**network** | [**NetworkEnum**](#NetworkEnum) (as [**Network**](Network.md): `network()`) | The card network that processes payments for this card. &#x60;null&#x60; occurs only on bank-derived cards whose institution cannot reveal the network from bank data, until the card is PAN-enrolled (upgrade-in-place).  |  [optional] |
|**country** | [**CountryEnum**](#CountryEnum) (deprecated: The API takes any value here now; this enum keeps the values the SDK released, until the next major version; read the value as text with getCountryRawValue()) | The country of issuance for this card, as an ISO 3166-1 alpha-3 code. Any valid code can appear, so read this as an open string and accept codes your integration does not know.  |  |
|**createdAt** | **OffsetDateTime** | Date and time when this resource was created, in UTC, following ISO 8601 format. |  |
|**updatedAt** | **OffsetDateTime** | Date and time when this resource was last updated, in UTC, following ISO 8601 format. |  |



## Enum: NetworkEnum

| Name | Value |
|---- | -----|
| VISA | &quot;visa&quot; |
| MASTERCARD | &quot;mastercard&quot; |
| AMEX | &quot;amex&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: CountryEnum

| Name | Value |
|---- | -----|
| USA | &quot;USA&quot; |
| CAN | &quot;CAN&quot; |
| GBR | &quot;GBR&quot; |
| SWE | &quot;SWE&quot; |
| ITA | &quot;ITA&quot; |
| AUS | &quot;AUS&quot; |
| NZL | &quot;NZL&quot; |
| PRT | &quot;PRT&quot; |
| BEL | &quot;BEL&quot; |
| SGP | &quot;SGP&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



