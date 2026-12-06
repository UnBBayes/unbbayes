package unbbayes.web.editing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Serves {@link EditingHandler} at {@code /ws/networks/{id}}. Browsers may connect from this
 * server's own origin only, unless {@code unbbayes.web.allowed-origins} lists others.
 */
@Configuration
@EnableWebSocket
public class EditingConfig implements WebSocketConfigurer {

	private final EditingHandler handler;
	private final String[] allowedOrigins;

	public EditingConfig(EditingHandler handler, @Value("${unbbayes.web.allowed-origins:}") String[] allowedOrigins) {
		this.handler = handler;
		this.allowedOrigins = allowedOrigins;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		var registration = registry.addHandler(handler, "/ws/networks/*");
		if (allowedOrigins.length > 0) {
			registration.setAllowedOrigins(allowedOrigins);
		}
	}
}
