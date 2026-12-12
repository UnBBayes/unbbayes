package unbbayes.io;

import java.io.File;
import java.util.Collection;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Round-trip tests for the Hugin NET format ({@link NetIO}), part of issue #13 (CORE-19).
 * <p>
 * For every {@code examples/bn/net/*.net} file, the test loads the file, saves it with
 * {@link NetIO} to a temporary file, and loads the saved copy. It then proves that the
 * copy is the same Bayesian network as the original:
 * <ul>
 * <li>{@link #structureIsPreserved()}: same node names and classes, states in the same
 * order, parents in the same order;</li>
 * <li>{@link #tablesArePreserved()}: same CPT (and utility table) variables in the same
 * order and values within 1e-6;</li>
 * <li>{@link #marginalsArePreserved()}: after junction-tree compilation, the same prior
 * marginal for every chance and decision node, within 1e-6.</li>
 * </ul>
 * Each file is a separate parameterized case named after the file, so a failure names it.
 * All example NET files currently pass; there are no exclusions.
 */
@RunWith(Parameterized.class)
public class NetIORoundTripTest {

	/**
	 * @return one case per {@code .net} file in {@code examples/bn/net}
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> files() {
		return RoundTripAssert.exampleFiles("examples/bn/net", "net");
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
	public NetIORoundTripTest(String name, File file) {
		this.name = name;
		this.file = file;
	}

	/**
	 * Loads, saves and reloads the example file. A file that fails to load or save fails
	 * every test of its case with the exception.
	 */
	@Before
	public void roundTrip() throws Exception {
		ProbabilisticNetwork[] nets = RoundTripAssert.roundTrip(NetIO::new, file, tmp.newFile(name));
		original = nets[0];
		reloaded = nets[1];
	}

	/** Proves node names, classes, states and parents (with order) survive the round trip. */
	@Test
	public void structureIsPreserved() {
		RoundTripAssert.assertSameStructure(name, original, reloaded);
	}

	/** Proves every CPT and utility table survives the round trip, within 1e-6. */
	@Test
	public void tablesArePreserved() {
		RoundTripAssert.assertSameTables(name, original, reloaded);
	}

	/** Proves the round trip does not change inference: equal prior marginals, within 1e-6. */
	@Test
	public void marginalsArePreserved() {
		RoundTripAssert.assertSameMarginals(name, original, reloaded);
	}
}
