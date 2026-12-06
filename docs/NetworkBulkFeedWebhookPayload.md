

# NetworkBulkFeedWebhookPayload

Payload delivered when a network bulk feed changes state (`networkbulkfeed.statechanged`). 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**links** | [**SelfLinks**](SelfLinks.md) |  |  |
|**id** | **UUID** | The unique identifier of this network bulk feed entity. |  |
|**subaccountId** | **UUID** | The unique identifier of the subaccount related to this entity. |  |
|**network** | [**NetworkEnum**](#NetworkEnum) (as [**NetworkCode**](NetworkCode.md): `network()`) | The network where the feed belongs. |  |
|**networkReference** | **String** | The identifier associated with the card network&#39;s bulk enrollment feed. Its format depends on the network. For Amex, the Recipient ID in the format &#39;R{RecipientId}&#39;, such as &#39;R123456&#39;, or the 6-digit Amex corporate ID (CID), such as &#39;014640&#39;. For Mastercard, the Delivery ID, such as &#39;G1234567&#39;; its format is not checked. For Visa-VBDS, the RPIC: four numeric parts joined by underscores, &#39;RegionId_ProcessorId_IssuerId_CompanyId&#39;, such as &#39;1_123_45_6789&#39;. For Visa-VCF, the same RPIC &#39;RegionId_ProcessorId_IssuerId_CompanyId&#39;, such as &#39;1_123_45_6789&#39; (the region segment is ignored), or the 3-segment PIC form &#39;ProcessorId_IssuerId_CompanyId&#39;, such as &#39;123_45_6789&#39;. For Visa, a part that is not all digits is refused with &#x60;400&#x60;, naming the part. Spaces around each part and leading zeros are removed before the reference is stored. For more details on our bulk enrollment process, refer to [this guide](https://docs.astrada.co/docs/network-bulk-enrollment).  |  |
|**type** | [**TypeEnum**](#TypeEnum) (as [**NetworkBulkFeedType**](NetworkBulkFeedType.md): `type()`) | The feed&#39;s delivery rail at the time of the transition. &#x60;null&#x60; while a &#x60;VISA&#x60; feed created without a type is still discovering its rail; the &#x60;submitted&#x60; to &#x60;active&#x60; transition carries the rail that confirmed (&#x60;VBDS&#x60; or &#x60;VCF&#x60;). Sent on every delivery since late September 2026; a delivery from before then may not include it, for example when it is resent.  |  [optional] |
|**oldState** | [**OldStateEnum**](#OldStateEnum) (as [**NetworkBulkFeedState**](NetworkBulkFeedState.md): `oldState()`) | The previous state of the network bulk feed. |  |
|**newState** | [**NewStateEnum**](#NewStateEnum) (as [**NetworkBulkFeedState**](NetworkBulkFeedState.md): `newState()`) | The new state of the network bulk feed. |  |
|**errorReason** | **String** | A human-readable reason explaining why the bulk feed failed. Only present when &#x60;newState&#x60; is &#x60;failed&#x60;; absent or &#x60;null&#x60; for all other state transitions.  &gt; **Note**: Currently only applicable to VISA bulk feeds.  |  [optional] |
|**expectedCardCount** | **Integer** | The expected number of cards that will be enrolled under this bulk feed, as provided at creation time. Only present when the feed was created with this field.  |  [optional] |
|**createdAt** | **OffsetDateTime** | Date and time when the resource was created, in UTC, following ISO 8601 format. |  |
|**updatedAt** | **OffsetDateTime** | Date and time when the resource was last updated, in UTC, following ISO 8601 format. |  |



## Enum: NetworkEnum

| Name | Value |
|---- | -----|
| AMEX | &quot;AMEX&quot; |
| MASTERCARD | &quot;MASTERCARD&quot; |
| VISA | &quot;VISA&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: TypeEnum

| Name | Value |
|---- | -----|
| GL | &quot;GL&quot; |
| SMARTDATA | &quot;SMARTDATA&quot; |
| VBDS | &quot;VBDS&quot; |
| VCF | &quot;VCF&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: OldStateEnum

| Name | Value |
|---- | -----|
| SUBMITTED | &quot;submitted&quot; |
| ACTIVE | &quot;active&quot; |
| DEACTIVATED | &quot;deactivated&quot; |
| FAILED | &quot;failed&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: NewStateEnum

| Name | Value |
|---- | -----|
| SUBMITTED | &quot;submitted&quot; |
| ACTIVE | &quot;active&quot; |
| DEACTIVATED | &quot;deactivated&quot; |
| FAILED | &quot;failed&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



