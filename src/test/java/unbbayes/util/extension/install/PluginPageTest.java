package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;

/** The texts of a plug-in's page (#4071), from those inside UnBBayes and from a list that a later UnBBayes may have changed. */
public class PluginPageTest {

	private static final Locale EN = Locale.ENGLISH;
	private static final Locale PT = new Locale("pt", "BR");

	private static PluginPage page(String more) {
		return PluginPage.read(new JSONObject("{'format': 1, 'theme': 'learn', 'status': 'supported', 'name': {'en': 'One', 'pt': 'Um'}, "
				.replace('\'', '"') + "\"sentence\": {\"en\": \"Does it.\", \"pt\": \"Faz.\"}" + more.replace('\'', '"') + "}"));
	}

	/** One of the two examples in plugin-pages/README.md: it has every optional field but one. */
	@Test
	public void markovLogicNetworks() {
		PluginPage page = PluginPage.readAll().get("unbbayes.prs.mln");
		assertEquals(2, page.getGoodFor(EN).size());
		assertTrue(page.getGoodFor(PT).get(0).startsWith("Voc\u00ea conhece regras"));
		assertEquals("MLN", page.getItem(EN));
		assertEquals("no menu Ferramentas", page.getPlace(PT));
		assertTrue(page.getExperimental(EN).startsWith("You can load a model"));
		assertEquals("A PostgreSQL server", page.getAlsoNeeded(EN));
		assertEquals("docs/pt/mln.md#3-prepare-o-postgresql-uma-vez", page.getHowTo(PT));
		assertEquals("docs/tutorials/mln.md", page.getTutorial(EN));
		assertEquals(Arrays.asList(".mln", ".db"), page.getReads());
	}

	/** A warning goes away when a newer version than the one it holds for is installed. */
	@Test
	public void goodToKnowHoldsForSomeVersions() {
		PluginPage page = PluginPage.readAll().get("unbbayes.prs.mln");
		assertEquals(3, page.getGoodToKnow("1.0.8", EN).size());
		assertEquals(3, page.getGoodToKnow("1.0.7", EN).size());
		assertEquals(Arrays.asList("Set up the server before or after you install: only Infer needs it.",
				"Without the server you can read a model, but not calculate."), page.getGoodToKnow("1.0.9", EN));
		assertEquals("10 is more than 8", 2, page.getGoodToKnow("1.0.10", EN).size());
		assertEquals("nobody knows the version", 3, page.getGoodToKnow(null, EN).size());
	}

	/** Every page inside UnBBayes says in both languages what it is good for and where it is. */
	@Test
	public void allPagesAreComplete() {
		Map<String, PluginPage> all = PluginPage.readAll();
		assertTrue(String.valueOf(all.size()), all.size() >= 27);
		all.forEach((name, page) -> {
			for (Locale each : new Locale[] { EN, PT }) {
				assertFalse(name, page.getGoodFor(each).isEmpty());
				assertNotNull(name, page.getPlace(each));
				assertEquals(name, page.isSupported(), page.getExperimental(each) == null);
			}
		});
	}

	@Test
	public void whatIsMissingIsLeftOut() {
		PluginPage page = page("");
		assertTrue(page.getGoodFor(EN).isEmpty() && page.getReads().isEmpty() && page.getGoodToKnow("1.0.0", EN).isEmpty());
		assertNull(page.getItem(EN));
		assertNull(page.getPlace(EN));
		assertNull(page.getTutorial(EN));
		assertNull(page.getAlsoNeeded(EN));
		assertNull(page.getHowTo(EN));
	}

	/** An old UnBBayes reads the list for years. A field in another form never costs the rest of the page. */
	@Test
	public void anotherFormIsLeftOut() {
		PluginPage page = page(", 'goodFor': 'a text', 'reads': [1, '.net', null], 'where': [], 'tutorial': 5, 'goodToKnow': ['a', {'en': 'Know it.'}, {}]");
		assertTrue(page.getGoodFor(EN).isEmpty());
		assertEquals(Collections.singletonList(".net"), page.getReads());
		assertNull(page.getPlace(EN));
		assertNull(page.getTutorial(EN));
		assertEquals("the English one, if there is no other", Collections.singletonList("Know it."), page.getGoodToKnow("1.0.0", PT));
	}

	@Test
	public void whatsNew() throws Exception {
		JSONObject list = Folder.listText("base, 1.0.0", "base, 2.0.0");
		for (Object each : list.getJSONObject("plugins").getJSONObject("base").getJSONArray("versions")) {
			if (((JSONObject) each).getString("version").equals("2.0.0")) {
				((JSONObject) each).put("whatsNew", new JSONObject("{\"en\": [\"Is faster\"], \"pt\": [\"\u00c9 mais r\u00e1pido\"]}"));
			}
		}
		PluginList read = PluginList.read(list.toString());
		for (PluginRelease each : read.getReleases("base")) {
			boolean has = each.getVersion().equals("2.0.0");
			assertEquals(has ? Collections.singletonList("Is faster") : Collections.emptyList(), each.getWhatsNew(EN));
			assertEquals(has ? Collections.singletonList("\u00c9 mais r\u00e1pido") : Collections.emptyList(), each.getWhatsNew(PT));
		}
		PluginList again = PluginList.read(PluginList.write(read.getReleases("base")).toString());
		assertEquals("it stays with a change that waits", 1, again.getReleases("base").stream().filter(each -> !each.getWhatsNew(EN).isEmpty()).count());
	}
}
