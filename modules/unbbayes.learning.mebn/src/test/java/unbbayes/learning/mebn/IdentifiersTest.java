package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #2700: the names of an imported database ({@code Table.Column}) are written as identifiers UnBBayes' table compiler accepts,
 * and the learner's names still work everywhere a name is given.
 * <p>
 * The theory in {@code /imported} was learned (VALUE,ANY) on tables sampled from Vehicle Identification (10 regions, 60 objects,
 * 2 time steps, seed 7) and imported with {@code mebn-learning import}, so every name has a dot. Its findings file is the one
 * {@code mebn_learning.roundtrip} writes, with each query's posterior from the learner's own ground network (exact variable
 * elimination in Python). Before #2700 every query on it failed with {@code TableFunctionMalformedException}.
 */
public class IdentifiersTest {

	private static JSONObject read(String name) throws Exception {
		try (InputStream in = IdentifiersTest.class.getResourceAsStream("/imported/" + name)) {
			return new JSONObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		}
	}

	// --- the rule ---------------------------------------------------------------------------------------------------

	@Test
	public void aDotBecomesTwoUnderscores() {
		assertEquals("Object__ObjectType", Identifiers.of("Object.ObjectType"));
		assertEquals("a__b__c", Identifiers.of("a.b.c"));
	}

	/**
	 * #2709: one character outside the BMP (an emoji, two UTF-16 units in Java) gives one underscore, as Python's
	 * {@code mtheory.identifier} gives it; a combining mark is a character of its own. test_identifiers.py has the same cases.
	 */
	@Test
	public void aCharacterOutsideTheBmpGivesOneUnderscoreAsInPython() {
		assertEquals("T__a_b", Identifiers.of("T.a\uD83D\uDE00b")); // U+1F600
		assertEquals("x_x", Identifiers.of("\uD83D\uDE00x"));
		assertEquals("e_", Identifiers.of("e\u0301")); // e and a combining acute accent: two code points
		assertEquals("T__a_b", Identifiers.of("T__a_b"));
	}

	@Test
	public void aValidNameIsKeptAsItIs() {
		for (String name : new String[] { "A0", "T0", "f0", "Object_TimeStep", "Region" }) {
			assertEquals(name, Identifiers.of(name));
		}
	}

	@Test
	public void otherCharactersBecomeOneUnderscoreAndANameStartsWithALetter() {
		assertEquals("order_line__unit_price", Identifiers.of("order-line.unit price"));
		assertEquals("x2020__sales", Identifiers.of("2020.sales"));
		assertEquals("x_id", Identifiers.of("_id"));
		assertEquals("caf_", Identifiers.of("caf\u00e9")); // ASCII only: the compiler's letters
		assertEquals("x", Identifiers.of(""));
	}

	@Test
	public void theRuleIsIdempotent() {
		for (String name : new String[] { "Object.ObjectType", "order-line.unit price", "2020.sales", "_id", "A0", "" }) {
			assertEquals(name, Identifiers.of(name), Identifiers.of(Identifiers.of(name)));
		}
	}

	// --- the plan ---------------------------------------------------------------------------------------------------

	private static JSONObject schema(String[] types, String[][] fks, String[] attrs) throws Exception {
		JSONObject s = new JSONObject().put("types", new JSONArray(types));
		JSONArray f = new JSONArray();
		for (String[] fk : fks) {
			f.put(new JSONObject().put("name", fk[0]).put("src", fk[1]).put("dst", fk[2]));
		}
		JSONArray a = new JSONArray();
		for (String attr : attrs) {
			a.put(new JSONObject().put("name", attr).put("etype", types[0]).put("r", 2));
		}
		return s.put("fks", f).put("attrs", a);
	}

	@Test
	public void thePlanListsOnlyTheNamesThatChange() throws Exception {
		Map<String, String> plan = Identifiers.plan(schema(new String[] { "Object", "Region" },
				new String[][] { { "Object.Location", "Object", "Region" } }, new String[] { "Object.ObjectType", "A0" }));
		assertEquals(2, plan.size());
		assertEquals("Object__Location", plan.get("Object.Location"));
		assertEquals("Object__ObjectType", plan.get("Object.ObjectType"));
		assertNull(plan.get("A0"));
		assertEquals("Object.ObjectType", Identifiers.inverse(plan).get("Object__ObjectType"));
	}

