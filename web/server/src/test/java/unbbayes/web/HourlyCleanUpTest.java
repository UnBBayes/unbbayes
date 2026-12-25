package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/** The one clock of the clean-ups (#3875). */
class HourlyCleanUpTest {

	@Test
	void oneThatFailsDoesNotStopTheOthers() {
		List<String> ran = new ArrayList<>();
		new HourlyCleanUp(List.of(() -> ran.add("networks"), () -> {
			throw new IllegalStateException("database down");
		}, () -> {
			throw new StackOverflowError("an Error, not an exception");
		}, () -> ran.add("sessions")), Duration.ofHours(1), Duration.ofHours(1)).run();
		assertEquals(List.of("networks", "sessions"), ran);
	}

	/** Also after a run that failed: a clock that stops then would never delete anything again. */
	@Test
	void itRunsSoonAfterTheStartAndAgain() throws Exception {
		CountDownLatch runs = new CountDownLatch(3);
		HourlyCleanUp cleanUp = new HourlyCleanUp(List.of(() -> {
			runs.countDown();
			throw new IllegalStateException("database down");
		}), Duration.ofMillis(1), Duration.ofMillis(1));
		cleanUp.start();
		try {
			assertTrue(runs.await(20, TimeUnit.SECONDS));
		} finally {
			cleanUp.stop();
		}
	}
}
