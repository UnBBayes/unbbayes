package unbbayes.prs.medg.ssid;

import static org.junit.Assert.assertEquals;

import java.util.Collections;

import org.junit.Test;

/**
 * Tests {@link SSIDGenerator#diagramName}, the title of the SSID window (#687). The name and layout of a real
 * query are checked by {@code MedgPageTest}, which runs the fisher example.
 */
public class SSIDGeneratorLayoutTest {

	/** With no queries, the name is just "SSID". */
	@Test
	public void nameWithoutQueries() {
		assertEquals("SSID", SSIDGenerator.diagramName(Collections.emptyList()));
	}
}
