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
		File file = folder.newFile("scores.csv");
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
}
