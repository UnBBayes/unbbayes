package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning;
import unbbayes.learning.virtualevidence.VirtualEvidenceParameterLearning;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The network of clues is made from the header of a file of scores (#3138). */
public class ClueScoresTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private File file(String... lines) throws Exception {
		File file = folder.newFile();
		Files.write(file.toPath(), Arrays.asList(lines), StandardCharsets.UTF_8);
		return file;
	}

	@Test
	public void theNetworkComesFromTheHeaderAndIsTrainedFromTheSameFile() throws Exception {
		File file = file("Disease,Cough,Fever", "flu,0.9,0.8", "cold,0.7,0.1", "flu,0.5,high", "cold,1.5,0.2");
		ClueScores scores = ClueScores.of(LearningData.read(file), "Disease");
		assertTrue(scores.areScores());
		assertEquals(Arrays.asList("Cough", "Fever"), scores.getClues());
		assertEquals("[row 3, Fever: \"high\", row 4, Cough: \"1.5\"]", scores.getBadCells().toString());

		ProbabilisticNetwork network = scores.createNetwork();
		ProbabilisticNode cough = (ProbabilisticNode) network.getNode("Cough");
		assertEquals(2, network.getEdges().size());
		assertEquals("Disease", cough.getParents().get(0).getName());
		assertEquals("true", cough.getStateAt(0));
		assertEquals(0.5f, cough.getProbabilityFunction().getValue(0), 0);

		try (InputStream data = new FileInputStream(file)) {
			VirtualEvidenceParameterLearning kit = CSVLikelihoodEvidenceParameterLearning.getInstance(network, data);
			kit.run();
			// the kit leaves out the cells that were named
			assertEquals(2, ((CSVLikelihoodEvidenceParameterLearning) kit).getSkippedCells().size());
		}
		assertTrue(cough.getProbabilityFunction().getValue(0) > 0.5f);
	}

	@Test
	public void aFileOfWordsKeepsOnlyTheFirstBadCells() throws Exception {
		String[] lines = new String[1001];
		lines[0] = "C,A";
		for (int i = 1; i < lines.length; i++) {
			lines[i] = "x,word";
		}
		ClueScores scores = ClueScores.of(LearningData.read(file(lines)), "C");
		assertEquals(1000, scores.getBadCellCount());
		assertEquals(ClueScores.MOST_BAD_CELLS, scores.getBadCells().size());
		assertEquals(0, scores.getBadCells().get(0).getRow());
	}

	@Test
	public void statesAreNotScores() throws Exception {
		LearningData chest = LearningData.read(new File("examples/Chest_Clinic.txt"));
		assertFalse(ClueScores.of(chest, chest.getNames().get(0)).areScores());
		assertFalse("only 0 and 1 are states",
				ClueScores.of(LearningData.read(file("C,A", "x,0", "y,1", "x,1")), "C").areScores());
	}

	@Test(expected = IllegalArgumentException.class)
	public void theColumnToPredictMustBeThere() throws Exception {
		ClueScores.of(LearningData.read(file("C,A", "x,0.2")), "D");
	}

	@Test
	public void trainsFromAFileThatThePageReads() throws Exception {
		ProbabilisticNetwork plain = ClueScores
				.of(LearningData.read(file("D,Cough,Fever", "flu,0.9,0.8", "cold,0.2,0.1", "flu,0.7,0.6")), "D").train()
				.getNetwork();
		// semicolons, two columns that differ only in capitals, and a row with nothing to predict
		ClueScores.Trained trained = ClueScores.of(LearningData.read(file("D;Cough;cough", "flu;0.9;0.8",
				"cold;0.2;0.1", "?;0.5;0.5", "flu;0.7;0.6")), "D").train();
		assertEquals(1, trained.getRowsLeftOut());
		assertEquals(table(plain, "Cough"), table(trained.getNetwork(), "Cough"));
		assertEquals(table(plain, "Fever"), table(trained.getNetwork(), "cough"));
		assertEquals(table(plain, "D"), table(trained.getNetwork(), "D"));
		String note = (String) trained.getNetwork().getProperty(unbbayes.learning.LearnedFromFileNote.PROPERTY);
		assertTrue(note, note.contains("\"cough\"") && !note.contains("\"c0\""));
	}

	/** A row that stands for millions of cases is read once, not written out millions of times. */
	@Test(timeout = 60000)
	public void trainsAFileWithLargeCounts() throws Exception {
		ProbabilisticNetwork network = ClueScores.of(LearningData.from(file("D,Cough,count", "flu,0.9,400000000",
				"cold,0.2,300000000", "flu,0.4,100000000")).countColumn("count").read(), "D").train().getNetwork();
		// P(flu) = 5/8; Cough true given flu = (4 * 0.9 + 1 * 0.4) / 5
		assertEquals(0.625, Math.max(table(network, "D").get(0), table(network, "D").get(1)), 1e-6);
		assertTrue(table(network, "Cough").toString(), table(network, "Cough").stream().anyMatch(v -> Math.abs(v - 0.8) < 1e-6));
	}

	/** Columns named like the names that stand in while the trainer runs are still found by their own. */
	@Test
	public void findsEachColumnByItsOwnName() throws Exception {
		ProbabilisticNetwork plain = ClueScores
				.of(LearningData.read(file("D,A,B", "flu,0.9,0.8", "cold,0.2,0.1", "flu,0.7,0.6")), "D").train()
				.getNetwork();
		ProbabilisticNetwork network = ClueScores
				.of(LearningData.read(file("class,c2,C1", "flu,0.9,0.8", "cold,0.2,0.1", "flu,0.7,0.6")), "class").train()
				.getNetwork();
		for (String name : new String[] { "class", "c2", "C1" }) {
			assertEquals(name, network.getNode(name).getName());
		}
		assertEquals(table(plain, "A"), table(network, "c2"));
		assertEquals(table(plain, "B"), table(network, "C1"));
	}

	private static java.util.List<Float> table(ProbabilisticNetwork network, String name) {
		ProbabilisticNode node = (ProbabilisticNode) network.getNodes().stream().filter(n -> n.getName().equals(name))
				.findFirst().get();
		java.util.List<Float> values = new java.util.ArrayList<Float>();
		for (int i = 0; i < node.getProbabilityFunction().tableSize(); i++) {
			values.add(node.getProbabilityFunction().getValue(i));
		}
		return values;
	}
}
