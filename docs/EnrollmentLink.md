

# EnrollmentLink

An enrollment link to the Astrada-hosted page where people enroll their own cards into one subaccount, or an admin connects the company's bank to it. The link's `url` is returned only by the request that creates it. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**links** | [**SelfLinks**](SelfLinks.md) |  |  |
|**id** | **UUID** | The link&#39;s identifier. |  |
|**kind** | [**KindEnum**](#KindEnum) (as [**EnrollmentLinkKind**](EnrollmentLinkKind.md): `kind()`) | - &#x60;cardholder&#x60;: a personal link for one employee. It allows up to 5 session starts and   is used up by the first session that completes something. - &#x60;team&#x60;: a link to share with a team. Every session start counts as a use, up to   &#x60;maxUses&#x60;.  |  |
|**subaccountId** | **UUID** | The subaccount that cards and banks connected through the link join. |  |
|**startingPoint** | [**StartingPointEnum**](#StartingPointEnum) (as [**EnrollmentLinkStartingPoint**](EnrollmentLinkStartingPoint.md): `startingPoint()`) | - &#x60;card&#x60;: a person enrolls their own card. Links made before the field existed read as   &#x60;card&#x60;. - &#x60;bank-setup&#x60;: an admin connects the company&#39;s bank. - &#x60;card-and-bank&#x60;: an admin connects a company card and its bank.  |  |
|**bankCountryCode** | **String** | The bank country given when a &#x60;bank-setup&#x60; link was created. Absent when none was given. |  [optional] |
|**state** | [**StateEnum**](#StateEnum) (as [**EnrollmentLinkState**](EnrollmentLinkState.md): `state()`) | - &#x60;active&#x60;: sessions can start. - &#x60;used&#x60;: a personal link whose session completed something. - &#x60;revoked&#x60;: revoked with &#x60;POST /enrollment-links/{linkId}/revoke&#x60; or by deleting its   subaccount. Team links revoked by the former five-active-link limit on   &#x60;POST /subaccounts/{subaccountId}/team-link&#x60; stay revoked. - &#x60;expired&#x60;: an active link past &#x60;expiresAt&#x60;.  |  |
|**expiresAt** | **OffsetDateTime** | After this time no session starts from the link. |  |
|**maxUses** | **Integer** | 1 on a personal link. On a team link, the session starts it allows. |  |
|**uses** | **Integer** | On a team link, the sessions started so far. On a personal link, 1 once it is used, otherwise 0. |  |
|**starts** | **Integer** | The sessions started from the link so far. |  |
|**customerReferenceId** | **UUID** | The reference given when the link was created. Absent when none was given. |  [optional] |
|**platformName** | **String** | The platform name given when the link was created. Absent when none was given. The hosted page ignores it once the account has a brand profile.  |  [optional] |
|**organizationName** | **String** | The organization name given when the link was created. Absent when none was given. |  [optional] |
|**returnUrl** | **URI** | The return address given when the link was created. Absent when none was given.  |  [optional] |
|**createdBy** | [**EnrollmentLinkCreatedBy**](EnrollmentLinkCreatedBy.md) |  |  |
|**createdAt** | **OffsetDateTime** |  |  |
|**updatedAt** | **OffsetDateTime** |  |  |
|**usedAt** | **OffsetDateTime** | When a personal link was used up. |  [optional] |
|**revokedAt** | **OffsetDateTime** | When the link was revoked. |  [optional] |



## Enum: KindEnum

| Name | Value |
|---- | -----|
| CARDHOLDER | &quot;cardholder&quot; |
| TEAM | &quot;team&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: StartingPointEnum

| Name | Value |
|---- | -----|
| CARD | &quot;card&quot; |
| BANK_SETUP | &quot;bank-setup&quot; |
| CARD_AND_BANK | &quot;card-and-bank&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: StateEnum

| Name | Value |
|---- | -----|
| ACTIVE | &quot;active&quot; |
| USED | &quot;used&quot; |
| REVOKED | &quot;revoked&quot; |
| EXPIRED | &quot;expired&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



