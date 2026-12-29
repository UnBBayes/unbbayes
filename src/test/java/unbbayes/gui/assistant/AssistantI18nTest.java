package unbbayes.gui.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.gui.assistant.resources.AssistantResources;
import unbbayes.gui.assistant.resources.AssistantResources_pt;

/**
 * #1406: every key the assistant panel shows exists in both bundles, {@code AssistantResources}
 * (English) and {@code AssistantResources_pt} (Portuguese), with a non-empty text in each.
 */
public class AssistantI18nTest {

	/**
	 * A Portuguese bundle falls back to the English one for a missing key, so {@code keySet()} on
	 * the resolved bundle would hide exactly the gap this test is meant to catch. The contents are
	 * read from each bundle's own array instead.
	 */
	@Test
	public void testBothBundlesHaveTheSameKeys() {
		Map<String, String> en = contents(new AssistantResources().getContents());
		Map<String, String> pt = contents(new AssistantResources_pt().getContents());

		TreeSet<String> keys = new TreeSet<String>(en.keySet());
		keys.addAll(pt.keySet());

		List<String> problems = new ArrayList<String>();
		for (String key : keys) {
			if (!en.containsKey(key)) {
				problems.add(key + " is in Portuguese but not in English");
			} else if (en.get(key).trim().isEmpty()) {
				problems.add(key + " is empty in English");
			}
			if (!pt.containsKey(key)) {
				problems.add(key + " is in English but not in Portuguese");
			} else if (pt.get(key).trim().isEmpty()) {
				problems.add(key + " is empty in Portuguese");
			}
		}
		assertEquals(new ArrayList<String>(), problems);
	}

	/** @return the key/value pairs defined by the bundle itself, without falling back to English. */
	private static Map<String, String> contents(Object[][] contents) {
		Map<String, String> map = new TreeMap<String, String>();
		for (Object[] pair : contents) {
			// a repeated key silently takes the last text, so one message showed another's (#2930)
			assertNull("the key " + pair[0] + " is there twice", map.put((String) pair[0], String.valueOf(pair[1])));
		}
		return map;
	}
}
