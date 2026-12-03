# NetworkBulkFeedsApi

> Deprecated since 3.0: call these through the client's namespaces instead (for example
> `client.subaccounts().list(ListSubaccountsRequest.builder().limit(10).build())`); see the README.

All URIs are relative to *https://api.astrada.co*

| Method | HTTP request | Description |
|------------- | ------------- | -------------|
| [**createNetworkBulkFeed**](NetworkBulkFeedsApi.md#createNetworkBulkFeed) | **POST** /network-bulk-feeds | Create network bulk feed |
| [**getNetworkBulkFeed**](NetworkBulkFeedsApi.md#getNetworkBulkFeed) | **GET** /network-bulk-feeds/{networkBulkFeedId} | Retrieve a network bulk feed |
| [**listNetworkBulkFeeds**](NetworkBulkFeedsApi.md#listNetworkBulkFeeds) | **GET** /network-bulk-feeds | List network bulk feed |
| [**updateNetworkBulkFeed**](NetworkBulkFeedsApi.md#updateNetworkBulkFeed) | **PATCH** /network-bulk-feeds/{networkBulkFeedId} | Update a network bulk feed |


<a id="createNetworkBulkFeed"></a>
# **createNetworkBulkFeed**
> NetworkBulkFeeds createNetworkBulkFeed(networkBulkFeedCreateParams, idempotencyKey)

Create network bulk feed

Registers a new feed for network bulk. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.NetworkBulkFeedsApi;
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
    NetworkBulkFeedsApi api = new NetworkBulkFeedsApi(client);
    NetworkBulkFeedCreateParams networkBulkFeedCreateParams = new NetworkBulkFeedCreateParams();
    String idempotencyKey = null; // optional
    try {
      NetworkBulkFeeds result = api.createNetworkBulkFeed(networkBulkFeedCreateParams, idempotencyKey);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("createNetworkBulkFeed failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **networkBulkFeedCreateParams** | [**NetworkBulkFeedCreateParams**](NetworkBulkFeedCreateParams.md)|  | |
| **idempotencyKey** | **String**| Optional. A unique value you choose for this create, so that sending the request again cannot create a second object. Use a new random UUID for each new create, and send the same key with the same body when you retry it.  For 24 hours after the first request, a request with the same key, method and path from the same account is not run again: it gets the first request&#39;s status and body, with the &#x60;Idempotent-Replayed: true&#x60; header. That includes a &#x60;4xx&#x60; answer, such as a &#x60;400&#x60; for a bad field: fix the body and send it with a new key. A first request that ended in a &#x60;429&#x60; or a &#x60;5xx&#x60; is not stored, so a retry runs the create again.  The same key with a different body answers &#x60;422&#x60; with code &#x60;IDEMPOTENCY_KEY_REUSED&#x60;. A retry that arrives while the first request is still running answers &#x60;409&#x60; with code &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;; send it again after a second or two. After an attempt that got no answer (for example one that timed out), this &#x60;409&#x60; can last up to 60 seconds, until that attempt&#39;s lock on the key runs out.  At most 255 printable ASCII characters, without spaces; any other value answers &#x60;400&#x60; with code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;. The backend SDKs send one on every create that lists this header and retry those creates with the same key. If Astrada cannot check the key, the request answers &#x60;503&#x60; without running; retry it with the same key.  | [optional] |

### Return type

[**NetworkBulkFeeds**](NetworkBulkFeeds.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **201** | Resource created |  * Idempotent-Replayed -  <br>  |
| **400** | The request failed validation, or the &#x60;Idempotency-Key&#x60; header is not a valid key (code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;).  |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **409** | The network bulk feed already exists, or a request with the same &#x60;Idempotency-Key&#x60; is still running (code &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;; send it again after a second or two).  |  -  |
| **422** | The &#x60;Idempotency-Key&#x60; was already used, within the last 24 hours, for a request with a different body. Nothing was created. Use a new key for a new create.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |
| **503** | Service unavailable. The operation is temporarily disabled or a dependency failed; retry later. |  -  |

<a id="getNetworkBulkFeed"></a>
# **getNetworkBulkFeed**
> NetworkBulkFeeds getNetworkBulkFeed(networkBulkFeedId)

Retrieve a network bulk feed

Returns detailed information about a specific network bulk feed by its identifier.

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.NetworkBulkFeedsApi;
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
    NetworkBulkFeedsApi api = new NetworkBulkFeedsApi(client);
    UUID networkBulkFeedId = UUID.fromString("eb2ded7e-11fa-46fc-bd3e-f5b1d56fd3b3");
    try {
      NetworkBulkFeeds result = api.getNetworkBulkFeed(networkBulkFeedId);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("getNetworkBulkFeed failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **networkBulkFeedId** | **UUID**|  | |

### Return type

[**NetworkBulkFeeds**](NetworkBulkFeeds.md)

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

<a id="listNetworkBulkFeeds"></a>
# **listNetworkBulkFeeds**
> NetworkBulkFeedList listNetworkBulkFeeds(networkReference, subaccountId, limit, offset)

List network bulk feed

Returns all network bulk feeds under the account.  By default, &#x60;GET /network-bulk-feeds&#x60; returns network bulk feeds ordered by the latest &#x60;createdAt&#x60;.  This endpoint supports [offset-based pagination](https://docs.astrada.co/reference/pagination). 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.NetworkBulkFeedsApi;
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
    NetworkBulkFeedsApi api = new NetworkBulkFeedsApi(client);
    String networkReference = null; // optional
    UUID subaccountId = null; // optional
    Integer limit = null; // optional
    Integer offset = null; // optional
    try {
      NetworkBulkFeedList result = api.listNetworkBulkFeeds(networkReference, subaccountId, limit, offset);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("listNetworkBulkFeeds failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **networkReference** | **String**| Filters the returned feeds to an exact match on the feed&#39;s network reference. The network reference format depends on the card network (see the schema below).  | [optional] |
| **subaccountId** | **UUID**|  | [optional] |
| **limit** | **Integer**| Maximum number of items to return | [optional] [default to 50] |
| **offset** | **Integer**| The offset to use for pagination. Identifies the position of the first item returned in the collection | [optional] [default to 0] |

### Return type

[**NetworkBulkFeedList**](NetworkBulkFeedList.md)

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
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

<a id="updateNetworkBulkFeed"></a>
# **updateNetworkBulkFeed**
> NetworkBulkFeeds updateNetworkBulkFeed(networkBulkFeedId, networkBulkFeedUpdateParams)

Update a network bulk feed

Updates a network bulk feed. Supports setting &#x60;transactionStartDate&#x60; (currently for &#x60;SMARTDATA&#x60; feeds only; other feed types are rejected with a 422) and &#x60;expectedCardCount&#x60;. At least one field must be provided; &#x60;transactionStartDate&#x60; cannot be unset (&#x60;null&#x60; is rejected).  Setting &#x60;transactionStartDate&#x60; widens the feed&#39;s ingestion window: transactions posted on or after the date are ingested for the feed&#39;s deliveries, replacing the default 15-day window. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.NetworkBulkFeedsApi;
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
    NetworkBulkFeedsApi api = new NetworkBulkFeedsApi(client);
    UUID networkBulkFeedId = UUID.fromString("eb2ded7e-11fa-46fc-bd3e-f5b1d56fd3b3");
    NetworkBulkFeedUpdateParams networkBulkFeedUpdateParams = new NetworkBulkFeedUpdateParams();
    try {
      NetworkBulkFeeds result = api.updateNetworkBulkFeed(networkBulkFeedId, networkBulkFeedUpdateParams);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("updateNetworkBulkFeed failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **networkBulkFeedId** | **UUID**|  | |
| **networkBulkFeedUpdateParams** | [**NetworkBulkFeedUpdateParams**](NetworkBulkFeedUpdateParams.md)|  | |

### Return type

[**NetworkBulkFeeds**](NetworkBulkFeeds.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **200** | Successful operation |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **404** | The requested resource was not found on the server |  -  |
| **422** | The request is well formatted but it fails some business logic validation |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

