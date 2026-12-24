package unbbayes.prs.mebn.compiler.chain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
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
import unbbayes.prs.mebn.compiler.lpd.LpdParser;
import unbbayes.prs.mebn.compiler.lpd.LpdTree;

/**
 * The chains against today's compiler (#2593), on every different script of the golden tests, those of the shipped examples and those of
 * {@code golden/scripts.json}: a script gets either a chain that gives the compiler's table back, for 0 to 6 instances, or a reason.
 */
public class ChainGoldenScriptsTest {

	private static final int MAX_INSTANCES = 6;
	/** the largest table the compiler is asked to fill here, to keep the test short */
	private static final BigInteger MAX_CELLS = BigInteger.valueOf(4000);

	@Test
	public void everyScriptGetsTheCompilersTableOrAReason() throws Exception {
		JSONArray cases = new JSONObject(new String(Files.readAllBytes(Paths.get("src/test/resources/golden/cases.json")),
				StandardCharsets.UTF_8)).getJSONArray("cases");
		Set<String> models = new TreeSet<String>();
		for (int i = 0; i < cases.length(); i++) {
			models.add(cases.getJSONObject(i).getString("model"));
		}
		Map<String, ResidentNode> scripts = new LinkedHashMap<String, ResidentNode>();
		for (String model : models) {
			for (MFrag mfrag : UbfIO.getInstance().loadMebn(new File("../..", model)).getMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					if (node.getTableFunction() != null && !node.getTableFunction().trim().isEmpty()) {
						scripts.putIfAbsent(node.getName() + " " + node.getTableFunction(), node);
					}
				}
			}
		}
		// the scripts of their own, each on a node of a small model or of a shipped one
		JSONArray own = new JSONObject(new String(Files.readAllBytes(Paths.get("src/test/resources/golden/scripts.json")),
				StandardCharsets.UTF_8)).getJSONArray("cases");
		for (int i = 0; i < own.length(); i++) {
			JSONObject entry = own.getJSONObject(i);
			File model = new File(entry.has("kb") ? "../.." : "src/test/resources", entry.getString("model"));
			ResidentNode node = UbfIO.getInstance().loadMebn(model).getDomainResidentNode(entry.getString("node"));
			node.setTableFunction(entry.getString("script"));
			scripts.putIfAbsent(node.getName() + " " + node.getTableFunction(), node);
		}
		Map<String, Integer> reasons = new TreeMap<String, Integer>();
		int chains = 0;
		int compared = 0;
		for (ResidentNode node : scripts.values()) {
			LpdTree.Script script = LpdParser.parse(node.getTableFunction()).getScript();
			if (script == null) {
				reasons.merge("does not parse", 1, Integer::sum);
				continue;
			}
			ChainBuilder.Result two = ChainBuilder.build(script, new GroundNode(node, 2).input, true);
			if (two.getChain() == null) {
				assertNotNull(node + " has a chain or a reason", two.getReason());
				reasons.merge(two.getReason(), 1, Integer::sum);
				continue;
			}
			chains++;
			for (int n = 0; n <= MAX_INSTANCES; n++) {
				GroundNode ground = new GroundNode(node, n);
				ChainBuilder.Result result = ChainBuilder.build(script, ground.input, true);
				if (n == 0 && result.getChain() == null) {
					assertNotNull(result.getReason()); // the node has other parents, but none that the script names
					continue;
				}
				assertNotNull(node + " with " + n + " instances: " + result.getReason(), result.getChain());
				if (result.getTableCells().compareTo(MAX_CELLS) > 0) {
					break;
				}
				double difference = GroundNode.difference(ground.compile(), GroundNode.sumOut(result.getChain(), ground.input));
				assertEquals(node + " with " + n + " instances", 0, difference, 1e-6);
				compared++;
			}
		}
		System.out.println("TOTAL " + scripts.size() + " scripts, " + chains + " chains, " + compared + " tables; " + reasons);
		assertTrue("scripts with a chain: " + chains, chains >= 28);
	}
}
