

# BankLinkCompletedWebhookPayloadBankAccount


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**id** | **UUID** | The bank account id. |  |
|**name** | **String** | The account name from the bank. |  |
|**mask** | **String** | The last digits of the account number; for a &#x60;credit&#x60; account, the card&#39;s last 4. |  |
|**type** | **String** | The normalized account type, such as &#x60;credit&#x60;. |  |
|**cardIds** | **List&lt;UUID&gt;** | Every card linked to the account at completion. Empty when there is none. |  |
|**cards** | [**List&lt;BankLinkCompletedWebhookPayloadBankAccountCard&gt;**](BankLinkCompletedWebhookPayloadBankAccountCard.md) | The &#x60;bank-feed&#x60; cards created from the account at completion. Absent when none was created. |  [optional] |



