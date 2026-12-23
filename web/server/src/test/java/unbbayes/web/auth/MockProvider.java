package unbbayes.web.auth;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.json.JSONObject;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * An identity provider for the sign-in tests, on this computer: OpenID Connect at its root, and GitHub's plain
 * OAuth 2.0 under {@code /gh}. It signs in whoever {@link #person} says without asking, and it is strict where real
 * providers are: the redirect URI must be the registered one, and the token request must carry the client's
 * secret, the same redirect URI and the PKCE verifier.
 */
final class MockProvider {

	static final String CLIENT_ID = "test-client";
	static final String CLIENT_SECRET = "test-secret-never-logged";
	static final String ACCESS_TOKEN = "test-access-token-never-kept";

	/** Who the next sign-in is. {@code authTime} may be null: a provider need not say it. */
	record Person(String subject, String name, String login, Instant authTime) {
	}

	volatile Person person = new Person("sub-1", "Ana", null, null);
	/** The user presses Cancel. */
	volatile boolean deny;

	private record Grant(Map<String, String> request, Person person) {
	}

	private final Map<String, Grant> codes = new ConcurrentHashMap<>();
	private final HttpServer server;
	private final RSAKey key;
	private final String redirectBase;
	final String issuer;

	/** @param redirectBase the only address it sends a browser back to, followed by the provider's id */
	MockProvider(String redirectBase) throws Exception {
		this.redirectBase = redirectBase;
		key = new RSAKeyGenerator(2048).keyID("k1").generate();
		server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		issuer = "http://localhost:" + server.getAddress().getPort();
		server.createContext("/.well-known/openid-configuration", x -> json(x, 200, new JSONObject().put("issuer", issuer)
				.put("authorization_endpoint", issuer + "/authorize").put("token_endpoint", issuer + "/token")
				.put("jwks_uri", issuer + "/jwks").put("userinfo_endpoint", issuer + "/userinfo")
				.put("subject_types_supported", new String[] { "public" })
				.put("response_types_supported", new String[] { "code" })
				.put("id_token_signing_alg_values_supported", new String[] { "RS256" })));
		server.createContext("/jwks", x -> json(x, 200, new JSONObject(new JWKSet(key.toPublicJWK()).toJSONObject())));
		server.createContext("/authorize", this::authorize);
		server.createContext("/token", x -> token(x, true));
		server.createContext("/userinfo", x -> json(x, 200,
				new JSONObject().put("sub", person.subject()).put("name", person.name())));
		server.createContext("/gh/authorize", this::authorize);
		server.createContext("/gh/token", x -> token(x, false));
		// GitHub: a numeric id, a login, and a name that may be null
		server.createContext("/gh/user", x -> json(x, 200, new JSONObject().put("id", Long.parseLong(person.subject()))
				.put("login", person.login()).put("name", person.name() == null ? JSONObject.NULL : person.name())));
		server.start();
	}

	private void authorize(HttpExchange x) throws IOException {
		Map<String, String> q = form(x.getRequestURI().getRawQuery());
		if (!q.getOrDefault("redirect_uri", "").startsWith(redirectBase) || !CLIENT_ID.equals(q.get("client_id"))
				|| !"S256".equals(q.get("code_challenge_method"))) {
			json(x, 400, new JSONObject().put("error", "invalid_request"));
			return;
		}
		String answer;
		if (deny) {
			answer = "error=access_denied";
		} else {
			String code = UUID.randomUUID().toString();
			codes.put(code, new Grant(q, person));
			answer = "code=" + code;
		}
		x.getResponseHeaders().set("Location", q.get("redirect_uri") + "?" + answer + "&state="
				+ URLEncoder.encode(q.get("state"), StandardCharsets.UTF_8));
		x.sendResponseHeaders(302, -1);
		x.close();
	}

	private void token(HttpExchange x, boolean openId) throws IOException {
		Map<String, String> q = form(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
		Grant grant = codes.remove(q.getOrDefault("code", ""));
		String basic = "Basic " + Base64.getEncoder()
				.encodeToString((CLIENT_ID + ":" + CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
		if (grant == null || !basic.equals(x.getRequestHeaders().getFirst("Authorization"))
				|| !grant.request().get("redirect_uri").equals(q.get("redirect_uri"))
				|| !grant.request().get("code_challenge").equals(challenge(q.getOrDefault("code_verifier", "")))) {
			json(x, 400, new JSONObject().put("error", "invalid_grant"));
			return;
		}
		JSONObject answer = new JSONObject().put("access_token", ACCESS_TOKEN).put("token_type", "Bearer")
				.put("expires_in", 300).put("scope", grant.request().get("scope"));
		if (openId) {
			answer.put("id_token", idToken(grant));
		}
		json(x, 200, answer);
	}

	private String idToken(Grant grant) {
		try {
			JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().issuer(issuer).audience(CLIENT_ID)
					.subject(grant.person().subject()).issueTime(new Date())
					.expirationTime(Date.from(Instant.now().plusSeconds(300))).claim("nonce", grant.request().get("nonce"));
			if (grant.person().authTime() != null) {
				claims.claim("auth_time", grant.person().authTime().getEpochSecond());
			}
			SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k1").build(), claims.build());
			jwt.sign(new RSASSASigner(key));
			return jwt.serialize();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static String challenge(String verifier) {
		try {
			return Base64.getUrlEncoder().withoutPadding().encodeToString(
					MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** A query string or form body as a map. */
	static Map<String, String> form(String text) {
		Map<String, String> ret = new HashMap<>();
		for (String pair : (text == null ? "" : text).split("&")) {
			int at = pair.indexOf('=');
			if (at > 0) {
				ret.put(URLDecoder.decode(pair.substring(0, at), StandardCharsets.UTF_8),
						URLDecoder.decode(pair.substring(at + 1), StandardCharsets.UTF_8));
			}
		}
		return ret;
	}

	private static void json(HttpExchange x, int status, JSONObject body) throws IOException {
		byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
		x.getResponseHeaders().set("Content-Type", "application/json");
		x.sendResponseHeaders(status, bytes.length);
		x.getResponseBody().write(bytes);
		x.close();
	}
}
