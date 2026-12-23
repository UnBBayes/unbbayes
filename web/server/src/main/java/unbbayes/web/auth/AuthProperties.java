package unbbayes.web.auth;

import java.net.InetAddress;
import java.net.UnknownHostException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * The sign-in settings ({@code unbbayes.web.auth.*}, design docs/design/web-login.md §8) and the checks that
 * make {@code auth.mode=on} fail closed: the server refuses to start with sign-in on but no provider to sign in
 * with, or with no {@code allowed-origins} on a host that is not this computer.
 */
@Component
public class AuthProperties {

	private final AuthMode mode;
	private final boolean hasProvider;
	private final String[] allowedOrigins;
	private final String address;
	private final boolean hasDatabase;

	/**
	 * @param mode           {@code unbbayes.web.auth.mode}: {@code off} (default) or {@code on}
	 * @param googleClientId {@code unbbayes.web.auth.google.client-id}, empty when not set
	 * @param githubClientId {@code unbbayes.web.auth.github.client-id}, empty when not set
	 * @param allowedOrigins {@code unbbayes.web.allowed-origins}
	 * @param address        {@code server.address}: empty means every address
	 * @param databaseUrl    {@code spring.datasource.url}: set by the postgres profile; sessions live there
	 */
	public AuthProperties(@Value("${unbbayes.web.auth.mode:off}") String mode,
			@Value("${unbbayes.web.auth.google.client-id:}") String googleClientId,
			@Value("${unbbayes.web.auth.github.client-id:}") String githubClientId,
			@Value("${unbbayes.web.allowed-origins:}") String[] allowedOrigins,
			@Value("${server.address:}") String address,
			@Value("${spring.datasource.url:}") String databaseUrl) {
		this.mode = AuthMode.parse(mode);
		this.hasProvider = !googleClientId.isBlank() || !githubClientId.isBlank();
		this.allowedOrigins = allowedOrigins;
		this.address = address;
		this.hasDatabase = !databaseUrl.isBlank();
	}

	/** The configured mode. */
	public AuthMode mode() {
		return mode;
	}

	/** True when sign-in is on. */
	public boolean enabled() {
		return mode == AuthMode.ON;
	}

	/**
	 * The fail-closed start-up check; a bean that throws here stops the server from starting.
	 *
	 * @throws IllegalStateException with sign-in on and no provider, or no allowed origin on a non-local host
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
		if (!hasProvider) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on needs at least one sign-in provider: set "
					+ "unbbayes.web.auth.google.client-id or unbbayes.web.auth.github.client-id (with its secret), "
					+ "or leave unbbayes.web.auth.mode=off.");
		}
		if (!hasDatabase) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on keeps sessions in the database: run with the "
					+ "postgres profile (--spring.profiles.active=postgres) and a database, or leave "
					+ "unbbayes.web.auth.mode=off.");
		}
		boolean noOrigins = allowedOrigins == null || allowedOrigins.length == 0
				|| (allowedOrigins.length == 1 && allowedOrigins[0].isBlank());
		if (noOrigins && !isLoopback(address)) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on on a host that is not this computer needs "
					+ "unbbayes.web.allowed-origins (the page's own origin, for the editor's live channel).");
		}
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
