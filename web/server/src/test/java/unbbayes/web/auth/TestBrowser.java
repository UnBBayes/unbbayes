package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.json.JSONObject;

/** A browser for the sign-in tests: it keeps cookies, comes from an address of its own, and echoes the CSRF cookie. */
final class TestBrowser {

	static final AtomicInteger NEXT = new AtomicInteger(1);
	private static final SignInServer SERVER = SignInServer.get();
	private static final HttpClient HTTP = HttpClient.newHttpClient();

	final Map<String, String> cookies = new LinkedHashMap<>();
	final Map<String, String> headers = new LinkedHashMap<>(
			Map.of("X-Forwarded-For", "198.51.100." + NEXT.getAndIncrement()));

	private final String base;

	TestBrowser() {
		this(SERVER.base);
	}

	/** @param base the address of another server of the test's own */
	TestBrowser(String base) {
		this.base = base;
	}

	HttpResponse<String> send(String method, String path, String body) throws Exception {
		return send(method, path, body, "application/x-www-form-urlencoded");
	}

	/** A call of the editor's script: a JSON body, and the CSRF token in its header. */
	HttpResponse<String> script(String method, String path, String json) throws Exception {
		headers.put("X-XSRF-TOKEN", cookies.getOrDefault(SecurityConfig.CSRF_COOKIE, "none"));
		try {
			return send(method, path, json, "application/json");
		} finally {
			headers.remove("X-XSRF-TOKEN");
		}
	}

	HttpResponse<String> send(String method, String path, String body, String type) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path)).method(method,
				body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
		headers.forEach(request::header);
		if (body != null) {
			request.header("Content-Type", type);
		}
		if (!cookies.isEmpty()) {
			request.header("Cookie", cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
					.collect(Collectors.joining("; ")));
		}
		HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
		for (String cookie : response.headers().allValues("set-cookie")) {
			String name = cookie.substring(0, cookie.indexOf('='));
			String value = cookie.substring(cookie.indexOf('=') + 1).split(";", 2)[0];
			if (value.isEmpty() || cookie.contains("Max-Age=0")) {
				cookies.remove(name);
			} else {
				cookies.put(name, value);
			}
		}
		return response;
	}

	JSONObject account() throws Exception {
		HttpResponse<String> response = send("GET", "/api/account", null);
		assertEquals(200, response.statusCode(), response.body());
		assertEquals("no-store", response.headers().firstValue("cache-control").orElse(""));
		return new JSONObject(response.body());
	}

	/** Opens the page, as a first visit does, and submits the sign-in form. */
	HttpResponse<String> start(String provider, String returnTo) throws Exception {
		return post("/auth/login/", provider, returnTo);
	}

	/** Submits the account page's form to link another provider. */
	HttpResponse<String> startLink(String provider) throws Exception {
		return post("/account/link/", provider, "/account");
	}

	private HttpResponse<String> post(String path, String provider, String returnTo) throws Exception {
		account();
		return send("POST", path + provider,
				"_csrf=" + cookies.get(SecurityConfig.CSRF_COOKIE) + "&returnTo=" + enc(returnTo));
	}

	/** The whole sign-in; returns where the browser ends up. */
	String signIn(String provider, String returnTo) throws Exception {
		return callback(atProvider(start(provider, returnTo)));
	}

	/** Follows the provider's redirect back here. */
	String callback(String address) throws Exception {
		assertTrue(address.startsWith(SignInServer.BASE_URL + "/auth/callback/"), address);
		HttpResponse<String> back = send("GET", address.substring(SignInServer.BASE_URL.length()), null);
		assertEquals(302, back.statusCode(), back.body());
		return back.headers().firstValue("location").orElseThrow();
	}

	String session() {
		return cookies.get(SessionConfig.COOKIE_NAME);
	}

	private static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	/** A GET whose answer is a file. */
	HttpResponse<byte[]> file(String path) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path));
		headers.forEach(request::header);
		if (!cookies.isEmpty()) {
			request.header("Cookie", cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
					.collect(Collectors.joining("; ")));
		}
		return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
	}

	/** What the provider does with the redirect: the address it sends the browser back to. */
	static String atProvider(HttpResponse<String> start) throws Exception {
		assertEquals(302, start.statusCode(), start.body());
		HttpResponse<String> response = HTTP.send(
				HttpRequest.newBuilder(URI.create(start.headers().firstValue("location").orElseThrow())).build(),
				HttpResponse.BodyHandlers.ofString());
		assertEquals(302, response.statusCode(), response.body());
		return response.headers().firstValue("location").orElseThrow();
	}
}
