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
	 * answer is {@code text/event-stream} and not an error, its lines go to {@code lines} as they
	 * arrive and the response's body is null. Otherwise, the body is read whole, as by
	 * {@link #send}. This default does not stream: it calls {@link #send}, so test transports
	 * that only implement {@code send} keep working.
	 */
	default Response stream(String method, String url, Map<String, String> headers, String body, int timeoutMs,
			Lines lines) throws IOException {
		return send(method, url, headers, body, timeoutMs);
	}

	/** The default transport, over {@link HttpURLConnection}. */
	Transport DEFAULT = new Transport() {
		public Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs)
				throws IOException {
			return stream(method, url, headers, body, timeoutMs, null);
		}

		@Override
		public Response stream(String method, String url, Map<String, String> headers, String body, int timeoutMs,
				Lines lines) throws IOException {
			HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
			try {
				connection.setRequestMethod(method);
				connection.setConnectTimeout(timeoutMs);
				connection.setReadTimeout(timeoutMs);
				connection.setRequestProperty("Accept", lines == null ? "application/json"
						: "application/json, text/event-stream");
				for (Map.Entry<String, String> header : headers.entrySet()) {
					connection.setRequestProperty(header.getKey(), header.getValue());
				}
				if (body != null) {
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
				String type = connection.getContentType();
				if (lines != null && status < 400 && type != null && type.startsWith("text/event-stream")) {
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
