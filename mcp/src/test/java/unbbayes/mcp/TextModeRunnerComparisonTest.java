package unbbayes.mcp;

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
import unbbayes.mcp.NetworkFacade.Finding;
import unbbayes.mcp.NetworkFacade.QueryResult;

/**
 * query returns the same numbers as the core's command-line runner ({@link TextModeRunner}: -n -i -o)
 * on three example networks in the three formats (acceptance criterion of #138 step 1.3).
 */
public class TextModeRunnerComparisonTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final NetworkFacade facade = new NetworkFacade(ServerConfig.of(Fixtures.root()));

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
		String id = facade.open(Fixtures.path(network)).id();
		Map<String, Finding> evidence = new LinkedHashMap<String, Finding>();
		StringBuilder evidenceFile = new StringBuilder("# written by TextModeRunnerComparisonTest\n");
		for (int i = 0; i < findings.length; i += 2) {
			String node = findings[i];
			List<String> states = facade.listNodes(id).stream().filter(n -> n.name().equals(node)).findFirst().get().states();
			String state = findings[i + 1] == null ? states.get(0) : findings[i + 1];
			evidence.put(node, Finding.state(state));
			// EvidenceIO reads "node index" with 1-based indices (state names with digits or dots would not tokenise)
			evidenceFile.append(node).append(' ').append(states.indexOf(state) + 1).append('\n');
		}
		QueryResult result = facade.query(id, evidence, null);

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

		long chance = facade.listNodes(id).stream().filter(n -> n.type().equals("chance")).count();
		assertEquals(network, chance, (long) result.posteriors().size());
		assertTrue(network + ": TextModeRunner printed " + expected.keySet(), expected.keySet().containsAll(result.posteriors().keySet()));
		for (Map.Entry<String, Map<String, Double>> posterior : result.posteriors().entrySet()) {
			float[] reference = expected.get(posterior.getKey());
			int i = 0;
			for (double value : posterior.getValue().values()) {
				// the same algorithm on the same file: the same float, printed the same way
				assertEquals(network + " " + posterior.getKey() + " state " + i, NetworkFacade.decimal(reference[i]), value, 0.0);
				i++;
			}
			assertEquals(reference.length, i);
		}
		assertTrue(network + ": the evidence changed something",
				result.probabilityOfEvidence() < 1.0);
	}
}
