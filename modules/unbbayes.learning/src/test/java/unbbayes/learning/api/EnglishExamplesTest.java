package unbbayes.learning.api;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The English example files differ from the Portuguese ones in the names only, and learn the same network (#3137). */
public class EnglishExamplesTest {

	private static final String EXAMPLES = "examples/";
	private static final String PORTUGUESE_UPDATE = "../unbbayes.learning.incrementalLearning/examples/";

	@Test
	public void theRowsAreTheSame() throws IOException {
		assertSameRows(EXAMPLES + "Chest_Clinic.txt", EXAMPLES + "Chest_Clinic_en.txt");
		assertSameRows(PORTUGUESE_UPDATE + "Chest_Clinic_new_cases.txt", EXAMPLES + "Chest_Clinic_new_cases_en.txt");
	}

	/** Every method: the names of the columns decide no tie (#4114). */
	@Test
	public void bothDataFilesLearnTheSameNetwork() throws Exception {
		for (LearningMethod method : LearningMethod.values()) {
			assertSameNetwork(method.name(), learn(EXAMPLES + "Chest_Clinic.txt", method),
					learn(EXAMPLES + "Chest_Clinic_en.txt", method));
		}
	}

	@Test
	public void theLearnedNetworkIsThePortugueseOneWithEnglishNames() throws Exception {
		ProbabilisticNetwork english = open(EXAMPLES + "Chest_Clinic_learned_en.net");

		assertSameNetwork("learned", open(PORTUGUESE_UPDATE + "Chest_Clinic_learned.net"), english);
		assertEquals("the new rows name the nodes", Arrays.asList(firstLine(EXAMPLES + "Chest_Clinic_new_cases_en.txt")),
				names(english));
	}

	private static ProbabilisticNetwork learn(String path, LearningMethod method) throws Exception {
		LearningData data = LearningData.read(new File(path));
		return new LearningRun(LearningRequest.of(data).method(method).build()).learn().createNetwork();
	}

	private static ProbabilisticNetwork open(String path) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(path));
	}

	private static void assertSameNetwork(String of, ProbabilisticNetwork portuguese, ProbabilisticNetwork english)
			throws Exception {
		assertEquals(of, arcs(portuguese), arcs(english));
		portuguese.compile();
		english.compile();
		for (int i = 0; i < portuguese.getNodeCount(); i++) {
			ProbabilisticNode a = (ProbabilisticNode) portuguese.getNodeAt(i);
			ProbabilisticNode b = (ProbabilisticNode) english.getNodeAt(i);
			assertArrayEquals(of + " table of " + b.getName(), table(a), table(b), 1e-6f);
			for (int state = 0; state < a.getStatesSize(); state++) {
				assertEquals(of + " " + b.getName(), a.getStateAt(state), b.getStateAt(state));
				assertEquals(of + " percentage of " + b.getName(), a.getMarginalAt(state), b.getMarginalAt(state), 1e-6f);
			}
		}
	}

	/** The arcs by the places of their nodes. */
	private static List<String> arcs(ProbabilisticNetwork network) {
		List<String> arcs = new ArrayList<String>();
		for (Edge arc : network.getEdges()) {
			arcs.add(network.getNodes().indexOf(arc.getOriginNode()) + ">"
					+ network.getNodes().indexOf(arc.getDestinationNode()));
		}
		java.util.Collections.sort(arcs);
		return arcs;
	}

	private static float[] table(ProbabilisticNode node) {
		float[] values = new float[node.getProbabilityFunction().tableSize()];
		for (int i = 0; i < values.length; i++) {
			values[i] = node.getProbabilityFunction().getValue(i);
		}
		return values;
	}

	private static List<String> names(ProbabilisticNetwork network) {
		List<String> names = new ArrayList<String>();
		for (Node node : network.getNodes()) {
			names.add(node.getName());
		}
		return names;
	}

	private static String[] firstLine(String path) throws IOException {
		return Files.readAllLines(new File(path).toPath(), StandardCharsets.UTF_8).get(0).trim().split("\\s+");
	}

	private static void assertSameRows(String portuguese, String english) throws IOException {
		List<String> a = Files.readAllLines(new File(portuguese).toPath(), StandardCharsets.UTF_8);
		List<String> b = Files.readAllLines(new File(english).toPath(), StandardCharsets.UTF_8);
		assertEquals(a.subList(1, a.size()), b.subList(1, b.size()));
	}
}
