package unbbayes.web.limits;

import java.net.InetAddress;
import java.net.UnknownHostException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * Refuses to start on an address other than this computer's (issue #1263, design D10): there is no
 * sign-in, so anyone who can reach the server can read, change and delete every network. Setting
 * {@code unbbayes.web.allow-remote=true} says the operator knows (a private network, or a
 * container whose published port is on 127.0.0.1). The active limits are logged at start.
 */
@Component
public class ExposureGuard {

	private static final Logger log = LoggerFactory.getLogger(ExposureGuard.class);

	private final String address;
	private final boolean allowRemote;
	private final Limits limits;

	public ExposureGuard(@Value("${server.address:}") String address,
			@Value("${unbbayes.web.allow-remote:false}") boolean allowRemote, Limits limits) {
		this.address = address;
		this.allowRemote = allowRemote;
		this.limits = limits;
	}

	/** Checks the address and logs the limits; the bean fails to start if the check fails. */
	@PostConstruct
	void start() {
		check(address, allowRemote);
		log.info("Web limits: {}", limits.describe());
		if (allowRemote && !isLoopback(address)) {
			log.warn("Listening on {} with no sign-in: anyone who can reach this address can read, change and delete "
					+ "every network. Run it on your own computer, or on a private network you trust.",
					address == null || address.isBlank() ? "every address" : address);
		}
	}

	/**
	 * @param address     {@code server.address}: empty means every address
	 * @param allowRemote {@code unbbayes.web.allow-remote}
	 * @throws IllegalStateException if the address is not loopback and remote use is not allowed
	 */
	static void check(String address, boolean allowRemote) {
		if (!allowRemote && !isLoopback(address)) {
			throw new IllegalStateException("The server would listen on "
					+ (address == null || address.isBlank() ? "every address" : address)
					+ ", but there is no sign-in: anyone who can reach it could change or delete every network. "
					+ "Listen on 127.0.0.1 (server.address), or set unbbayes.web.allow-remote=true if this is a "
					+ "private network you trust.");
		}
	}

	/** True for 127.0.0.0/8, ::1 and localhost; false for anything else, including an empty address. */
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
