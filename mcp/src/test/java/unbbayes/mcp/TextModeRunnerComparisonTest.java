package unbbayes.mcp;

import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.example.TextModeRunner;

/**
 * query returns the same numbers as the core's command-line runner ({@link TextModeRunner}: -n -i -o)
 * on three example networks in the three formats (acceptance criterion of #138 step 1.3).
 */
public class TextModeRunnerComparisonTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final McpTools tools = Fixtures.tools(ServerConfig.of(Fixtures.root()));

	@Test
	public void testAsiaNet() throws Exception {
		compare("asia.net", "A", "yes", "X", "yes");
	}

	@Test
	public void testThreatAssessmentDne() throws Exception {
		compare("Threat_Assessment.dne", "Speed", "High", "IFF", "Mode4");
	}

	@Test
	public void testAlarmXmlbif() throws Exception {
		compare("alarm.xml", "HRBP", null, "BP", null);
	}

	/**
	 * @param findings node, state pairs; a null state means the node's first state
	 */
	private void compare(String network, String... findings) throws Exception {
		JSONObject opened = tools.call("open_network", new JSONObject().put("path", Fixtures.path(network)));
		assertTrue(opened.toString(), opened.getBoolean("ok"));
		JSONArray nodes = opened.getJSONObject("data").getJSONArray("nodes");
		JSONObject evidence = new JSONObject();
		StringBuilder evidenceFile = new StringBuilder("# written by TextModeRunnerComparisonTest\n");
		for (int i = 0; i < findings.length; i += 2) {
			String node = findings[i];
			List<String> states = new ArrayList<String>();
			for (int n = 0; n < nodes.length(); n++) {
				if (nodes.getJSONObject(n).getString("name").equals(node)) {
					JSONArray names = nodes.getJSONObject(n).getJSONArray("states");
					for (int k = 0; k < names.length(); k++) {
						states.add(names.getString(k));
					}
				}
			}
			String state = findings[i + 1] == null ? states.get(0) : findings[i + 1];
			evidence.put(node, state);
			// EvidenceIO reads "node index" with 1-based indices (state names with digits or dots would not tokenise)
			evidenceFile.append(node).append(' ').append(states.indexOf(state) + 1).append('\n');
		}
		JSONObject query = tools.call("query", new JSONObject().put("evidence", evidence));
		assertTrue(query.toString(), query.getBoolean("ok"));
		JSONObject result = query.getJSONObject("data");

		File in = temp.newFile("evidence.txt");
		Files.write(in.toPath(), evidenceFile.toString().getBytes(StandardCharsets.UTF_8));
		File out = temp.newFile("out.txt");
		TextModeRunner runner = TextModeRunner.newInstance(new String[] {
				"-n", Fixtures.path(network), "-i", in.getPath(), "-o", out.getPath() });
		runner.run();
		Map<String, float[]> expected = new LinkedHashMap<String, float[]>();
		for (String line : Files.readAllLines(out.toPath(), StandardCharsets.UTF_8)) {
			if (line.trim().isEmpty() || line.startsWith("#")) {
				continue;
			}
			int equals = line.indexOf('=');
			String[] values = line.substring(equals + 1).split(",");
			float[] numbers = new float[values.length];
			for (int i = 0; i < values.length; i++) {
				numbers[i] = Float.parseFloat(values[i]);
			}
			expected.put(line.substring(0, equals), numbers);
		}

		long chance = 0;
		for (int n = 0; n < nodes.length(); n++) {
			chance += nodes.getJSONObject(n).getString("type").equals("chance") ? 1 : 0;
		}
		JSONArray posteriors = result.getJSONArray("posteriors");
		assertEquals(network, chance, (long) posteriors.length());
		for (int p = 0; p < posteriors.length(); p++) {
			JSONObject posterior = posteriors.getJSONObject(p);
			float[] reference = expected.get(posterior.getString("node"));
			assertTrue(network + ": TextModeRunner printed " + expected.keySet(), reference != null);
			JSONArray values = posterior.getJSONArray("probabilities");
			assertEquals(reference.length, values.length());
			for (int i = 0; i < reference.length; i++) {
				// the same algorithm on the same file: the same float, printed the same way
				assertEquals(network + " " + posterior.getString("node") + " state " + i,
						Double.parseDouble(Float.toString(reference[i])), values.getDouble(i), 0.0);
			}
		}
		assertTrue(network + ": the evidence changed something", result.getDouble("probabilityOfEvidence") < 1.0);
	}
}
