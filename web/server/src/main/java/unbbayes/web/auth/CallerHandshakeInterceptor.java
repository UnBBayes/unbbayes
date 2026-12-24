package unbbayes.web.auth;

import java.util.Map;

import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * Puts the {@link Caller} that {@link CallerFilter} resolved for the upgrade request into the WebSocket
 * session's attributes (under {@link CallerFilter#ATTRIBUTE}), so the editing handler sees the same caller
 * REST does. It never refuses a handshake: with sign-in, the handler accepts the upgrade and closes with
 * 4401 or 4403 (design §2), since a failed upgrade gives the browser no status.
 */
public class CallerHandshakeInterceptor implements HandshakeInterceptor {

	/**
	 * The WebSocket attribute with the id of the session that opened it, only for a signed-in caller, so that
	 * {@link SignedOut} can be matched to its sockets. It is a credential: never log it or send it to a browser.
	 */
	public static final String SESSION_ID = CallerHandshakeInterceptor.class.getName() + ".session";

	@Override
	public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
			Map<String, Object> attributes) {
		if (request instanceof ServletServerHttpRequest servlet) {
			Object caller = servlet.getServletRequest().getAttribute(CallerFilter.ATTRIBUTE);
			if (caller != null) {
				attributes.put(CallerFilter.ATTRIBUTE, caller);
			}
			if (caller instanceof Caller c && c.kind() == Caller.Kind.USER) {
				attributes.put(SESSION_ID, servlet.getServletRequest().getSession(false).getId());
			}
		}
		return true;
	}

	@Override
	public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
			Exception exception) {
		// nothing to do after the upgrade
	}
}
