package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.ResidentNode;

/**
 * Every script of the shipped example models compiles without a warning, except the ones named here with the reason (#3149). A new
 * example with a broken script fails this test, and so does an exception that is no longer needed.
 *
 * <p>The models are those of the golden tests' list, which {@code MebnExampleListTest} keeps complete. The ones that list excludes need
 * another module's plug-in to load.</p>
 */
public class ShippedScriptsTest {

	/** "model node" to the reason, for the scripts that do not compile. */
	private static final Map<String, String> REFUSED = new TreeMap<String, String>();
	/** "model node" to the reason, for the scripts that compile with a warning, such as an "if" that can never apply. */
	private static final Map<String, String> WARNED = new TreeMap<String, String>();

	static {
		String starship = "\"any sr2\" matches no parent; the Starship models are corrected in a pull request of their own (#3149)";
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza.ubf WineSugar",
				"the author's placeholder \"formula\" stands for three probabilities");
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza_Recursion.ubf WineType",
				"no final else, and no other model says which probabilities it needs");
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza_Recursion.ubf OriginCountry",
				"no final else, and no other model says which probabilities it needs");
		WARNED.put("examples/mebn/StarTrek/StarTrek.ubf SRDistance", starship);
		WARNED.put("examples/mebn/StarTrek/StarTrek_Laxmi.ubf SRDistance", starship);
		WARNED.put("examples/mebn/StarTrek/StarTrek_Laxmi.ubf SRClass", starship);
		WARNED.put("examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf SRDistance", starship);
		WARNED.put("examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf SRClass", starship);
		WARNED.put("modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf SRDistance", starship);
		WARNED.put("modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf SRDistance", starship);
		WARNED.put("modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf SRClass", starship);
		String zone = "\"any t\" doesn't match a parent (#3181); corrected with the Starship models (#3149)";
		WARNED.put("examples/mebn/StarTrek/StarTrek_Laxmi.ubf ZoneMD", zone);
		WARNED.put("examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf ZoneMD", zone);
		WARNED.put("modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf ZoneMD", zone);
	}

	@Test
	public void everyScriptCompilesExceptTheNamedOnes() throws Exception {
		Set<String> models = new TreeSet<String>();
		JSONArray cases = new JSONObject(new String(Files.readAllBytes(Paths.get("src/test/resources/golden/cases.json")),
				StandardCharsets.UTF_8)).getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			models.add(cases.getJSONObject(i).getString("model"));
		}
		Set<String> refused = new TreeSet<String>();
		Set<String> warned = new TreeSet<String>();
		int scripts = 0;
		for (String model : models) {
			for (MFrag mfrag : UbfIO.getInstance().loadMebn(new File("../..", model)).getMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					String script = node.getTableFunction();
					if (script == null || script.trim().isEmpty()) {
						continue;
					}
					scripts++;
					if (!LpdParserTest.compiles(node, script)) {
						refused.add(model + " " + node.getName());
					} else if (!LpdChecker.warnings(script, node).isEmpty()) {
						warned.add(model + " " + node.getName());
					}
				}
			}
		}
		assertEquals("scripts that do not compile", String.join("\n", REFUSED.keySet()), String.join("\n", refused));
		assertEquals("scripts that compile with a warning", String.join("\n", WARNED.keySet()), String.join("\n", warned));
		assertTrue("the test must see the examples' scripts: " + scripts, scripts > 400);
	}
}
