package unbbayes.web.editing;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.ForwardedHeaderFilter;

/**
 * Behind a proxy that ends TLS (Cloud Run), the server sees plain http while the browser's page, and so
 * its WebSocket {@code Origin}, is https. Spring's same-origin check of the handshake then refuses every
 * connection (403) and the editor stays on "Connecting…" (#1866). When {@code unbbayes.web.trust-proxy}
 * is true the operator has said a proxy sits in front, so the request's scheme and host are taken from
 * its {@code X-Forwarded-Proto} and {@code X-Forwarded-Host}; an {@code Origin} of any other site is
 * still refused. With trust-proxy off (a computer, compose) the headers are ignored, as before.
 */
@Configuration
public class ProxyConfig {

	/** Applies the proxy's forwarded scheme and host to every request, the handshake included. */
	@Bean
	@ConditionalOnProperty(name = "unbbayes.web.trust-proxy", havingValue = "true")
	public ForwardedHeaderFilter forwardedHeaderFilter() {
		return new ForwardedHeaderFilter();
	}
}