	@Test
	public void twoNamesWithTheSameIdentifierAreRefusedNamingBoth() throws Exception {
		try {
			Identifiers.plan(schema(new String[] { "T" }, new String[0][], new String[] { "T.a", "T__a" }));
			fail("a collision must be refused");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("'T.a'") && e.getMessage().contains("'T__a'"));
		}
		try {
			Identifiers.plan(schema(new String[] { "T" }, new String[0][], new String[] { "T.a b", "T.a-b" }));
			fail("a collision must be refused");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("T__a_b"));
		}
	}

	@Test
	public void renameChangesExactKeysAndStringsOnly() throws Exception {
		JSONObject in = new JSONObject("{\"a.b\": [\"a.b\", \"a.b x\", 1, true], \"k\": {\"a.b\": \"v\"}}");
		JSONObject out = (JSONObject) Identifiers.rename(in, java.util.Collections.singletonMap("a.b", "a__b"));
		assertEquals("a__b", out.getJSONArray("a__b").getString(0));
		assertEquals("a.b x", out.getJSONArray("a__b").getString(1)); // not a name: kept
		assertEquals(1, out.getJSONArray("a__b").getInt(2));
		assertEquals("v", out.getJSONObject("k").getString("a__b"));
		assertFalse(in.has("a__b")); // the input is not changed
	}

	/**
	 * #2711: the theory's names are replaced in the schema's positions only. A string spelled exactly like a name elsewhere (a
	 * description, a row label, a source, a subclass) is kept.
	 */
	@Test
	public void renameTheoryChangesTheSchemasPositionsOnly() throws Exception {
		JSONObject in = new JSONObject("{\"format\": \"T.a\", \"schema\": {\"types\": [\"T\"], \"order\": [\"T.a\"],"
				+ " \"fks\": [{\"name\": \"T.f\", \"src\": \"T\", \"dst\": \"T\"}], \"attrs\": [{\"name\": \"T.a\", \"etype\": \"T\", \"r\": 2}],"
				+ " \"subs\": {\"T\": [\"T.a\"]}}, \"subclass_shares\": {\"T.a\": 0.5},"
				+ " \"families\": {\"T.a\": {\"entity_type\": \"T\", \"source\": \"T.a\","
				+ " \"arcs\": [{\"attr\": \"T.a\", \"path\": [{\"fk\": \"T.f\", \"fwd\": true}], \"description\": \"T.a\"}],"
				+ " \"map\": {\"features\": [{\"attr\": \"T.a\", \"path\": [{\"fk\": \"T.f\"}], \"agg\": [\"T.a\", 1]}],"
				+ " \"gate\": {\"sub\": \"T.a\"}, \"rows\": [{\"label\": \"T.a\"}]}}}}");
		Map<String, String> plan = new java.util.TreeMap<String, String>();
		plan.put("T.a", "T__a");
		plan.put("T.f", "T__f");
		JSONObject out = Identifiers.renameTheory(in, plan);
		JSONObject schema = out.getJSONObject("schema");
		assertEquals("T__a", schema.getJSONArray("order").getString(0));
		assertEquals("T__f", schema.getJSONArray("fks").getJSONObject(0).getString("name"));
		assertEquals("T__a", schema.getJSONArray("attrs").getJSONObject(0).getString("name"));
		JSONObject fam = out.getJSONObject("families").getJSONObject("T__a");
		assertEquals("T__a", fam.getJSONArray("arcs").getJSONObject(0).getString("attr"));
		assertEquals("T__f", fam.getJSONArray("arcs").getJSONObject(0).getJSONArray("path").getJSONObject(0).getString("fk"));
		JSONObject feature = fam.getJSONObject("map").getJSONArray("features").getJSONObject(0);
		assertEquals("T__a", feature.getString("attr"));
		assertEquals("T__f", feature.getJSONArray("path").getJSONObject(0).getString("fk"));
		// spelled like a name, not in a name's position: kept
		assertEquals("T.a", out.getString("format"));
		assertEquals("T.a", schema.getJSONObject("subs").getJSONArray("T").getString(0));
		assertTrue(out.getJSONObject("subclass_shares").has("T.a"));
		assertEquals("T.a", fam.getString("source"));
		assertEquals("T.a", fam.getJSONArray("arcs").getJSONObject(0).getString("description"));
		assertEquals("T.a", feature.getJSONArray("agg").getString(0));
		assertEquals("T.a", fam.getJSONObject("map").getJSONObject("gate").getString("sub"));
		assertEquals("T.a", fam.getJSONObject("map").getJSONArray("rows").getJSONObject(0).getString("label"));
		assertFalse(in.getJSONObject("families").has("T__a")); // the input is not changed
	}

	/** #2711: the report gets the learner's names back on its families only; its own words are kept. */
	@Test
	public void renameReportChangesTheFamiliesOnly() throws Exception {
		JSONObject in = new JSONObject("{\"families\": {\"not_exported\": {\"fidelity\": \"not_exported\"}},"
				+ " \"hub_counts\": [{\"family\": \"not_exported\", \"node\": \"not_exported\"}], \"notes\": [\"not_exported\"]}");
		JSONObject out = Identifiers.renameReport(in, java.util.Collections.singletonMap("not_exported", "not exported"));
		assertEquals("not_exported", out.getJSONObject("families").getJSONObject("not exported").getString("fidelity"));
		assertEquals("not exported", out.getJSONArray("hub_counts").getJSONObject(0).getString("family"));
		assertEquals("not_exported", out.getJSONArray("hub_counts").getJSONObject(0).getString("node"));
		assertEquals("not_exported", out.getJSONArray("notes").getString(0));
	}

	@Test
	public void aMessageGetsTheLearnersNamesBackForWholeWordsOnly() {
		Map<String, String> plan = java.util.Collections.singletonMap("T.a", "T__a");
		assertEquals("T.a: parent T.a is not exported; T__a_any0 kept",
				TheoryExporter.learnersNames("T__a: parent T__a is not exported; T__a_any0 kept", plan));
	}

	// --- the export -------------------------------------------------------------------------------------------------

	@Test
	public void anImportedTheoryIsWrittenWithIdentifiersAndTheReportMapsThemBack() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(read("theory.json"), "Imported");
		assertNotNull(mebn.getDomainResidentNode("Region__TerrainType"));
		assertNull(mebn.getDomainResidentNode("Region.TerrainType"));
		JSONObject report = exporter.getReport();
		assertTrue(report.getJSONObject("families").has("Region.TerrainType")); // the learner's names
		assertEquals("Region__TerrainType", report.getJSONObject("names").getString("Region.TerrainType"));
		assertEquals("Object__Location", report.getJSONObject("names").getString("Object.Location"));
		assertFalse(report.getJSONObject("names").has("Region")); // a valid name is not listed
	}

	@Test
	public void aGeneratedTheoryIsExportedAsBefore() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.export(new JSONObject(new String(
				IdentifiersTest.class.getResourceAsStream("/same-parent/theory.json").readAllBytes(), StandardCharsets.UTF_8)), "S");
		assertFalse(exporter.getReport().has("names"));
	}

	@Test
	public void theQueriesOfAnImportedTheoryGiveTheLearnersPosteriors() throws Exception {
		JSONObject theory = read("theory.json");
		JSONObject fx = read("findings.json");
		JSONArray queries = fx.getJSONArray("queries");
		JSONArray order = fx.getJSONObject("states").getJSONArray("order");
		double worst = 0;
		for (int q = 0; q < queries.length(); q++) {
			JSONObject query = queries.getJSONObject(q);
			String attr = query.getString("attr"); // a learner's name, Table.Column
			// as RoundTripTest: the attributes before attr in the learner's order are observed, so the posterior is attr's row
			java.util.List<String> before = new ArrayList<String>();
			for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
				before.add(order.getString(k));
			}
			TheoryExporter exporter = new TheoryExporter();
			MultiEntityBayesianNetwork mebn = exporter.export(theory, "Imported");
			Findings.load(mebn, fx, before); // the findings file and the observed attributes are in the learner's names
			double[] got = RoundTrip.query(mebn, exporter, attr, query.getString("entity")).marginals;
			JSONArray want = query.getJSONArray("expected");
			assertEquals(attr, want.length(), got.length);
			for (int i = 0; i < got.length; i++) {
				worst = Math.max(worst, Math.abs(want.getDouble(i) - got[i]));
				assertEquals(attr + "(" + query.getString("entity") + ") state " + i, want.getDouble(i), got[i], 1e-6);
			}
		}
		System.out.println("IMPORTED " + queries.length() + " queries, worst difference " + worst);
	}

	/**
	 * #2711: an entity instance spelled exactly like a template's name ({@code Region.TerrainType}) is a data value: the findings
	 * file's names are written as identifiers, its values are not. The region the first query asks about is renamed so, and the
	 * query gives the same posterior.
	 */
	@Test
	public void anInstanceSpelledLikeANameIsKeptAsItIs() throws Exception {
		JSONObject theory = read("theory.json");
		JSONObject first = read("findings.json").getJSONArray("queries").getJSONObject(0);
		String region = first.getString("entity");
		String attr = first.getString("attr");
		assertEquals("the first query asks about the first template", "Region.TerrainType", attr);
		String text = read("findings.json").toString().replace("\"" + region + "\"", "\"" + attr + "\"");
		JSONObject fx = new JSONObject(text);

		JSONObject written = Findings.written(fx);
		assertTrue(written.getJSONObject("relations").has("Object__Location")); // a name: written as its identifier
		assertTrue(written.getJSONObject("entities").getJSONArray("Region").toList().contains(attr)); // a value: kept
		assertFalse(written.getJSONObject("entities").getJSONArray("Region").toList().contains("Region__TerrainType"));

		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(theory, "Imported");
		Findings.load(mebn, fx, new ArrayList<String>()); // nothing before the first template is observed
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName(attr));
		double[] got = RoundTrip.query(mebn, exporter, attr, attr).marginals;
		JSONArray want = first.getJSONArray("expected");
		for (int i = 0; i < got.length; i++) {
			assertEquals("state " + i, want.getDouble(i), got[i], 1e-6);
		}
	}
}
