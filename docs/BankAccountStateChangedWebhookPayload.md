

# BankAccountStateChangedWebhookPayload

Body of `bankaccount.state_changed`, sent when a bank account's connection state changes.

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**bankAccountId** | **UUID** | The bank account whose state changed. |  |
|**state** | [**StateEnum**](#StateEnum) (as [**BankAccountState**](BankAccountState.md): `state()`) | The new state. |  |
|**previousState** | **String** | The state before the change, as stored on the bank account. |  |
|**reason** | **String** | Why the state changed, such as &#x60;consent_expiring&#x60;. New values may be added. &#x60;null&#x60; when no reason applies. |  |
|**expiresAt** | **OffsetDateTime** | When the bank consent expires, when known; &#x60;null&#x60; otherwise. |  |



## Enum: StateEnum

| Name | Value |
|---- | -----|
| ACTIVE | &quot;active&quot; |
| AUTH_REQUIRED | &quot;auth_required&quot; |
| DISCONNECTED | &quot;disconnected&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



