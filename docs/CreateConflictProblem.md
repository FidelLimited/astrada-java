

# CreateConflictProblem

A `409` from a create that takes an `Idempotency-Key`. Without `code`, the object already exists, and `currentValue` (when present) is its id. With `code` `IDEMPOTENCY_KEY_IN_FLIGHT`, a request with the same `Idempotency-Key` is still running; send it again after a second or two. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**title** | [**TitleEnum**](#TitleEnum) |  |  [optional] |
|**detail** | **String** |  |  |
|**currentValue** | **String** | The id of the object that already exists. |  [optional] |
|**code** | [**CodeEnum**](#CodeEnum) |  |  [optional] |



## Enum: TitleEnum

| Name | Value |
|---- | -----|
| CONFLICT | &quot;Conflict&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: CodeEnum

| Name | Value |
|---- | -----|
| IDEMPOTENCY_KEY_IN_FLIGHT | &quot;IDEMPOTENCY_KEY_IN_FLIGHT&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



