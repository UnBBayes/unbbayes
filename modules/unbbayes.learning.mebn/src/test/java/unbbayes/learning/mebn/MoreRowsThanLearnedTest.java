package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;

/**
 * #3684: the learner offers the most common value only where the learned tables have few enough linked rows. Later somebody can open the model and add houses
 * to a town. Then the answer is right, or UnBBayes says that the table is too large, at once and before it fills any.
 */
public class MoreRowsThanLearnedTest {

	private static final double RED = 0.4;
	/** P(style is red) when most houses are blue, most are red, there is no house. */
	private static final double[] STYLE = { 0.2, 0.9, 0.5 };

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork town(int houses) throws Exception {
		JSONObject theory = new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"mode_as\":\"helper\",\"schema\":{\"types\":[\"Town\",\"House\"],\"fks\":["
				+ "{\"name\":\"town\",\"src\":\"House\",\"dst\":\"Town\"}],\"attrs\":[{\"name\":\"Paint\",\"etype\":\"House\",\"r\":2},{\"name\":\"Style\",\"etype\":\"Town\",\"r\":2}],"
				+ "\"subs\":{},\"order\":[\"Paint\",\"Style\"]},\"families\":{\"Paint\":{\"entity_type\":\"House\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.6,0.4]]}},"
				+ "\"Style\":{\"entity_type\":\"Town\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[{\"path\":[{\"fk\":\"town\",\"fwd\":false}],\"attr\":\"Paint\",\"agg\":[\"MODE\"]}],"
				+ "\"gate\":null,\"table\":[[0.8,0.2],[0.1,0.9],[0.5,0.5]]}}}}");
		TheoryExporter exporter = new TheoryExporter();
		exporter.setModeHelpers(true);
		File file = new File(folder.newFolder(), "town.ubf");
		exporter.save(exporter.export(theory, "Towns"), file);
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(file);
		JSONArray names = new JSONArray(), links = new JSONArray(), unknown = new JSONArray();
		for (int i = 0; i < houses; i++) {
			names.put("h" + i);
			links.put(new JSONArray().put("h" + i).put("t0"));
			unknown.put(JSONObject.NULL);
		}
		Findings.load(mebn, new JSONObject().put("entities", new JSONObject().put("Town", new JSONArray().put("t0")).put("House", names)).put("relations", new JSONObject().put("town", links))
				.put("subclasses", new JSONObject()).put("states", new JSONObject().put("values", new JSONObject().put("Paint", unknown))), Arrays.asList("Paint"));
		return mebn;
	}

	/** The number of red houses is binomial, and of equally many the first state, blue, counts. */
	private static double byHand(int houses) {
		double red = 0, p = Math.pow(1 - RED, houses);
		for (int k = 0; k <= houses; k++) {
			red += p * STYLE[houses == 0 ? 2 : 2 * k > houses ? 1 : 0];
			p *= (houses - k) / (k + 1.0) * RED / (1 - RED);
		}
		return red;
	}

	@Test(timeout = 60000)
	public void aTownWithMoreHousesIsAnsweredOrRefused() throws Exception {
		int answered = 0, refused = 0;
		for (int houses : new int[] { 3, 18, 19, 20, 24, 30, 60 }) {
			MultiEntityBayesianNetwork mebn = town(houses);
			try {
				double[] found = RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGatesOf(mebn), "Style", "t0").marginals;
				assertEquals(houses + " houses", byHand(houses), found[1], 1e-5);
				answered++;
			} catch (SSBNTableTooLargeException e) {
				assertTrue(houses + " houses fit the limit", houses > 18);
				refused++;
			}
		}
		assertTrue(answered + " answered, " + refused + " refused", answered >= 2 && refused >= 1);
	}
}
