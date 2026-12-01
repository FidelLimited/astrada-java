package co.astrada.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.Test;

/**
 * Which network failures are timeouts (Review Bot on astrada-java#3 and #142): a socket timeout and
 * OkHttp's call timeout are; an interrupted thread or a cancelled call is a connection failure. The
 * real OkHttp exceptions are made against a MockWebServer, so an OkHttp or Okio upgrade that changes
 * their shape fails here instead of quietly changing the class users catch.
 */
class ForIOExceptionTest {
    private static IOException failureOf(OkHttpClient client, Request request) {
        try {
            client.newCall(request).execute().close();
        } catch (IOException e) {
            return e;
        }
        return fail("the call did not fail");
    }

    @Test
    void realOkHttpTimeoutsAreTimeoutsAndAnInterruptIsNot() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            // In call order: call timeout, read timeout, cancel (all late), then the interrupted POST.
            server.enqueue(new MockResponse().setHeadersDelay(3, TimeUnit.SECONDS).setBody("late"));
            server.enqueue(new MockResponse().setHeadersDelay(3, TimeUnit.SECONDS).setBody("late"));
            server.enqueue(new MockResponse().setHeadersDelay(3, TimeUnit.SECONDS).setBody("late"));
            server.enqueue(new MockResponse().setBody("{}"));
            server.start();
            Request get = new Request.Builder().url(server.url("/")).build();

            // OkHttp's call timeout (an InterruptedIOException, not a SocketTimeoutException).
            OkHttpClient callTimeout = new OkHttpClient.Builder().callTimeout(200, TimeUnit.MILLISECONDS).build();
            IOException call = failureOf(callTimeout, get);
            assertTrue(call instanceof InterruptedIOException && !(call instanceof SocketTimeoutException), call.toString());
            assertEquals(AstradaTimeoutException.class, ApiException.forIOException(call).getClass());

            // A read timeout.
            OkHttpClient readTimeout = new OkHttpClient.Builder().readTimeout(200, TimeUnit.MILLISECONDS).build();
            IOException read = failureOf(readTimeout, get);
            assertTrue(read instanceof SocketTimeoutException, read.toString());
            assertEquals(AstradaTimeoutException.class, ApiException.forIOException(read).getClass());

            // A cancelled call (call.cancel() from another thread): an IOException, not a timeout.
            okhttp3.Call cancelled = new OkHttpClient().newCall(get);
            new Thread(() -> {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException ignored) {
                    // the cancel still runs
                }
                cancelled.cancel();
            }).start();
            IOException cancel;
            try {
                cancelled.execute().close();
                cancel = fail("the call was not cancelled");
            } catch (IOException e) {
                cancel = e;
            }
            assertTrue(!(cancel instanceof InterruptedIOException), cancel.toString());
            assertEquals(AstradaConnectionException.class, ApiException.forIOException(cancel).getClass());

            // An interrupted thread: Okio throws InterruptedIOException and keeps the flag set.
            Request post = new Request.Builder().url(server.url("/"))
                    .post(RequestBody.create("{}", MediaType.get("application/json"))).build();
            Thread.currentThread().interrupt();
            try {
                IOException interrupted = failureOf(new OkHttpClient(), post);
                assertTrue(interrupted instanceof InterruptedIOException, interrupted.toString());
                ApiException mapped = ApiException.forIOException(interrupted);
                assertEquals(AstradaConnectionException.class, mapped.getClass());
                assertTrue(Thread.currentThread().isInterrupted(), "the interrupt flag must stay set");
            } finally {
                Thread.interrupted();
            }
        }
    }

    @Test
    void anInterruptDuringARetryWaitIsAConnectionFailureAndKeepsTheFlag() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setHeader("Content-Type", "application/json")
                    .setBody("{\"access_token\":\"token-1\",\"token_type\":\"Bearer\",\"expires_in\":300}"));
            // A 503 with a long Retry-After: the SDK's RetryInterceptor waits before the retry.
            server.enqueue(new MockResponse().setResponseCode(503).setHeader("Retry-After", "30"));
            server.start();
            ApiClient client = Astrada.builder().baseUrl(server.url("/").toString())
                    .credentials("acct-1", "client-1", "secret-1").maxRetries(2).build();
            Thread caller = Thread.currentThread();
            Thread interrupter = new Thread(() -> {
                try {
                    server.takeRequest(5, TimeUnit.SECONDS); // the login
                    server.takeRequest(5, TimeUnit.SECONDS); // the call that got the 503
                    // Wait for the retry wait itself: the caller is TIMED_WAITING with
                    // RetryInterceptor.sleep on its stack. No fixed delay, and no other wait counts.
                    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                    while (!inRetrySleep(caller)) {
                        if (System.nanoTime() > deadline) {
                            return; // the call then fails the test by not being interrupted
                        }
                        Thread.onSpinWait();
                    }
                } catch (InterruptedException ignored) {
                    return;
                }
                caller.interrupt();
            });
            interrupter.start();
            long started = System.nanoTime();
            try {
                client.subaccounts().get(java.util.UUID.randomUUID());
                fail("the call was not interrupted");
            } catch (AstradaException e) {
                assertEquals(AstradaConnectionException.class, e.getClass(), e.toString());
                assertTrue(e.getCause() instanceof InterruptedIOException, String.valueOf(e.getCause()));
                assertTrue(Thread.currentThread().isInterrupted(), "the interrupt flag must stay set");
            } finally {
                Thread.interrupted();
                interrupter.join();
            }
            assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(20), "the retry wait was not cut short");
            assertEquals(2, server.getRequestCount(), "no retry after the interrupt");
        }
    }

    /** Whether {@code thread} is waiting inside {@code RetryInterceptor.sleep}. */
    private static boolean inRetrySleep(Thread thread) {
        if (thread.getState() != Thread.State.TIMED_WAITING) {
            return false;
        }
        for (StackTraceElement frame : thread.getStackTrace()) {
            if (frame.getClassName().equals(co.astrada.client.http.RetryInterceptor.class.getName())
                    && frame.getMethodName().equals("sleep")) {
                return true;
            }
        }
        return false;
    }

    @Test
    void classificationDoesNotReadTheMessage() {
        assertEquals(AstradaTimeoutException.class,
                ApiException.forIOException(new InterruptedIOException("worded differently")).getClass());
        assertEquals(AstradaTimeoutException.class,
                ApiException.forIOException(new SocketTimeoutException(null)).getClass());
        assertEquals(AstradaConnectionException.class, ApiException.forIOException(new IOException("Canceled")).getClass());
        Thread.currentThread().interrupt();
        try {
            assertEquals(AstradaConnectionException.class,
                    ApiException.forIOException(new InterruptedIOException("timeout")).getClass());
        } finally {
            Thread.interrupted();
        }
    }
}
