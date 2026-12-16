# EnrollmentLinksApi

> Deprecated since 3.0: call these through the client's namespaces instead (for example
> `client.subaccounts().list(ListSubaccountsRequest.builder().limit(10).build())`); see the README.

All URIs are relative to *https://api.astrada.co*

| Method | HTTP request | Description |
|------------- | ------------- | -------------|
| [**createEnrollmentLink**](EnrollmentLinksApi.md#createEnrollmentLink) | **POST** /enrollment-links | Create enrollment link |
| [**createTeamLink**](EnrollmentLinksApi.md#createTeamLink) | **POST** /subaccounts/{subaccountId}/team-link | Create team link |
| [**getEnrollmentLink**](EnrollmentLinksApi.md#getEnrollmentLink) | **GET** /enrollment-links/{linkId} | Retrieve enrollment link |
| [**listEnrollmentLinks**](EnrollmentLinksApi.md#listEnrollmentLinks) | **GET** /enrollment-links | List enrollment links |
| [**revokeEnrollmentLink**](EnrollmentLinksApi.md#revokeEnrollmentLink) | **POST** /enrollment-links/{linkId}/revoke | Revoke enrollment link |


<a id="createEnrollmentLink"></a>
# **createEnrollmentLink**
> EnrollmentLinkCreateResult createEnrollmentLink(enrollmentLinkCreateParams, idempotencyKey)

Create enrollment link

Creates an enrollment link for one of your subaccounts. The link opens a page on Astrada&#39;s SDK host where the person who has it enrolls their own cards into that subaccount or, on a &#x60;bank-setup&#x60; or &#x60;card-and-bank&#x60; link, connects the company&#39;s bank to it.  - A personal link (&#x60;kind: cardholder&#x60;) is for one employee. It allows up to 5 session   starts and is used up by the first session that completes something. - A team link (&#x60;kind: team&#x60;) is for sharing. Each session start counts as a use, up to   &#x60;maxUses&#x60;. - A bank setup link (&#x60;startingPoint: bank-setup&#x60;) is a personal link for an admin of the   company. It lasts 3 days unless you set &#x60;expiresInHours&#x60;. - A card and bank link (&#x60;startingPoint: card-and-bank&#x60;) is the same for a company card and   the bank that issued it.  The response&#39;s &#x60;url&#x60; carries the link&#39;s secret after &#x60;#&#x60;. This response is the only one that returns it, and it is sent with &#x60;Cache-Control: no-store&#x60;. Astrada stores only a hash of the secret. In sandbox the &#x60;url&#x60; starts with &#x60;https://sdk.sandbox.astrada.co/unified/v2/enroll.html#&#x60;.  Requires &#x60;subaccounts:write&#x60;.  Refusals carry a &#x60;code&#x60;:  - &#x60;404&#x60; &#x60;SUBACCOUNT_NOT_FOUND&#x60;: &#x60;subaccountId&#x60; is not one of your subaccounts. - &#x60;409&#x60; &#x60;ENROLLMENT_LINKS_NOT_ENABLED&#x60;: enrollment links are not enabled for your   account. - &#x60;409&#x60; &#x60;CARD_ENROLLMENT_OFF&#x60;: a &#x60;card&#x60; or &#x60;card-and-bank&#x60; link, and card enrollment is off   for the subaccount (its &#x60;enrollmentPolicy.cardEnrollment&#x60; is &#x60;false&#x60;), so the link could   not enroll a card. - &#x60;409&#x60; &#x60;BANK_ENROLLMENT_OFF&#x60;: a &#x60;bank-setup&#x60; or &#x60;card-and-bank&#x60; link, and the subaccount&#39;s   &#x60;enrollmentPolicy.bankEnrollment&#x60; is not &#x60;on&#x60;, so the link could not connect a bank. Both checks run before the daily limit is counted, so a refused request does   not use it up. - &#x60;400&#x60; &#x60;LINK_NAME_NOT_ALLOWED&#x60;: &#x60;organizationName&#x60; or &#x60;platformName&#x60; is a   well-known brand name, such as a card network or a large bank, matched ignoring case,   accents and punctuation. Astrada and Plaid are also refused inside a longer name. - &#x60;400&#x60; &#x60;BANK_COUNTRY_NOT_AVAILABLE&#x60;: a &#x60;bank-setup&#x60; link, and Astrada cannot connect   banks in its country for this subaccount. Or a &#x60;card-and-bank&#x60; link, and the subaccount&#39;s   bank provider connects no banks in any country for this subaccount.   A refused request does not count toward the   daily limit. - &#x60;429&#x60; &#x60;RATE_LIMITED&#x60;: your account has created 2,000 links today (UTC), team links   made with &#x60;POST /subaccounts/{subaccountId}/team-link&#x60; included.  A link made before that enrollment was turned off starts no session while it stays off: &#x60;POST /enrollment-link-sessions/preview&#x60; and &#x60;POST /enrollment-link-sessions&#x60; answer the same &#x60;409&#x60;, and no start is counted. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.EnrollmentLinksApi;
import java.math.*;
import java.time.*;
import java.util.*;

@SuppressWarnings("deprecation") // the 2.x API classes; see the README for the 3.0 client
public class Example {
  public static void main(String[] args) {
    ApiClient client = Astrada.builder()
        .environment(Environment.SANDBOX)
        .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
            System.getenv("ASTRADA_CLIENT_SECRET"))
        .build();
    EnrollmentLinksApi api = new EnrollmentLinksApi(client);
    EnrollmentLinkCreateParams enrollmentLinkCreateParams = new EnrollmentLinkCreateParams();
    String idempotencyKey = null; // optional
    try {
      EnrollmentLinkCreateResult result = api.createEnrollmentLink(enrollmentLinkCreateParams, idempotencyKey);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("createEnrollmentLink failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **enrollmentLinkCreateParams** | [**EnrollmentLinkCreateParams**](EnrollmentLinkCreateParams.md)|  | |
| **idempotencyKey** | **String**| Optional. A unique value you choose for this create, so that sending the request again cannot create a second object. Use a new random UUID for each new create, and send the same key with the same body when you retry it.  For 24 hours after the first request, a request with the same key, method and path from the same account is not run again: it gets the first request&#39;s status and body, with the &#x60;Idempotent-Replayed: true&#x60; header. That includes a &#x60;4xx&#x60; answer, such as a &#x60;400&#x60; for a bad field: fix the body and send it with a new key. A first request that ended in a &#x60;429&#x60; or a &#x60;5xx&#x60; is not stored, so a retry runs the create again.  The same key with a different body answers &#x60;422&#x60; with code &#x60;IDEMPOTENCY_KEY_REUSED&#x60;. A retry that arrives while the first request is still running answers &#x60;409&#x60; with code &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;; send it again after a second or two. After an attempt that got no answer (for example one that timed out), this &#x60;409&#x60; can last up to 60 seconds, until that attempt&#39;s lock on the key runs out.  At most 255 printable ASCII characters, without spaces; any other value answers &#x60;400&#x60; with code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;. The backend SDKs send one on every create that lists this header and retry those creates with the same key. If Astrada cannot check the key, the request answers &#x60;503&#x60; without running; retry it with the same key.  | [optional] |

### Return type

[**EnrollmentLinkCreateResult**](EnrollmentLinkCreateResult.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **201** | The link, with its &#x60;url&#x60;. |  * Idempotent-Replayed -  <br>  |
| **400** | The body failed validation, and &#x60;errors&#x60; names the field. Or &#x60;organizationName&#x60; or &#x60;platformName&#x60; is a well-known brand name, with &#x60;code&#x60; &#x60;LINK_NAME_NOT_ALLOWED&#x60;. Or the subaccount&#39;s bank provider cannot serve the link, with &#x60;code&#x60; &#x60;BANK_COUNTRY_NOT_AVAILABLE&#x60;. Or the &#x60;Idempotency-Key&#x60; header is not a valid key, with &#x60;code&#x60; &#x60;IDEMPOTENCY_KEY_INVALID&#x60;.  |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token holds none of the scopes the route accepts, or it is an enrollment link session&#39;s token, which no scope lets manage links. A missing scope answers without a &#x60;code&#x60;. A link session token that holds an accepted scope answers with &#x60;code&#x60; &#x60;LINK_SESSION_FORBIDDEN&#x60;.  |  -  |
| **404** | The subaccount is not one of your account&#39;s subaccounts. Nothing is created.  |  -  |
| **409** | The link was not created, and nothing is stored. &#x60;code&#x60; says why:  - &#x60;ENROLLMENT_LINKS_NOT_ENABLED&#x60;: enrollment links are not enabled for the account.   Astrada enables them per account. - &#x60;CARD_ENROLLMENT_OFF&#x60;: card enrollment is off for the subaccount (its   &#x60;enrollmentPolicy.cardEnrollment&#x60; is &#x60;false&#x60;), so a &#x60;card&#x60; or &#x60;card-and-bank&#x60; link   could not enroll a card. - &#x60;BANK_ENROLLMENT_OFF&#x60;: the subaccount&#39;s &#x60;enrollmentPolicy.bankEnrollment&#x60; is not &#x60;on&#x60;,   so a &#x60;bank-setup&#x60; or &#x60;card-and-bank&#x60; link could not connect a bank. - &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;: a request with the same &#x60;Idempotency-Key&#x60; is still running.   Send it again after a second or two.  |  -  |
| **422** | The &#x60;Idempotency-Key&#x60; was already used, within the last 24 hours, for a request with a different body. Nothing was created. Use a new key for a new create.  |  -  |
| **429** | A rate limit was reached. The operation&#39;s description names its limits. Retry later.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |
| **503** | Service unavailable. The operation is temporarily disabled or a dependency failed; retry later. |  -  |

<a id="createTeamLink"></a>
# **createTeamLink**
> TeamLink createTeamLink(subaccountId, idempotencyKey)

Create team link

Creates a team link for the subaccount: the route for the SDK&#39;s \&quot;Invite your team\&quot; ending, which calls it with the SDK token&#39;s &#x60;card-subscriptions:create&#x60;. A token with &#x60;card-subscriptions:write&#x60; or &#x60;subaccounts:write&#x60; may call it too. No body.  &#x60;_links.team-link&#x60; on &#x60;GET /subaccounts/{subaccountId}&#x60; points here when the route is available to the caller.  The link has the team defaults: it expires after 14 days and allows 50 session starts. The response holds only what the SDK screen shows, and is sent with &#x60;Cache-Control: no-store&#x60;. Every call makes a new link. A new link does not revoke an older one: each link ends at its own expiry, when its session starts are used up, or when it is revoked. Revoke a link you no longer want shared with &#x60;POST /enrollment-links/{linkId}/revoke&#x60;.  Refusals carry a &#x60;code&#x60;:  - &#x60;403&#x60; &#x60;LINK_SESSION_FORBIDDEN&#x60;: the token is an enrollment link session&#39;s. It holds   &#x60;card-subscriptions:write&#x60; too, but cannot make links. - &#x60;404&#x60; &#x60;SUBACCOUNT_NOT_FOUND&#x60;: the subaccount is not one of your account&#39;s. - &#x60;409&#x60; &#x60;ENROLLMENT_LINKS_NOT_ENABLED&#x60;: enrollment links are not enabled for your   account. - &#x60;409&#x60; &#x60;CARD_ENROLLMENT_OFF&#x60;: card enrollment is off for the subaccount (its   &#x60;enrollmentPolicy.cardEnrollment&#x60; is &#x60;false&#x60;). The hosted page offers card enrollment   only, so a link would have nothing to enroll. This check runs before the daily limits   are counted, so a refused request does not use them up. - &#x60;429&#x60; &#x60;RATE_LIMITED&#x60;: 20 links were made here for the subaccount today (UTC), or your   account has created 2,000 links today.  A link made before card enrollment was turned off starts no session while card enrollment stays off: &#x60;POST /enrollment-link-sessions/preview&#x60; and &#x60;POST /enrollment-link-sessions&#x60; answer &#x60;409&#x60; &#x60;CARD_ENROLLMENT_OFF&#x60;, and no start is counted. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.EnrollmentLinksApi;
import java.math.*;
import java.time.*;
import java.util.*;

@SuppressWarnings("deprecation") // the 2.x API classes; see the README for the 3.0 client
public class Example {
  public static void main(String[] args) {
    ApiClient client = Astrada.builder()
        .environment(Environment.SANDBOX)
        .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
            System.getenv("ASTRADA_CLIENT_SECRET"))
        .build();
    EnrollmentLinksApi api = new EnrollmentLinksApi(client);
    UUID subaccountId = UUID.fromString("24c4f90d-ab3b-4f6e-8a1d-d251a4fcf34c");
    String idempotencyKey = null; // optional
    try {
      TeamLink result = api.createTeamLink(subaccountId, idempotencyKey);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("createTeamLink failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **subaccountId** | **UUID**|  | |
| **idempotencyKey** | **String**| Optional. A unique value you choose for this create, so that sending the request again cannot create a second object. Use a new random UUID for each new create, and send the same key with the same body when you retry it.  For 24 hours after the first request, a request with the same key, method and path from the same account is not run again: it gets the first request&#39;s status and body, with the &#x60;Idempotent-Replayed: true&#x60; header. That includes a &#x60;4xx&#x60; answer, such as a &#x60;400&#x60; for a bad field: fix the body and send it with a new key. A first request that ended in a &#x60;429&#x60; or a &#x60;5xx&#x60; is not stored, so a retry runs the create again.  The same key with a different body answers &#x60;422&#x60; with code &#x60;IDEMPOTENCY_KEY_REUSED&#x60;. A retry that arrives while the first request is still running answers &#x60;409&#x60; with code &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;; send it again after a second or two. After an attempt that got no answer (for example one that timed out), this &#x60;409&#x60; can last up to 60 seconds, until that attempt&#39;s lock on the key runs out.  At most 255 printable ASCII characters, without spaces; any other value answers &#x60;400&#x60; with code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;. The backend SDKs send one on every create that lists this header and retry those creates with the same key. If Astrada cannot check the key, the request answers &#x60;503&#x60; without running; retry it with the same key.  | [optional] |

### Return type

[**TeamLink**](TeamLink.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **201** | The team link. |  * Idempotent-Replayed -  <br>  |
| **400** | The request failed validation, or the &#x60;Idempotency-Key&#x60; header is not a valid key (code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;).  |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token holds none of the scopes the route accepts, or it is an enrollment link session&#39;s token, which no scope lets manage links. A missing scope answers without a &#x60;code&#x60;. A link session token that holds an accepted scope answers with &#x60;code&#x60; &#x60;LINK_SESSION_FORBIDDEN&#x60;.  |  -  |
| **404** | The subaccount is not one of your account&#39;s subaccounts. Nothing is created.  |  -  |
| **409** | The link was not created, and nothing is stored. &#x60;code&#x60; says why:  - &#x60;ENROLLMENT_LINKS_NOT_ENABLED&#x60;: enrollment links are not enabled for the account.   Astrada enables them per account. - &#x60;CARD_ENROLLMENT_OFF&#x60;: card enrollment is off for the subaccount (its   &#x60;enrollmentPolicy.cardEnrollment&#x60; is &#x60;false&#x60;), so a &#x60;card&#x60; or &#x60;card-and-bank&#x60; link   could not enroll a card. - &#x60;BANK_ENROLLMENT_OFF&#x60;: the subaccount&#39;s &#x60;enrollmentPolicy.bankEnrollment&#x60; is not &#x60;on&#x60;,   so a &#x60;bank-setup&#x60; or &#x60;card-and-bank&#x60; link could not connect a bank. - &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;: a request with the same &#x60;Idempotency-Key&#x60; is still running.   Send it again after a second or two.  |  -  |
| **422** | The &#x60;Idempotency-Key&#x60; was already used, within the last 24 hours, for a request with a different body. Nothing was created. Use a new key for a new create.  |  -  |
| **429** | A rate limit was reached. The operation&#39;s description names its limits. Retry later.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |
| **503** | Service unavailable. The operation is temporarily disabled or a dependency failed; retry later. |  -  |

<a id="getEnrollmentLink"></a>
# **getEnrollmentLink**
> EnrollmentLinkDetail getEnrollmentLink(linkId)

Retrieve enrollment link

Returns one of your enrollment links with its sessions, oldest first, without its &#x60;url&#x60;. With the &#x60;cardsubscription&#x60; and bank linking webhooks, this is how you see what happened on the hosted page.  Each session&#39;s &#x60;outcome&#x60; holds the ids the hosted page reported. Nothing checks them against the card or bank APIs: the &#x60;cardsubscription&#x60; webhooks are the source of truth for the cards, and the bank linking webhooks for the bank.  Requires &#x60;subaccounts:write&#x60;. A link that is not one of yours answers &#x60;404&#x60; with &#x60;code&#x60; &#x60;ENROLLMENT_LINK_NOT_FOUND&#x60;. A link and its sessions are kept for 90 days after &#x60;expiresAt&#x60;, then answer &#x60;404&#x60;. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.EnrollmentLinksApi;
import java.math.*;
import java.time.*;
import java.util.*;

@SuppressWarnings("deprecation") // the 2.x API classes; see the README for the 3.0 client
public class Example {
  public static void main(String[] args) {
    ApiClient client = Astrada.builder()
        .environment(Environment.SANDBOX)
        .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
            System.getenv("ASTRADA_CLIENT_SECRET"))
        .build();
    EnrollmentLinksApi api = new EnrollmentLinksApi(client);
    UUID linkId = UUID.fromString("1d0a6c52-8f3e-4b7a-9c21-5e4d3b2a1f09");
    try {
      EnrollmentLinkDetail result = api.getEnrollmentLink(linkId);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("getEnrollmentLink failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **linkId** | **UUID**| The enrollment link&#39;s identifier, the &#x60;id&#x60; returned when the link was created. | |

### Return type

[**EnrollmentLinkDetail**](EnrollmentLinkDetail.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | The link and its sessions. |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token holds none of the scopes the route accepts, or it is an enrollment link session&#39;s token, which no scope lets manage links. A missing scope answers without a &#x60;code&#x60;. A link session token that holds an accepted scope answers with &#x60;code&#x60; &#x60;LINK_SESSION_FORBIDDEN&#x60;.  |  -  |
| **404** | No link with this id belongs to your account. Another account&#39;s link answers the same.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

<a id="listEnrollmentLinks"></a>
# **listEnrollmentLinks**
> EnrollmentLinkList listEnrollmentLinks(subaccountId, state, limit, cursor)

List enrollment links

Lists the enrollment links of one of your subaccounts, newest first, without their &#x60;url&#x60;.  A page holds at most &#x60;limit&#x60; links and can hold fewer, even none, while more remain. Keep following &#x60;_links.next&#x60; until a response has no &#x60;_links.next&#x60;. Use its &#x60;href&#x60; as it is: it keeps your &#x60;subaccountId&#x60;, &#x60;state&#x60; and &#x60;limit&#x60;.  A subaccount that has no links, or that is not one of yours, gives an empty list.  Requires &#x60;subaccounts:write&#x60;, so link details such as references and counts never reach a browser SDK token. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.EnrollmentLinksApi;
import java.math.*;
import java.time.*;
import java.util.*;

@SuppressWarnings("deprecation") // the 2.x API classes; see the README for the 3.0 client
public class Example {
  public static void main(String[] args) {
    ApiClient client = Astrada.builder()
        .environment(Environment.SANDBOX)
        .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
            System.getenv("ASTRADA_CLIENT_SECRET"))
        .build();
    EnrollmentLinksApi api = new EnrollmentLinksApi(client);
    UUID subaccountId = UUID.fromString("6f1c2a3b-4d5e-4f60-8a7b-9c0d1e2f3a4b");
    String state = null; // optional
    Integer limit = null; // optional
    String cursor = null; // optional
    try {
      EnrollmentLinkList result = api.listEnrollmentLinks(subaccountId, state, limit, cursor);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("listEnrollmentLinks failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **subaccountId** | **UUID**| The subaccount whose links to list. | |
| **state** | **String**| Only links in this state. &#x60;active&#x60; and &#x60;expired&#x60; are told apart by &#x60;expiresAt&#x60;. | [optional] [enum: active, used, revoked, expired] |
| **limit** | **Integer**| The most links a page holds. | [optional] [default to 50] |
| **cursor** | **String**| Where the page starts, as set in &#x60;_links.next&#x60;. A cursor from another subaccount&#39;s listing, or one that does not decode, answers &#x60;400&#x60; &#x60;INVALID_CURSOR&#x60;.  | [optional] |

### Return type

[**EnrollmentLinkList**](EnrollmentLinkList.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | A page of links. |  -  |
| **400** | A query parameter is not valid, and &#x60;errors&#x60; names it. Or the cursor is not one this listing gave out, with &#x60;code&#x60; &#x60;INVALID_CURSOR&#x60;.  |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token holds none of the scopes the route accepts, or it is an enrollment link session&#39;s token, which no scope lets manage links. A missing scope answers without a &#x60;code&#x60;. A link session token that holds an accepted scope answers with &#x60;code&#x60; &#x60;LINK_SESSION_FORBIDDEN&#x60;.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

<a id="revokeEnrollmentLink"></a>
# **revokeEnrollmentLink**
> EnrollmentLink revokeEnrollmentLink(linkId)

Revoke enrollment link

Revokes one of your enrollment links. No body. An active link, an expired one included, becomes &#x60;revoked&#x60;: no session starts from it again, and its open sessions fail their next token refresh, so their access ends within one access token lifetime (at most 300 seconds). A link that is already used or revoked is returned as it is.  Requires &#x60;subaccounts:write&#x60;. A link that is not one of yours answers &#x60;404&#x60; with &#x60;code&#x60; &#x60;ENROLLMENT_LINK_NOT_FOUND&#x60;. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.EnrollmentLinksApi;
import java.math.*;
import java.time.*;
import java.util.*;

@SuppressWarnings("deprecation") // the 2.x API classes; see the README for the 3.0 client
public class Example {
  public static void main(String[] args) {
    ApiClient client = Astrada.builder()
        .environment(Environment.SANDBOX)
        .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
            System.getenv("ASTRADA_CLIENT_SECRET"))
        .build();
    EnrollmentLinksApi api = new EnrollmentLinksApi(client);
    UUID linkId = UUID.fromString("1d0a6c52-8f3e-4b7a-9c21-5e4d3b2a1f09");
    try {
      EnrollmentLink result = api.revokeEnrollmentLink(linkId);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("revokeEnrollmentLink failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **linkId** | **UUID**| The enrollment link&#39;s identifier, the &#x60;id&#x60; returned when the link was created. | |

### Return type

[**EnrollmentLink**](EnrollmentLink.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | The link as it is now. |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token holds none of the scopes the route accepts, or it is an enrollment link session&#39;s token, which no scope lets manage links. A missing scope answers without a &#x60;code&#x60;. A link session token that holds an accepted scope answers with &#x60;code&#x60; &#x60;LINK_SESSION_FORBIDDEN&#x60;.  |  -  |
| **404** | No link with this id belongs to your account. Another account&#39;s link answers the same.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

