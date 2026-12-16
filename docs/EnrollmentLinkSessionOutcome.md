

# EnrollmentLinkSessionOutcome

What the hosted page reported when the session completed. A session completes something when it reports at least one id.  The ids are as the page sent them: nothing checks them against the card or bank APIs. The `cardsubscription` webhooks are the source of truth for the cards, and the bank linking webhooks for the bank. When the link has a `customerReferenceId`, a card enrolled by its number carries that reference. A card that came in through a bank connection does not. 

## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**subscriptionIds** | **List&lt;UUID&gt;** | Card subscriptions the page reports it created. |  [optional] |
|**cardIds** | **List&lt;UUID&gt;** | Cards the page reports it enrolled. |  [optional] |
|**bankLinkIds** | **List&lt;String&gt;** | Bank links the page reports it completed. |  [optional] |
|**summary** | **Map&lt;String, Integer&gt;** | Up to 10 counts the page reports. Each name is 1 to 40 letters and digits and starts with a letter.  |  [optional] |



