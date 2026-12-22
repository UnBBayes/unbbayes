package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Executable example for the documentation page {@code docs/developer/library.md} ("Using UnBBayes as a
 * library"), issue #151.
 * <p>
 * The page shows the code between the {@code --8<-- [start:example]} and {@code --8<-- [end:example]}
 * markers below: the site includes it from this file when it is built, so the page cannot show code that
 * does not compile or does not give the numbers in its comments. This test runs that code and checks those
 * numbers.
 * <p>
 * <b>If you change the code between the markers, keep it short and readable: it is documentation.</b>
 * If this test fails, update the page's text (and the comments in the code) in the same PR.
 */
public class JavaApiPageTest {

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void loadCompileQuerySave() throws Exception {
		// The test runs in the project folder, like the page's example, which runs in the unzipped release.
		assertTrue(new File("examples/bn/net/asia.net").isFile());
		File outputFolder = temporaryFolder.getRoot();

		// --8<-- [start:example]
		// 1. Load a network from a file. NetIO reads .net files; DneIO (.dne) and XMLBIFIO (.xml)
		//    work the same way.
		ProbabilisticNetwork net =
				(ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));

		// 2. Compile it with the junction tree algorithm. This also computes the prior probabilities.
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();

		// 3. Read a marginal: the probability of each state, in the file's state order.
		ProbabilisticNode tuberculosis = (ProbabilisticNode) net.getNode("T");
		String yes = tuberculosis.getStateAt(0);            // "yes"
		float prior = tuberculosis.getMarginalAt(0);        // P(T = yes) = 0.0104

		// 4. Enter evidence (the X-ray is positive) and propagate it.
		ProbabilisticNode xRay = (ProbabilisticNode) net.getNode("X");
		xRay.addFinding(0);                                 // X = yes, its state 0
		algorithm.propagate();
		float posterior = tuberculosis.getMarginalAt(0);    // P(T = yes | X = yes) = 0.0924

		// 5. Remove all evidence: the marginals are the priors again.
		algorithm.reset();
		float afterReset = tuberculosis.getMarginalAt(0);   // 0.0104

		// 6. Save the network (in the .net format here).
		File saved = new File(outputFolder, "asia-copy.net");
		new NetIO().save(saved, net);
		// --8<-- [end:example]

		String page = " on docs/developer/library.md";
		assertEquals("state name" + page, "yes", yes);
		assertEquals("prior" + page, 0.0104, prior, 0.00005);
		assertEquals("posterior" + page, 0.0924, posterior, 0.00005);
		assertEquals("after reset" + page, 0.0104, afterReset, 0.00005);

		// The saved file loads and gives the same prior.
		ProbabilisticNetwork reloaded = (ProbabilisticNetwork) new NetIO().load(saved);
		assertEquals(net.getNodeCount(), reloaded.getNodeCount());
		JunctionTreeAlgorithm again = new JunctionTreeAlgorithm(reloaded);
		again.run();
		assertEquals("saved copy" + page, prior,
				((ProbabilisticNode) reloaded.getNode("T")).getMarginalAt(0), 0.000001);
	}
}
