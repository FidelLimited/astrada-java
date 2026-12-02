

# SubaccountEnrollmentPolicy


## Properties

| Name | Type | Description | Notes |
|------------ | ------------- | ------------- | -------------|
|**linkAnotherCard** | **Boolean** | Whether the unified SDK&#39;s success screen offers the \&quot;Link another card\&quot; secondary CTA. Absent / &#x60;null&#x60; &#x3D; not configured: enabled by default (the SDK falls back to the host page&#39;s &#x60;open()&#x60; configuration, then its built-in default: shown).  Resolution (fail-open): subaccount GETs return the **effective** value: &#x60;false&#x60; when either the account or the subaccount stores an explicit &#x60;false&#x60;, &#x60;true&#x60; when either side stores &#x60;true&#x60; and neither stores &#x60;false&#x60;, omitted when neither level sets it. Resolves live on every read (no create-time snapshot), so an account-level &#x60;false&#x60; immediately hides the CTA for every subaccount and clearing it restores stored subaccount values. No account gate on writes: any value is accepted on the subaccount regardless of the account&#39;s value.  |  [optional] |
|**bulkEnrollmentEnabled** | **Boolean** | **Deprecated:** superseded by the &#x60;bulkEnrollment&#x60; tri-state rail (the SDK maps &#x60;true&#x60; to &#x60;suggested&#x60;, &#x60;false&#x60; to &#x60;off&#x60;, and prefers the tri-state when present).  Whether the unified enrollment SDK offers bulk-enrollment steering (BIN eligibility check + bulk feed wizard) for this account/subaccount. &#x60;false&#x60; &#x3D; the SDK skips the eligibility check entirely and opens the card form directly (American Express cards pivot to the bank-linking flow). Absent / &#x60;null&#x60; &#x3D; not configured: the SDK falls back to the host page&#39;s client configuration, then its card-only default (bulk off).  Resolution: plain override-fallback: a subaccount value overrides the account value when set (no master gate). An explicit &#x60;bulkEnrollment&#x60; flag in the SDK&#39;s &#x60;open()&#x60; config wins over this policy in SDK v1. In SDK v2 the server value wins field by field over &#x60;open()&#x60;; the boolean is read only when &#x60;bulkEnrollment&#x60; is absent (&#x60;true&#x60; is &#x60;suggested&#x60;, &#x60;false&#x60; is &#x60;off&#x60;), and a boolean &#x60;bulkEnrollment&#x60; in &#x60;open()&#x60; is itself read as a set of rails (&#x60;true&#x60; is card on, bank &#x60;on&#x60;, bulk &#x60;suggested&#x60;; &#x60;false&#x60; is card on, bank &#x60;amex-only&#x60;, bulk &#x60;off&#x60;).  |  [optional] |
|**cardEnrollment** | **Boolean** | Unified-SDK rail: offer manual card enrollment (PAN entry + 3DS verification). Resolution: live per-field override-fallback (subaccount value if set, else account).  |  [optional] |
|**bankEnrollment** | [**BankEnrollmentEnum**](#BankEnrollmentEnum) (as [**EnrollmentPolicyBankEnrollment**](EnrollmentPolicyBankEnrollment.md): `bankEnrollment()`) | Unified-SDK rail: offer bank linking. &#x60;on&#x60; &#x3D; offered for every network that can link a bank (a route after the card number in SDK v2, a chooser tile in SDK v1); &#x60;amex-only&#x60; &#x3D; reachable only via the American Express card number; &#x60;amex-visa&#x60; &#x3D; the American Express route plus the Visa rule below (an interim mode while a program&#39;s Visa approval is pending; still reachable only through the card number; expected to be retired once approval lands: do not build long-lived integrations on it); &#x60;off&#x60; &#x3D; disabled. Resolution: live per-field override-fallback, except for the two account settings at the end of this description.  Under &#x60;amex-visa&#x60;, &#x60;POST /card-subscriptions&#x60; single-enrolls a Visa card only when its BIN is classified as business: a &#x60;cardCategory&#x60; of &#x60;BUSINESS&#x60;, &#x60;CORPORATE&#x60;, &#x60;FLEET&#x60; or &#x60;PURCHASING&#x60;, or, when &#x60;cardCategory&#x60; is absent or &#x60;UNKNOWN&#x60;, a &#x60;type&#x60; of &#x60;COMMERCIAL&#x60;, &#x60;CORPORATE&#x60; or &#x60;SMALL_BUSINESS&#x60; (the fields &#x60;GET /bin-lookup&#x60; returns). It refuses every other Visa card with &#x60;403&#x60;. Unless another enrollment control refuses the card first, the code is &#x60;card_subscription.subaccount_blocking_card_type&#x60; and the body adds &#x60;reasonCode: card_subscription.bank_enrollment_required&#x60; and &#x60;cardClass&#x60;, the class the rule read (&#x60;CONSUMER&#x60;, &#x60;PREPAID&#x60;, &#x60;GIFT&#x60;, &#x60;SPECIALTY&#x60;, or &#x60;UNCLASSIFIED&#x60; when the BIN has no class). A refused credit card can enroll through bank linking (&#x60;POST /bank-links&#x60;) instead, and the unified SDK sends it there itself; the SDK offers no bank route to a debit or prepaid Visa card. &#x60;POST /enrollment-methods&#x60; with a &#x60;subaccountId&#x60; names this refusal &#x60;bank-enrollment-required&#x60; in &#x60;singleDecision.reason&#x60;. Bulk enrollment is not affected.  Rollout note for &#x60;amex-visa&#x60;: SDK bundles released before this value treat it as &#x60;off&#x60; (lenient parsing turns an unknown rail value into the safest mode), and &#x60;off&#x60; disables bank linking ENTIRELY: a program sitting on &#x60;amex-only&#x60; that is flipped early does not merely miss the new Visa pivot, it loses its existing American Express pivot and Amex cards cannot enroll at all. The SDK deploy must precede flipping any account or subaccount to this value, and rolling the SDK bundle back while accounts still carry &#x60;amex-visa&#x60; re-opens the same hazard in reverse.  Astrada can lock the account&#39;s value: while &#x60;bankEnrollmentLocked&#x60; is &#x60;true&#x60;, the account&#39;s &#x60;bankEnrollment&#x60; applies to every subaccount.  An &#x60;amex-visa&#x60; set on the account applies to every subaccount too, with or without the lock: subaccount reads return &#x60;amex-visa&#x60; whatever the subaccount stores. Stored subaccount values are kept.  |  [optional] |
|**bankEnrollmentLocked** | **Boolean** | Read-only. &#x60;true&#x60; while the account has locked &#x60;bankEnrollment&#x60;, and the account&#39;s &#x60;bankEnrollment&#x60; then applies whatever value the subaccount stores. Absent otherwise. A subaccount accepts no value for it: the lock is set on the account only.  |  [optional] [readonly] |
|**bulkEnrollment** | [**BulkEnrollmentEnum**](#BulkEnrollmentEnum) (as [**EnrollmentPolicyBulkEnrollment**](EnrollmentPolicyBulkEnrollment.md): `bulkEnrollment()`) | Unified-SDK rail: offer network bulk-feed enrollment for bulk-capable programs. &#x60;suggested&#x60; &#x3D; the bulk flow (the kickoff form in SDK v2, a wizard in SDK v1) offered next to a connect-this-card-now option; &#x60;forced&#x60; &#x3D; the bulk flow is the only path for bulk-capable cards; &#x60;off&#x60; &#x3D; no bulk routing (direct card form). Supersedes the deprecated &#x60;bulkEnrollmentEnabled&#x60; boolean; when both are set, the SDK prefers this field. Resolution: live per-field override-fallback.  |  [optional] |



## Enum: BankEnrollmentEnum

| Name | Value |
|---- | -----|
| OFF | &quot;off&quot; |
| AMEX_ONLY | &quot;amex-only&quot; |
| AMEX_VISA | &quot;amex-visa&quot; |
| ON | &quot;on&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



## Enum: BulkEnrollmentEnum

| Name | Value |
|---- | -----|
| OFF | &quot;off&quot; |
| SUGGESTED | &quot;suggested&quot; |
| FORCED | &quot;forced&quot; |
| UNKNOWN_DEFAULT_OPEN_API | &quot;unknown_default_open_api&quot; |



