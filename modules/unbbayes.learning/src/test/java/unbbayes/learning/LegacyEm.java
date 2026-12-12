package unbbayes.learning;

import java.util.List;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Parameter learning with the per-family EM that Tools &gt; Learning used for missing values before
 * issue #803 (LearningToolkit, issue #363), for tests that compare it with the network EM now used.
 * It turns off {@link LearningToolkit#getExpectedCounts(List)}, so every family is counted by
 * {@link LearningToolkit#getFrequencies(LearningNode, List)}.
 */
class LegacyEm extends TextModeLearningToolkit {

	LegacyEm(List<LearningNode> variables) {
		super(null, variables);
	}

	@Override
	protected Map<LearningNode, float[][]> getExpectedCounts(List<? extends Node> variables) {
		return null;
	}
}
