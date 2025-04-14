package unbbayes.prs.bn;

import java.io.File;

import junit.framework.TestCase;
import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;

public class TestProbabilisticNetwork extends TestCase {

	public static File ASIA_FILE = new File(
			"src/test/resources/testCases/asia.net");

	public static double DELTA = 0.0001;

	private ProbabilisticNetwork net;

	public TestProbabilisticNetwork(String s) {
		super(s);
	}

	public void setUp() throws Exception {
		BaseIO io = new NetIO();
		net = (ProbabilisticNetwork) io.load(ASIA_FILE);
	}

	/**
	 * Old test to ensure backward compatibility.
	 * 
	 * @deprecated {@link ProbabilisticNetwork#compile()} is deprecated. Use
	 *             {@link JunctionTreeAlgorithm#run()} instead.
	 * @throws Exception
	 * @see {@link #testJunctionTreeAlgorithm()}
	 */
	public void testCompileAsia() throws Exception {
		net.compile();
		ProbabilisticNode temp = (ProbabilisticNode) net.getNode("D");
		assertEquals(temp.getMarginalAt(0), 0.4360, DELTA);

		temp = (ProbabilisticNode) net.getNode("B");
		assertEquals(temp.getMarginalAt(0), 0.45, DELTA);

		temp = (ProbabilisticNode) net.getNode("L");
		assertEquals(temp.getMarginalAt(0), 0.055, DELTA);

		temp = (ProbabilisticNode) net.getNode("L");
		assertEquals(temp.getMarginalAt(0), 0.055, DELTA);

		temp = (ProbabilisticNode) net.getNode("T");
		assertEquals(temp.getMarginalAt(0), 0.0104, DELTA);

		temp = (ProbabilisticNode) net.getNode("X");
		assertEquals(temp.getMarginalAt(0), 0.1103, DELTA);

		temp = (ProbabilisticNode) net.getNode("S");
		assertEquals(temp.getMarginalAt(0), 0.50, DELTA);

		temp = (ProbabilisticNode) net.getNode("E");
		assertEquals(temp.getMarginalAt(0), 0.0648, DELTA);

		temp = (ProbabilisticNode) net.getNode("A");
		assertEquals(temp.getMarginalAt(0), 0.01, DELTA);
	}

	/**
	 * New test that uses {@link JunctionTreeAlgorithm} to compile a
	 * {@link ProbabilisticNetwork}
	 * 
	 * @throws Exception
	 */
	public void testJunctionTreeAlgorithm() throws Exception {

		assertNotNull(net);

		// compile the network with Junction Tree algorithm
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();

		// sanity check after compilation
		ProbabilisticNode temp = (ProbabilisticNode) algorithm.getNet()
				.getNode("D");
		assertEquals(temp.getMarginalAt(0), 0.4360, DELTA);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("B");
		assertEquals(temp.getMarginalAt(0), 0.45, DELTA);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("L");
		assertEquals(temp.getMarginalAt(0), 0.055, DELTA);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("T");
		assertEquals(temp.getMarginalAt(0), 0.0104, DELTA);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("X");
		assertEquals(temp.getMarginalAt(0), 0.1103, DELTA);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("S");
		assertEquals(temp.getMarginalAt(0), 0.50, DELTA);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("E");
		assertEquals(temp.getMarginalAt(0), 0.0648, DELTA);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("A");
		assertEquals(temp.getMarginalAt(0), 0.01, DELTA);

		// add hard evidence

		// X = true
		((ProbabilisticNode) algorithm.getNet().getNode("X")).addFinding(0);
		// D = not true (i.e., D = false)
		((ProbabilisticNode) algorithm.getNet().getNode("D")).addFinding(0,
				true);

		// add likelihood evidence
		float[] likelihood = { 99f, 1f };
		((ProbabilisticNode) algorithm.getNet().getNode("A"))
				.addLikeliHood(likelihood);
		// also add likelihood that won't change the marginals
		float[] equalLikelihood = { 1f, 1f };
		((ProbabilisticNode) algorithm.getNet().getNode("S"))
				.addLikeliHood(equalLikelihood);

		// algorithm.getNet().updateEvidences();
		// The deprecated metho9d ProbabilisticNetwork#updateEvidences()
		// has a bug related to likelihood evidence.
		// It's only kept for backward compatibility.
		// We should use JunctionTreeAlgorithm#propagate()
		// to propagate the virtual/likelihood evidence.
		algorithm.propagate();

		// Make sure the probabilities have changed.

		temp = (ProbabilisticNode) algorithm.getNet().getNode("D");
		assertEquals(temp.getMarginalAt(0), 0f,
				// Using half of original precision.
				DELTA / 2f);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("B");
		assertEquals(temp.getMarginalAt(0), 0.1952,
				// Using half of original precision.
				DELTA / 2f);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("L");
		assertEquals(temp.getMarginalAt(0), 0.2329,
				// Using half of original precision.
				DELTA / 2f);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("T");
		assertEquals(temp.getMarginalAt(0), 0.1439,
				// Using half of original precision.
				DELTA / 2f);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("X");
		assertEquals(temp.getMarginalAt(0), 1f,
				// Using half of original precision.
				DELTA / 2f);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("S");
		assertEquals(temp.getMarginalAt(0), 0.5052,
				// Using half of original precision.
				DELTA / 2f);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("E");
		assertEquals(temp.getMarginalAt(0), 0.3698,
				// Using half of original precision.
				DELTA / 2f);

		temp = (ProbabilisticNode) algorithm.getNet().getNode("A");
		assertEquals(temp.getMarginalAt(0), 0.5391,
				// Using half of original precision.
				DELTA / 2f);

	}
}
