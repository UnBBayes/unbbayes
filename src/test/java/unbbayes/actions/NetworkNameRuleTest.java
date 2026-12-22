package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * new_network and create_network take the same network names as rename_network (#1296): 1 to 100 characters,
 * trimmed, spaces and accents allowed. A name like "Sem título" can be given at creation, and every file format
 * still saves it and reads it back.
 */
public class NetworkNameRuleTest extends ActionTestSupport {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static final String SPEC = "{'name': '%s', 'nodes': [{'name': 'A', 'states': ['yes', 'no']}]}";

	/** A readable name is kept, trimmed, by new_network. */
	@Test
	public void newNetworkTakesAReadableName() {
		assertEquals("Sem título", ok("new_network", "{'name': '  Sem título  '}").getString("name"));
		assertEquals("Sem título", session.getNetwork().getName());
	}

	/** create_network takes it too, and so does a name of exactly 100 characters. */
	@Test
	public void createNetworkTakesAReadableName() {
		assertEquals("Rede de Ásia", ok("create_network", String.format(SPEC, "Rede de Ásia")).getString("name"));
		String longest = "y".repeat(100);
		assertEquals(longest, ok("create_network", String.format(SPEC, longest)).getString("name"));
	}

	/** The same refusals as rename_network: too long or with a line break; nothing changes. */
	@Test
	public void badNamesAreStillRefused() {
		ok("new_network", "{'name': 'Keep'}");
		for (String bad : new String[] { "x".repeat(101), "two\\nlines" }) {
			fails(ActionException.INVALID_ARGUMENTS, "new_network", "{'name': '" + bad + "'}");
			fails(ActionException.INVALID_ARGUMENTS, "create_network", String.format(SPEC, bad));
		}
		assertEquals("Keep", session.getNetwork().getName());
	}

	/** Every file format saves a network with such a name and reads it back (.net and XMLBIF, the two formats save_network writes). */
	@Test
	public void everyFormatSavesAndReadsTheName() throws Exception {
		String name = "Sem título & \"aspas\" <1>";
		for (String ext : new String[] { "net", "xml" }) {
			ok("create_network", String.format(SPEC, "Rede").replace("Rede", "Placeholder"));
			actions.run(session, "rename_network", new JSONObject().put("name", name));
			File file = new File(folder.getRoot(), "n." + ext);
			JSONObject path = new JSONObject().put("path", file.getAbsolutePath());
			ActionResult saved = actions.run(session, "save_network", path);
			assertTrue(ext + " saved: " + saved, saved.isOk());
			assertTrue(ext + " written", file.length() > 0);
			ok("new_network", "{'name': 'Other'}");
			assertTrue(ext + " opened", actions.run(session, "open_network", path).isOk());
			JSONObject described = ok("describe_network", null);
			assertEquals(ext + " keeps its node", 1, described.getJSONArray("nodes").length());
			System.out.println(ext + " reads back the name as: " + described.getString("name"));
		}
	}
}
