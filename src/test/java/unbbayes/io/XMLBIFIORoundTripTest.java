package unbbayes.io;

import static org.junit.Assume.assumeFalse;

import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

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
 * <li>{@link #tablesArePreserved()}: same CPT (and utility table) variables in the same
 * order and values within 1e-6;</li>
 * <li>{@link #marginalsArePreserved()}: after junction-tree compilation, the same prior
 * marginal for every chance and decision node, within 1e-6.</li>
 * </ul>
 * Each file is a separate parameterized case named after the file. Known problems are
 * skipped with a JUnit assumption that names the reason, so they show up as skipped tests,
 * not as passes: see {@link #KNOWN_PARENT_ORDER_BUG} and {@link #marginalsArePreserved()}.
 */
@RunWith(Parameterized.class)
public class XMLBIFIORoundTripTest {

	/**
	 * Files whose parent order changes on a round trip because of a bug in the XMLBIF 0.6
	 * loader (UnBBayes/unbbayes#21). Both are XMLBIF 0.5 files whose {@code <edge>} order for
	 * one node differs from its {@code <parents>} order. The 0.5 loader orders
	 * {@code getParents()} by {@code <parents>}; the 0.6 loader orders it by {@code <edge>},
	 * so after save (0.6) and reload the parent list no longer matches the CPT variable
	 * order. Tables and marginals are unaffected and are still checked for these files.
	 * Remove an entry once #21 is fixed.
	 */
	static final Map<String, String> KNOWN_PARENT_ORDER_BUG;
	static {
		Map<String, String> m = new HashMap<String, String>();
		m.put("asia_XMLBIF5.xml", "bug: node D parents [E, B] reload as [B, E], see #21");
		m.put("Simulation.xml", "bug: node E parents [D, C] reload as [C, D], see #21");
		KNOWN_PARENT_ORDER_BUG = Collections.unmodifiableMap(m);
	}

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
	 * Skipped for the files in {@link #KNOWN_PARENT_ORDER_BUG}.
	 */
	@Test
	public void structureIsPreserved() {
		assumeFalse(KNOWN_PARENT_ORDER_BUG.get(name), KNOWN_PARENT_ORDER_BUG.containsKey(name));
		RoundTripAssert.assertSameStructure(name, original, reloaded);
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
