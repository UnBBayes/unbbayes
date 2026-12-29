package unbbayes.learning.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #4173: when nobody says which town a house is in, it can be in each one, and the answer is the average. The learner never sees a row
 * without a link, so its tables say nothing about a house without a town (#4190; before, #4050 took it as a house without other houses). The
 * models are saved and opened again, and each answer is compared with a count by hand over the towns and the values that aren't known.
 * Houses and shops belong to towns; the alarm of a house reads the other houses of its town and the shops there.
 */
public class EmptyLinkTest {

	private static final double TOL = 1e-6;
	private static final double RED = 0.3, OPEN = 0.6;
	/** P(no alarm), P(alarm) for: no other red house or some, no open shop or some. */
	private static final double[][] ANY = { { 0.9, 0.1 }, { 0.6, 0.4 }, { 0.3, 0.7 }, { 0.05, 0.95 } };
	/** The same for: most of the other houses blue, most of them red, no other house. */
	private static final double[][] MOST = { { 0.7, 0.3 }, { 0.1, 0.9 }, { 0.9, 0.1 } };

	private enum Form {
		COUNTS, DIRECT, MOST_COMMON
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The town of each house and shop, or -1, and their values, or null where they aren't known. */
	private static final class World {
		int towns;
		int[] house, shop;
		Integer[] red, open;

		World(int towns, int[] house, Integer[] red, int[] shop, Integer[] open) {
			this.towns = towns;
			this.house = house;
			this.red = red;
			this.shop = shop;
			this.open = open;
		}

		@Override
		public String toString() {
			return towns + " towns, houses in " + Arrays.toString(house) + " red " + Arrays.toString(red) + ", shops in "
					+ Arrays.toString(shop) + " open " + Arrays.toString(open);
		}
	}

	private static String step(String fk, boolean fwd) {
		return "{\"fk\":\"" + fk + "\",\"fwd\":" + fwd + "}";
	}

	private static JSONObject theory(Form form) throws Exception {
		String houses = "\"path\":[" + step("town", true) + "," + step("town", false) + "],\"attr\":\"Red\"";
		String shops = "\"path\":[" + step("town", true) + "," + step("at", false) + "],\"attr\":\"Open\"";
		String features = form == Form.MOST_COMMON ? "{" + houses + ",\"agg\":[\"MODE\"]}"
				: "{" + houses + ",\"agg\":[\"ANY\",1]},{" + shops + ",\"agg\":[\"ANY\",1]}";
		double[][] table = form == Form.MOST_COMMON ? MOST : ANY;
		return new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"Town\",\"House\",\"Shop\"],\"fks\":["
				+ "{\"name\":\"town\",\"src\":\"House\",\"dst\":\"Town\"},{\"name\":\"at\",\"src\":\"Shop\",\"dst\":\"Town\"}],\"attrs\":["
				+ "{\"name\":\"Red\",\"etype\":\"House\",\"r\":2},{\"name\":\"Open\",\"etype\":\"Shop\",\"r\":2},{\"name\":\"Alarm\",\"etype\":\"House\",\"r\":2}],"
				+ "\"subs\":{},\"order\":[\"Red\",\"Open\",\"Alarm\"]},\"families\":{" + root("Red", "House", RED) + "," + root("Open", "Shop", OPEN)
				+ ",\"Alarm\":{\"entity_type\":\"House\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[" + features + "],\"gate\":null,\"table\":"
				+ Arrays.deepToString(table) + "}}}}");
	}

	private static String root(String name, String type, double p) {
		return "\"" + name + "\":{\"entity_type\":\"" + type + "\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[["
				+ (1 - p) + "," + p + "]]}}";
	}

	private MultiEntityBayesianNetwork model(Form form, World w) throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.setHubCounts(form != Form.DIRECT);
		exporter.setModeHelpers(form == Form.MOST_COMMON);
		File file = new File(folder.newFolder(), "towns.ubf");
		exporter.save(exporter.export(theory(form), "Towns"), file);
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(file);
		JSONObject entities = new JSONObject().put("Town", names("t", w.towns)).put("House", names("h", w.house.length)).put("Shop",
				names("s", w.shop.length));
		JSONObject relations = new JSONObject().put("town", links("h", w.house)).put("at", links("s", w.shop));
		JSONObject values = new JSONObject().put("Red", values(w.red)).put("Open", values(w.open));
		Findings.load(mebn, new JSONObject().put("entities", entities).put("relations", relations).put("subclasses", new JSONObject())
				.put("states", new JSONObject().put("values", values)), Arrays.asList("Red", "Open"));
		return mebn;
	}

	private static JSONArray names(String of, int n) {
		JSONArray out = new JSONArray();
		for (int i = 0; i < n; i++) {
			out.put(of + i);
		}
		return out;
	}

	private static JSONArray links(String of, int[] towns) {
		JSONArray out = new JSONArray();
		for (int i = 0; i < towns.length; i++) {
			if (towns[i] >= 0) {
				out.put(new JSONArray().put(of + i).put("t" + towns[i]));
			}
		}
		return out;
	}

	private static JSONArray values(Integer[] known) {
		JSONArray out = new JSONArray();
		for (Integer v : known) {
			out.put(v == null ? JSONObject.NULL : v);
		}
		return out;
	}

	/** Every combination of the towns and values that aren't known, with its probability. */
	private static double[] byHand(Form form, World w, int asked) {
		int n = w.house.length, all = n + w.shop.length, worlds = 1;
		for (int i = 0; i < all; i++) {
			worlds *= town(w, i) < 0 ? w.towns : 1;
		}
		double[] sum = new double[2];
		for (int world = 0; world < worlds; world++) {
			int[] town = new int[all];
			for (int i = 0, left = world; i < all; i++) {
				town[i] = town(w, i);
				if (town[i] < 0) {
					town[i] = left % w.towns;
					left /= w.towns;
				}
			}
			for (int bits = 0; bits < 1 << all; bits++) {
				double p = 1.0 / worlds;
				int red = 0, blue = 0, open = 0;
				for (int i = 0; i < all; i++) {
					boolean isHouse = i < n;
					int v = bits >> i & 1;
					Integer known = isHouse ? w.red[i] : w.open[i - n];
					double one = isHouse ? RED : OPEN;
					p *= known == null ? v == 1 ? one : 1 - one : known == v ? 1 : 0;
					if (i == asked || town[i] != town[asked]) {
						continue;
					}
					if (!isHouse) {
						open += v;
					} else if (v == 1) {
						red++;
					} else {
						blue++;
					}
				}
				double[] row = form == Form.MOST_COMMON ? MOST[red + blue == 0 ? 2 : red > blue ? 1 : 0]
						: ANY[(red > 0 ? 2 : 0) + (open > 0 ? 1 : 0)];
				sum[0] += p * row[0];
				sum[1] += p * row[1];
			}
		}
		return sum;
	}

	private static int town(World w, int row) {
		return row < w.house.length ? w.house[row] : w.shop[row - w.house.length];
	}

	private void check(Form form, World w, int house) throws Exception {
		MultiEntityBayesianNetwork mebn = model(form, w);
		RoundTrip.Result result = RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGatesOf(mebn), "Alarm", "h" + house);
		double[] right = byHand(form, w, house);
		assertFalse(result.warnings.toString(), result.warnings.toString().contains("MEBN left "));
		assertArrayEquals(form + ", house " + house + " of " + w, right, result.marginals, TOL);
	}

	/** Two houses, and nobody knows the town of the first. Then such a house, and two red ones in one of two towns with an open shop in each. */
	@Test
	public void aHouseWithAnUnknownTownGetsTheAverage() throws Exception {
		World two = new World(2, new int[] { -1, 1 }, new Integer[] { null, null }, new int[0], new Integer[0]);
		World shops = new World(2, new int[] { -1, 0, 0 }, new Integer[] { null, 1, 1 }, new int[] { 0, 1 }, new Integer[] { 1, 1 });
		assertArrayEquals("0.9 in the empty town, 0.7 * 0.9 + 0.3 * 0.3 = 0.72 in the other", new double[] { 0.81, 0.19 }, byHand(Form.DIRECT, two, 0), TOL);
		assertArrayEquals("0.05 beside the red houses, 0.6 in the other town", new double[] { 0.325, 0.675 }, byHand(Form.DIRECT, shops, 0), TOL);
		assertArrayEquals("0.1 beside the red houses, 0.9 alone", new double[] { 0.5, 0.5 }, byHand(Form.MOST_COMMON, shops, 0), TOL);
		for (World w : new World[] { two, shops }) {
			for (Form form : Form.values()) {
				check(form, w, 0);
			}
		}
	}

	/** 0.4.0 wrote the condition that gives the town twice (#4050). It is there once now, and a file with both answers the same (#4178). */
	@Test
	public void theConditionIsWrittenOnceAndAFileWithTwoAnswersTheSame() throws Exception {
		World w = new World(2, new int[] { -1, 0, 0 }, new Integer[] { null, 1, null }, new int[] { 0, 1 }, new Integer[] { 1, null });
		check(Form.COUNTS, w, 0);
		MultiEntityBayesianNetwork mebn = model(Form.COUNTS, w);
		int hubs = 0;
		for (MFrag mfrag : mebn.getMFragList()) {
			if (mfrag.getName().matches("Alarm_any\\d+_MFrag")) {
				hubs++;
				assertEquals(mfrag.getName(), 1, mfrag.getContextNodeList().size());
				ContextNode one = mfrag.getContextNodeList().get(0), two = new ContextNode(one.getName() + "_again", mfrag);
				two.setFormulaTree(one.getFormulaTree());
				mfrag.addContextNode(two);
			}
		}
		assertEquals(2, hubs);
		RoundTrip.Result result = RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGatesOf(mebn), "Alarm", "h0");
		assertArrayEquals(byHand(Form.COUNTS, w, 0), result.marginals, TOL);
	}

	@Test
	public void theAnswersAreLikeACountByHand() throws Exception {
		Random random = new Random(4050);
		int without = 0, with = 0;
		for (int k = 0; k < 24; k++) {
			int towns = 1 + random.nextInt(3), houses = 1 + random.nextInt(4), shops = random.nextInt(4), asked = random.nextInt(houses);
			World w = new World(towns, new int[houses], new Integer[houses], new int[shops], new Integer[shops]);
			for (int i = 0; i < houses; i++) {
				w.house[i] = random.nextInt(2) == 0 ? -1 : random.nextInt(towns);
				w.red[i] = random.nextInt(3) == 0 ? null : Integer.valueOf(random.nextInt(2));
			}
			for (int i = 0; i < shops; i++) {
				w.shop[i] = random.nextInt(3) == 0 ? -1 : random.nextInt(towns);
				w.open[i] = random.nextInt(3) == 0 ? null : Integer.valueOf(random.nextInt(2));
			}
			for (Form form : Form.values()) {
				check(form, w, asked);
			}
			if (w.house[asked] < 0) {
				without++;
			} else {
				with++;
			}
		}
		assertTrue(without + " without a town, " + with + " with one", without >= 8 && with >= 8);
	}
}
