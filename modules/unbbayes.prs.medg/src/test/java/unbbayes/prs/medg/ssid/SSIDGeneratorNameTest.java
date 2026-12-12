package unbbayes.prs.medg.ssid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

/**
 * Tests {@link SSIDGenerator#diagramName} and {@link SSIDGenerator#askedQueries}, which give the SSID window its
 * title (#687). With a real query (AllowableCatchVolume(NORTHSEA, YEAR2015), to which the generator adds the
 * utility queries) both are checked by {@code MedgPageTest}, which runs the fisher example.
 */
public class SSIDGeneratorNameTest {

	/** With no queries, the name is just "SSID". */
	@Test
	public void nameWithoutQueries() {
		assertEquals("SSID", SSIDGenerator.diagramName(Collections.emptyList()));
	}

	/** No list, or an empty one, gives no asked queries, and no exception. */
	@Test
	public void askedQueriesOfNothing() {
		assertTrue(SSIDGenerator.askedQueries(null).isEmpty());
		assertTrue(SSIDGenerator.askedQueries(Collections.emptyList()).isEmpty());
	}
}
