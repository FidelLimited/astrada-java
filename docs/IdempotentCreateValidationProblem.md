

# IdempotentCreateValidationProblem

A `400 Bad Request` body from a create that takes an `Idempotency-Key`. `errors`, when present, lists each problem found in the request. `code` `IDEMPOTENCY_KEY_INVALID` means the `Idempotency-Key` header is not a valid key, and nothing was run. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**status** | **Integer** | The HTTP status code of the response, repeated in the body. |  [optional] |
|**detail** | **String** |  |  |
|**title** | **String** | A short summary of the status, &#x60;Bad Request&#x60; on this response. |  |
|**code** | [**CodeEnum**](#CodeEnum) |  |  [optional] |
|**errors** | [**List&lt;ValidationProblemItem&gt;**](ValidationProblemItem.md) |  |  [optional] |



## Enum: CodeEnum

| Name | Value |
|---- | -----|
| IDEMPOTENCY_KEY_INVALID | &quot;IDEMPOTENCY_KEY_INVALID&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



