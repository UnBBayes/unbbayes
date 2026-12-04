package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeFalse;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Round-trip tests for the XMLBIF format ({@link XMLBIFIO}), part of issue #13 (CORE-19).
 * <p>
 * For every {@code examples/bn/xml-bif/*.xml} file (the {@code Prognos/} subfolder is not
 * included), the test loads the file, saves it with {@link XMLBIFIO} to a temporary file,
 * and loads the saved copy. {@link XMLBIFIO} reads XMLBIF 0.4, 0.5 and 0.6 but always
 * writes 0.6, so for older files this also checks the upgrade path. The test proves that
 * the copy is the same Bayesian network as the original:
 * <ul>
 * <li>{@link #structureIsPreserved()}: same node names and classes, states in the same
 * order, parents in the same order;</li>
 * <li>{@link #parentsFollowTableOrder()}: in both networks, each node's parent list is in
 * the order of its CPT variables;</li>
 * <li>{@link #tablesArePreserved()}: same CPT (and utility table) variables in the same
 * order and values within 1e-6;</li>
 * <li>{@link #marginalsArePreserved()}: after junction-tree compilation, the same prior
 * marginal for every chance and decision node, within 1e-6.</li>
 * </ul>
 * Each file is a separate parameterized case named after the file. Known problems are
 * skipped with a JUnit assumption that names the reason, so they show up as skipped tests,
 * not as passes: see {@link #marginalsArePreserved()}. Parent order used to be skipped for
 * {@code asia_XMLBIF5.xml} and {@code Simulation.xml}; it is checked for every file since
 * the 0.5 and 0.6 loaders order {@code getParents()} like the CPT (UnBBayes/unbbayes#21).
 */
@RunWith(Parameterized.class)
public class XMLBIFIORoundTripTest {

	/**
	 * @return one case per {@code .xml} file in {@code examples/bn/xml-bif}
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> files() {
		return RoundTripAssert.exampleFiles("examples/bn/xml-bif", "xml");
	}

	/** Holds the re-saved copy; deleted after each test. */
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final String name;
	private final File file;
	private ProbabilisticNetwork original;
	private ProbabilisticNetwork reloaded;

	/**
	 * @param name file name, used as the case label and in failure messages
	 * @param file the example file
	 */
	public XMLBIFIORoundTripTest(String name, File file) {
		this.name = name;
		this.file = file;
	}

	/**
	 * Loads, saves and reloads the example file. A file that fails to load or save fails
	 * every test of its case with the exception.
	 */
	@Before
	public void roundTrip() throws Exception {
		ProbabilisticNetwork[] nets = RoundTripAssert.roundTrip(XMLBIFIO::new, file, tmp.newFile(name));
		original = nets[0];
		reloaded = nets[1];
	}

	/**
	 * Proves node names, classes, states and parents (with order) survive the round trip.
	 */
	@Test
	public void structureIsPreserved() {
		RoundTripAssert.assertSameStructure(name, original, reloaded);
	}

	/**
	 * Proves that, in both the original and the re-saved copy, every node's parent list is in
	 * CPT variable order: {@code getParents().get(i)} is table variable {@code i + 1}
	 * (variable 0 is the node itself). This is the invariant #21 broke; nodes without a table
	 * (decision and continuous nodes) are skipped.
	 */
	@Test
	public void parentsFollowTableOrder() {
		assertParentsFollowTableOrder(name + " (original)", original);
		assertParentsFollowTableOrder(name + " (round-tripped)", reloaded);
	}

	/**
	 * @param label name used in failure messages
	 * @param net network whose nodes are checked
	 */
	private static void assertParentsFollowTableOrder(String label, ProbabilisticNetwork net) {
		for (Node n : net.getNodes()) {
			if (!(n instanceof IRandomVariable)) {
				continue;
			}
			PotentialTable table = (PotentialTable) ((IRandomVariable) n).getProbabilityFunction();
			List<String> tableParents = new ArrayList<String>();
			for (int i = 1; i < table.variableCount(); i++) {
				tableParents.add(table.getVariableAt(i).getName());
			}
			List<String> parents = new ArrayList<String>();
			for (Node p : n.getParents()) {
				parents.add(p.getName());
			}
			assertEquals(label + ", node " + n.getName() + ": parents vs CPT variables", tableParents, parents);
		}
	}

	/** Proves every CPT and utility table survives the round trip, within 1e-6. */
	@Test
	public void tablesArePreserved() {
		RoundTripAssert.assertSameTables(name, original, reloaded);
	}

	/**
	 * Proves the round trip does not change inference: equal prior marginals, within 1e-6.
	 * Skipped for networks with continuous (Gaussian) nodes, such as {@code CN.xml}: the
	 * junction-tree algorithm rejects them ("Junction tree cannot handle continuous nodes"),
	 * which is a limit of the algorithm, not of the file format. Their structure and
	 * discrete tables are still checked; the Gaussian parameters are not compared.
	 */
	@Test
	public void marginalsArePreserved() {
		assumeFalse(name + ": has continuous nodes; junction tree cannot compile it",
				RoundTripAssert.hasContinuousNodes(original));
		RoundTripAssert.assertSameMarginals(name, original, reloaded);
	}
}
