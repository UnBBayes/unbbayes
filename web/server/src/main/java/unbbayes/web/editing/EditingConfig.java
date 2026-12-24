package unbbayes.web.editing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import unbbayes.web.auth.CallerHandshakeInterceptor;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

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

	/** The characters Tomcat keeps room for in every connection, from its start to its end, used or not. */
	private static final int CONNECTION_BUFFER = 8 * 1024;

	/**
	 * A small buffer for each connection. A longer message comes in pieces, which {@link EditingHandler} puts together up
	 * to {@code unbbayes.web.ws-max-message-size}.
	 * So a connection costs little memory, whatever the longest message may be (#3592).
	 */
	@Bean
	public ServletServerContainerFactoryBean webSocketContainer() {
		ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
		container.setMaxTextMessageBufferSize(CONNECTION_BUFFER);
		return container;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		var registration = registry.addHandler(handler, "/ws/networks/*").addInterceptors(new CallerHandshakeInterceptor());
		if (allowedOrigins.length > 0) {
			registration.setAllowedOrigins(allowedOrigins);
		}
	}
}
