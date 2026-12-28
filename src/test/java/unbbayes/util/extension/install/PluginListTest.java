package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.stream.Collectors;

import org.java.plugin.registry.Version;
import org.junit.Test;

import unbbayes.util.extension.install.PluginInstallException.Kind;

/** The published list of plug-ins (#4066). Its form is that of tools/release/plugin_list.py. */
public class PluginListTest {

	private static final Version CORE = Version.parse("5.0.0");

	private static Kind refused(String text) {
		try {
			PluginList.read(text);
		} catch (PluginInstallException e) {
			return e.getKind();
		}
		fail("read: " + text);
		return null;
	}

	private static final String LEARNING = "'unbbayes.learning': {'format': 1, 'name': {'en': 'Learning'}, 'versions': ["
			+ Zips.version("2.9.0", "5.0.0", "'unbbayes.learning': '2.9.0'", "") + ", "
			+ Zips.version("2.10.0", "5.0.0", "'unbbayes.learning': '2.10.0', 'unbbayes.other': '1.0'", "'a': " + Zips.from("1.2.0") + ", 'b': {}, 'c': {'from': '1.2.0', 'sameMajor': false}")
			+ ", " + Zips.version("3.0.0", "5.1.0", "'unbbayes.learning': '3.0.0'", "") + "]}";

	@Test
	public void aList() throws Exception {
		PluginList list = PluginList.read(Zips.list(LEARNING + ", 'unbbayes.prs.mln': {'versions': []}"));
		assertEquals("newest first, by number", "[3.0.0, 2.10.0, 2.9.0]",
				list.getReleases("unbbayes.learning").stream().map(PluginRelease::getVersion).collect(Collectors.toList()).toString());
		PluginRelease newest = list.getNewest("unbbayes.learning", CORE);
		assertEquals("3.0.0 needs a newer UnBBayes", "2.10.0", newest.getVersion());
		assertEquals("3.0.0", list.getNewest("unbbayes.learning", Version.parse("5.1.0")).getVersion());
		assertNull("made for UnBBayes 5", list.getNewest("unbbayes.learning", Version.parse("6.0.0")));
		assertEquals("[unbbayes.learning, unbbayes.other]", newest.getContains().keySet().stream().sorted().collect(Collectors.toList()).toString());
		assertTrue(newest.getNeeds().get("a").allows(Version.parse("1.3.0")));
		assertFalse(newest.getNeeds().get("a").allows(Version.parse("1.1.9")));
		assertFalse(newest.getNeeds().get("a").allows(Version.parse("2.0.0")));
		assertTrue(newest.getNeeds().get("b").allows(Version.parse("0.0.1")));
		assertFalse("not there", newest.getNeeds().get("b").allows(null));
		assertTrue(newest.getNeeds().get("c").allows(Version.parse("2.0.0")));
		assertTrue("in the list, without a version for UnBBayes 5", list.getNames().contains("unbbayes.prs.mln"));
		assertNull(list.getNewest("unbbayes.prs.mln", CORE));
	}

	/** UnBBayes reads lists that are written years later. */
	@Test
	public void fieldsThatItDoesNotKnow() throws Exception {
		String list = Zips.list(LEARNING).replace("\"format\": 1,", "\"format\": 1, \"new\": [1, {}],").replace("\"size\"", "\"signed\": true, \"size\"");
		assertEquals(3, PluginList.read(list).getReleases("unbbayes.learning").size());
	}

	@Test
	public void aNewerFormat() {
		assertEquals(Kind.LIST_TOO_NEW, refused("{\"format\": 2, \"everything\": \"else\"}"));
	}

	/** Each would look like a list in which a plug-in, or all of them, isn't published. */
	@Test
	public void somethingElseIsNoList() {
		String good = Zips.list(LEARNING);
		for (String bad : new String[] { "", "<html>Please sign in</html>", "[]", "{}", "{\"format\": 1}", Zips.list(""),
				good.substring(0, good.length() / 2), good.replace("\"format\": 1, \"plugins\"", "\"format\": 0, \"plugins\""),
				good.replace("\"versions\"", "\"version\""), good.replace("\"sha256\"", "\"sha\""), good.replace("\"2.9.0\"", "\"../2.9.0\""),
				good.replace("\"2.9.0\"", "\"new\""), good.replace("\"unbbayes.learning\": {", "\"../learning\": {"),
				good.replace("\"size\": 1", "\"size\": 0") }) {
			assertEquals(bad, Kind.LIST_UNREADABLE, refused(bad));
		}
	}
}
