package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.boot.info.BuildProperties;

/** The result memo's two bounds and the engine version in result ETags (review of #1644, #1466). */
class ResultMemoTest {

	private static NetworkView result(int dataChars) {
		return new NetworkView("n", 1, null, Map.of("text", "x".repeat(dataChars)));
	}

	@Test
	void aLargeResultIsNeverKept() {
		ResultMemo memo = new ResultMemo(1000, 16_000);
		memo.put("big", result(5_000));
		assertNull(memo.get("big"), "over a sixteenth of the byte bound");
		assertEquals(0, memo.bytes());
		memo.put("small", result(100));
		assertNotNull(memo.get("small"));
	}

	@Test
	void evictsTheLeastRecentlyUsedUntilTheBytesFit() {
		ResultMemo memo = new ResultMemo(1000, 16_000);
		for (int i = 0; i < 40; i++) {
			memo.put("r" + i, result(800));
			assertTrue(memo.bytes() <= 16_000, "bytes " + memo.bytes());
		}
		assertNull(memo.get("r0"), "the oldest went first");
		assertNotNull(memo.get("r39"));
		assertTrue(memo.size() < 40);
	}

	@Test
	void evictsByEntriesToo() {
		ResultMemo memo = new ResultMemo(3, 1 << 20);
		for (int i = 0; i < 5; i++) {
			memo.put("r" + i, result(10));
		}
		assertEquals(3, memo.size());
		assertNull(memo.get("r1"));
	}

	@Test
	void aServerUpgradeWithTheSameCoreChangesTheEngineVersion() {
		assertNotEquals(ActionsController.engineVersion(build("1.1.0", "4.2.0")),
				ActionsController.engineVersion(build("1.1.1", "4.2.0")));
		assertNotEquals(ActionsController.engineVersion(build("1.1.0", "4.2.0")),
				ActionsController.engineVersion(build("1.1.0", "4.2.1")));
		assertEquals("dev", ActionsController.engineVersion(null));
	}

	private static BuildProperties build(String web, String core) {
		Properties p = new Properties();
		p.setProperty("version", web);
		p.setProperty("core.version", core);
		return new BuildProperties(p);
	}
}
