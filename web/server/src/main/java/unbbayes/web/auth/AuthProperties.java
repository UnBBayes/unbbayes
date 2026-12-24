package unbbayes.web.auth;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * The sign-in settings ({@code unbbayes.web.auth.*}, design docs/design/web-login.md §8) and the checks that
 * make {@code auth.mode=on} fail closed: the server refuses to start with sign-in on but no provider to sign in
 * with, a half-configured provider, no {@code base-url}, no database, or no {@code allowed-origins} on a host
 * that is not this computer.
 *
 * <p>Providers are configuration only: {@code google.client-id} and {@code client-secret}, the same for
 * {@code github}, and any other OpenID Connect provider under {@code oidc.<id>} with {@code issuer-uri},
 * {@code client-id}, {@code client-secret} and an optional {@code name}.
 */
@Component
public class AuthProperties {

	static final String GOOGLE = "google";
	static final String GITHUB = "github";

	private static final String PREFIX = "unbbayes.web.auth.";
	private static final Pattern PROVIDER_ID = Pattern.compile("[a-z][a-z0-9-]{0,30}");

	/**
	 * One provider's settings.
	 *
	 * @param id           its id in URLs and in the {@code identities} table; never reuse one for another issuer
	 * @param name         what the sign-in button calls it
	 * @param clientId     the OAuth client id
	 * @param clientSecret the OAuth client secret; never printed
	 * @param issuerUri    the OpenID Connect issuer; empty for Google and GitHub, whose endpoints are built in
	 */
	public record Provider(String id, String name, String clientId, String clientSecret, String issuerUri) {
		/** Without the secret, so a log line or an exception can never carry it. */
		@Override
		public String toString() {
			return "Provider[" + id + "]";
		}
	}

	/** {@code unbbayes.web.auth.oidc.<id>.*} as Spring binds it. */
	record Oidc(String name, String issuerUri, String clientId, String clientSecret) {
		@Override
		public String toString() {
			return "Oidc[" + issuerUri + "]";
		}
	}

	/** The value of {@code privacy-notice} that stands for this server's own page, {@code PrivacyPage} (#3830). */
	public static final String OWN_NOTICE = "/privacy";
	/** The value of {@code terms-of-use} that stands for this server's own page, {@code TermsPage} (#3863). */
	public static final String OWN_TERMS = "/terms";

	private final AuthMode mode;
	private final List<Provider> providers = new ArrayList<>();
	private final String baseUrl;
	private final String[] allowedOrigins;
	private final String address;
	private final boolean hasDatabase;
	private final String legacyGraceEnd;
	private final String privacyNotice;
	private final String termsOfUse;

	public AuthProperties(ConfigurableEnvironment env) {
		this.mode = AuthMode.parse(env.getProperty(PREFIX + "mode"));
		addBuiltIn(env, GOOGLE, "Google");
		addBuiltIn(env, GITHUB, "GitHub");
		Map<String, Oidc> oidc = Binder.get(env).bind(PREFIX + "oidc", Bindable.mapOf(String.class, Oidc.class))
				.orElse(Map.of());
		// by name: environment variables come in no order, and the dialog must not change from one start to the next
		oidc.entrySet().stream().map(e -> new Provider(e.getKey(),
				text(e.getValue().name()).isEmpty() ? e.getKey() : text(e.getValue().name()), text(e.getValue().clientId()),
				text(e.getValue().clientSecret()), text(e.getValue().issuerUri())))
				.sorted(Comparator.comparing(Provider::name).thenComparing(Provider::id)).forEach(providers::add);
		this.baseUrl = text(env.getProperty(PREFIX + "base-url")).replaceAll("/+$", "");
		this.allowedOrigins = env.getProperty("unbbayes.web.allowed-origins", String[].class, new String[0]);
		this.address = env.getProperty("server.address", "");
		this.legacyGraceEnd = text(env.getProperty(PREFIX + "legacy-grace-end"));
		this.privacyNotice = text(env.getProperty(PREFIX + "privacy-notice"));
		this.termsOfUse = text(env.getProperty(PREFIX + "terms-of-use"));
		this.hasDatabase = !text(env.getProperty("spring.datasource.url")).isEmpty();
	}

