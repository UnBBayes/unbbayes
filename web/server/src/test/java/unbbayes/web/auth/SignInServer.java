package unbbayes.web.auth;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.testcontainers.postgresql.PostgreSQLContainer;

import unbbayes.web.WebServerApplication;

/**
 * One server with sign-in on, for all the tests that need one: started once per test JVM, with PostgreSQL in Docker
 * and the {@link MockProvider} as an OpenID Connect provider, {@code mock}, and as GitHub. It runs as if behind a
 * proxy ({@code trust-proxy}), so each test's browser has an address, and rate limits, of its own.
 */
final class SignInServer {

	/** Its public address, on purpose not the one the tests connect to: nothing may be built from the request's. */
	static final String BASE_URL = "https://web.test";

	private static SignInServer instance;

	final PostgreSQLContainer db;
	final MockProvider provider;
	final ConfigurableApplicationContext context;
	final String base;

	private SignInServer() {
		try {
			db = new PostgreSQLContainer("postgres:17-alpine");
			db.start();
			provider = new MockProvider(BASE_URL + SignInProviders.CALLBACK);
			context = new SpringApplicationBuilder(WebServerApplication.class).profiles("postgres")
					.initializers((GenericApplicationContext c) -> c.registerBean(SignInProviders.class,
							() -> withMockGitHub(SignInProviders.of(c.getBean(AuthProperties.class)))))
					.run(arguments());
			base = "http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port");
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	static synchronized SignInServer get() {
		if (instance == null) {
			instance = new SignInServer();
		}
		return instance;
	}

	/** The server's own GitHub registration with only its three addresses changed. */
	private SignInProviders withMockGitHub(SignInProviders real) {
		return new SignInProviders(real.registrations().stream()
				.map(r -> !r.getRegistrationId().equals("github") ? r
						: ClientRegistration.withClientRegistration(r).authorizationUri(provider.issuer + "/gh/authorize")
								.tokenUri(provider.issuer + "/gh/token").userInfoUri(provider.issuer + "/gh/user").build())
				.toList());
	}

	/** The command line, with {@code more} after it (the last value of a setting wins). */
	String[] arguments(String... more) {
		List<String> ret = new ArrayList<>(List.of("--server.port=0", "--spring.datasource.url=" + db.getJdbcUrl(),
				"--spring.datasource.username=" + db.getUsername(), "--spring.datasource.password=" + db.getPassword(),
				"--unbbayes.web.trust-proxy=true", "--unbbayes.web.auth.mode=on",
				"--unbbayes.web.limits.networks=2000", // every test class shares the database, and some bring a whole class
				"--unbbayes.web.auth.base-url=" + BASE_URL, "--unbbayes.web.auth.github.client-id=" + MockProvider.CLIENT_ID,
				"--unbbayes.web.auth.github.client-secret=" + MockProvider.CLIENT_SECRET,
				"--unbbayes.web.auth.oidc.mock.name=Mock ID", "--unbbayes.web.auth.oidc.mock.issuer-uri=" + provider.issuer,
				"--unbbayes.web.auth.oidc.mock.client-id=" + MockProvider.CLIENT_ID,
				"--unbbayes.web.auth.oidc.mock.client-secret=" + MockProvider.CLIENT_SECRET,
				"--unbbayes.web.allowed-origins=http://localhost", "--unbbayes.web.gallery.enabled=true"));
		ret.addAll(List.of(more));
		// a repeated option would be joined with a comma: keep the last
		var last = new java.util.LinkedHashMap<String, String>();
		ret.forEach(a -> last.put(a.substring(0, a.indexOf('=')), a));
		return last.values().toArray(String[]::new);
	}
}
