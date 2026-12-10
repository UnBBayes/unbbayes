package unbbayes.web.limits;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Reads the limits from {@code unbbayes.web.limits.*} (issue #1263); each property has the default
 * of {@link Limits#DEFAULTS}. A value below 1 is refused at start, since "no limit" is not one of
 * the choices on a server with no login.
 */
@Configuration
public class LimitsConfig {

	@Bean
	public Limits limits(
			@Value("${unbbayes.web.limits.networks:200}") int networks,
			@Value("${unbbayes.web.limits.create-per-minute:10}") int createPerMinute,
			@Value("${unbbayes.web.limits.edits-per-second:20}") int editsPerSecond,
			@Value("${unbbayes.web.limits.edit-burst:50}") int editBurst,
			@Value("${unbbayes.web.limits.connections-per-client:10}") int connectionsPerClient,
			@Value("${unbbayes.web.limits.ops-per-network:20000}") int opsPerNetwork,
			@Value("${unbbayes.web.limits.storage-bytes:1073741824}") long storageBytes,
			@Value("${unbbayes.web.limits.body-bytes:1048576}") int bodyBytes,
			@Value("${unbbayes.web.limits.compile-cells:10000000}") long compileCells,
			@Value("${unbbayes.web.limits.open-networks:50}") int openNetworks,
			@Value("${unbbayes.web.limits.idle-minutes:30}") int idleMinutes,
			@Value("${unbbayes.web.trust-proxy:false}") boolean trustProxy) {
		Limits limits = new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				opsPerNetwork, storageBytes, bodyBytes, compileCells, openNetworks, idleMinutes, trustProxy);
		check(limits);
		return limits;
	}

	/** Refuses a limit below 1, naming it. */
	static void check(Limits l) {
		require("networks", l.networks());
		require("create-per-minute", l.createPerMinute());
		require("edits-per-second", l.editsPerSecond());
		require("edit-burst", l.editBurst());
		require("connections-per-client", l.connectionsPerClient());
		require("ops-per-network", l.opsPerNetwork());
		require("storage-bytes", l.storageBytes());
		require("body-bytes", l.bodyBytes());
		require("compile-cells", l.compileCells());
		require("open-networks", l.openNetworks());
		require("idle-minutes", l.idleMinutes());
	}

	private static void require(String name, long value) {
		if (value < 1) {
			throw new IllegalArgumentException("unbbayes.web.limits." + name + " must be at least 1, not " + value);
		}
	}
}
