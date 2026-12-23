package unbbayes.web.mcp;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Hidden;
import unbbayes.mcp.McpServer;
import unbbayes.mcp.ServerConfig;
import unbbayes.web.access.Authorizer;
import unbbayes.web.network.NetworkService;

/**
 * The MCP endpoint of the web server (#851, decided in #715): {@code POST /mcp} takes one JSON-RPC
 * message (the protocol layer is {@link McpServer}, the tools {@link McpBackend}) and answers with
 * JSON, or with 202 and no body for a notification. Streamable HTTP's optional streaming (GET, SSE)
 * is not offered: the server never starts a message of its own.
 * <p>
 * Until there are logins (design D10) a bearer token guards it: the {@code unbbayes.web.mcp.token}
 * property, usually set through the {@code UNBBAYES_WEB_MCP_TOKEN} environment variable. With no
 * token the endpoint answers 404, as if it were not there, so it is never open by accident. The
 * server itself listens on localhost only (the jar's default; in Docker publish the port on
 * 127.0.0.1, as {@code compose.yaml} does, since the image listens on all addresses in its container).
 */
@Hidden
@RestController
@RequestMapping("/mcp")
public class McpController {

	private final byte[] token;
	private final McpServer server;
	private final McpBackend backend;
	private final NetworkService networks;

	public McpController(NetworkService networks, Authorizer authorizer, @Value("${unbbayes.web.mcp.token:}") String token,
			@Value("${unbbayes.web.rest.timeout-seconds:60}") long timeoutSeconds) {
		this.token = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
		// ServerConfig insists on a folder, but nothing here reads it: the backend offers no file tool and
		// the service has its own limits (max nodes, queue); only the protocol layer of McpServer is used
		Path unused = Path.of(System.getProperty("java.io.tmpdir"));
		this.networks = networks;
		this.backend = new McpBackend(networks, authorizer, timeoutSeconds);
		this.server = new McpServer(backend, ServerConfig.of(unused));
	}

	/** True when the endpoint is switched on, that is when a token is set. */
	boolean enabled() {
		return token.length > 0;
	}

	@PostMapping(consumes = MediaType.ALL_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<String> post(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
			@RequestBody String body, HttpServletRequest http) {
		if (!enabled()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
		}
		if (!authorized(authorization)) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).header(HttpHeaders.WWW_AUTHENTICATE, "Bearer").build();
		}
		// per-client limits (#1263) key on the caller's address, as for REST
		String client = networks.clientOf(http.getRemoteAddr(), http.getHeader("X-Forwarded-For"));
		Object response = backend.asClient(client, () -> server.handleLine(body));
		if (response == null) {
			// a notification or a response from the client: nothing to answer
			return ResponseEntity.accepted().build();
		}
		return ResponseEntity.ok(response.toString());
	}

	/** "Bearer &lt;token&gt;", compared in constant time. */
	private boolean authorized(String authorization) {
		String prefix = "Bearer ";
		if (authorization == null || !authorization.regionMatches(true, 0, prefix, 0, prefix.length())) {
			return false;
		}
		byte[] given = authorization.substring(prefix.length()).trim().getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(given, token);
	}
}
