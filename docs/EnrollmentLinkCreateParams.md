

# EnrollmentLinkCreateParams


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**subaccountId** | **UUID** | The subaccount that cards and banks connected through the link join. It must be one of your subaccounts. |  |
|**kind** | [**KindEnum**](#KindEnum) (as [**EnrollmentLinkKind**](EnrollmentLinkKind.md): `kind()`) | &#x60;cardholder&#x60; for a personal link, &#x60;team&#x60; for a team link. A &#x60;bank-setup&#x60; or &#x60;card-and-bank&#x60; link is always &#x60;cardholder&#x60;; with &#x60;team&#x60; it answers &#x60;400&#x60;. |  |
|**customerReferenceId** | **UUID** | Your reference for the link, such as the employee a personal link is for. It must be a UUID, as &#x60;customerReferenceId&#x60; on &#x60;POST /card-subscriptions&#x60; is; any other value answers &#x60;400&#x60;. A session from the link can create card subscriptions only with this reference. On a &#x60;bank-setup&#x60; link, which enrolls no card, it answers &#x60;400&#x60;.  |  [optional] |
|**platformName** | **String** | The platform&#39;s name, shown on the hosted page. Letters, digits, spaces and &#x60;. , &amp; &#39; ’ ( ) - _ + ! # @&#x60; only, with at least one letter or digit; surrounding spaces are trimmed. Default: your account&#39;s name. A name that is a well-known brand, such as a card network or a large bank, answers &#x60;400&#x60; &#x60;LINK_NAME_NOT_ALLOWED&#x60;. Once Astrada has set a brand profile for your account, the hosted pages show its name and ignore this one.  |  [optional] |
|**organizationName** | **String** | The employer&#39;s name, shown on the hosted page. The same characters as &#x60;platformName&#x60;, and the same &#x60;LINK_NAME_NOT_ALLOWED&#x60; refusal. Default: none; the hosted page then names only the platform.  |  [optional] |
|**returnUrl** | **URI** | Where the button on the hosted page&#39;s last screen takes the person: an &#x60;https&#x60; address on a domain name. One with a port, a user name, a password or an IP address is refused. Without a &#x60;returnUrl&#x60; the last screen has no button.  |  [optional] |
|**startingPoint** | [**StartingPointEnum**](#StartingPointEnum) (as [**EnrollmentLinkStartingPoint**](EnrollmentLinkStartingPoint.md): `startingPoint()`) | What the link connects, and where the hosted page starts:  - &#x60;card&#x60;: a person enrolls their own card. - &#x60;bank-setup&#x60;: an admin connects the company&#39;s bank. The page opens on the bank step   and takes no card. The subaccount&#39;s &#x60;enrollmentPolicy.bankEnrollment&#x60; must be &#x60;on&#x60;. - &#x60;card-and-bank&#x60;: an admin connects a company card and its bank. The page asks for the   card&#39;s first digits, connects the bank that issued it, then offers to enroll the card,   which the admin can skip. Card enrollment must not be off, and &#x60;bankEnrollment&#x60; must   be &#x60;on&#x60;.  Any other value answers &#x60;400&#x60;.  |  [optional] |
|**bankCountryCode** | **String** | &#x60;bank-setup&#x60; links only: the country of the company&#39;s bank, as an ISO 3166-1 alpha-3 code. &#x60;USA&#x60; and &#x60;CAN&#x60; work on every account that uses the default bank provider, Plaid. A country Astrada cannot connect for the subaccount answers &#x60;400&#x60; &#x60;BANK_COUNTRY_NOT_AVAILABLE&#x60;. Default: the &#x60;defaultCountryCode&#x60; of the subaccount&#39;s &#x60;bankLinkingPolicy&#x60;, or &#x60;USA&#x60; when it has none. On any other link it answers &#x60;400&#x60;; on a &#x60;card-and-bank&#x60; link the card&#39;s country is the bank&#39;s.  |  [optional] |
|**expiresInHours** | **Integer** | How long the link can start sessions. Default: 168 (7 days) for a personal link, 336 (14 days) for a team link, 72 (3 days) for a &#x60;bank-setup&#x60; or &#x60;card-and-bank&#x60; link.  |  [optional] |
|**maxUses** | **Integer** | Team links only: the session starts the link allows. Default: 50. On a personal link it answers &#x60;400&#x60;.  |  [optional] |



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



