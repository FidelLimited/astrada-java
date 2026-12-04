# WebhooksApi

> Deprecated since 3.0: call these through the client's namespaces instead (for example
> `client.subaccounts().list(ListSubaccountsRequest.builder().limit(10).build())`); see the README.

All URIs are relative to *https://api.astrada.co*

| Method | HTTP request | Description |
|------------- | ------------- | -------------|
| [**createWebhook**](WebhooksApi.md#createWebhook) | **POST** /webhooks | Create webhook |
| [**deleteWebhook**](WebhooksApi.md#deleteWebhook) | **DELETE** /webhooks/{webhookId} | Delete webhook |
| [**getWebhook**](WebhooksApi.md#getWebhook) | **GET** /webhooks/{webhookId} | Retrieve webhook |
| [**listWebhooks**](WebhooksApi.md#listWebhooks) | **GET** /webhooks | List webhooks |
| [**updateWebhook**](WebhooksApi.md#updateWebhook) | **PATCH** /webhooks/{webhookId} | Update webhook |


<a id="createWebhook"></a>
# **createWebhook**
> WebhookCreateResult createWebhook(webhookCreateParams, idempotencyKey)

Create webhook

Registers a new webhook for capturing event notifications.  A &#x60;subaccountId&#x60; that is not one of your subaccounts is refused with &#x60;400&#x60; \&quot;Request parameters are invalid\&quot;, and its &#x60;errors&#x60; list holds \&quot;Given subaccount does not exist\&quot;. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.WebhooksApi;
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
    WebhooksApi api = new WebhooksApi(client);
    WebhookCreateParams webhookCreateParams = new WebhookCreateParams();
    String idempotencyKey = null; // optional
    try {
      WebhookCreateResult result = api.createWebhook(webhookCreateParams, idempotencyKey);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("createWebhook failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **webhookCreateParams** | [**WebhookCreateParams**](WebhookCreateParams.md)|  | |
| **idempotencyKey** | **String**| Optional. A unique value you choose for this create, so that sending the request again cannot create a second object. Use a new random UUID for each new create, and send the same key with the same body when you retry it.  For 24 hours after the first request, a request with the same key, method and path from the same account is not run again: it gets the first request&#39;s status and body, with the &#x60;Idempotent-Replayed: true&#x60; header. That includes a &#x60;4xx&#x60; answer, such as a &#x60;400&#x60; for a bad field: fix the body and send it with a new key. A first request that ended in a &#x60;429&#x60; or a &#x60;5xx&#x60; is not stored, so a retry runs the create again.  The same key with a different body answers &#x60;422&#x60; with code &#x60;IDEMPOTENCY_KEY_REUSED&#x60;. A retry that arrives while the first request is still running answers &#x60;409&#x60; with code &#x60;IDEMPOTENCY_KEY_IN_FLIGHT&#x60;; send it again after a second or two. After an attempt that got no answer (for example one that timed out), this &#x60;409&#x60; can last up to 60 seconds, until that attempt&#39;s lock on the key runs out.  At most 255 printable ASCII characters, without spaces; any other value answers &#x60;400&#x60; with code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;. The backend SDKs send one on every create that lists this header and retry those creates with the same key. If Astrada cannot check the key, the request answers &#x60;503&#x60; without running; retry it with the same key.  | [optional] |

### Return type

[**WebhookCreateResult**](WebhookCreateResult.md)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: application/hal+json, application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **201** | Successful operation |  * Idempotent-Replayed -  <br>  |
| **400** | The request body is invalid, &#x60;subaccountId&#x60; is not one of your subaccounts, or the &#x60;Idempotency-Key&#x60; header is not a valid key (code &#x60;IDEMPOTENCY_KEY_INVALID&#x60;). |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **409** | A request with the same &#x60;Idempotency-Key&#x60; is still running. Nothing was done for this one. Send it again after a second or two.  |  -  |
| **422** | The &#x60;Idempotency-Key&#x60; was already used, within the last 24 hours, for a request with a different body. Nothing was created. Use a new key for a new create.  |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |
| **503** | Service unavailable. The operation is temporarily disabled or a dependency failed; retry later. |  -  |

<a id="deleteWebhook"></a>
# **deleteWebhook**
> deleteWebhook(webhookId)

Delete webhook

Remove a configured webhook by its identifier. Results in the resource being deleted and no longer available.

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.WebhooksApi;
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
    WebhooksApi api = new WebhooksApi(client);
    UUID webhookId = UUID.fromString("3c750084-a60f-478c-ab91-c53567d11fac");
    try {
      api.deleteWebhook(webhookId);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("deleteWebhook failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **webhookId** | **UUID**|  | |

### Return type

null (empty response body)

### Authorization

OAuth2 client credentials; `Astrada.builder().credentials(...)` logs in (see the [README](../README.md#log-in)).

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/problem+json

### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
| **204** | Successful operation |  -  |
| **400** | The server cannot or will not process the request due to something that is perceived to be a client error |  -  |
| **401** | Authentication credentials were either missing or incorrect |  -  |
| **403** | The token lacks a scope the call needs, or the request was refused (for example a card the subaccount does not accept); &#x60;errorCode&#x60; says which. |  -  |
| **404** | The requested resource was not found on the server |  -  |
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

<a id="getWebhook"></a>
# **getWebhook**
> Webhook getWebhook(webhookId)

Retrieve webhook

Returns detailed information about a specific webhook by its identifier, including its configuration and event subscription details.

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.WebhooksApi;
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
    WebhooksApi api = new WebhooksApi(client);
    UUID webhookId = UUID.fromString("3c750084-a60f-478c-ab91-c53567d11fac");
    try {
      Webhook result = api.getWebhook(webhookId);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("getWebhook failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **webhookId** | **UUID**|  | |

### Return type

[**Webhook**](Webhook.md)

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

<a id="listWebhooks"></a>
# **listWebhooks**
> WebhookList listWebhooks(subaccountId, limit, cursor)

List webhooks

Returns all webhooks configured under the account, optionally filtered by subaccount, including details on the events each webhook is subscribed to.  This endpoint supports [cursor-based pagination](https://docs.astrada.co/reference/pagination). 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.WebhooksApi;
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
    WebhooksApi api = new WebhooksApi(client);
    UUID subaccountId = null; // optional
    Integer limit = null; // optional
    String cursor = null; // optional
    try {
      WebhookList result = api.listWebhooks(subaccountId, limit, cursor);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("listWebhooks failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **subaccountId** | **UUID**|  | [optional] |
| **limit** | **Integer**| Maximum number of items to return | [optional] [default to 50] |
| **cursor** | **String**| The cursor to use for pagination. Identifies your place on the list | [optional] |

### Return type

[**WebhookList**](WebhookList.md)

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

<a id="updateWebhook"></a>
# **updateWebhook**
> Webhook updateWebhook(webhookId, webhookUpdateParams)

Update webhook

Updates the configuration of an existing webhook, allowing changes to the event subscriptions or notification URL.  Only &#x60;url&#x60;, &#x60;description&#x60;, &#x60;eventTypes&#x60; and &#x60;enabled&#x60; can be sent. Any other field, &#x60;subaccountId&#x60; included, is refused with &#x60;400&#x60;: a webhook&#39;s subaccount can&#39;t be changed. 

### Example
```java
import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.*;
import co.astrada.client.api.WebhooksApi;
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
    WebhooksApi api = new WebhooksApi(client);
    UUID webhookId = UUID.fromString("3c750084-a60f-478c-ab91-c53567d11fac");
    WebhookUpdateParams webhookUpdateParams = new WebhookUpdateParams();
    try {
      Webhook result = api.updateWebhook(webhookId, webhookUpdateParams);
      System.out.println(result);
    } catch (ApiException e) {
      // getStatus() is the HTTP status (0 if no response arrived); getMessage() has the title,
      // detail and error code from the body.
      System.err.println("updateWebhook failed: " + e.getMessage());
    }
  }
}
```

### Parameters

| Name | Type | Description  | Notes |
|------------- | ------------- | ------------- | -------------|
| **webhookId** | **UUID**|  | |
| **webhookUpdateParams** | [**WebhookUpdateParams**](WebhookUpdateParams.md)|  | |

### Return type

[**Webhook**](Webhook.md)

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
| **500** | The server encountered an unexpected condition that prevented it from fulfilling the request |  -  |

