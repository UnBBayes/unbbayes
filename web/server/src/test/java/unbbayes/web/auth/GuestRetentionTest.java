package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

import unbbayes.web.CoreSetup;
import unbbayes.web.access.ShareLinks;
import unbbayes.web.network.InMemoryOpLog;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.OpRecord;
import unbbayes.web.network.Ownership;

/** What the hourly clean-up deletes (#1348, #1349); when each network is due is tested with the network service. */
@ExtendWith(OutputCaptureExtension.class)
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

	private final ShareLinks links = mock(ShareLinks.class);
	private final AccountDeletion accounts = mock(AccountDeletion.class);

	private GuestRetention retention(String graceEnd) {
		return new GuestRetention(networks, new AuthProperties(new MockEnvironment()
				.withProperty("unbbayes.web.auth.mode", "on").withProperty("unbbayes.web.auth.legacy-grace-end", graceEnd)),
				links, mock(ApiTokens.class), accounts);
	}

	private void cleanUp(String graceEnd) {
		retention(graceEnd).cleanUp();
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

	/** With an error too: if it came back every hour, a deleted account would never go (#3875). */
	@Test
	void aStepThatFailsDoesNotStopTheNextOnes() {
		when(links.purge()).thenThrow(new StackOverflowError());
		cleanUp("");
		verify(accounts).clearLeftovers(any());
		verify(accounts).purge(any());
	}

	/** The line a server with this end date logs when it starts. */
	private String startLine(String graceEnd, CapturedOutput output) {
		int before = output.getAll().length();
		retention(graceEnd).start(); // the clean-up comes later, with the other hourly jobs
		return output.getAll().substring(before);
	}

	@Test
	void aServerStartedAfterTheGracePeriodWarnsAndSaysWhenNetworksAreDeleted(CapturedOutput output) {
		String past = startLine("2026-01-31T00:00:00Z", output);
		assertTrue(past.contains("WARN") && past.contains("2026-01-31T00:00:00Z, has passed"), past);
		assertTrue(past.contains("deleted from 2026-02-07T00:00:00Z on"), past);
		String ahead = startLine(Instant.now().plus(Duration.ofDays(90)).toString(), output);
		assertTrue(ahead.contains("INFO") && !ahead.contains("WARN"), ahead);
	}
}
