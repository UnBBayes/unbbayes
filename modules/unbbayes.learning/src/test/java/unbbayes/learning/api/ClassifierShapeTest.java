package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import java.util.HashSet;
import java.util.Set;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.StructureConstraints;

public class ClassifierShapeTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void theTreeJoinsTheCluesThatGoTogether() throws Exception {
		List<String> lines = new ArrayList<String>();
		lines.add("D,A,B,C");
		for (int i = 0; i < 64; i++) {
			String a = (i & 1) == 0 ? "x" : "y";
			// B is A nearly always, C has nothing to do with them
			String b = i % 16 == 15 ? "x" : a;
			lines.add(((i & 8) == 0 ? "p" : "q") + "," + a + "," + b + "," + ((i & 2) == 0 ? "u" : "v"));
		}
		lines.add("p,?,x,u");
		File file = folder.newFile();
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
		Map<String, String> tree = ClassifierShape.tree(LearningData.read(file), "D", Arrays.asList("A", "B", "C"));
		// three clues: one is the root, each other one has one parent among them
		assertEquals(2, tree.size());
		assertTrue(tree.toString(), "A".equals(tree.get("B")) || "B".equals(tree.get("A")));
		assertTrue(ClassifierShape.tree(LearningData.read(file), "D", Arrays.asList("A")).isEmpty());
	}

	@Test(expected = IllegalStateException.class)
	public void moreCasesThanAnIntHoldsAreRefused() throws Exception {
		List<String> lines = new ArrayList<String>();
		lines.add("D,A,B,count");
		for (int i = 0; i < 16; i++) {
			lines.add(((i & 8) == 0 ? "p," : "q,") + "x" + (i & 1) + ",y" + (i & 2) + ",200000000");
		}
		File file = folder.newFile();
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
		ClassifierShape.tree(LearningData.from(file).countColumn("count").read(), "D", Arrays.asList("A", "B"));
	}

	@Test(expected = IllegalStateException.class)
	public void cluesOfVeryManyValuesAreRefused() throws Exception {
		List<String> lines = new ArrayList<String>();
		lines.add("D,A,B");
		for (int i = 0; i < 2000; i++) {
			lines.add((i % 2 == 0 ? "p" : "q") + ",a" + i + ",b" + i);
		}
		File file = folder.newFile();
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
		ClassifierShape.tree(LearningData.read(file), "D", Arrays.asList("A", "B"));
	}

	/** The old code also compares what is predicted with each clue: its values, squared, times the clue's. */
	@Test(expected = IllegalStateException.class)
	public void veryManyValuesToPredictAreRefused() throws Exception {
		List<String> lines = new ArrayList<String>();
		lines.add("D,A,B");
		for (int i = 0; i < 1100; i++) {
			lines.add("d" + i + ",x" + (i & 1) + ",y" + (i & 2));
		}
		File file = folder.newFile();
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
		ClassifierShape.tree(LearningData.read(file), "D", Arrays.asList("A", "B"));
	}

	@Test
	public void eachOnAtMostOneOtherLearnsTheArcsOfTheTreeAndNoOther() throws Exception {
		List<String> lines = new ArrayList<String>();
		lines.add("D,A,B,C");
		for (int i = 0; i < 48; i++) {
			String a = (i & 1) == 0 ? "x" : "y";
			String b = i % 16 == 15 ? "x" : a;
			lines.add((i % 3 == 0 ? "p" : "q") + "," + a + "," + b + "," + ((i & 2) == 0 ? "u" : "v"));
		}
		File file = folder.newFile();
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
		LearningData data = LearningData.read(file);
		List<String> clues = Arrays.asList("A", "B", "C");
		Map<String, String> tree = ClassifierShape.tree(data, "D", clues);
		Set<String> expected = new HashSet<String>();
		for (String clue : clues) {
			expected.add("D>" + clue);
		}
		for (Map.Entry<String, String> arc : tree.entrySet()) {
			expected.add(arc.getValue() + ">" + arc.getKey());
		}
		// B is before A in the file's order here: what a clue depends on needn't come before it
		ProbabilisticNetwork network = new LearningRun(ClassifierShape
				.onAtMostOneOther(LearningRequest.of(data).variables(Arrays.asList("A", "D", "B", "C")), "D").build())
						.learn().createNetwork();
		Set<String> arcs = new HashSet<String>();
		for (Edge edge : network.getEdges()) {
			arcs.add(edge.getOriginNode().getName() + ">" + edge.getDestinationNode().getName());
		}
		assertEquals(expected, arcs);
		// one more case than was seen of each value, as Tools > TAN fills its tables: 16 rows of p and 32 of q
		PotentialTable table = ((ProbabilisticNode) network.getNode("D")).getProbabilityFunction();
		assertEquals(17 / 50f, table.getValue(0), 1e-6);
	}

	@Test
	public void asTheDataSayRequiresAnArcToEachClue() {
		StructureConstraints knowledge = ClassifierShape.asTheDataSay("D", Arrays.asList("A", "B"));
		assertTrue(knowledge.isRequired("D", "A") && knowledge.isRequired("D", "B"));
		assertTrue(!knowledge.isAllowed("A", "D"));
	}
}
