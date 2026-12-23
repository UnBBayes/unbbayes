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

	/**
	 * The largest message a client may send, in characters ({@code unbbayes.web.ws-max-message-size},
	 * 1 MB by default; Tomcat's own default is 8 KB, too small for a batch or a node with a long
	 * description). A larger message closes the connection with code 1009.
	 */
	@Bean
	public ServletServerContainerFactoryBean webSocketContainer(
			@Value("${unbbayes.web.ws-max-message-size:1048576}") int maxMessageSize) {
		ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
		container.setMaxTextMessageBufferSize(maxMessageSize);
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
