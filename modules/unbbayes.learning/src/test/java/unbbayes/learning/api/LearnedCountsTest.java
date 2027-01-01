package unbbayes.learning.api;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.nio.charset.StandardCharsets;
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
import unbbayes.prs.bn.StateOrder;

/** The learned network keeps the counts of its tables (#3137). */
public class LearnedCountsTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The second-order algorithms add one case to each count themselves (`initialVirtualCounts`). */
	@Test
	public void theCountsAreTheRowsAloneAndWithOneMoreInEachCellTheTable() throws Exception {
		// rows with a gap, so that some counts are expected ones and not whole numbers
		ProbabilisticNetwork network = learn("a b", "x x", "x x", "x x", "y y", "y y", "x ?", "? y", "x y");

		PotentialTable root = counts(learn("a", "x", "x", "x", "y"), "a");
		assertEquals(3, root.getValue(0), 0);
		assertEquals(1, root.getValue(1), 0);
		for (Node node : network.getNodes()) {
			PotentialTable counts = counts(network, node.getName());
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int first = 0; first < table.tableSize(); first += 2) {
				float sum = counts.getValue(first) + counts.getValue(first + 1) + 2;
				assertEquals((counts.getValue(first) + 1) / sum, table.getValue(first), 1e-5);
			}
		}
	}

	@Test
	public void changedCountsAreSavedAsDirichlet() throws Exception {
		ProbabilisticNetwork opened = saveAsDirichlet(learnedAndReopened()); // counts that a file named
		counts(opened, "a").setValue(1, 9); // as in the tab Absolute frequency, without Update CPT

		assertEquals(9, counts(saveAsDirichlet(opened), "a").getValue(1), 0);

		ProbabilisticNetwork learned = learn("a", "x", "x", "x", "y");
		counts(learned, "a").setValue(1, 9);
		assertEquals(9, counts(saveAsDirichlet(learned), "a").getValue(1), 0);
	}

	@Test
	public void countsWithTheirTableAreSavedInBothFormats() throws Exception {
		ProbabilisticNetwork network = learn("a", "x", "x", "x", "y");
		PotentialTable table = ((ProbabilisticNode) network.getNode("a")).getProbabilityFunction();
		counts(network, "a").setValue(1, 9);
		table.setValue(0, .25f); // Update CPT
		table.setValue(1, .75f);

		File plain = folder.newFile("plain.net");
		new NetIO().save(plain, network);

		assertEquals(9, counts((ProbabilisticNetwork) new NetIO().load(plain), "a").getValue(1), 0);
		assertEquals(9, counts(saveAsDirichlet(network), "a").getValue(1), 0);
	}

	/** A network as a file with named counts gives it. */
	private ProbabilisticNetwork learnedAndReopened() throws Exception {
		ProbabilisticNetwork network = learn("a", "x", "x", "x", "y");
		PotentialTable table = ((ProbabilisticNode) network.getNode("a")).getProbabilityFunction();
		table.setValue(0, .75f);
		table.setValue(1, .25f);
		return network;
	}

	@Test
	public void aChangedTableIsNotReplacedByTheLearnedCounts() throws Exception {
		ProbabilisticNetwork network = learn("a", "x", "x", "x", "y");
		((ProbabilisticNode) network.getNode("a")).getProbabilityFunction().setValue(0, .9f);
		((ProbabilisticNode) network.getNode("a")).getProbabilityFunction().setValue(1, .1f);

		ProbabilisticNode opened = (ProbabilisticNode) saveAsDirichlet(network).getNode("a");

		assertEquals(.9f, opened.getProbabilityFunction().getValue(0), 1e-6);
	}

	/** The file has the probabilities as ever, and the counts beside them (#3137). */
	@Test
	public void aLearnedNetworkKeepsItsCountsAndTableInBothFormats() throws Exception {
		ProbabilisticNetwork network = learn("a b", "x x", "x x", "x y", "y y");
		for (NetIO format : new NetIO[] { new NetIO(), new CountCompatibleNetIO() }) {
			File file = folder.newFile("saved" + System.nanoTime() + ".net");
			format.save(file, network);
			String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
			assertTrue(text, text.contains("UnBBayes_Learned_Counts"));

			ProbabilisticNetwork opened = (ProbabilisticNetwork) (format instanceof CountCompatibleNetIO
					? new CountCompatibleNetIO() : new NetIO()).load(file);

			for (String node : new String[] { "a", "b" }) {
				PotentialTable before = ((ProbabilisticNode) network.getNode(node)).getProbabilityFunction();
				PotentialTable after = ((ProbabilisticNode) opened.getNode(node)).getProbabilityFunction();
				for (int cell = 0; cell < before.tableSize(); cell++) {
					assertEquals(node, before.getValue(cell), after.getValue(cell), 1e-6);
					assertEquals(node, counts(network, node).getValue(cell), counts(opened, node).getValue(cell), 0);
				}
			}
		}
	}

	@Test
	public void aTableThatWasChangedInTheFileGetsNoCounts() throws Exception {
		File file = folder.newFile("edited" + System.nanoTime() + ".net");
		ProbabilisticNetwork learned = learn("a b", "x x", "x x", "x y", "y y");
		new NetIO().save(file, learned);
		String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
		String changed = text.replaceFirst("data = \\( [^()]*\\)", "data = ( 0.9 0.1 )"); // the table without parents
		assertFalse(text.equals(changed));
		Files.write(file.toPath(), changed.getBytes(StandardCharsets.ISO_8859_1));
		String root = learned.getNodeAt(0).getParents().isEmpty() ? learned.getNodeAt(0).getName()
				: learned.getNodeAt(1).getName();

		for (NetIO format : new NetIO[] { new NetIO(), new CountCompatibleNetIO() }) {
			PotentialTable kept = (PotentialTable) ((ProbabilisticNetwork) format.load(file))
					.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + root);

			// the Dirichlet reader keeps a copy of the probabilities where a file names no counts
			assertTrue("the learned counts are gone", kept == null || kept.getValue(0) < 1);
		}
	}

	/** Even counts have the shares of the table, and gaps in the data give counts that are not whole numbers (#3137). */
	@Test
	public void evenCountsAndCountsFromGapsStandBesideTheProbabilities() throws Exception {
		for (ProbabilisticNetwork network : Arrays.asList(learn("a", "x", "x", "y", "y"),
				learn("a b", "x x", "x x", "x x", "y y", "y y", "x ?", "? y", "x y"))) {
			File file = folder.newFile("saved" + System.nanoTime() + ".net");
			new NetIO().save(file, network);
			String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
			assertFalse(text, text.contains("UnBBayes_Count_Tables ="));
			File dirichlet = folder.newFile("dirichlet" + System.nanoTime() + ".net");
			new CountCompatibleNetIO().save(dirichlet, network);

			for (ProbabilisticNetwork opened : Arrays.asList((ProbabilisticNetwork) new NetIO().load(file),
					(ProbabilisticNetwork) new CountCompatibleNetIO().load(dirichlet))) {
				for (int i = 0; i < network.getNodeCount(); i++) {
					String node = network.getNodeAt(i).getName();
					for (int cell = 0; cell < counts(network, node).tableSize(); cell++) {
						assertEquals(node, counts(network, node).getValue(cell), counts(opened, node).getValue(cell), 0);
					}
				}
			}
		}
	}

	@Test
	public void countsThatMovedWithAStateAreStillUntouched() throws Exception {
		ProbabilisticNetwork network = learn("a", "x", "x", "x", "y");
		ProbabilisticNode node = (ProbabilisticNode) network.getNode("a");
		node.getProbabilityFunction().setValue(0, .9f);
		node.getProbabilityFunction().setValue(1, .1f);
		StateOrder.apply(network, node, StateOrder.moving(2, 0, 1));

		ProbabilisticNode opened = (ProbabilisticNode) saveAsDirichlet(network).getNode("a");

		assertEquals(.1f, opened.getProbabilityFunction().getValue(0), 1e-6);
	}

	@Test
	public void aNewStateStillMakesAFileThatOpens() throws Exception {
		ProbabilisticNetwork network = learn("a b", "x x", "x y", "y y", "y y");
		network.getNode("a").appendState("z");

		assertEquals(3, saveAsDirichlet(network).getNode("a").getStatesSize());
	}

	private ProbabilisticNetwork saveAsDirichlet(ProbabilisticNetwork network) throws Exception {
		File file = folder.newFile("dirichlet" + System.nanoTime() + ".net");
		new CountCompatibleNetIO().save(file, network);
		return (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
	}

	private ProbabilisticNetwork learn(String... lines) throws Exception {
		File data = folder.newFile("data" + System.nanoTime() + ".txt");
		Files.write(data.toPath(), Arrays.asList(lines));
		return new LearningRun(LearningRequest.of(LearningData.read(data)).resamples(0).build()).learn().createNetwork();
	}

	private static PotentialTable counts(ProbabilisticNetwork network, String node) {
		PotentialTable counts = (PotentialTable) network
				.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node);
		assertNotNull("no counts for " + node, counts);
		return counts;
	}
}
