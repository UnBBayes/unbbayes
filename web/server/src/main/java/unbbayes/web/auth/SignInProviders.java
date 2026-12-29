package unbbayes.web.auth;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrations;

/**
 * The configured providers as Spring Security's client registrations. Every redirect URI is fixed,
 * {@code <base-url>/auth/callback/<provider>}, and the scopes ask for a name and an id only, never an e-mail.
 * A provider under {@code unbbayes.web.auth.oidc} is discovered from its issuer when the server starts.
 *
 * @param registrations one per provider, in the order the sign-in dialog shows them
 */
record SignInProviders(List<ClientRegistration> registrations) {

	/** Where a provider sends the browser back to. */
	static final String CALLBACK = "/auth/callback/";

	/** The registrations for the settings; discovers the OpenID Connect ones over the network. */
	static SignInProviders of(AuthProperties auth) {
		return new SignInProviders(auth.providers().stream().map(p -> registration(p, auth.baseUrl())).toList());
	}

	static ClientRegistration registration(AuthProperties.Provider p, String baseUrl) {
		ClientRegistration.Builder builder = switch (p.id()) {
			case AuthProperties.GOOGLE -> CommonOAuth2Provider.GOOGLE.getBuilder(p.id()).scope("openid", "profile");
			case AuthProperties.GITHUB -> CommonOAuth2Provider.GITHUB.getBuilder(p.id()).scope("read:user");
			default -> ClientRegistrations.fromIssuerLocation(p.issuerUri()).registrationId(p.id())
					.scope("openid", "profile");
		};
		return builder.clientName(p.name()).clientId(p.clientId()).clientSecret(p.clientSecret())
				.redirectUri(baseUrl + CALLBACK + p.id()).build();
	}

	/** The providers' ids. */
	Set<String> ids() {
		return registrations.stream().map(ClientRegistration::getRegistrationId).collect(Collectors.toSet());
	}

	/** True if {@code id} is one of the providers. */
	boolean has(String id) {
		return registrations.stream().anyMatch(r -> r.getRegistrationId().equals(id));
	}
}
