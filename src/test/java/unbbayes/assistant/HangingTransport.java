package unbbayes.assistant;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * A {@link Transport} for tests whose requests never answer (issue #913), as a slow local model
 * that is still thinking: each request waits until it is aborted, then fails as a closed
 * connection would. It records that it was aborted, so a test can check Stop dropped the request
 * and did not only stop waiting for it.
 */
class HangingTransport implements Transport {

	/** Counts down when a request has been sent and is waiting. */
	final CountDownLatch sent = new CountDownLatch(1);
	/** Counts down when the waiting request is aborted. */
	final CountDownLatch aborted = new CountDownLatch(1);
	/** True to ignore aborts, as a transport that can't drop a request. */
	private final boolean ignoreAbort;

	/** @param ignoreAbort true to wait on after an abort, as a transport that can't drop a request */
	HangingTransport(boolean ignoreAbort) {
		this.ignoreAbort = ignoreAbort;
	}

	/** Without an abort, waits for a long time; no test should get here. */
	public Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs)
			throws IOException {
		return send(method, url, headers, body, timeoutMs, (Abort) null);
	}

	@Override
	public Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs,
			Abort abort) throws IOException {
		return hang(abort);
	}

	@Override
	public Response stream(String method, String url, Map<String, String> headers, String body, int timeoutMs,
			Lines lines, Abort abort) throws IOException {
		return hang(abort);
	}

	private Response hang(Abort abort) throws IOException {
		final CountDownLatch closed = new CountDownLatch(1);
		if (abort != null && !ignoreAbort) {
			abort.onAbort(() -> {
				aborted.countDown();
				closed.countDown();
			});
		}
		sent.countDown();
		try {
			closed.await(30, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		throw new IOException("connection closed");
	}
}
