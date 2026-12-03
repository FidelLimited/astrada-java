

# IdempotencyProblem

An `Idempotency-Key` error. `code` says which:  - `IDEMPOTENCY_KEY_IN_FLIGHT` (`409`): a request with this key is still running. Send the   same request again after a second or two; once the first one finishes, you get its   response. - `IDEMPOTENCY_KEY_INVALID` (`400`): the header is empty, longer than 255 characters, or   holds a space or a character outside printable ASCII. Nothing was run. - `IDEMPOTENCY_KEY_REUSED` (`422`): this key was already used, within the last 24 hours,   for a request with a different body. Nothing was created. Use a new key for a new create. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**title** | **String** |  |  |
|**detail** | **String** |  |  |
|**status** | **Integer** | The HTTP status code of the response, repeated in the body. |  [optional] |
|**code** | [**CodeEnum**](#CodeEnum) (as [**IdempotencyProblemCode**](IdempotencyProblemCode.md): `code()`) |  |  |



## Enum: CodeEnum

| Name | Value |
|---- | -----|
| IDEMPOTENCY_KEY_INVALID | &quot;IDEMPOTENCY_KEY_INVALID&quot; |
| IDEMPOTENCY_KEY_IN_FLIGHT | &quot;IDEMPOTENCY_KEY_IN_FLIGHT&quot; |
| IDEMPOTENCY_KEY_REUSED | &quot;IDEMPOTENCY_KEY_REUSED&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



