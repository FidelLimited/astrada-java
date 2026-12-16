# SubaccountsApi

> Deprecated since 3.0: call these through the client's namespaces instead (for example
> `client.subaccounts().list(ListSubaccountsRequest.builder().limit(10).build())`); see the README.

All URIs are relative to *https://api.astrada.co*

| Method | HTTP request | Description |
|------------- | ------------- | -------------|
| [**createSubaccount**](SubaccountsApi.md#createSubaccount) | **POST** /subaccounts | Create subaccount |
| [**getSubaccount**](SubaccountsApi.md#getSubaccount) | **GET** /subaccounts/{subaccountId} | Retrieve subaccount |
| [**listSubaccounts**](SubaccountsApi.md#listSubaccounts) | **GET** /subaccounts | List subaccounts |
| [**updateSubaccount**](SubaccountsApi.md#updateSubaccount) | **PATCH** /subaccounts/{subaccountId} | Update subaccount configurations |


<a id="createSubaccount"></a>
# **createSubaccount**
> Subaccount createSubaccount(subaccountCreateParams, idempotencyKey)

Create subaccount

Creates a new subaccount, allowing you to set network and regional configurations.  Each network&#39;s &#x60;countries&#x60; can be set to either an array of specific ISO 3166 alpha-3 country codes, or the string &#x60;\&quot;*\&quot;&#x60; to inherit all countries from the parent account&#39;s capabilities for that network.  When using &#x60;\&quot;*\&quot;&#x60;, the subaccount will automatically reflect the parent account&#39;s current country list. If the parent account&#39;s capabilities change, subaccounts configured with &#x60;\&quot;*\&quot;&#x60; will inherit the updated countries.  The single and bulk enrollment configurations are optional. Countries are set per network: each one&#39;s country list is the network&#39;s &#x60;countries&#x60;, limited to the countries the account allows for that way of enrolling. The supported card types for single and bulk enrollment is CONSUMER, while the supported funding card types is DEBIT. If not provided, the block rules for both card types will default to the parent account&#39;s default block rule for that network and enrollment level. A list you send is combined with the account&#39;s defaults, so it can add blocks but never remove one of the account&#39;s defaults. Visa consumer debit and prepaid cards are blocked at the network level regardless of these settings; see &#x60;networkBlockedCards&#x60; on the subaccount.  To set the default rule on the parent account, please reach out to your account manager or support. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.SubaccountsApi;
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
    SubaccountsApi api = new SubaccountsApi(client);
    SubaccountCreateParams subaccountCreateParams = new SubaccountCreateParams();
    String idempotencyKey = null; // optional
    try {
      Subaccount result = api.createSubaccount(subaccountCreateParams, idempotencyKey);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("createSubaccount failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **subaccountCreateParams** | [**SubaccountCreateParams**](SubaccountCreateParams.md)|  | |
| **idempotencyKey** | **String**| Optional. A unique value you choose for this create, so that sending the request again cannot create a second object. Use a new random UUID for each new create, and send the same key with the same body when you retry it.  For 24 hours after the first request, a request with the same key, method and path from the same account is not run again: it gets the first request&#39;s status and body, with the &#x60;Idempotent-Replayed: true&#x60; header. That includes a &#x60;4xx&#x60; answer, such as a &#x60;400&#x60; for a bad field: fix the body and send it with a new key. A first request that ended in a &#x60;429&#x60; or a &#x60;5xx&#x60; is not stored, so a retry runs the create again.  The same key with a different body answers &#x60;422&#x60; with code &#x60;IDEMPOTENCY_KEY_REUSED&#x60;. A retry that arrives while the first request is still running answers &#x60;409&#x60; with code &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;; send it again after a second or two. After an attempt that got no answer (for example one that timed out), this &#x60;409&#x60; can last up to 60 seconds, until that attempt&#39;s lock on the key runs out.  At most 255 printable ASCII characters, without spaces; any other value answers &#x60;400&#x60; with code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;. The backend SDKs send one on every create that lists this header and retry those creates with the same key. If Astrada cannot check the key, the request answers &#x60;503&#x60; without running; retry it with the same key.  | [optional] |

### Return type

[**Subaccount**](Subaccount.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **201** | New subaccount created successfully. The body is the same effective read model &#x60;GET /subaccounts/{subaccountId}&#x60; returns (&#x60;enrollmentPolicy&#x60;, &#x60;bankLinkingPolicy&#x60;, &#x60;plaidEndCustomer&#x60; and &#x60;enforceIssuerCountry&#x60; resolved against the parent account, and &#x60;networkBlockedCards&#x60; resolved from the platform network configuration), not the raw create-time snapshot. Account-level and platform-level settings therefore appear here even though the new subaccount stores no value for them.  |  * Idempotent-Replayed -  <br>  |
| **400** | The request failed validation, or the &#x60;Idempotency-Key&#x60; header is not a valid key (code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;).  |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **409** | A request with the same &#x60;Idempotency-Key&#x60; is still running. Nothing was done for this one. Send it again after a second or two.  |  -  |
| **422** | The &#x60;Idempotency-Key&#x60; was already used, within the last 24 hours, for a request with a different body. Nothing was created. Use a new key for a new create.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |
| **503** | Service unavailable. The operation is temporarily disabled or a dependency failed; retry later. |  -  |

<a id="getSubaccount"></a>
# **getSubaccount**
> Subaccount getSubaccount(subaccountId)

Retrieve subaccount

Returns detailed information about a specific subaccount by its identifier, including configuration details and associated data.  &#x60;_links.team-link&#x60; appears when enrollment links are enabled for the account, the token holds &#x60;card-subscriptions:create&#x60;, &#x60;card-subscriptions:write&#x60; or &#x60;subaccounts:write&#x60;, and the subaccount&#39;s card enrollment is on (its &#x60;enrollmentPolicy.cardEnrollment&#x60; is not &#x60;false&#x60;). It points to &#x60;POST /subaccounts/{subaccountId}/team-link&#x60;, which creates a team link for the subaccount. An enrollment link session&#39;s token never gets it. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.SubaccountsApi;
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
    SubaccountsApi api = new SubaccountsApi(client);
    UUID subaccountId = UUID.fromString("24c4f90d-ab3b-4f6e-8a1d-d251a4fcf34c");
    try {
      Subaccount result = api.getSubaccount(subaccountId);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("getSubaccount failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **subaccountId** | **UUID**|  | |

### Return type

[**Subaccount**](Subaccount.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | Details of the subaccount giving the accountId and subaccountId |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **404** | The requested resource was not found on the server |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

<a id="listSubaccounts"></a>
# **listSubaccounts**
> SubaccountList listSubaccounts(cursor, limit)

List subaccounts

Returns a list of all subaccounts associated with the account.  This endpoint supports [cursor-based pagination](https://docs.astrada.co/reference/pagination). 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.SubaccountsApi;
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
    SubaccountsApi api = new SubaccountsApi(client);
    String cursor = null; // optional
    Integer limit = null; // optional
    try {
      SubaccountList result = api.listSubaccounts(cursor, limit);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("listSubaccounts failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **cursor** | **String**| The cursor to use for pagination. Identifies your place on the list | [optional] |
| **limit** | **Integer**| Maximum number of items to return | [optional] [default to 50] |

### Return type

[**SubaccountList**](SubaccountList.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | Subaccounts list retrieved successfully |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **404** | The requested resource was not found on the server |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

<a id="updateSubaccount"></a>
# **updateSubaccount**
> SubaccountUpdateResult updateSubaccount(subaccountId, subaccountUpdateParams)

Update subaccount configurations

Update a subaccount name and configurations. All updated configurations are validated against the capabilities of the main account to ensure compliance. It is possible to add new networks and/or regions but it is not possible to remove any configurations that were previously set. &#x60;configurations&#x60; replaces the whole object: send every network the subaccount has (a network left out is refused with &#x60;Delete a configuration is not supported.&#x60;), and every block list you want to keep (a block list left out goes back to the account&#39;s default).  Each network&#39;s &#x60;countries&#x60; can be set to either an array of specific ISO 3166 alpha-3 country codes, or the string &#x60;\&quot;*\&quot;&#x60; to inherit all countries from the parent account&#39;s capabilities for that network.  When using &#x60;\&quot;*\&quot;&#x60;, the subaccount will automatically reflect the parent account&#39;s current country list. If the parent account&#39;s capabilities change, subaccounts configured with &#x60;\&quot;*\&quot;&#x60; will inherit the updated countries.  The single and bulk enrollment configurations are optional. Countries are set per network: each one&#39;s country list is the network&#39;s &#x60;countries&#x60;, limited to the countries the account allows for that way of enrolling. The supported card types for single and bulk enrollment is CONSUMER, while the supported funding card types is DEBIT. If not provided, the block rules for both card types will default to the parent account&#39;s default block rule for that network and enrollment level. A list you send is combined with the account&#39;s defaults, so it can add blocks but never remove one of the account&#39;s defaults. Visa consumer debit and prepaid cards are blocked at the network level regardless of these settings; see &#x60;networkBlockedCards&#x60; on the subaccount.  To set the default rule on the parent account, please reach out to your account manager or support. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.SubaccountsApi;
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
    SubaccountsApi api = new SubaccountsApi(client);
    UUID subaccountId = UUID.fromString("24c4f90d-ab3b-4f6e-8a1d-d251a4fcf34c");
    SubaccountUpdateParams subaccountUpdateParams = new SubaccountUpdateParams();
    try {
      SubaccountUpdateResult result = api.updateSubaccount(subaccountId, subaccountUpdateParams);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("updateSubaccount failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **subaccountId** | **UUID**|  | |
| **subaccountUpdateParams** | [**SubaccountUpdateParams**](SubaccountUpdateParams.md)|  | |

### Return type

[**SubaccountUpdateResult**](SubaccountUpdateResult.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | Specified subaccount updated successfully. The body is the same effective read model &#x60;GET /subaccounts/{subaccountId}&#x60; returns (&#x60;enrollmentPolicy&#x60;, &#x60;bankLinkingPolicy&#x60;, &#x60;plaidEndCustomer&#x60; and &#x60;enforceIssuerCountry&#x60; resolved against the parent account, and &#x60;networkBlockedCards&#x60; resolved from the platform network configuration), so it may include account-level and platform-level settings that were not part of the request and that the subaccount stores no value for.  When the request&#39;s &#x60;enrollmentPolicy&#x60; holds keys this endpoint does not accept, the body also carries &#x60;ignoredFields&#x60;, which names each of them. Unknown keys outside &#x60;enrollmentPolicy&#x60; are ignored and not listed.  |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **404** | The requested resource was not found on the server |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

