package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;

/** The plug-in's texts exist in English and Portuguese (issue #554). */
public class NoisyMaxTextsTest {

	private Locale saved;

	@Before
	public void setUp() {
		saved = Locale.getDefault();
	}

	@After
	public void tearDown() {
		Locale.setDefault(saved);
	}

	private static Set<String> keys(ResourceBundle b) {
		Set<String> s = new HashSet<String>();
		Collections.addAll(s, b.keySet().toArray(new String[0]));
		return s;
	}

	@Test
	public void bothBundlesHaveTheSameKeys() {
		assertEquals(keys(new NoisyMaxResources()), keys(new NoisyMaxResources_pt()));
	}

	@Test
	public void portugueseIsTranslated() {
		Locale.setDefault(new Locale("pt", "BR"));
		assertEquals("Distribuição: ", NoisyMaxTexts.get("distributionLabel"));
		assertEquals("Árvore de Junção com ICI", NoisyMaxTexts.get("iciJunctionTreeName"));
		Locale.setDefault(Locale.ENGLISH);
		assertEquals("Distribution: ", NoisyMaxTexts.get("distributionLabel"));
	}

	@Test
	public void distributionsHaveReadableNames() {
		Locale.setDefault(Locale.ENGLISH);
		for (Distribution d : Distribution.values()) {
			String name = NoisyMaxTexts.getDistributionName(d);
			assertNotEquals(d.name(), name);
			assertTrue(name, name.startsWith("Noisy-"));
		}
		assertEquals("Noisy-MAX", NoisyMaxTexts.getDistributionName(Distribution.NOISY_MAX));
	}
}
