

# Conflict


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**detail** | **String** |  |  |
|**title** | [**TitleEnum**](#TitleEnum) |  |  [optional] |
|**status** | **Integer** | The HTTP status code of the response, repeated in the body. |  [optional] |
|**currentValue** | **String** | Current value for the property causing the conflict |  [optional] |
|**requestedValue** | **String** | Requested value for the property causing the conflict |  [optional] |



## Enum: TitleEnum

| Name | Value |
|---- | -----|
| CONFLICT | &quot;Conflict&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



