package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

/**
 * Issue #537: propagating with Junction Tree Least PE must not write to the standard output or error
 * (unless the debug mode is on).
 */
public class JunctionTreeLPEAlgorithmQuietTest {

	@Test
	public void propagateWritesNothingToStdoutOrStderr() throws Exception {
		File file = new File("../../examples/bn/net/asia.net");
		if (!file.exists()) {
			file = new File("examples/bn/net/asia.net");
		}
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		boolean debug = Debug.isDebugMode();
		Debug.setDebug(false);
		PrintStream oldOut = System.out, oldErr = System.err;
		ByteArrayOutputStream out = new ByteArrayOutputStream(), err = new ByteArrayOutputStream();
		try {
			JunctionTreeLPEAlgorithm lpe = new JunctionTreeLPEAlgorithm(net);
			lpe.run();
			ProbabilisticNode x = (ProbabilisticNode) net.getNode("X");
			x.addFinding(0);
			System.setOut(new PrintStream(out, true));
			System.setErr(new PrintStream(err, true));
			lpe.propagate();
		} finally {
			System.setOut(oldOut);
			System.setErr(oldErr);
			Debug.setDebug(debug);
		}
		assertEquals("stdout", "", out.toString());
		assertEquals("stderr", "", err.toString());
	}
}
