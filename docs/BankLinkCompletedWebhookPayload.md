

# BankLinkCompletedWebhookPayload

Body of `banklink.completed`, sent once per completed bank link with every bank account found under it.

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**bankLinkId** | **String** | The id of the completed bank link, as given when it was created (not always a UUID). |  |
|**bankAccounts** | [**List&lt;BankLinkCompletedWebhookPayloadBankAccount&gt;**](BankLinkCompletedWebhookPayloadBankAccount.md) |  |  |



