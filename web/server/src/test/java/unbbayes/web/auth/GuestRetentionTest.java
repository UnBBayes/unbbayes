package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import unbbayes.web.CoreSetup;
import unbbayes.web.network.InMemoryOpLog;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.OpRecord;
import unbbayes.web.network.Ownership;

/** What the hourly clean-up deletes (#1348, #1349); when each network is due is tested with the network service. */
class GuestRetentionTest {

	private final InMemoryOpLog log = new InMemoryOpLog();
	private final NetworkService networks = new NetworkService(log, new CoreSetup(), 64);

	@AfterEach
	void shutDown() {
		networks.shutdown();
	}

	/** A network last edited a month ago. */
	private String unused(Ownership ownership) {
		String id = networks.create(null, ownership);
		log.append(new OpRecord(id, 1, "web-1", "c1", 0, "new_network", "{}", "{}", Instant.now().minus(Duration.ofDays(30))));
		return id;
	}

	private void cleanUp(String graceEnd) {
		GuestRetention retention = new GuestRetention(networks, new AuthProperties(new MockEnvironment()
				.withProperty("unbbayes.web.auth.mode", "on").withProperty("unbbayes.web.auth.legacy-grace-end", graceEnd)));
		retention.run();
		retention.stop();
	}

	@Test
	void itDeletesGuestsNetworksAndAfterTheGracePeriodUnclaimedLegacyOnes() {
		String guests = unused(Ownership.ofGuest("ab12"));
		String legacy = unused(Ownership.LEGACY);
		String agents = unused(Ownership.TOKEN_ONLY);
		cleanUp("");
		assertEquals(true, networks.isDeleted(guests));
		assertEquals(false, networks.isDeleted(legacy), "no date is set");
		cleanUp(Instant.now().plus(Duration.ofDays(1)).toString());
		assertEquals(false, networks.isDeleted(legacy), "the grace period is not over");
		cleanUp(Instant.now().minus(Duration.ofDays(8)).toString());
		assertEquals(true, networks.isDeleted(legacy));
		assertEquals(false, networks.isDeleted(agents));
	}
}
