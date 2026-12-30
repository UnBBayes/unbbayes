package unbbayes.web.homework;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/** A guest's cookie has to outlive every copy of homework the guest may have (#3892, design §3). */
class HomeworkCookieTest {

	private static final Duration RETENTION = Duration.ofDays(7);

	@Test
	void theDefaultCookieOutlivesTheLongestHomework() {
		assertDoesNotThrow(() -> HomeworkCopies.requireAccessFor(Duration.ofDays(90), RETENTION));
	}

	@Test
	void aCookieThatACopyCouldOutliveIsRefused() {
		// 50 days of homework and the rest of its last day, 30 after the end, 7 to restore
		assertThrows(IllegalStateException.class, () -> HomeworkCopies.requireAccessFor(Duration.ofDays(88), RETENTION));
		assertThrows(IllegalStateException.class,
				() -> HomeworkCopies.requireAccessFor(Duration.ofDays(90), Duration.ofDays(9)));
	}

	@Test
	void theServerChecksItWhenHomeworkStarts() {
		// the check comes first, so nothing else is needed to see it
		assertThrows(IllegalStateException.class,
				() -> new HomeworkCopies(null, null, null, null, null, Duration.ofDays(88), RETENTION));
		assertDoesNotThrow(() -> new HomeworkCopies(null, null, null, null, null, Duration.ofDays(90), RETENTION));
	}
}
