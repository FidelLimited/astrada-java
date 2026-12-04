# NetworkBulkEnrollmentsApi

> Deprecated since 3.0: call these through the client's namespaces instead (for example
> `client.subaccounts().list(ListSubaccountsRequest.builder().limit(10).build())`); see the README.

All URIs are relative to *https://api.astrada.co*

| Method | HTTP request | Description |
|------------- | ------------- | -------------|
| [**createNetworkBulkConfirmation**](NetworkBulkEnrollmentsApi.md#createNetworkBulkConfirmation) | **POST** /network-bulk-confirmations | Create network bulk confirmation |
| [**createNetworkBulkEnrollment**](NetworkBulkEnrollmentsApi.md#createNetworkBulkEnrollment) | **POST** /network-bulk-enrollments | Create network bulk enrollment |
| [**getNetworkBulkEnrollment**](NetworkBulkEnrollmentsApi.md#getNetworkBulkEnrollment) | **GET** /network-bulk-enrollments/{networkBulkEnrollmentId} | Retrieve a network bulk enrollment |
| [**getOpenNetworkBulkEnrollment**](NetworkBulkEnrollmentsApi.md#getOpenNetworkBulkEnrollment) | **GET** /network-bulk-enrollments/open | Check for an open network bulk enrollment |


<a id="createNetworkBulkConfirmation"></a>
# **createNetworkBulkConfirmation**
> NetworkBulkConfirmationCreateResult createNetworkBulkConfirmation(networkBulkConfirmationCreateParams, idempotencyKey)

Create network bulk confirmation

Asks Astrada to confirm that a card program can join a network bulk feed. Astrada checks with the issuing bank and the network by hand, then emails the card program admin with the answer. Unlike &#x60;POST /network-bulk-enrollments&#x60;, this is not a kickoff: it does not start outreach to the bank and can never be linked to a feed. A validation failure or an unknown subaccount answers &#x60;400&#x60;, as for the kickoff.  A program has one open confirmation request at a time. A program is the calling account, the &#x60;subaccountId&#x60;, the &#x60;network&#x60; and the &#x60;bin&#x60;. Every stored request is open for 30 days from its &#x60;createdAt&#x60;, as nothing closes a request yet. When the program already has an open request that another request wrote, this request stores nothing and answers &#x60;200&#x60; with that request&#39;s summary (&#x60;alreadyOpen: true&#x60;), whatever new &#x60;requestId&#x60; it sent. No second request reaches Astrada. Two requests for one program sent at the same time store one request between them.  Once a request is 30 days old it stops holding its program: nothing is written to it, and the next request for the program is stored with &#x60;201&#x60; and reaches Astrada again.  The route answers these errors as &#x60;application/problem+json&#x60;, with &#x60;title&#x60; and &#x60;detail&#x60;:  | Status | When | &#x60;detail&#x60; | | --- | --- | --- | | &#x60;400&#x60; | The body does not pass validation. &#x60;errors&#x60; lists each field that failed. | &#x60;Request parameters are invalid&#x60; | | &#x60;400&#x60; | &#x60;subaccountId&#x60; is not a subaccount of the calling account. | &#x60;The subaccount {subaccountId} was not found&#x60; | | &#x60;403&#x60; | The token holds neither &#x60;network-bulk-enrollments:write&#x60; nor &#x60;network-bulk-feeds:write&#x60;. | &#x60;You do not have permission to access the requested resource&#x60; | | &#x60;500&#x60; | The request could not be completed. | &#x60;An unexpected error occurred&#x60; or &#x60;The server encountered an unexpected condition that prevented it from fulfilling the request&#x60; | 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.NetworkBulkEnrollmentsApi;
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
    NetworkBulkEnrollmentsApi api = new NetworkBulkEnrollmentsApi(client);
    NetworkBulkConfirmationCreateParams networkBulkConfirmationCreateParams = new NetworkBulkConfirmationCreateParams();
    String idempotencyKey = null; // optional
    try {
      NetworkBulkConfirmationCreateResult result = api.createNetworkBulkConfirmation(networkBulkConfirmationCreateParams, idempotencyKey);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("createNetworkBulkConfirmation failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **networkBulkConfirmationCreateParams** | [**NetworkBulkConfirmationCreateParams**](NetworkBulkConfirmationCreateParams.md)|  | |
| **idempotencyKey** | **String**| Optional. A unique value you choose for this create, so that sending the request again cannot create a second object. Use a new random UUID for each new create, and send the same key with the same body when you retry it.  For 24 hours after the first request, a request with the same key, method and path from the same account is not run again: it gets the first request&#39;s status and body, with the &#x60;Idempotent-Replayed: true&#x60; header. That includes a &#x60;4xx&#x60; answer, such as a &#x60;400&#x60; for a bad field: fix the body and send it with a new key. A first request that ended in a &#x60;429&#x60; or a &#x60;5xx&#x60; is not stored, so a retry runs the create again.  The same key with a different body answers &#x60;422&#x60; with code &#x60;IDEMPOTENCY_KEY_REUSED&#x60;. A retry that arrives while the first request is still running answers &#x60;409&#x60; with code &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;; send it again after a second or two. After an attempt that got no answer (for example one that timed out), this &#x60;409&#x60; can last up to 60 seconds, until that attempt&#39;s lock on the key runs out.  At most 255 printable ASCII characters, without spaces; any other value answers &#x60;400&#x60; with code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;. The backend SDKs send one on every create that lists this header and retry those creates with the same key. If Astrada cannot check the key, the request answers &#x60;503&#x60; without running; retry it with the same key.  | [optional] |

### Return type

[**NetworkBulkConfirmationCreateResult**](NetworkBulkConfirmationCreateResult.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: application/json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | A stored confirmation request, returned unchanged, in one of two shapes:  - A confirmation with this &#x60;requestId&#x60; already exists: the full confirmation, as your   request wrote it. - The program already has an open request that another request wrote: its summary,   marked &#x60;alreadyOpen: true&#x60;, with the &#x60;requestId&#x60; this request sent. Names, emails,   bank contact, &#x60;binInfo&#x60; and &#x60;grade&#x60; are left out.  Both are plain JSON with no &#x60;_links&#x60;.  |  * Idempotent-Replayed -  <br>  |
| **201** | Resource created. The program had no open request, so this request wrote one. Served as plain JSON rather than HAL, since a confirmation has no GET and so carries no &#x60;_links&#x60;. |  * Idempotent-Replayed -  <br>  |
| **400** | The request failed validation, or the &#x60;Idempotency-Key&#x60; header is not a valid key (code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;).  |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **409** | A request with the same &#x60;Idempotency-Key&#x60; is still running. Nothing was done for this one. Send it again after a second or two.  |  -  |
| **422** | The &#x60;Idempotency-Key&#x60; was already used, within the last 24 hours, for a request with a different body. Nothing was created. Use a new key for a new create.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |
| **503** | Service unavailable. The operation is temporarily disabled or a dependency failed; retry later. |  -  |

<a id="createNetworkBulkEnrollment"></a>
# **createNetworkBulkEnrollment**
> NetworkBulkEnrollmentCreateResult createNetworkBulkEnrollment(networkBulkEnrollmentCreateParams, idempotencyKey)

Create network bulk enrollment

Starts a bulk enrollment kickoff for a whole card program. The request records the company, the card program admin, an optional bank contact and program size, and the admin&#39;s consent, and Astrada&#39;s onboarding team takes it from there with the issuing bank. The Unified Enrollment SDK calls this endpoint when an admin sends the bulk kickoff form (in SDK v1, with &#x60;bulkFlow: \&quot;kickoff\&quot;&#x60;); you can also call it directly.  Nothing is enrolled yet at this point. Once the bank has issued the network reference, register the feed with &#x60;POST /network-bulk-feeds&#x60; and pass this enrollment&#39;s &#x60;id&#x60; as &#x60;networkBulkEnrollmentId&#x60;; the enrollment then moves to &#x60;feed-created&#x60; and links to the feed.  The subaccount must belong to the calling account. The BIN&#39;s bulk eligibility is not re-checked here. A validation failure or an unknown subaccount answers &#x60;400&#x60;.  A program has one open kickoff at a time. A program is the calling account, the &#x60;subaccountId&#x60;, the &#x60;network&#x60; and the first 8 digits of the &#x60;bin&#x60;; a &#x60;bin&#x60; shorter than 8 digits matches only a kickoff with exactly the same digits. A kickoff is open while it is &#x60;requested&#x60; and was created less than 90 days ago, or while it is &#x60;feed-created&#x60; and its feed is live (not &#x60;failed&#x60; or &#x60;deactivated&#x60;, and not deleted), at any age. When the program already has an open kickoff that another request wrote, this request stores no second kickoff and answers &#x60;200&#x60; with that kickoff&#39;s summary (&#x60;alreadyOpen: true&#x60;), whatever new &#x60;requestId&#x60; it sent, or none. Astrada keeps the card admin named in this request with the open kickoff, so its onboarding team knows who else is waiting, and the open kickoff stays the only one they work on. A repeat of the same &#x60;requestId&#x60; is kept once. &#x60;GET /network-bulk-enrollments/open&#x60; answers the same question before the form. Two kickoffs for one program sent at the same time store one kickoff between them.  The 90 days count from the kickoff&#39;s &#x60;createdAt&#x60;. Once a &#x60;requested&#x60; kickoff is 90 days old it stops holding its program: nothing is written to it, it keeps its state and can still be read, and the next kickoff for the program is created with &#x60;201&#x60;. A &#x60;cancelled&#x60; kickoff, or one whose feed failed, was deactivated or was deleted, does not hold its program either.  Requires the &#x60;network-bulk-enrollments:write&#x60; scope. Tokens that only hold &#x60;network-bulk-feeds:write&#x60; are still accepted, so existing integrations keep working. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.NetworkBulkEnrollmentsApi;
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
    NetworkBulkEnrollmentsApi api = new NetworkBulkEnrollmentsApi(client);
    NetworkBulkEnrollmentCreateParams networkBulkEnrollmentCreateParams = new NetworkBulkEnrollmentCreateParams();
    String idempotencyKey = null; // optional
    try {
      NetworkBulkEnrollmentCreateResult result = api.createNetworkBulkEnrollment(networkBulkEnrollmentCreateParams, idempotencyKey);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("createNetworkBulkEnrollment failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **networkBulkEnrollmentCreateParams** | [**NetworkBulkEnrollmentCreateParams**](NetworkBulkEnrollmentCreateParams.md)|  | |
| **idempotencyKey** | **String**| Optional. A unique value you choose for this create, so that sending the request again cannot create a second object. Use a new random UUID for each new create, and send the same key with the same body when you retry it.  For 24 hours after the first request, a request with the same key, method and path from the same account is not run again: it gets the first request&#39;s status and body, with the &#x60;Idempotent-Replayed: true&#x60; header. That includes a &#x60;4xx&#x60; answer, such as a &#x60;400&#x60; for a bad field: fix the body and send it with a new key. A first request that ended in a &#x60;429&#x60; or a &#x60;5xx&#x60; is not stored, so a retry runs the create again.  The same key with a different body answers &#x60;422&#x60; with code &#x60;IDEMPOTENCY_KEY_REUSED&#x60;. A retry that arrives while the first request is still running answers &#x60;409&#x60; with code &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;; send it again after a second or two. After an attempt that got no answer (for example one that timed out), this &#x60;409&#x60; can last up to 60 seconds, until that attempt&#39;s lock on the key runs out.  At most 255 printable ASCII characters, without spaces; any other value answers &#x60;400&#x60; with code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;. The backend SDKs send one on every create that lists this header and retry those creates with the same key. If Astrada cannot check the key, the request answers &#x60;503&#x60; without running; retry it with the same key.  | [optional] |

### Return type

[**NetworkBulkEnrollmentCreateResult**](NetworkBulkEnrollmentCreateResult.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | A stored kickoff, returned unchanged, in one of two shapes:  - An enrollment with this &#x60;requestId&#x60; already exists: the full enrollment, as your   request wrote it. - The program already has an open kickoff that another request wrote: its summary,   marked &#x60;alreadyOpen: true&#x60;, with the &#x60;requestId&#x60; this request sent (&#x60;null&#x60; when it   sent none) and only the &#x60;self&#x60; link. Names, emails, bank contact, &#x60;binInfo&#x60;, consent   and outreach are left out.  |  * Idempotent-Replayed -  <br>  |
| **201** | Resource created. The program had no open kickoff, so this request wrote one. |  * Idempotent-Replayed -  <br>  |
| **400** | The request failed validation, or the &#x60;Idempotency-Key&#x60; header is not a valid key (code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;).  |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **409** | A request with the same &#x60;Idempotency-Key&#x60; is still running. Nothing was done for this one. Send it again after a second or two.  |  -  |
| **422** | The &#x60;Idempotency-Key&#x60; was already used, within the last 24 hours, for a request with a different body. Nothing was created. Use a new key for a new create.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |
| **503** | Service unavailable. The operation is temporarily disabled or a dependency failed; retry later. |  -  |

<a id="getNetworkBulkEnrollment"></a>
# **getNetworkBulkEnrollment**
> NetworkBulkEnrollment getNetworkBulkEnrollment(networkBulkEnrollmentId)

Retrieve a network bulk enrollment

Returns a network bulk enrollment by its identifier. Once a feed has been registered with this enrollment&#39;s id on &#x60;POST /network-bulk-feeds&#x60;, the representation carries &#x60;networkBulkFeedId&#x60; and a &#x60;networkBulkFeed&#x60; link. An enrollment that belongs to another account answers &#x60;404&#x60;.  Requires the &#x60;network-bulk-enrollments:read&#x60; scope. Tokens that only hold &#x60;network-bulk-feeds:read&#x60; are still accepted, so existing integrations keep working. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.NetworkBulkEnrollmentsApi;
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
    NetworkBulkEnrollmentsApi api = new NetworkBulkEnrollmentsApi(client);
    UUID networkBulkEnrollmentId = UUID.fromString("9c1f0c4e-2f0e-4a9c-9a1b-0c1d2e3f4a5b");
    try {
      NetworkBulkEnrollment result = api.getNetworkBulkEnrollment(networkBulkEnrollmentId);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("getNetworkBulkEnrollment failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **networkBulkEnrollmentId** | **UUID**|  | |

### Return type

[**NetworkBulkEnrollment**](NetworkBulkEnrollment.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | Successful operation |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **404** | The requested resource was not found on the server |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

<a id="getOpenNetworkBulkEnrollment"></a>
# **getOpenNetworkBulkEnrollment**
> NetworkBulkEnrollmentOpen getOpenNetworkBulkEnrollment(subaccountId, network, bin)

Check for an open network bulk enrollment

Answers whether a card program already has an open bulk enrollment kickoff, before anyone fills in the kickoff form. The Unified Enrollment SDK calls it while it looks up a card, and shows \&quot;Already under way\&quot; instead of the program screen when the program has one; you can also call it directly.  A program is the calling account, the &#x60;subaccountId&#x60;, the &#x60;network&#x60; and the card&#39;s first 8 digits (&#x60;bin&#x60;). The rule is the one &#x60;POST /network-bulk-enrollments&#x60; uses: a kickoff is open while it is &#x60;requested&#x60; and was created less than 90 days ago, or while it is &#x60;feed-created&#x60; and its feed is live, at any age. The account comes from the token, never from the query.  The answer carries only the open kickoff&#39;s &#x60;enrollmentId&#x60;, &#x60;state&#x60; and &#x60;requestedAt&#x60;. A &#x60;bin&#x60; of more or fewer than 8 digits, a missing or unknown parameter, or an &#x60;accountId&#x60; in the query answers &#x60;400&#x60;.  Requires the &#x60;network-bulk-enrollments:write&#x60; scope, the one the kickoff itself takes. Tokens that only hold &#x60;network-bulk-feeds:write&#x60; are also accepted. A token with only a read scope answers &#x60;403&#x60;. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.NetworkBulkEnrollmentsApi;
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
    NetworkBulkEnrollmentsApi api = new NetworkBulkEnrollmentsApi(client);
    UUID subaccountId = UUID.randomUUID();
    String network = "AMEX";
    String bin = "41111111";
    try {
      NetworkBulkEnrollmentOpen result = api.getOpenNetworkBulkEnrollment(subaccountId, network, bin);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("getOpenNetworkBulkEnrollment failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **subaccountId** | **UUID**| The subaccount of the card program. Must belong to the calling account to find anything. | |
| **network** | **String**| The card&#39;s network. | [enum: AMEX, MASTERCARD, VISA] |
| **bin** | **String**| Exactly the card&#39;s first 8 digits. | |

### Return type

[**NetworkBulkEnrollmentOpen**](NetworkBulkEnrollmentOpen.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | Whether the program has an open kickoff. |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

