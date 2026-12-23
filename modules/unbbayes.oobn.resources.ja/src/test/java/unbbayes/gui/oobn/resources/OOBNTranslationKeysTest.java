package unbbayes.gui.oobn.resources;

import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Test;

/**
 * Every key of each English OOBN resource bundle has a Japanese and a Portuguese text, so no
 * text of the OOBN module falls back to English in those languages (issue #520).
 *
 * <p>Each bundle's own {@code getContents()} is read, so an English parent never fills in a missing
 * translation.</p>
 */
public class OOBNTranslationKeysTest {

	private static final String[] BUNDLES = {
		"unbbayes.gui.oobn.resources.OOBNGuiResource",
		"unbbayes.controller.oobn.resources.OOBNControllerResources",
		"unbbayes.io.oobn.resources.OOBNIOResources",
		"unbbayes.prs.oobn.resources.Resources",
	};

	@Test
	public void everyEnglishKeyHasAJapaneseText() throws Exception {
		assertNoMissingKeys("_ja");
	}

	@Test
	public void everyEnglishKeyHasAPortugueseText() throws Exception {
		assertNoMissingKeys("_pt");
	}

	@Test
	public void theFourTextsOfIssue520AreInJapanese() throws Exception {
		Set<String> ja = keys("unbbayes.gui.oobn.resources.OOBNGuiResource_ja");
		for (String key : new String[] {"OOBNModuleName", "NewOOBNName", "resizeToFitText", "changeColor"}) {
			assertTrue(key + " has no Japanese text", ja.contains(key));
		}
	}

	private static void assertNoMissingKeys(String suffix) throws Exception {
		List<String> missing = new ArrayList<String>();
		for (String base : BUNDLES) {
			Set<String> translated = keys(base + suffix);
			for (String key : keys(base)) {
				if (!translated.contains(key)) {
					missing.add(base.substring(base.lastIndexOf('.') + 1) + suffix + ": " + key);
				}
			}
		}
		assertTrue("English keys with no " + suffix + " text: " + missing, missing.isEmpty());
	}

	/** The keys the bundle class declares in its own contents, without a parent's. */
	private static Set<String> keys(String className) throws Exception {
		Object bundle = Class.forName(className).getDeclaredConstructor().newInstance();
		Object[][] contents = (Object[][]) bundle.getClass().getMethod("getContents").invoke(bundle);
		Set<String> keys = new TreeSet<String>();
		for (Object[] pair : contents) {
			keys.add((String) pair[0]);
		}
		return keys;
	}
}
