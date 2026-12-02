

# SubaccountConfigurationVISASingleEnrollment


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**countries** | [**Set&lt;CountriesEnum&gt;**](#Set&lt;CountriesEnum&gt;) (deprecated: The API takes any value here now; this enum keeps the values the SDK released, until the next major version; read the values as text with getCountriesRawValues()) | List of countries supported for Visa single enrollment |  |
|**blockedCardTypes** | [**Set&lt;BlockedCardTypesEnum&gt;**](#Set&lt;BlockedCardTypesEnum&gt;) (as a set of [**CardType**](CardType.md): `blockedCardTypes()`) | Card types blocked for Visa single enrollment. The account&#39;s defaults for this network and enrollment mode are always added, so the stored list can include values that were not sent. |  |
|**blockedFundingCardTypes** | [**Set&lt;BlockedFundingCardTypesEnum&gt;**](#Set&lt;BlockedFundingCardTypesEnum&gt;) (as a set of [**FundingType**](FundingType.md): `blockedFundingCardTypes()`) | Funding card types blocked for Visa single enrollment. The account&#39;s defaults for this network and enrollment mode are always added, so the stored list can include values that were not sent. |  |



## Enum: Set&lt;CountriesEnum&gt;

| Name | Value |
|---- | -----|
| USA | &quot;USA&quot; |
| CAN | &quot;CAN&quot; |
| IRL | &quot;IRL&quot; |
| DEU | &quot;DEU&quot; |
| CZE | &quot;CZE&quot; |
| SWE | &quot;SWE&quot; |
| NLD | &quot;NLD&quot; |
| LTU | &quot;LTU&quot; |
| GBR | &quot;GBR&quot; |
| SVN | &quot;SVN&quot; |
| LUX | &quot;LUX&quot; |
| POL | &quot;POL&quot; |
| SVK | &quot;SVK&quot; |
| HUN | &quot;HUN&quot; |
| ITA | &quot;ITA&quot; |
| ROU | &quot;ROU&quot; |
| FIN | &quot;FIN&quot; |
| DNK | &quot;DNK&quot; |
| MLT | &quot;MLT&quot; |
| LVA | &quot;LVA&quot; |
| GRC | &quot;GRC&quot; |
| AUT | &quot;AUT&quot; |
| HRV | &quot;HRV&quot; |
| CHE | &quot;CHE&quot; |
| NOR | &quot;NOR&quot; |
| ISL | &quot;ISL&quot; |
| FRA | &quot;FRA&quot; |
| ESP | &quot;ESP&quot; |
| ISR | &quot;ISR&quot; |
| SMR | &quot;SMR&quot; |
| VAT | &quot;VAT&quot; |
| AND | &quot;AND&quot; |
| GIB | &quot;GIB&quot; |
| PRT | &quot;PRT&quot; |
| BEL | &quot;BEL&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: Set&lt;BlockedCardTypesEnum&gt;

| Name | Value |
|---- | -----|
| CONSUMER | &quot;CONSUMER&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: Set&lt;BlockedFundingCardTypesEnum&gt;

| Name | Value |
|---- | -----|
| DEBIT | &quot;DEBIT&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



