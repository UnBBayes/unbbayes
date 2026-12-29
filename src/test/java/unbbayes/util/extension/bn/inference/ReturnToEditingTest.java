package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;

import unbbayes.prs.Graph;
import unbbayes.prs.bn.ApproximateMutualInformationAlgorithmWrapper;
import unbbayes.prs.bn.JunctionTreeAlgorithm;

/** An algorithm that hands the work to another one passes "back to editing" on (#54). Runs without a window. */
public class ReturnToEditingTest {

	private int calls;

	private final JunctionTreeAlgorithm inner = new JunctionTreeAlgorithm() {
		@Override
		public void returnToEditing() {
			calls++;
		}
	};

	@Test
	public void theWrappersPassItOn() {
		new CPTMutualInformationAlgorithm(inner).returnToEditing();
		new ApproximateMutualInformationAlgorithmWrapper(inner).returnToEditing();
		ChainOfResponsibilityInferenceDelegator.getInstance(Arrays.asList(new IAlgorithmChainEntry() {
			public boolean supports(Graph graph) {
				return false;
			}

			public IInferenceAlgorithm getInferenceAlgorithm() {
				return inner;
			}
		})).returnToEditing();
		assertEquals("each one, also an entry that supports no network now", 3, calls);
	}
}
