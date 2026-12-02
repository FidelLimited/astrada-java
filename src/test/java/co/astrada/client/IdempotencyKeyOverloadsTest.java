package co.astrada.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import co.astrada.client.api.EnrollmentLinksApi;
import co.astrada.client.api.NetworkBulkEnrollmentsApi;
import co.astrada.client.api.NetworkBulkFeedsApi;
import co.astrada.client.api.SubaccountsApi;
import co.astrada.client.api.WebhooksApi;
import co.astrada.client.model.EnrollmentLinkCreateParams;
import co.astrada.client.model.EnrollmentLinkCreateResult;
import co.astrada.client.model.NetworkBulkConfirmationCreateParams;
import co.astrada.client.model.NetworkBulkConfirmationCreateResult;
import co.astrada.client.model.NetworkBulkEnrollmentCreateParams;
import co.astrada.client.model.NetworkBulkEnrollmentCreateResult;
import co.astrada.client.model.NetworkBulkFeedCreateParams;
import co.astrada.client.model.NetworkBulkFeeds;
import co.astrada.client.model.Subaccount;
import co.astrada.client.model.SubaccountCreateParams;
import co.astrada.client.model.TeamLink;
import co.astrada.client.model.WebhookCreateParams;
import co.astrada.client.model.WebhookCreateResult;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * The generated API classes keep their 2.x create signatures once a create declares the optional
 * {@code Idempotency-Key} header (api-spec #714): the generator then adds an {@code idempotencyKey}
 * parameter, and the api template adds overloads without it. Every call below is in the form the
 * classes had before the header (listed from main at ee9e603: each public create method of the
 * operations #714 gives the header), so removing the overloads breaks compilation. Hand-written.
 */
@SuppressWarnings("deprecation")
class IdempotencyKeyOverloadsTest {
    private final ApiClient client = new ApiClient().setBasePath("http://localhost:1");

    /** The ...Call overloads build the request without sending it: POST, and no key header. */
    @Test
    void theCallOverloadsBuildARequestWithoutAKey() throws Exception {
        List<okhttp3.Call> calls = Arrays.asList(
                new EnrollmentLinksApi(client).createEnrollmentLinkCall(new EnrollmentLinkCreateParams(), null),
                new EnrollmentLinksApi(client).createTeamLinkCall(UUID.randomUUID(), null),
                new NetworkBulkEnrollmentsApi(client).createNetworkBulkEnrollmentCall(new NetworkBulkEnrollmentCreateParams(), null),
                new NetworkBulkEnrollmentsApi(client).createNetworkBulkConfirmationCall(new NetworkBulkConfirmationCreateParams(), null),
                new NetworkBulkFeedsApi(client).createNetworkBulkFeedCall(new NetworkBulkFeedCreateParams(), null),
                new SubaccountsApi(client).createSubaccountCall(new SubaccountCreateParams(), null),
                new WebhooksApi(client).createWebhookCall(new WebhookCreateParams(), null));
        assertEquals(7, calls.size());
        for (okhttp3.Call call : calls) {
            assertEquals("POST", call.request().method());
            assertNull(call.request().header("Idempotency-Key"), call.request().url().toString());
        }
    }

    /**
     * The plain, ...WithHttpInfo and ...Async forms, with their 2.x return types: compiled, not run
     * (they would send the request).
     */
    @Test
    void thePlainWithHttpInfoAndAsyncFormsCompile() {
        List<Executable> forms = Arrays.asList(
                () -> {
                    EnrollmentLinkCreateResult result = new EnrollmentLinksApi(client).createEnrollmentLink(new EnrollmentLinkCreateParams());
                },
                () -> {
                    ApiResponse<EnrollmentLinkCreateResult> result = new EnrollmentLinksApi(client).createEnrollmentLinkWithHttpInfo(new EnrollmentLinkCreateParams());
                },
                () -> {
                    okhttp3.Call result = new EnrollmentLinksApi(client).createEnrollmentLinkAsync(new EnrollmentLinkCreateParams(), (ApiCallback<EnrollmentLinkCreateResult>) null);
                },
                () -> {
                    TeamLink result = new EnrollmentLinksApi(client).createTeamLink(UUID.randomUUID());
                },
                () -> {
                    ApiResponse<TeamLink> result = new EnrollmentLinksApi(client).createTeamLinkWithHttpInfo(UUID.randomUUID());
                },
                () -> {
                    okhttp3.Call result = new EnrollmentLinksApi(client).createTeamLinkAsync(UUID.randomUUID(), (ApiCallback<TeamLink>) null);
                },
                () -> {
                    NetworkBulkEnrollmentCreateResult result = new NetworkBulkEnrollmentsApi(client).createNetworkBulkEnrollment(new NetworkBulkEnrollmentCreateParams());
                },
                () -> {
                    ApiResponse<NetworkBulkEnrollmentCreateResult> result = new NetworkBulkEnrollmentsApi(client).createNetworkBulkEnrollmentWithHttpInfo(new NetworkBulkEnrollmentCreateParams());
                },
                () -> {
                    okhttp3.Call result = new NetworkBulkEnrollmentsApi(client).createNetworkBulkEnrollmentAsync(new NetworkBulkEnrollmentCreateParams(), (ApiCallback<NetworkBulkEnrollmentCreateResult>) null);
                },
                () -> {
                    NetworkBulkConfirmationCreateResult result = new NetworkBulkEnrollmentsApi(client).createNetworkBulkConfirmation(new NetworkBulkConfirmationCreateParams());
                },
                () -> {
                    ApiResponse<NetworkBulkConfirmationCreateResult> result = new NetworkBulkEnrollmentsApi(client).createNetworkBulkConfirmationWithHttpInfo(new NetworkBulkConfirmationCreateParams());
                },
                () -> {
                    okhttp3.Call result = new NetworkBulkEnrollmentsApi(client).createNetworkBulkConfirmationAsync(new NetworkBulkConfirmationCreateParams(), (ApiCallback<NetworkBulkConfirmationCreateResult>) null);
                },
                () -> {
                    NetworkBulkFeeds result = new NetworkBulkFeedsApi(client).createNetworkBulkFeed(new NetworkBulkFeedCreateParams());
                },
                () -> {
                    ApiResponse<NetworkBulkFeeds> result = new NetworkBulkFeedsApi(client).createNetworkBulkFeedWithHttpInfo(new NetworkBulkFeedCreateParams());
                },
                () -> {
                    okhttp3.Call result = new NetworkBulkFeedsApi(client).createNetworkBulkFeedAsync(new NetworkBulkFeedCreateParams(), (ApiCallback<NetworkBulkFeeds>) null);
                },
                () -> {
                    Subaccount result = new SubaccountsApi(client).createSubaccount(new SubaccountCreateParams());
                },
                () -> {
                    ApiResponse<Subaccount> result = new SubaccountsApi(client).createSubaccountWithHttpInfo(new SubaccountCreateParams());
                },
                () -> {
                    okhttp3.Call result = new SubaccountsApi(client).createSubaccountAsync(new SubaccountCreateParams(), (ApiCallback<Subaccount>) null);
                },
                () -> {
                    WebhookCreateResult result = new WebhooksApi(client).createWebhook(new WebhookCreateParams());
                },
                () -> {
                    ApiResponse<WebhookCreateResult> result = new WebhooksApi(client).createWebhookWithHttpInfo(new WebhookCreateParams());
                },
                () -> {
                    okhttp3.Call result = new WebhooksApi(client).createWebhookAsync(new WebhookCreateParams(), (ApiCallback<WebhookCreateResult>) null);
                });
        // Nothing to assert: the check is that the forms above compile.
    }
}
