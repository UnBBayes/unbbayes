package unbbayes.web.limits;

import java.time.Duration;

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
			@Value("${unbbayes.web.limits.connections-per-address:60}") int connectionsPerAddress,
			@Value("${unbbayes.web.limits.connections:180}") int connections,
			@Value("${unbbayes.web.limits.address.create-burst:60}") int addressCreateBurst,
			@Value("${unbbayes.web.limits.address.edits-per-second:100}") int addressEditsPerSecond,
			@Value("${unbbayes.web.limits.address.edit-burst:300}") int addressEditBurst,
			@Value("${unbbayes.web.limits.ops-per-network:20000}") int opsPerNetwork,
			@Value("${unbbayes.web.limits.storage-bytes:1073741824}") long storageBytes,
			@Value("${unbbayes.web.limits.body-bytes:1048576}") int bodyBytes,
			@Value("${unbbayes.web.limits.compile-cells:10000000}") long compileCells,
			@Value("${unbbayes.web.limits.open-networks:150}") int openNetworks,
			@Value("${unbbayes.web.limits.idle-minutes:30}") int idleMinutes,
			@Value("${unbbayes.web.trust-proxy:false}") boolean trustProxy) {
		Limits limits = new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				connectionsPerAddress, connections, addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork, storageBytes,
				bodyBytes, compileCells, openNetworks, idleMinutes, trustProxy);
		check(limits);
		return limits;
	}

	/** The limits per guest and per account (#1348), which only a server with sign-in on applies. */
	@Bean
	public AccountLimits accountLimits(
			@Value("${unbbayes.web.limits.guest.networks:3}") int networks,
			@Value("${unbbayes.web.limits.guest.nodes:50}") int nodes,
			@Value("${unbbayes.web.limits.guest.compile-cells:1000000}") long compileCells,
			@Value("${unbbayes.web.limits.guest.import-bytes:262144}") int importBytes,
			@Value("${unbbayes.web.limits.guest.create-per-minute:3}") int createPerMinute,
			@Value("${unbbayes.web.limits.guest.edits-per-second:5}") int editsPerSecond,
			@Value("${unbbayes.web.limits.guest.edit-burst:20}") int editBurst,
			@Value("${unbbayes.web.limits.guest.kept-for:P7D}") Duration keptFor,
			@Value("${unbbayes.web.limits.user.networks:200}") int userNetworks) {
		AccountLimits limits = new AccountLimits(new AccountLimits.Guest(networks, nodes, compileCells, importBytes,
				createPerMinute, editsPerSecond, editBurst, keptFor), userNetworks);
		check(limits);
		return limits;
	}

	/** Refuses a limit below 1, naming it. */
	static void check(AccountLimits l) {
		AccountLimits.Guest guest = l.guest();
		require("guest.networks", guest.networks());
		require("guest.nodes", guest.nodes());
		require("guest.compile-cells", guest.compileCells());
		require("guest.import-bytes", guest.importBytes());
		require("guest.create-per-minute", guest.createPerMinute());
		require("guest.edits-per-second", guest.editsPerSecond());
		require("guest.edit-burst", guest.editBurst());
		require("guest.kept-for (in days)", guest.keptFor().toDays());
		require("user.networks", l.userNetworks());
	}

	/** Refuses a limit below 1, naming it. */
	static void check(Limits l) {
		require("networks", l.networks());
		require("create-per-minute", l.createPerMinute());
		require("edits-per-second", l.editsPerSecond());
		require("edit-burst", l.editBurst());
		require("connections-per-client", l.connectionsPerClient());
		require("connections-per-address", l.connectionsPerAddress());
		require("connections", l.connections());
		require("address.create-burst", l.addressCreateBurst());
		require("address.edits-per-second", l.addressEditsPerSecond());
		require("address.edit-burst", l.addressEditBurst());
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
