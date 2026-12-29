package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.EngineLock;

/** {@link EngineUse} finds the MEBN engine's lock by name (#2959): this fails if the lock is renamed or moved. */
public class EngineUseTest {

	@Test
	public void itTakesAndReleasesTheEnginesLock() {
		try (EngineUse use = EngineUse.begin("MEBN Learning")) {
			assertEquals("MEBN Learning", EngineLock.getInstance().getHolder());
		}
		assertNull(EngineLock.getInstance().getHolder());
	}
}
