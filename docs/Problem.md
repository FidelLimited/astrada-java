

# Problem

An error body in the problem details format (`application/problem+json`). Every error response without its own fields uses it. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**type** | **String** |  |  [optional] |
|**instance** | **String** |  |  [optional] |
|**status** | **Integer** | The HTTP status code of the response, repeated in the body. |  [optional] |
|**detail** | **String** |  |  |
|**title** | **String** | A short summary of the status, for example &#x60;Unauthorized&#x60;, &#x60;Forbidden&#x60;, &#x60;Not Found&#x60; or &#x60;Internal Server Error&#x60;. Each response&#39;s example shows its value.  |  |