	/** Adds Google or GitHub if either half of its credentials is set; {@link #validate()} refuses a half. */
	private void addBuiltIn(ConfigurableEnvironment env, String id, String name) {
		String clientId = text(env.getProperty(PREFIX + id + ".client-id"));
		String secret = text(env.getProperty(PREFIX + id + ".client-secret"));
		if (!clientId.isEmpty() || !secret.isEmpty()) {
			providers.add(new Provider(id, name, clientId, secret, ""));
		}
	}

	/** The value without surrounding space: a secret read from a file or a secret store often ends in a newline. */
	private static String text(String value) {
		return value == null ? "" : value.strip();
	}

	/** The configured mode. */
	public AuthMode mode() {
		return mode;
	}

	/** True when sign-in is on. */
	public boolean enabled() {
		return mode == AuthMode.ON;
	}

	/** The providers, in the order the sign-in dialog shows them: Google, GitHub, then the others by name. */
	public List<Provider> providers() {
		return List.copyOf(providers);
	}

	/**
	 * This server's public address, for example {@code https://web.unbbayes.org}, without a trailing slash. The
	 * redirect URIs and the way back after sign-in are built from it and never from a request, so a forged
	 * {@code Host} header cannot steer them.
	 */
	public String baseUrl() {
		return baseUrl;
	}

	/**
	 * When networks from before accounts stop opening by their link ({@code unbbayes.web.auth.legacy-grace-end}, #1349);
	 * empty while no date is set, and always with sign-in off.
	 *
	 * @throws IllegalStateException if it is set to something else than a time
	 */
	public Optional<Instant> legacyGraceEnd() {
		if (!enabled() || legacyGraceEnd.isEmpty()) {
			return Optional.empty();
		}
		try {
			return Optional.of(OffsetDateTime.parse(legacyGraceEnd).toInstant());
		} catch (DateTimeParseException e) {
			throw new IllegalStateException("unbbayes.web.auth.legacy-grace-end must be a date and time with its offset, "
					+ "for example 2030-01-31T00:00:00Z, not " + legacyGraceEnd + ".", e);
		}
	}

	/**
	 * The address of this server's privacy notice ({@code unbbayes.web.auth.privacy-notice}, #3558), which the editor links
	 * from its footer, its cookie bar and the sign-in dialog; {@link #OWN_NOTICE} for the page this server has itself. Empty while the operator has set none, and always with
	 * sign-in off: the editor then shows neither the footer nor the bar, since they would link to nothing.
	 */
	public Optional<String> privacyNotice() {
		return enabled() && !privacyNotice.isEmpty() ? Optional.of(privacyNotice) : Optional.empty();
	}

	/** True if this server shows the notice of the project's public copy itself (#3830), with sign-in on or off. */
	public static boolean isOwnNotice(Environment env) {
		return OWN_NOTICE.equals(text(env.getProperty(PREFIX + "privacy-notice")));
	}

	/**
	 * The address of this server's terms of use ({@code unbbayes.web.auth.terms-of-use}, #3863), which the editor links from
	 * its footer, its Help menu and the sign-in dialog; {@link #OWN_TERMS} for the page this server has itself. Empty while
	 * the operator has set none, and always with sign-in off: the editor then says nothing about terms.
	 */
	public Optional<String> termsOfUse() {
		return enabled() && !termsOfUse.isEmpty() ? Optional.of(termsOfUse) : Optional.empty();
	}

	/** True if this server shows the terms of the project's public copy itself (#3863), with sign-in on or off. */
	public static boolean isOwnTerms(Environment env) {
		return OWN_TERMS.equals(text(env.getProperty(PREFIX + "terms-of-use")));
	}

	/**
	 * The fail-closed start-up check; a bean that throws here stops the server from starting.
	 *
	 * @throws IllegalStateException if sign-in is on and a setting it needs is missing or wrong
	 */
	@PostConstruct
	void check() {
		validate();
	}

