package unbbayes.learning.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Translator;

/** The scripts that the exporter writes, with its count nodes (#2174), translate to LPD 2 without a warning and give the same tables (#3164). */
public class TranslatedScriptsTest {

	/** how many questions of each theory are asked with both scripts; GoldenTheoriesTest asks all of them with the old ones */
	private static final int QUESTIONS = 10;

	private int scripts;
	private int tables;

	@After
	public void dropTheProbe() {
		RoundTrip.networkProbe = null;
	}

	private static JSONObject read(File f) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	private void translate(MultiEntityBayesianNetwork mebn, String label) {
		for (ResidentNode node : mebn.getDomainResidentNodes()) {
			String script = node.getTableFunction();
			if (script == null || script.trim().isEmpty()) {
				continue;
			}
			Lpd2Translator.Result result = Lpd2Translator.translate(script, node);
			assertNull(label + " " + node.getName() + ": " + result.getReason() + "\n" + script, result.getReason());
			assertEquals(label + " " + node.getName() + "\n" + script, "[]", result.getWarnings().toString());
			node.setTableFunction(result.getScript());
			scripts++;
		}
	}

	private interface Question {
		void ask(MultiEntityBayesianNetwork mebn, TheoryExporter exporter) throws Exception;
	}

	private void compare(JSONObject theory, String label, Question question) throws Exception {
		List<Map<String, float[]>> found = new ArrayList<Map<String, float[]>>();
		for (boolean translated : new boolean[] { false, true }) {
			TheoryExporter exporter = new TheoryExporter();
			MultiEntityBayesianNetwork mebn = exporter.export(theory, label.substring(0, 1));
			if (translated) {
				translate(mebn, label);
			}
			Map<String, float[]> cells = new TreeMap<String, float[]>();
			RoundTrip.networkProbe = net -> {
				for (Node n : net.getNodes()) {
					if (n instanceof ProbabilisticNode) {
						PotentialTable table = ((ProbabilisticNode) n).getProbabilityFunction();
						StringBuilder key = new StringBuilder();
						for (int i = 0; i < table.getVariablesSize(); i++) {
							key.append(table.getVariableAt(i).getName()).append(' ');
						}
						float[] values = new float[table.tableSize()];
						for (int i = 0; i < values.length; i++) {
							values[i] = table.getValue(i);
						}
						cells.put(key.toString(), values);
					}
				}
			};
			question.ask(mebn, exporter);
			found.add(cells);
		}
		assertEquals(label, found.get(0).keySet(), found.get(1).keySet());
		for (Map.Entry<String, float[]> each : found.get(0).entrySet()) {
			assertArrayEquals(label + ": " + each.getKey(), each.getValue(), found.get(1).get(each.getKey()), 1e-6f);
			tables++;
		}
	}

	@Test
	public void theTwentyTheories() throws Exception {
		String[] names = new File(GoldenTheoriesTest.DIR).list((dir, name) -> new File(dir, name).isDirectory());
		Arrays.sort(names);
		for (String name : names) {
			JSONObject theory = read(new File(GoldenTheoriesTest.DIR, name + "/theory.json"));
			JSONObject findings = read(new File(GoldenTheoriesTest.DIR, name + "/findings.json"));
			JSONArray order = findings.getJSONObject("states").getJSONArray("order");
			JSONArray queries = findings.getJSONArray("queries");
			int asked = 0;
			for (int q = 0; q < queries.length() && asked < QUESTIONS; q += Math.max(1, queries.length() / QUESTIONS)) {
				JSONObject query = queries.getJSONObject(q);
				if (RoundTripTest.cells(query).compareTo(java.math.BigInteger.valueOf(RoundTripTest.MAX_CELLS)) > 0) {
					continue;
				}
				List<String> before = new ArrayList<String>();
				for (int k = 0; k < order.length() && !order.getString(k).equals(query.getString("attr")); k++) {
					before.add(order.getString(k));
				}
				compare(theory, name + " question " + q, (mebn, exporter) -> {
					Findings.load(mebn, findings, before);
					RoundTrip.query(mebn, exporter, query.getString("attr"), query.getString("entity"));
				});
				asked++;
			}
		}
		System.out.println("TRANSLATED>> " + scripts + " scripts, " + tables + " tables");
		assertTrue("tables: " + tables, tables > 150);
	}

	@Test
	public void theCountNodes() throws Exception {
		HubCountTest.World world = HubCountTest.world(4, new int[] { 1, 2, 2, 3, 3, 3 }, new int[] { 1, 2, 2, 3, 3, 0 }, new int[] { 1, 0, 1, 2, 1, 1 });
		for (String[] question : new String[][] { { "W", "c1" }, { "V", "c4" }, { "Q", "p3" }, { "Q", "p0" } }) {
			compare(new JSONObject(HubCountTest.THEORY), "Hub " + question[0], (mebn, exporter) -> {
				Findings.load(mebn, HubCountTest.findings(world), Arrays.asList("Cause"));
				RoundTrip.query(mebn, exporter, question[0], question[1]);
			});
		}
	}
}
