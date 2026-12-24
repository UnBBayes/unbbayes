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
		REFUSED.put("examples/mebn/CGU/FraudInPublicProcurement-v03.ubf hasToChangeCommittee",
				"names that are not parents");
		REFUSED.put("examples/mebn/CGU/FraudInPublicProcurement-v03.ubf existsFrontInEnterprise",
				"names that are not parents");
		REFUSED.put("examples/mebn/CGU/Procurement.ubf IsOwnerFront",
				"names that are not parents");
		REFUSED.put("examples/mebn/CGU/Procurement.ubf EnterpriseBusinessRelationship",
				"names that are not parents");
		REFUSED.put("examples/mebn/CGU/Procurement.ubf BasicProjectDerivedFromObject",
				"names that are not parents");
		REFUSED.put("examples/mebn/CGU/Procurement.ubf IrregularidadeLicitacao",
				"names that are not parents");
		REFUSED.put("examples/mebn/CGU/versao 2/Licitacao05.ubf SocioLaranja",
				"a row that adds up to .5");
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza_Recursion.ubf WineBody",
				"no final else");
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza.ubf WineSugar",
				"the author's placeholder \"formula\" stands for three probabilities");
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza_Recursion.ubf WineType",
				"no final else, and no other model says which probabilities it needs");
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza_Recursion.ubf OriginCountry",
				"no final else, and no other model says which probabilities it needs");
		WARNED.put("examples/mebn/CGU/Procurement_Indexes.ubf IsProcurementDirectedByIndexes",
				"\"any ind\" matches no parent");
		WARNED.put("examples/mebn/StarTrek/StarTrek.ubf SRDistance",
				"\"any sr2\" matches no parent");
		WARNED.put("examples/mebn/StarTrek/StarTrek_Laxmi.ubf SRDistance",
				"\"any sr2\" matches no parent");
		WARNED.put("examples/mebn/StarTrek/StarTrek_Laxmi.ubf SRClass",
				"\"any sr2\" matches no parent");
		WARNED.put("examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf SRDistance",
				"\"any sr2\" matches no parent");
		WARNED.put("examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf SRClass",
				"\"any sr2\" matches no parent");
		WARNED.put("modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf SRDistance",
				"\"any sr2\" matches no parent");
		WARNED.put("modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf SRDistance",
				"\"any sr2\" matches no parent");
		WARNED.put("modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf SRClass",
				"\"any sr2\" matches no parent");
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
