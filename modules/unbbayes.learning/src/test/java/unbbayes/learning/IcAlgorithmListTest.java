package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

/**
 * The learning dialog offers only PC-stable and PC-stable-DAG for the IC paradigm (issue #391).
 * <p>
 * CBL-A and CBL-B were hidden on Rommel's decision of 2026-12-09: they are the weakest learners in
 * the benchmark (learning-benchmark finding 5), and CBL-B could return a directed cycle that then
 * failed to compile. Both stay in the API, under the names {@link AlgorithmController} defines.
 */
public class IcAlgorithmListTest {

	@Test
	public void theDialogOffersPcStableOnly() {
		assertArrayEquals(new String[] { AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE,
				AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE_DAG }, OrdenationWindow.IC_ALGORITHMS);
	}
}
