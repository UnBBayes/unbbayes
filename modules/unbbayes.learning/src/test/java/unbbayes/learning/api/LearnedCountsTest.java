package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The learned network keeps the counts of its tables, also after a plain .net is saved and opened (#3137). */
public class LearnedCountsTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void aRootKeepsTheRowsOfEachStateAndTheAddedCase() throws Exception {
		ProbabilisticNetwork network = learn("a", "x", "x", "x", "y");

		PotentialTable counts = counts(network, network.getNode("a"));
		assertEquals(4, counts.getValue(0), 0); // three rows and the added case
		assertEquals(2, counts.getValue(1), 0);
	}

	@Test
	public void aPlainNetFileKeepsThem() throws Exception {
		// rows with a gap, so that some counts are expected ones and not whole numbers
		ProbabilisticNetwork network = learn("a b", "x x", "x x", "x x", "y y", "y y", "x ?", "? y", "x y");
		File file = folder.newFile("learned.net");

		new NetIO().save(file, network);
		ProbabilisticNetwork opened = (ProbabilisticNetwork) new NetIO().load(file);

		for (Node node : network.getNodes()) {
			PotentialTable before = counts(network, node);
			PotentialTable after = counts(opened, opened.getNode(node.getName()));
			assertEquals(before.tableSize(), after.tableSize());
			for (int cell = 0; cell < before.tableSize(); cell++) {
				assertEquals(node.getName(), before.getValue(cell), after.getValue(cell), 1e-4);
			}
		}
	}

	@Test
	public void aChangedTableIsNotReplacedByTheLearnedCounts() throws Exception {
		ProbabilisticNetwork network = learn("a", "x", "x", "x", "y");
		((ProbabilisticNode) network.getNode("a")).getProbabilityFunction().setValue(0, .9f);
		((ProbabilisticNode) network.getNode("a")).getProbabilityFunction().setValue(1, .1f);

		ProbabilisticNode opened = (ProbabilisticNode) saveAsDirichlet(network).getNode("a");

		assertEquals(.9f, opened.getProbabilityFunction().getValue(0), 1e-6);
	}

	@Test
	public void aNewStateStillMakesAFileThatOpens() throws Exception {
		ProbabilisticNetwork network = learn("a b", "x x", "x y", "y y", "y y");
		network.getNode("a").appendState("z");

		assertEquals(3, saveAsDirichlet(network).getNode("a").getStatesSize());
	}

	private ProbabilisticNetwork saveAsDirichlet(ProbabilisticNetwork network) throws Exception {
		File file = folder.newFile("dirichlet.net");
		new CountCompatibleNetIO().save(file, network);
		return (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
	}

	private ProbabilisticNetwork learn(String... lines) throws Exception {
		File data = folder.newFile("data.txt");
		Files.write(data.toPath(), Arrays.asList(lines));
		return new LearningRun(LearningRequest.of(LearningData.read(data)).resamples(0).build()).learn().createNetwork();
	}

	private static PotentialTable counts(ProbabilisticNetwork network, Node node) {
		PotentialTable counts = (PotentialTable) network
				.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName());
		assertNotNull("no counts for " + node.getName(), counts);
		return counts;
	}
}
