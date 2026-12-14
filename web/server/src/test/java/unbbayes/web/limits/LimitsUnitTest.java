package unbbayes.web.limits;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** The limiter, the client's address, the exposure guard and the limits' own checks (#1263). */
class LimitsUnitTest {

	private final AtomicLong now = new AtomicLong();

	private static final long SECOND = 1_000_000_000L;

	@Test
	void aRestedKeyMayActAsOftenAsTheBurstThenWaits() {
		RateLimiter limiter = new RateLimiter(2, 3, now::get);
		for (int i = 0; i < 3; i++) {
			assertEquals(0, limiter.tryAcquire("a"), "action " + i);
		}
		long wait = limiter.tryAcquire("a");
		assertTrue(wait > 0 && wait <= 500, "a token every 500 ms at 2 a second, got " + wait);
	}

	@Test
	void tokensComeBackAtTheRate() {
		RateLimiter limiter = new RateLimiter(2, 1, now::get);
		assertEquals(0, limiter.tryAcquire("a"));
		assertTrue(limiter.tryAcquire("a") > 0);
		now.addAndGet(SECOND / 2);
		assertEquals(0, limiter.tryAcquire("a"), "half a second later at 2 a second");
		assertTrue(limiter.tryAcquire("a") > 0);
		now.addAndGet(10 * SECOND);
		assertEquals(0, limiter.tryAcquire("a"));
		assertTrue(limiter.tryAcquire("a") > 0, "the bucket never holds more than the burst");
	}

	@Test
	void keysDoNotShareABucket() {
		RateLimiter limiter = new RateLimiter(1, 1, now::get);
		assertEquals(0, limiter.tryAcquire("a"));
		assertTrue(limiter.tryAcquire("a") > 0);
		assertEquals(0, limiter.tryAcquire("b"));
	}

	@Test
	void idleKeysAreForgotten() {
		RateLimiter limiter = new RateLimiter(1, 1, now::get);
		for (int i = 0; i < 10_001; i++) {
			limiter.tryAcquire("client" + i);
		}
		now.addAndGet(5 * SECOND);
		limiter.tryAcquire("one more");
		assertTrue(limiter.size() < 100, "rested keys are dropped, got " + limiter.size());
	}

	@Test
	void theClientIsTheRemoteAddressUnlessAProxyIsTrusted() {
		assertEquals("10.0.0.5", ClientAddress.of("10.0.0.5", "1.2.3.4", false));
		// one trusted proxy appends the address it saw: the rightmost entry
		assertEquals("10.0.0.9", ClientAddress.of("10.0.0.5", "1.2.3.4, 10.0.0.9", true));
		assertEquals("1.2.3.4", ClientAddress.of("10.0.0.5", "1.2.3.4", true));
		// a forged leftmost value does not change the key, so it cannot buy a fresh rate-limit bucket
		assertEquals(ClientAddress.of("10.0.0.5", "203.0.113.7", true),
				ClientAddress.of("10.0.0.5", "forged-1, 203.0.113.7", true));
		assertEquals(ClientAddress.of("10.0.0.5", "203.0.113.7", true),
				ClientAddress.of("10.0.0.5", "9.9.9.9, forged-2,203.0.113.7", true));
		// behind Cloud Run: the client wrote the left entries, the proxy appended the right one (#1866 review)
		assertEquals("9.9.9.9", ClientAddress.of("10.0.0.5", "1.2.3.4, 9.9.9.9", true));
		assertEquals("10.0.0.5", ClientAddress.of("10.0.0.5", null, true));
		assertEquals("10.0.0.5", ClientAddress.of("10.0.0.5", " ", true));
		assertEquals("unknown", ClientAddress.of(null, null, false));
	}

	@Test
	void theServerStartsOnLoopbackAndRefusesOtherAddressesUnlessAllowed() {
		for (String ok : new String[] { "127.0.0.1", "localhost", "::1", "127.0.0.2" }) {
			assertDoesNotThrow(() -> ExposureGuard.check(ok, false), ok);
		}
		for (String bad : new String[] { "0.0.0.0", "192.168.1.5", "", null, "::" }) {
			IllegalStateException e = assertThrows(IllegalStateException.class, () -> ExposureGuard.check(bad, false), String.valueOf(bad));
			assertTrue(e.getMessage().contains("allow-remote"), e.getMessage());
			assertDoesNotThrow(() -> ExposureGuard.check(bad, true), "allowed: " + bad);
		}
		assertFalse(ExposureGuard.isLoopback("no.such.host.invalid"));
	}

	@Test
	void everyLimitMustBeAtLeastOne() {
		assertDoesNotThrow(() -> LimitsConfig.check(Limits.DEFAULTS));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> LimitsConfig.check(Limits.DEFAULTS.withNetworks(0)));
		assertTrue(e.getMessage().contains("unbbayes.web.limits.networks"), e.getMessage());
		assertThrows(IllegalArgumentException.class, () -> LimitsConfig.check(Limits.DEFAULTS.withStorageBytes(-5)));
	}

	@Test
	void theDefaultsAreTheIssuesTable() {
		Limits l = Limits.DEFAULTS;
		assertEquals(200, l.networks());
		assertEquals(10, l.createPerMinute());
		assertEquals(20, l.editsPerSecond());
		assertEquals(50, l.editBurst());
		assertEquals(10, l.connectionsPerClient());
		assertEquals(20_000, l.opsPerNetwork());
		assertEquals(1L << 30, l.storageBytes());
		assertEquals(1 << 20, l.bodyBytes());
		assertEquals(10_000_000L, l.compileCells());
		assertEquals(50, l.openNetworks());
		assertEquals(30, l.idleMinutes());
		assertFalse(l.trustProxy());
		assertTrue(l.describe().contains("networks=200"));
	}
}
