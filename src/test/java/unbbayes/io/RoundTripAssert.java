package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FilenameFilter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * Shared assertions for the file-format round-trip tests ({@link NetIORoundTripTest},
 * {@link XMLBIFIORoundTripTest}).
 * <p>
 * A round trip is: load a file, save it with the same IO class, load the saved copy.
 * The helpers here check that the two in-memory networks describe the same Bayesian
 * network: same nodes, same states in the same order, same parents in the same order,
 * same CPT values, and same posterior marginals after junction-tree compilation.
 * Layout, colours, descriptions and other presentation data are deliberately not compared.
 */
final class RoundTripAssert {

	/** Absolute tolerance for CPT values and posterior marginals. */
	static final double TOLERANCE = 1e-6;

	private RoundTripAssert() {
	}

	/**
	 * Returns {@code true} if the network has a node that is not discrete (for example a
	 * Gaussian continuous node). The junction-tree algorithm rejects such networks, so the
	 * marginal comparison cannot run on them.
	 *
	 * @param net network to inspect
	 * @return whether any node is continuous
	 */
	static boolean hasContinuousNodes(ProbabilisticNetwork net) {
		for (Node n : net.getNodes()) {
			if (n instanceof ContinuousNode) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Lists the example files of one format, sorted by name, for use as JUnit
	 * {@code Parameterized} data.
	 *
	 * @param relativeDir directory relative to the project root, e.g. {@code examples/bn/net}
	 * @param extension file extension without the dot, e.g. {@code net}
	 * @return one {@code Object[]{fileName, File}} per matching file (the name is used in the test label)
	 */
	static List<Object[]> exampleFiles(String relativeDir, final String extension) {
		String baseDir = System.getProperty("basedir", System.getProperty("user.dir"));
		File dir = new File(baseDir, relativeDir);
		File[] files = dir.listFiles(new FilenameFilter() {
			public boolean accept(File d, String name) {
				return name.toLowerCase().endsWith("." + extension);
			}
		});
		assertNotNull("Example directory not found: " + dir.getAbsolutePath(), files);
		assertTrue("No ." + extension + " files in " + dir.getAbsolutePath(), files.length > 0);
		Arrays.sort(files);
		List<Object[]> data = new ArrayList<Object[]>();
		for (File f : files) {
			data.add(new Object[] { f.getName(), f });
		}
		return data;
	}

	/**
	 * Performs one round trip: loads {@code input}, saves it to {@code copy}, and loads
	 * {@code copy} again. Each step uses a new IO instance from {@code ioFactory}, so no
	 * state held by the IO object can hide a difference between the files.
	 *
	 * @param ioFactory creates the IO class under test (e.g. {@code NetIO::new})
	 * @param input the example file
	 * @param copy where the re-saved file is written
	 * @return {@code {original, reloaded}}
	 * @throws Exception if loading or saving fails; the test then fails with that exception
	 */
	static ProbabilisticNetwork[] roundTrip(Callable<BaseIO> ioFactory, File input, File copy) throws Exception {
		ProbabilisticNetwork original = (ProbabilisticNetwork) ioFactory.call().load(input);
		ioFactory.call().save(copy, original);
		ProbabilisticNetwork reloaded = (ProbabilisticNetwork) ioFactory.call().load(copy);
		return new ProbabilisticNetwork[] { original, reloaded };
	}

	/**
	 * Asserts that two networks have the same graph structure.
	 * <p>
	 * Proves that both networks have the same number of nodes and that, for every node of
	 * {@code expected}, a node with the same name exists in {@code actual}, of the same
	 * class, with the same states in the same order and the same parents in the same order.
	 *
	 * @param file name used in failure messages
	 * @param expected the network loaded from the original file
	 * @param actual the network loaded from the re-saved file
	 */
	static void assertSameStructure(String file, ProbabilisticNetwork expected, ProbabilisticNetwork actual) {
		assertTrue(file + ": original network has no nodes", expected.getNodeCount() > 0);
		assertEquals(file + ": node count", expected.getNodeCount(), actual.getNodeCount());
		for (Node e : expected.getNodes()) {
			String where = file + ", node " + e.getName();
			Node a = actual.getNode(e.getName());
			assertNotNull(where + ": missing after round trip", a);
			assertEquals(where + ": node class", e.getClass(), a.getClass());
			assertEquals(where + ": states", states(e), states(a));
			assertEquals(where + ": parents", names(e.getParentNodes()), names(a.getParentNodes()));
		}
	}

	/**
	 * Asserts that every node with a probability (or utility) table has the same table in
	 * both networks, using {@link #assertSameTable}. Nodes are matched by name.
	 *
	 * @param file name used in failure messages
	 * @param expected the network loaded from the original file
	 * @param actual the network loaded from the re-saved file
	 */
	static void assertSameTables(String file, ProbabilisticNetwork expected, ProbabilisticNetwork actual) {
		for (Node e : expected.getNodes()) {
			if (!(e instanceof IRandomVariable)) {
				continue;
			}
			String where = file + ", node " + e.getName();
			Node a = actual.getNode(e.getName());
			assertNotNull(where + ": missing after round trip", a);
			assertTrue(where + ": has no table after round trip", a instanceof IRandomVariable);
			assertSameTable(where, (PotentialTable) ((IRandomVariable) e).getProbabilityFunction(),
					(PotentialTable) ((IRandomVariable) a).getProbabilityFunction());
		}
	}

	/**
	 * Asserts that two tables have the same variables (by name, in order) and the same
	 * cell values within {@link #TOLERANCE}. The variable order matters because it fixes
	 * which cell index corresponds to which parent configuration.
	 *
	 * @param where context for failure messages
	 * @param expected table from the original network
	 * @param actual table from the round-tripped network
	 */
	static void assertSameTable(String where, PotentialTable expected, PotentialTable actual) {
		List<String> ev = new ArrayList<String>();
		List<String> av = new ArrayList<String>();
		for (int i = 0; i < expected.variableCount(); i++) {
			ev.add(expected.getVariableAt(i).getName());
		}
		for (int i = 0; i < actual.variableCount(); i++) {
			av.add(actual.getVariableAt(i).getName());
		}
		assertEquals(where + ": table variables", ev, av);
		assertEquals(where + ": table size", expected.tableSize(), actual.tableSize());
		for (int i = 0; i < expected.tableSize(); i++) {
			assertEquals(where + ": table cell " + i, expected.getValue(i), actual.getValue(i), TOLERANCE);
		}
	}

	/**
	 * Compiles both networks with the junction-tree algorithm (no evidence) and asserts
	 * that every chance and decision node has the same posterior marginal in both, within
	 * {@link #TOLERANCE}. This proves the round trip preserves the network's inference
	 * behaviour, not only its stored numbers. Utility nodes have no marginal and are skipped.
	 *
	 * @param file name used in failure messages
	 * @param expected the network loaded from the original file
	 * @param actual the network loaded from the re-saved file
	 */
	static void assertSameMarginals(String file, ProbabilisticNetwork expected, ProbabilisticNetwork actual) {
		compile(file + " (original)", expected);
		compile(file + " (round-tripped)", actual);
		for (Node e : expected.getNodes()) {
			if (!(e instanceof TreeVariable)) {
				continue;
			}
			String where = file + ", node " + e.getName();
			Node a = actual.getNode(e.getName());
			assertTrue(where + ": not a TreeVariable after round trip", a instanceof TreeVariable);
			for (int s = 0; s < e.getStatesSize(); s++) {
				assertEquals(where + ", state " + e.getStateAt(s) + ": marginal",
						((TreeVariable) e).getMarginalAt(s), ((TreeVariable) a).getMarginalAt(s), TOLERANCE);
			}
		}
	}

	/**
	 * Compiles a network with {@link JunctionTreeAlgorithm}, failing with the file name if
	 * compilation throws.
	 *
	 * @param label name used in the failure message
	 * @param net network to compile; its nodes hold the prior marginals afterwards
	 */
	static void compile(String label, ProbabilisticNetwork net) {
		JunctionTreeAlgorithm alg = new JunctionTreeAlgorithm();
		alg.setNetwork(net);
		try {
			alg.run();
		} catch (Exception ex) {
			throw new AssertionError(label + ": junction tree compilation failed: " + ex, ex);
		}
	}

	private static List<String> states(Node n) {
		List<String> s = new ArrayList<String>();
		for (int i = 0; i < n.getStatesSize(); i++) {
			s.add(n.getStateAt(i));
		}
		return s;
	}

	private static List<String> names(List<? extends INode> nodes) {
		List<String> s = new ArrayList<String>();
		for (INode n : nodes) {
			s.add(n.getName());
		}
		return s;
	}

}
