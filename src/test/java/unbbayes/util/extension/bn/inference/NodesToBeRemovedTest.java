package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.bn.ApproximateMutualInformationAlgorithmWrapper;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Which nodes an update will delete (#2989): the three answers, also through an algorithm that hands the evidence on. Runs without a window. */
public class NodesToBeRemovedTest {

	private List<INode> answer;

	private final JunctionTreeAlgorithm inner = new JunctionTreeAlgorithm() {
		@Override
		public List<INode> getNodesToBeRemoved() {
			return answer;
		}
	};

	@Test
	public void anAlgorithmThatSaysNothingCantSay() {
		assertNull(new JunctionTreeAlgorithm().getNodesToBeRemoved());
	}

	@Test
	public void theWrappersPassTheAnswerOn() {
		for (List<INode> each : Arrays.asList(new ArrayList<INode>(Arrays.asList(new ProbabilisticNode())),
				Collections.<INode>emptyList(), null)) {
			answer = each;
			assertSame(each, new CPTMutualInformationAlgorithm(inner).getNodesToBeRemoved());
			assertSame(each, new ApproximateMutualInformationAlgorithmWrapper(inner).getNodesToBeRemoved());
			assertSame(each, chain(true).getNodesToBeRemoved());
		}
	}

	/** Without an algorithm for the network, nobody can say. */
	@Test
	public void aChainWithoutAnAlgorithmCantSay() {
		answer = Collections.emptyList();
		assertNull(chain(false).getNodesToBeRemoved());
	}

	private IInferenceAlgorithm chain(boolean supports) {
		IInferenceAlgorithm chain = ChainOfResponsibilityInferenceDelegator.getInstance(Arrays.asList(new IAlgorithmChainEntry() {
			public boolean supports(Graph graph) {
				return supports;
			}

			public IInferenceAlgorithm getInferenceAlgorithm() {
				return inner;
			}
		}));
		chain.setNetwork(new ProbabilisticNetwork("n"));
		return chain;
	}
}
