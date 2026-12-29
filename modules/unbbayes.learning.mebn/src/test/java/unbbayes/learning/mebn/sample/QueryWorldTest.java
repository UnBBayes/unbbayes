package unbbayes.learning.mebn.sample;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.TheoryExporter;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;

/** {@link QueryWorld}: a query on the sampled world only (#2567). */
public class QueryWorldTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** The committed Fraud population as a call: its entities, its given relations as findings, one question. */
	private static JSONObject fraudCall() throws Exception {
		JSONObject pop = new JSONObject(new String(Files.readAllBytes(
				new File(GrounderTest.SAMPLES, "fraud-in-public-procurement-v04.population.json").toPath()), StandardCharsets.UTF_8));
		JSONArray findings = new JSONArray();
		JSONArray relations = pop.getJSONArray("relations");
		for (int i = 0; i < relations.length(); i++) {
			JSONObject r = relations.getJSONObject(i);
			findings.put(new JSONObject().put("node", r.getString("node")).put("arguments", r.getJSONArray("args"))
					.put("state", r.getString("value")));
		}
		String procurement = pop.getJSONObject("entities").getJSONArray("Procurement").getString(0);
		JSONArray queries = new JSONArray().put(new JSONObject().put("node", "doFurtherInvestigation")
				.put("arguments", new JSONArray().put(procurement)));
		return new JSONObject().put("entities", pop.getJSONObject("entities")).put("findings", findings).put("queries", queries);
	}

	private String run(JSONObject call, int expectedExit) throws Exception {
		File f = tmp.newFile("call.json");
		Files.write(f.toPath(), call.toString().getBytes(StandardCharsets.UTF_8));
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		int code = QueryWorld.run(new String[] {GrounderTest.FRAUD.getPath(), f.getPath()}, new PrintStream(out, true, "UTF-8"),
				new PrintStream(new ByteArrayOutputStream(), true, "UTF-8"));
		String text = new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
		assertEquals(text, expectedExit, code);
		return text;
	}

	/**
	 * The Fraud model file stores an entity of its own ({@code procurement1}). HeadlessMebn keeps it, so its context node
	 * {@code isProcurementFinished} is unknown and the SSBN fails; QueryWorld removes it, as the sampler does, and answers.
	 */
	@Test
	public void theModelsOwnEntitiesAreRemovedBeforeTheQuery() throws Exception {
		JSONObject call = fraudCall();
		HeadlessMebn.Model raw = HeadlessMebn.load(GrounderTest.FRAUD);
		assertTrue(raw.getMebn().getObjectEntityContainer().getEntityInstanceByName("procurement1") != null);
		try {
			HeadlessMebn.query(raw, QueryWorld.entities(call), QueryWorld.findings(call), QueryWorld.questions(call),
					new HeadlessMebn.Options());
			fail("the stray procurement1 should leave a context node unknown");
		} catch (HeadlessMebn.HeadlessMebnException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("procurement1"));
		}
		JSONObject result = new JSONObject(run(call, 0));
		JSONObject answer = result.getJSONArray("answers").getJSONObject(0);
		assertEquals("doFurtherInvestigation", answer.getString("node"));
		// each answer says where its marginals come from (#2792): the junction tree's float32 here; float64 when the findings are
		// too improbable for floats, a case HeadlessMebnTest covers (QueryWorld prints HeadlessMebn's JSON as it is)
		assertEquals("float32", answer.getString("precision"));
		double sum = 0;
		for (int i = 0; i < answer.getJSONArray("marginals").length(); i++) {
			sum += answer.getJSONArray("marginals").getDouble(i);
		}
		assertEquals(1.0, sum, 1e-5);
	}

	/**
	 * After loading, the model's own procurement1 is gone; and every finding of the call reaches the engine: the given relations and a
	 * drawn attribute, each asked back, come with probability 1 on the state the call gave.
	 */
	@Test
	public void theStrayEntityIsGoneAndEveryFindingOfTheWorldIsPresent() throws Exception {
		assertNull(QueryWorld.load(GrounderTest.FRAUD).getMebn().getObjectEntityContainer().getEntityInstanceByName("procurement1"));
		JSONObject call = fraudCall();
		JSONArray findings = call.getJSONArray("findings");
		findings.put(new JSONObject().put("node", "hasCriminalHistory").put("arguments", new JSONArray().put("p1"))
				.put("state", "NeverInvestigated"));
		JSONArray queries = new JSONArray();
		JSONArray expected = new JSONArray();
		for (int i = 0; i < findings.length(); i++) {
			JSONObject f = findings.getJSONObject(i);
			String node = f.getString("node");
			if (node.equals("isProcurementFinished") || node.equals("hasCriminalHistory")) {
				queries.put(new JSONObject().put("node", node).put("arguments", f.getJSONArray("arguments")));
				expected.put(f.getString("state"));
			}
		}
		assertEquals(3, queries.length());
		call.put("queries", queries);
		JSONArray answers = new JSONObject(run(call, 0)).getJSONArray("answers");
		for (int i = 0; i < answers.length(); i++) {
			JSONObject a = answers.getJSONObject(i);
			int k = a.getJSONArray("states").toList().indexOf(expected.getString(i));
			assertTrue(a.toString(), k >= 0);
			assertEquals(a.toString(), 1.0, a.getJSONArray("marginals").getDouble(k), 1e-5);
		}
	}

	/**
	 * #3015: a call with {@code "checked": true} gets the posterior of the pass in logarithms for every question, and it is the engine's own
	 * within a float's reach. When that pass couldn't run for one of them, there is no answer, and the reason is given.
	 */
	@Test
	public void aCheckedCallHasTheNumbersOfThePassInLogarithmsOrNoAnswer() throws Exception {
		JSONObject answer = new JSONObject(run(fraudCall().put("checked", true), 0)).getJSONArray("answers").getJSONObject(0);
		JSONArray floats = answer.getJSONArray("marginals"), exact = answer.getJSONArray("doubleMarginals");
		assertEquals(floats.length(), exact.length());
		for (int i = 0; i < exact.length(); i++) {
			assertEquals(floats.getDouble(i), exact.getDouble(i), 1e-5);
		}
		JSONObject result = new JSONObject().put("answers", new JSONArray().put(answer));
		assertNull(QueryWorld.unchecked(result));
		answer.remove("doubleMarginals");
		answer.put("doubleError", "out of memory");
		String why = QueryWorld.unchecked(result);
		assertTrue(why, why.contains("doFurtherInvestigation") && why.contains("out of memory"));
	}

	/** The limits of a query reach the engine: one cell is too few for any clique (#2886). A bad option is a usage error. */
	@Test
	public void theLimitsOfAQueryReachTheEngine() throws Exception {
		File f = tmp.newFile("limits.json");
		Files.write(f.toPath(), fraudCall().toString().getBytes(StandardCharsets.UTF_8));
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		PrintStream quiet = new PrintStream(new ByteArrayOutputStream(), true, "UTF-8");
		String[] model = {GrounderTest.FRAUD.getPath(), f.getPath()};
		assertEquals(2, QueryWorld.run(new String[] {model[0], model[1], "--max-cells", "1"}, new PrintStream(out, true, "UTF-8"), quiet));
		String text = new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
		assertTrue(text, new JSONObject(text).has("error"));
		assertEquals(0, QueryWorld.run(new String[] {model[0], model[1], "--max-cells", "1000000", "--timeout-ms", "600000"}, quiet, quiet));
		assertEquals(1, QueryWorld.run(new String[] {model[0], model[1], "--max-cells"}, quiet, quiet));
		assertEquals(1, QueryWorld.run(new String[] {model[0], model[1], "--max-cells", "many"}, quiet, quiet));
		assertEquals(1, QueryWorld.run(new String[] {model[0], model[1], "--kb", "facts.plm"}, quiet, quiet));
	}

	/**
	 * #4178: with 2 houses whose town nobody knows, each counts in every town, and the answer is right. With 30, the table over them would be
	 * too large, so MEBN leaves them out. Its answer is then a wrong one, and the result says so.
	 */
	@Test
	public void anAnswerWithoutTheUnknownLinksSaysSo() throws Exception {
		JSONObject theory = new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"Town\",\"House\"],\"fks\":["
				+ "{\"name\":\"town\",\"src\":\"House\",\"dst\":\"Town\"}],\"attrs\":[{\"name\":\"Red\",\"etype\":\"House\",\"r\":2},"
				+ "{\"name\":\"Style\",\"etype\":\"Town\",\"r\":2}],\"subs\":{},\"order\":[\"Red\",\"Style\"]},\"families\":{"
				+ "\"Red\":{\"entity_type\":\"House\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.7,0.3]]}},"
				+ "\"Style\":{\"entity_type\":\"Town\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[{\"path\":[{\"fk\":\"town\",\"fwd\":false}],"
				+ "\"attr\":\"Red\",\"agg\":[\"ANY\",1]}],\"gate\":null,\"table\":[[0.9,0.1],[0.2,0.8]]}}}}");
		File model = new File(tmp.getRoot(), "towns.ubf");
		TheoryExporter exporter = new TheoryExporter();
		exporter.save(exporter.export(theory, "Towns"), model);
		for (int houses : new int[] { 2, 30 }) {
			JSONArray names = new JSONArray();
			for (int i = 0; i < houses; i++) {
				names.put("h" + i);
			}
			JSONObject call = new JSONObject().put("checked", true).put("entities", new JSONObject().put("Town", new JSONArray("[\"t0\",\"t1\"]")).put("House", names))
					.put("queries", new JSONArray("[{\"node\":\"Style\",\"arguments\":[\"t0\"]}]"));
			File f = new File(tmp.getRoot(), houses + ".json");
			Files.write(f.toPath(), call.toString().getBytes(StandardCharsets.UTF_8));
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			int code = QueryWorld.run(new String[] { model.getPath(), f.getPath() }, new PrintStream(out, true, "UTF-8"), System.err);
			JSONObject result = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
			assertEquals(result.toString(), 0, code);
			double got = result.getJSONArray("answers").getJSONObject(0).getJSONArray("doubleMarginals").getDouble(1);
			double right = 0.8 - 0.7 * Math.pow(1 - 0.3 / 2, houses); // each house is in t0 with 1/2 and red with 0.3
			if (houses == 2) {
				assertEquals(right, got, 1e-6);
				assertTrue("a right answer: " + result, !result.has("leftOut") && result.getJSONArray("warnings").length() > 0);
			} else {
				assertTrue(got + " and not " + right, Math.abs(right - got) > 0.1);
				assertTrue(result.toString(), result.getString("leftOut").contains("30") && !result.getString("leftOut").contains("\n"));
			}
		}
	}

	/** A call without questions is an error in JSON with exit code 2; a wrong command line is exit code 1. */
	@Test
	public void errorsAreJsonAndBadCommandLinesAreUsage() throws Exception {
		JSONObject call = fraudCall();
		call.remove("queries");
		String text = run(call, 2);
		assertTrue(text, new JSONObject(text).getJSONObject("error").getString("message").contains("queries"));
		List<String> none = new ArrayList<String>();
		assertEquals(1, QueryWorld.run(none.toArray(new String[0]), System.out, new PrintStream(new ByteArrayOutputStream())));
	}
}
