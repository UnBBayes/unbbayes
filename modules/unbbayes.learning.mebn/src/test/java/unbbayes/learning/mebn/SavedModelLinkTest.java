package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * A model that MEBN Learning 0.4.0 learned and saved, as it is (#4190). A house's garden and its price depend on the size of its town. T1 is
 * big and T2 is small, and nobody knows in which one the house H1 is, so each counts as much as it explains the price (#4173).
 */
public class SavedModelLinkTest {

	private static final String DIR = "src/test/resources/garden-0.4.0/";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static JSONObject read(File file) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
	}

	/** @return for a big and a small town, the probability of the node's state */
	private static double[] byTown(String node, int state) throws Exception {
		JSONArray table = read(new File(DIR + "theory.json")).getJSONObject("families").getJSONObject(node).getJSONObject("map").getJSONArray("table");
		return new double[] { table.getJSONArray(0).getDouble(state), table.getJSONArray(1).getDouble(state) };
	}

	private double noGarden(String findings) throws Exception {
		File out = new File(folder.getRoot(), "answer.json");
		ByteArrayOutputStream said = new ByteArrayOutputStream();
		int exit = Main.run(new String[] { "query", DIR + "learned.ubf", DIR + findings, "--node", "house.garden", "--entity", "H1", "--observe",
				"town.size,house.garden,house.price", "--mapping", DIR + "mapping.json", "--out", out.getPath() }, new PrintStream(said, true),
				new PrintStream(said, true));
		assertEquals(said.toString(), 0, exit);
		JSONObject answer = read(out).getJSONArray("queries").getJSONObject(0);
		assertTrue(answer.toString(), answer.getJSONArray("warnings").toString().contains("(H1) has no finding, so nobody knows this link."));
		return answer.getJSONArray("probabilities").getDouble(0);
	}

	@Test
	public void theTownCountsAsMuchAsItExplainsThePrice() throws Exception {
		double[] garden = byTown("house.garden", 0);
		String[] findings = { "case.json", "case-price-low.json" };
		double[] rounded = { 0.748545, 0.360379 }; // 0.551071 for both in 0.4.0, which didn't use the price
		for (int price = 0; price < 2; price++) {
			double[] weight = byTown("house.price", price);
			double byHand = (weight[0] * garden[0] + weight[1] * garden[1]) / (weight[0] + weight[1]);
			assertEquals(rounded[price], byHand, 1e-6);
			assertEquals(findings[price], byHand, noGarden(findings[price]), 1e-6);
		}
	}
}
