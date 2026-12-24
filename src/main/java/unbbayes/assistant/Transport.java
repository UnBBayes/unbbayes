package unbbayes.assistant;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * How the assistant talks HTTP (issue #488). The default uses {@link HttpURLConnection} (the
 * core is Java 8); tests pass a fake, so no test needs the network.
 */
public interface Transport {

	/** An HTTP response: the status and the body as text. */
	final class Response {
		private final int status;
		private final String body;

		public Response(int status, String body) {
			this.status = status;
			this.body = body;
		}

		public int getStatus() {
			return status;
		}

		public String getBody() {
			return body;
		}
	}

	/**
	 * A server answered a request that has a body with a redirect the transport does not follow
	 * (issue #2940): the body is the user's conversation and network, and the user chose the first
	 * address, not this one. Nothing was sent to {@link #getTarget()}.
	 */
	final class RedirectException extends IOException {
		private static final long serialVersionUID = 1L;
		private final String target;

		/** @param target where the server pointed: scheme, host and port, without the path */
		public RedirectException(String target) {
			super("redirected to " + target + "; nothing was sent there");
			this.target = target;
		}

		/** The address the server pointed to, as scheme, host and port, without the path. */
		public String getTarget() {
			return target;
		}
	}

	/**
	 * Sends a request.
	 *
	 * @param method    GET or POST
	 * @param url       the URL
	 * @param headers   extra headers (e.g. Authorization); may be empty
	 * @param body      the JSON body for POST; null for GET
	 * @param timeoutMs connect and read time limit
	 * @throws IOException if there is no answer (refused, timed out)
	 */
	Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs)
			throws IOException;

	/** Receives a streamed response's lines (issue #723). */
	interface Lines {
		/**
		 * One line of the body, without its line break.
		 *
		 * @throws IOException to stop reading; the connection is closed and the exception thrown
		 *                     on from {@link Transport#stream}
		 */
		void line(String line) throws IOException;
	}

	/**
	 * Sends a request whose answer may be streamed as server-sent events (issue #723). If the
	 * answer is {@code text/event-stream}, or Ollama's {@code application/x-ndjson} (#3154), and
	 * not an error, its lines go to {@code lines} as they arrive and the response's body is null. Otherwise, the body is read whole, as by
	 * {@link #send}. This default does not stream: it calls {@link #send}, so test transports
	 * that only implement {@code send} keep working.
	 */
	default Response stream(String method, String url, Map<String, String> headers, String body, int timeoutMs,
			Lines lines) throws IOException {
		return send(method, url, headers, body, timeoutMs);
	}

	/**
	 * Lets another thread drop a request in progress (issue #913): Stop in the assistant calls
	 * {@link #abort()} while the request's own thread waits for the answer. A transport that can
	 * drop a request registers how with {@link #onAbort}; one that can't ignores it, and the caller
	 * stops waiting anyway.
	 */
	final class Abort {
		private Runnable action;
		private boolean aborted;

		/**
		 * Sets what {@link #abort()} does, such as closing the connection. If the request was
		 * already aborted, runs it at once.
		 */
		public void onAbort(Runnable action) {
			boolean now;
			synchronized (this) {
				this.action = action;
				now = aborted;
			}
			if (now && action != null) {
				action.run();
			}
		}

		/** Drops the request: runs the registered action once; later calls do nothing. */
		public void abort() {
			Runnable run;
			synchronized (this) {
				if (aborted) {
					return;
				}
				aborted = true;
				run = action;
			}
			if (run != null) {
				run.run();
			}
		}

		/** True once {@link #abort()} was called. */
		public synchronized boolean isAborted() {
			return aborted;
		}
	}

	/**
	 * Sends a request that {@code abort} can drop from another thread (issue #913). This default
	 * can't drop it and calls {@link #send}.
	 *
	 * @param abort drops the request when aborted; may be null
	 */
	default Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs,
			Abort abort) throws IOException {
		return send(method, url, headers, body, timeoutMs);
	}

	/**
	 * Streams a request, as {@link #stream(String, String, Map, String, int, Lines)}, that
	 * {@code abort} can drop from another thread (issue #913). This default can't drop it.
	 *
	 * @param abort drops the request when aborted; may be null
	 */
	default Response stream(String method, String url, Map<String, String> headers, String body, int timeoutMs,
			Lines lines, Abort abort) throws IOException {
		return stream(method, url, headers, body, timeoutMs, lines);
	}

	/**
	 * The default transport, over {@link HttpURLConnection}. An {@link Abort} closes the
	 * connection, which also tells the server (a local model) to stop writing the answer.
	 * <p>
	 * Redirects (issue #2940): a request with a body, a chat message, only follows a 307 or 308 to
	 * the same scheme, host and port, such as a server that adds a final slash to the path, and is
	 * sent again whole. A redirect to another server throws {@link RedirectException}. A request without
	 * a body (the list of Ollama's models, the documentation's search index) carries nothing of the
	 * user's, and follows redirects as {@link HttpURLConnection} does.
	 */
	Transport DEFAULT = new Transport() {
		public Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs)
				throws IOException {
			return stream(method, url, headers, body, timeoutMs, null, null);
		}

		@Override
		public Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs,
				Abort abort) throws IOException {
			return stream(method, url, headers, body, timeoutMs, null, abort);
		}

		@Override
		public Response stream(String method, String url, Map<String, String> headers, String body, int timeoutMs,
				Lines lines) throws IOException {
			return stream(method, url, headers, body, timeoutMs, lines, null);
		}

		@Override
		public Response stream(String method, String url, Map<String, String> headers, String body, int timeoutMs,
				Lines lines, Abort abort) throws IOException {
			String address = url;
			for (int redirects = 0; ; redirects++) {
				Object answer = attempt(method, address, headers, body, timeoutMs, lines, abort);
				if (answer instanceof Response) {
					return (Response) answer;
				}
				if (redirects == MAX_REDIRECTS) {
					throw new IOException("too many redirects");
				}
				if (abort != null && abort.isAborted()) {
					throw new IOException("aborted");
				}
				address = answer.toString();
			}
		}

		/** Same-server redirects followed for one request; a server that loops stops here. */
		private static final int MAX_REDIRECTS = 5;

		/**
		 * Sends the request once.
		 *
		 * @return the {@link Response}, or the {@link URL} on the same server to send it to instead
		 */
		private Object attempt(String method, String url, Map<String, String> headers, String body, int timeoutMs,
				Lines lines, Abort abort) throws IOException {
			final HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
			if (abort != null) {
				// closing the socket from the Stop thread ends a blocked connect, write or read here
				abort.onAbort(connection::disconnect);
			}
			try {
				connection.setRequestMethod(method);
				connection.setConnectTimeout(timeoutMs);
				connection.setReadTimeout(timeoutMs);
				connection.setRequestProperty("Accept", lines == null ? "application/json"
						: "application/json, application/x-ndjson, text/event-stream");
				for (Map.Entry<String, String> header : headers.entrySet()) {
					connection.setRequestProperty(header.getKey(), header.getValue());
				}
				if (body != null) {
					// Java would send the body on to any host the server names
					connection.setInstanceFollowRedirects(false);
					connection.setDoOutput(true);
					connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
					OutputStream out = connection.getOutputStream();
					try {
						out.write(body.getBytes(StandardCharsets.UTF_8));
					} finally {
						out.close();
					}
				}
				int status = connection.getResponseCode();
				String location = connection.getHeaderField("Location");
				if (body != null && location != null && isRedirect(status)) {
					URL from = connection.getURL();
					URL to = new URL(from, location);
					if (!sameServer(from, to)) {
						throw new RedirectException(server(to));
					}
					if (status == 307 || status == 308) {
						return to; // the two that ask for the same request again
					}
					throw new IOException("error " + status + " (redirected to " + to.getPath() + ")");
				}
				String type = connection.getContentType();
				if (lines != null && status < 400 && type != null
						&& (type.startsWith("text/event-stream") || type.startsWith("application/x-ndjson"))) {
					// the read time limit applies between lines, so a long answer is not cut off
					BufferedReader reader = new BufferedReader(
							new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
					try {
						String line;
						while ((line = reader.readLine()) != null) {
							lines.line(line);
						}
					} finally {
						reader.close();
					}
					return new Response(status, null);
				}
				InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
				return new Response(status, in == null ? "" : read(in));
			} finally {
				connection.disconnect();
			}
		}

		private boolean isRedirect(int status) {
			return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
		}

		private boolean sameServer(URL a, URL b) {
			return a.getProtocol().equalsIgnoreCase(b.getProtocol()) && a.getHost().equalsIgnoreCase(b.getHost())
					&& port(a) == port(b);
		}

		private int port(URL url) {
			return url.getPort() >= 0 ? url.getPort() : url.getDefaultPort();
		}

		/** Scheme, host and any unusual port: no path or user info, which could hold a token. */
		private String server(URL url) {
			return url.getProtocol() + "://" + url.getHost()
					+ (port(url) == url.getDefaultPort() ? "" : ":" + url.getPort());
		}

		private String read(InputStream in) throws IOException {
			try {
				ByteArrayOutputStream bytes = new ByteArrayOutputStream();
				byte[] buffer = new byte[8192];
				int n;
				while ((n = in.read(buffer)) > 0) {
					bytes.write(buffer, 0, n);
				}
				return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
			} finally {
				in.close();
			}
		}
	};
}