	/** The check itself, callable from tests. */
	void validate() {
		if (!enabled()) {
			return;
		}
		if (providers.isEmpty()) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on needs at least one sign-in provider: set "
					+ "unbbayes.web.auth.google.client-id or unbbayes.web.auth.github.client-id (with its secret), "
					+ "or leave unbbayes.web.auth.mode=off.");
		}
		for (Provider p : providers) {
			validate(p);
		}
		if (!hasDatabase) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on keeps sessions in the database: run with the "
					+ "postgres profile (--spring.profiles.active=postgres) and a database, or leave "
					+ "unbbayes.web.auth.mode=off.");
		}
		if (!isOrigin(baseUrl)) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on needs unbbayes.web.auth.base-url, this server's "
					+ "public address with no path, for example https://web.example.org (http only on this computer).");
		}
		if (!privacyNotice.isEmpty() && !privacyNotice.equals(OWN_NOTICE) && !isSecureUrl(privacyNotice)) {
			throw new IllegalStateException("unbbayes.web.auth.privacy-notice must be the whole address of this server's privacy "
					+ "notice, for example https://example.org/privacy (http only on this computer). Only the project's public copy "
					+ "uses " + OWN_NOTICE + ", its own page.");
		}
		if (!termsOfUse.isEmpty() && !termsOfUse.equals(OWN_TERMS) && !isSecureUrl(termsOfUse)) {
			throw new IllegalStateException("unbbayes.web.auth.terms-of-use must be the whole address of this server's terms of "
					+ "use, for example https://example.org/terms (http only on this computer). Only the project's public copy "
					+ "uses " + OWN_TERMS + ", its own page.");
		}
		legacyGraceEnd(); // a typo must not leave the networks open for ever, or close them early
		boolean noOrigins = allowedOrigins == null || allowedOrigins.length == 0
				|| (allowedOrigins.length == 1 && allowedOrigins[0].isBlank());
		if (noOrigins && !isLoopback(address)) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on on a host that is not this computer needs "
					+ "unbbayes.web.allowed-origins (the page's own origin, for the editor's live channel).");
		}
	}

	private static void validate(Provider p) {
		String where = "unbbayes.web.auth." + p.id();
		boolean builtIn = p.issuerUri().isEmpty() && (p.id().equals(GOOGLE) || p.id().equals(GITHUB));
		if (!builtIn) {
			where = "unbbayes.web.auth.oidc." + p.id();
			if (!PROVIDER_ID.matcher(p.id()).matches() || p.id().equals(GOOGLE) || p.id().equals(GITHUB)) {
				throw new IllegalStateException(where + ": a provider's id is lower-case letters, digits and hyphens, "
						+ "starts with a letter, and is not google or github.");
			}
			if (!isSecureUrl(p.issuerUri())) {
				throw new IllegalStateException(where + ".issuer-uri must be an https address (http only on this computer).");
			}
		}
		if (p.clientId().isEmpty() || p.clientSecret().isEmpty()) {
			throw new IllegalStateException(where + " needs both client-id and client-secret.");
		}
	}

	/** True for https, or for http on this computer. */
	private static boolean isSecureUrl(String url) {
		try {
			URI uri = URI.create(url);
			return uri.getHost() != null && ("https".equals(uri.getScheme())
					|| "http".equals(uri.getScheme()) && isLoopback(uri.getHost()));
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	/** True for a secure address with nothing after the host and port. */
	private static boolean isOrigin(String url) {
		if (!isSecureUrl(url)) {
			return false;
		}
		URI uri = URI.create(url);
		return uri.getRawPath().isEmpty() && uri.getRawQuery() == null && uri.getRawFragment() == null
				&& uri.getRawUserInfo() == null;
	}

	/** True for a loopback address; an empty address means every address, which is not loopback. */
	static boolean isLoopback(String address) {
		if (address == null || address.isBlank()) {
			return false;
		}
		try {
			return InetAddress.getByName(address.trim()).isLoopbackAddress();
		} catch (UnknownHostException e) {
			return false;
		}
	}
}
