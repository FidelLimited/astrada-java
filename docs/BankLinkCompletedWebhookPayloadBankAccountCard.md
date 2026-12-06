

# BankLinkCompletedWebhookPayloadBankAccountCard


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**id** | **UUID** | The new card&#39;s id. |  |
|**subscriptionId** | **UUID** | The new card&#39;s subscription. |  |
|**last4digits** | **String** |  |  |
|**network** | **String** | The card network, such as &#x60;amex&#x60;. |  |
|**enrollmentType** | [**EnrollmentTypeEnum**](#EnrollmentTypeEnum) |  |  |



## Enum: EnrollmentTypeEnum

| Name | Value |
|---- | -----|
| BANK_FEED | &quot;bank-feed&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



