package unbbayes.learning.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** A learned column of numbers is a number in the exported model, with a node for its groups (#3398). All answers are those of the model with groups. */
public class NumberNodesTest {

	private static final double TOL = 1e-6;
	/** Towns have a size; houses have an age, a price that depends on both and on whether another house of the town is new, and a garden. */
	private static final List<String> COLUMNS = Arrays.asList("town.size", "house.age", "house.price", "house.garden");
	private static final double[][] CUTS = { { 100, 1000 }, { 12, 40 }, { 1.5 }, {} };
	/** Where a group begins: the learner puts a number on a cut into the lower one. */
	private static final double[][] EDGES = { { 101, 1001 }, { 13, 41 }, { Math.nextUp(1.5) } };
	private static final boolean[] WHOLE = { true, true, false, false };

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final Map<File, String> mappings = new HashMap<File, String>();

	private static String feature(String attr, String agg, String... steps) {
		StringBuilder path = new StringBuilder();
		for (String step : steps) {
			path.append(path.length() == 0 ? "" : ",").append("{\"fk\":\"town\",\"fwd\":").append(step.equals("up")).append("}");
		}
		return "{\"path\":[" + path + "],\"attr\":\"" + attr + "\",\"agg\":[" + agg + "]}";
	}

	private static String family(String name, String type, int states, String features, double[][] table) {
		return "\"" + name + "\":{\"entity_type\":\"" + type + "\",\"states\":" + states + ",\"arcs\":[" + (features.isEmpty() ? "" : "{}")
				+ "],\"map\":{\"features\":[" + features + "],\"gate\":null,\"table\":" + Arrays.deepToString(table) + "}}";
	}

	private static double[][] table(Random random, int rows, int states) {
		double[][] out = new double[rows][states];
		for (double[] row : out) {
			double left = 1;
			for (int k = 0; k < states - 1; k++) {
				row[k] = Math.round((.1 + .8 * random.nextDouble()) * left * 1e6) / 1e6;
				left -= row[k];
			}
			row[states - 1] = left;
		}
		return out;
	}

	private static JSONObject theory() {
		Random random = new Random(3398);
		return new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"Town\",\"House\"],\"fks\":["
				+ "{\"name\":\"town\",\"src\":\"House\",\"dst\":\"Town\"}],\"attrs\":[{\"name\":\"town.size\",\"etype\":\"Town\",\"r\":3},"
				+ "{\"name\":\"house.age\",\"etype\":\"House\",\"r\":3},{\"name\":\"house.price\",\"etype\":\"House\",\"r\":2},"
				+ "{\"name\":\"house.garden\",\"etype\":\"House\",\"r\":2}],\"subs\":{},\"order\":[\"town.size\",\"house.age\",\"house.price\",\"house.garden\"]},"
				+ "\"families\":{" + family("town.size", "Town", 3, "", table(random, 1, 3)) + ","
				+ family("house.age", "House", 3, feature("town.size", "\"VALUE\"", "up"), table(random, 3, 3)) + ","
				+ family("house.price", "House", 2, feature("house.age", "\"VALUE\"") + "," + feature("house.age", "\"ANY\",0", "up", "down"), table(random, 6, 2)) + ","
				+ family("house.garden", "House", 2, feature("house.price", "\"VALUE\"") + "," + feature("town.size", "\"VALUE\"", "up"), table(random, 6, 2))
				+ "}}");
	}

	private static JSONObject groups() {
		JSONObject out = new JSONObject();
		for (int i = 0; i < 3; i++) {
			out.put(COLUMNS.get(i), new JSONObject().put("edges", new JSONArray(EDGES[i])).put("whole", WHOLE[i]));
		}
		return out;
	}

	private static JSONObject labels() {
		return new JSONObject().put("town.size", new JSONArray(Arrays.asList("(-inf, 100]", "(100, 1000]", "(1000, +inf]")))
				.put("house.age", new JSONArray(Arrays.asList("(-inf, 12]", "(12, 40]", "(40, +inf]")))
				.put("house.price", new JSONArray(Arrays.asList("(-inf, 1.5]", "(1.5, +inf]"))).put("house.garden", new JSONArray(Arrays.asList("no", "yes")));
	}

	/** The model through its file. */
	private MultiEntityBayesianNetwork model(boolean numbers, boolean named) throws Exception {
		File file = new File(folder.getRoot(), "houses-" + numbers + "-" + named + ".ubf");
		if (!file.exists()) {
			TheoryExporter exporter = new TheoryExporter();
			exporter.setNumbers(numbers ? groups() : null);
			exporter.save(named ? exporter.export(theory(), "Houses", labels()) : exporter.export(theory(), "Houses"), file);
			assertEquals(exporter.getNotExported().toString(), 0, exporter.getNotExported().size());
			mappings.put(file, String.valueOf(exporter.getMapping()));
		}
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(file);
		if (named) {
			StateNames.read(mebn, new JSONObject(mappings.get(file)));
		}
		return mebn;
	}

	/** The learner's own rule: a number on a cut is in the lower group. */
	private static int group(int column, double x) {
		int k = 0;
		while (k < CUTS[column].length && x > CUTS[column][k]) {
			k++;
		}
		return k;
	}

	private static double number(Random random, int column) {
		double[] cuts = CUTS[column];
		double cut = cuts[random.nextInt(cuts.length)];
		switch (random.nextInt(4)) {
		case 0:
			return cut; // exactly on a cut
		case 1:
			return WHOLE[column] ? cut + 1 : Math.nextUp(cut);
		case 2:
			return random.nextBoolean() ? 1e6 : -1e6; // beyond everything in the data
		default:
			return WHOLE[column] ? random.nextInt(2000) : random.nextDouble() * 3;
		}
	}

	@Test
	public void theAnswersAreThoseOfTheModelWithGroups() throws Exception {
		Random random = new Random(33980);
		int numbersKnown = 0, linksUnknown = 0;
		for (int round = 0; round < 12; round++) {
			boolean named = round % 2 == 0;
			int towns = 2, houses = 1 + random.nextInt(4);
			JSONArray townNames = new JSONArray(), houseNames = new JSONArray(), links = new JSONArray();
			for (int t = 0; t < towns; t++) {
				townNames.put("t" + t);
			}
			for (int h = 0; h < houses; h++) {
				houseNames.put("h" + h);
				if (random.nextInt(5) > 0) {
					links.put(new JSONArray().put("h" + h).put("t" + random.nextInt(towns)));
				} else {
					linksUnknown++;
				}
			}
			JSONObject states = new JSONObject(), numbers = new JSONObject();
			for (int c = 0; c < 4; c++) {
				JSONArray state = new JSONArray(), number = new JSONArray();
				for (int i = 0; i < (c == 0 ? towns : houses); i++) {
					boolean known = random.nextInt(2) == 0;
					double x = c == 3 ? 0 : number(random, c);
					state.put(known ? c == 3 ? random.nextInt(2) : group(c, x) : JSONObject.NULL);
					number.put(known ? x : JSONObject.NULL);
					numbersKnown += known && c < 3 ? 1 : 0;
				}
				states.put(COLUMNS.get(c), state);
				if (c < 3) {
					numbers.put(COLUMNS.get(c), number);
				}
			}
			JSONObject findings = new JSONObject().put("entities", new JSONObject().put("Town", townNames).put("House", houseNames))
					.put("relations", new JSONObject().put("town", links)).put("subclasses", new JSONObject())
					.put("states", new JSONObject().put("values", states));
			for (int c = 0; c < 4; c++) {
				double[] groups = ask(false, named, findings, c);
				assertArrayEquals("round " + round + ", " + COLUMNS.get(c) + ", groups known: " + findings, groups, ask(true, named, findings, c), TOL);
				JSONObject withNumbers = new JSONObject(findings.toString()).put("numbers", numbers);
				assertArrayEquals("round " + round + ", " + COLUMNS.get(c) + ", numbers known: " + withNumbers, groups, ask(true, named, withNumbers, c), TOL);
			}
		}
		assertTrue(numbersKnown > 30 && linksUnknown > 3);
	}

	private double[] ask(boolean numbers, boolean named, JSONObject findings, int column) throws Exception {
		MultiEntityBayesianNetwork mebn = model(numbers, named);
		Findings.load(mebn, findings, COLUMNS);
		return RoundTrip.queryChecked(mebn, RoundTrip.nativeGatesOf(mebn), COLUMNS.get(column), column == 0 ? "t0" : "h0").marginals;
	}

	/** A table for a subclass only, whose last row is for everything else, and one that reads the most common value of a column of numbers. */
	private static JSONObject gateAndMostCommon() {
		Random random = new Random(33981);
		String large = family("house.price", "House", 2, feature("house.age", "\"VALUE\""), table(random, 4, 2)).replace("\"gate\":null",
				"\"gate\":{\"sub\":\"House_large\",\"positive\":true}");
		return new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"Town\",\"House\"],\"fks\":["
				+ "{\"name\":\"town\",\"src\":\"House\",\"dst\":\"Town\"}],\"attrs\":[{\"name\":\"house.age\",\"etype\":\"House\",\"r\":3},"
				+ "{\"name\":\"house.price\",\"etype\":\"House\",\"r\":2},{\"name\":\"town.size\",\"etype\":\"Town\",\"r\":3}],"
				+ "\"subs\":{\"House\":[\"House_large\"]},\"order\":[\"house.age\",\"house.price\",\"town.size\"]},\"subclass_shares\":{\"House_large\":0.25},"
				+ "\"families\":{" + family("house.age", "House", 3, "", table(random, 1, 3)) + "," + large + ","
				+ family("town.size", "Town", 3, feature("house.age", "\"MODE\"", "down"), table(random, 4, 3)) + "}}");
	}

	@Test
	public void aTableForASubclassAndTheMostCommonValue() throws Exception {
		for (boolean context : new boolean[] { true, false }) {
			for (int known = 0; known < 3; known++) {
				for (boolean large : new boolean[] { true, false }) {
					double[][] answers = new double[2][];
					for (int numbers = 0; numbers < 2; numbers++) {
						TheoryExporter exporter = new TheoryExporter();
						exporter.setNumbers(numbers == 1 ? groups() : null);
						exporter.setModeHelpers(true);
						exporter.setNativeGates(context);
						File file = new File(folder.newFolder(), "houses.ubf");
						exporter.save(exporter.export(gateAndMostCommon(), "Houses"), file);
						assertEquals(exporter.getNotExported().toString(), 0, exporter.getNotExported().size());
						JSONArray ages = new JSONArray(Arrays.asList(known > 0 ? 12 : JSONObject.NULL, known > 1 ? 41 : JSONObject.NULL, JSONObject.NULL));
						JSONArray groups = new JSONArray(Arrays.asList(known > 0 ? 0 : JSONObject.NULL, known > 1 ? 2 : JSONObject.NULL, JSONObject.NULL));
						JSONArray prices = new JSONArray(Arrays.asList(JSONObject.NULL, 1, 0));
						JSONObject findings = new JSONObject().put("entities", new JSONObject().put("Town", new JSONArray(Arrays.asList("t0")))
								.put("House", new JSONArray(Arrays.asList("h0", "h1", "h2"))))
								.put("relations", new JSONObject().put("town", new JSONArray("[[\"h0\",\"t0\"],[\"h1\",\"t0\"],[\"h2\",\"t0\"]]")))
								.put("subclasses", new JSONObject().put("House_large", new JSONArray(Arrays.asList(large, !large, large))))
								.put("states", new JSONObject().put("values", new JSONObject().put("house.age", groups).put("house.price", prices)))
								.put("numbers", new JSONObject().put("house.age", ages));
						answers[numbers] = new double[8];
						int at = 0;
						for (String[] asked : new String[][] { { "house.price", "h0" }, { "house.age", "h2" }, { "town.size", "t0" } }) {
							MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(file);
							Findings.load(mebn, findings, Arrays.asList("house.age", "house.price"));
							for (double p : RoundTrip.queryChecked(mebn, RoundTrip.nativeGatesOf(mebn), asked[0], asked[1]).marginals) {
								answers[numbers][at++] = p;
							}
						}
						assertEquals(8, at);
					}
					assertArrayEquals("context node " + context + ", ages known " + known + ", large " + large, answers[0], answers[1], TOL);
				}
			}
		}
	}

	/** Its empty cells are a state, and no number stands for them. */
	@Test
	public void aColumnWithEmptyCellsKeepsItsGroups() throws Exception {
		JSONObject theory = new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"House\"],\"fks\":[],\"attrs\":["
				+ "{\"name\":\"house.age\",\"etype\":\"House\",\"r\":4}],\"subs\":{},\"order\":[\"house.age\"]},\"families\":{"
				+ family("house.age", "House", 4, "", new double[][] { { .1, .2, .3, .4 } }) + "}}");
		TheoryExporter exporter = new TheoryExporter();
		exporter.setNumbers(groups());
		MultiEntityBayesianNetwork mebn = exporter.export(theory, "Houses");
		assertNull(mebn.getDomainResidentNode("house__age").getNumber());
		assertNull(mebn.getDomainResidentNode("house__age_group"));
		assertTrue(exporter.getExportNotes().toString(), exporter.getExportNotes().toString().contains("because they have empty cells or a cut that is infinite: house.age."));
	}

	/** A column with the name that the group node would get. */
	@Test
	public void theGroupNodeTakesAFreeName() throws Exception {
		JSONObject theory = new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"House\"],\"fks\":[],\"attrs\":["
				+ "{\"name\":\"house.price\",\"etype\":\"House\",\"r\":2},{\"name\":\"house.price_group\",\"etype\":\"House\",\"r\":2}],\"subs\":{},"
				+ "\"order\":[\"house.price\",\"house.price_group\"]},\"families\":{" + family("house.price", "House", 2, "", new double[][] { { .4, .6 } }) + ","
				+ family("house.price_group", "House", 2, feature("house.price", "\"VALUE\""), new double[][] { { .1, .9 }, { .7, .3 } }) + "}}");
		TheoryExporter exporter = new TheoryExporter();
		exporter.setNumbers(groups());
		MultiEntityBayesianNetwork mebn = exporter.export(theory, "Houses");
		assertEquals("house__price_group_2", NumberNodes.learned(mebn, "house__price").getName());
		assertEquals("house__price_group_2", exporter.getReport().getJSONObject("numbers").getJSONObject("house.price").getString("group"));
		Findings.load(mebn, new JSONObject("{\"entities\":{\"House\":[\"h0\"]},\"relations\":{},\"subclasses\":{},\"states\":{\"values\":{}}}"), COLUMNS.subList(0, 0));
		assertEquals(.4 * .1 + .6 * .7, RoundTrip.queryChecked(mebn, RoundTrip.nativeGates(exporter), "house.price_group", "h0").marginals[0], TOL);
	}

	@Test
	public void theNumberHasTheLearnedTableAndTheGroupFollows() throws Exception {
		MultiEntityBayesianNetwork mebn = model(true, true);
		assertEquals("Int", mebn.getDomainResidentNode("house__age").getNumber().getType().toString());
		assertEquals("Real", mebn.getDomainResidentNode("house__price").getNumber().getType().toString());
		assertNull(mebn.getDomainResidentNode("house__garden").getNumber());
		String age = mebn.getDomainResidentNode("house__age").getTableFunction();
		assertTrue(age, age.contains("bins { -inf..13: ") && age.contains(", 13..41: ") && age.contains(", 41..inf: "));
		String price = mebn.getDomainResidentNode("house__price").getTableFunction();
		assertTrue(price, price.contains("..1.5000000000000002: "));
		String group = mebn.getDomainResidentNode("house__age_group").getTableFunction();
		assertTrue(group, group.contains("< 13 -> { up_to_12: 1, above_12_up_to_40: 0, above_40: 0 }"));
		assertNotNull(mebn.getDomainResidentNode("house__garden"));
	}
}
