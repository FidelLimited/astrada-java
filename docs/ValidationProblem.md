

# ValidationProblem

A `400 Bad Request` body. `errors`, when present, lists each problem found in the request. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**status** | **Integer** | The HTTP status code of the response, repeated in the body. |  [optional] |
|**detail** | **String** |  |  |
|**title** | **String** | A short summary of the status, &#x60;Bad Request&#x60; on this response. |  |
|**errors** | [**List&lt;ValidationProblemItem&gt;**](ValidationProblemItem.md) |  |  [optional] |



