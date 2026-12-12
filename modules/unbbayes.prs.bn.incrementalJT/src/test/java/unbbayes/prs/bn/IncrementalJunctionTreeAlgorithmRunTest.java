package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.ResourceBundle;

import org.junit.Test;

/**
 * {@link IncrementalJunctionTreeAlgorithm#run()} without a network, or with an empty one, fails
 * with the "empty net" {@link IllegalStateException}, not a NullPointerException (issue #325).
 */
public class IncrementalJunctionTreeAlgorithmRunTest {

	private static final String EMPTY_NET_MESSAGE = ResourceBundle
			.getBundle(unbbayes.prs.bn.resources.BnResources.class.getName()).getString("EmptyNetException");

	@Test
	public void runWithoutANetwork() {
		IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm();
		try {
			algorithm.run();
			fail("expected IllegalStateException");
		} catch (IllegalStateException expected) {
			assertEquals(EMPTY_NET_MESSAGE, expected.getMessage());
		}
	}

	@Test
	public void runWithAnEmptyNetwork() {
		IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm();
		algorithm.setNetwork(new ProbabilisticNetwork("empty"));
		try {
			algorithm.run();
			fail("expected IllegalStateException");
		} catch (IllegalStateException expected) {
			assertEquals(EMPTY_NET_MESSAGE, expected.getMessage());
		}
	}
}
