

# EnrollmentMethodsProblem

A `400 Bad Request` body from `POST /enrollment-methods`: a validation problem, or a problem with `errorCode` `card_subscription.card_network_not_supported` when the BIN's card network is not supported. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**status** | **Integer** | The HTTP status code of the response, repeated in the body. |  [optional] |
|**detail** | **String** |  |  |
|**title** | **String** |  |  |
|**errors** | [**List&lt;ValidationProblemItem&gt;**](ValidationProblemItem.md) |  |  [optional] |
|**type** | **String** |  |  |
|**errorCode** | **String** |  |  |



