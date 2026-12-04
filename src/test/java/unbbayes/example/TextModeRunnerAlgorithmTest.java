package unbbayes.example;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Tests the choice of the inference algorithm with {@code -a} in {@link TextModeRunner} (#159).
 */
public class TextModeRunnerAlgorithmTest {

	private PrintStream originalErr;
	private ByteArrayOutputStream err;

	@Before
	public void captureSystemErr() throws Exception {
		originalErr = System.err;
		err = new ByteArrayOutputStream();
		System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8.name()));
	}

	@After
	public void restoreSystemErr() {
		System.setErr(originalErr);
	}

	private IInferenceAlgorithm compileAsiaWith(String algorithmClassName) throws Exception {
		String[] args = {
				"-n",
				new File(TextModeRunner.class.getResource("/testCases/asia.net").toURI()).getAbsolutePath(),
				"-a",
				algorithmClassName
		};
		TextModeRunner runner = TextModeRunner.newInstance(args);
		ProbabilisticNetwork net = runner.loadNetFromFile();
		return runner.compileNet(net);
	}

	private String capturedErr() throws Exception {
		System.err.flush();
		return err.toString(StandardCharsets.UTF_8.name());
	}

	/** A class that does not exist: junction tree is used, with a warning that names the class. */
	@Test
	public void testUnknownClassWarnsAndUsesJunctionTree() throws Exception {
		IInferenceAlgorithm algorithm = compileAsiaWith("unbbayes.no.such.Algorithm");

		assertEquals(JunctionTreeAlgorithm.class, algorithm.getClass());
		String warning = capturedErr();
		assertTrue(warning, warning.contains("Warning"));
		assertTrue(warning, warning.contains("unbbayes.no.such.Algorithm"));
		assertTrue(warning, warning.contains("junction tree"));
	}

	/** A class that exists but is not an inference algorithm: the same warning. */
	@Test
	public void testClassThatIsNotAnAlgorithmWarns() throws Exception {
		IInferenceAlgorithm algorithm = compileAsiaWith(String.class.getName());

		assertEquals(JunctionTreeAlgorithm.class, algorithm.getClass());
		String warning = capturedErr();
		assertTrue(warning, warning.contains("java.lang.String"));
	}

	/** A known algorithm is used, without a warning. */
	@Test
	public void testKnownClassDoesNotWarn() throws Exception {
		IInferenceAlgorithm algorithm = compileAsiaWith(EqualWeightHeuristicsJunctionTreeAlgorithm.class.getName());

		assertEquals(EqualWeightHeuristicsJunctionTreeAlgorithm.class, algorithm.getClass());
		String warning = capturedErr();
		assertFalse(warning, warning.contains("Warning: could not use inference algorithm"));
	}
}
