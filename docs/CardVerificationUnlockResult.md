

# CardVerificationUnlockResult


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**unlocked** | **Boolean** | Always &#x60;true&#x60; on success. |  |
|**cleared** | **Boolean** | &#x60;true&#x60; when the card had failed attempts on record (locked or not) and they were cleared. &#x60;false&#x60; when there was nothing to clear (the idempotent no-op case).  |  |



