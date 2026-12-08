package unbbayes.web;

import org.springframework.stereotype.Component;

import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticTable;

/**
 * Prepares the core for several networks propagating at once (design D8): turns off the three
 * shared static buffers. Issue #712 tests that this is enough.
 */
@Component
public class CoreSetup {

	public CoreSetup() {
		ProbabilisticTable.setToUseSingletonInstanceAsTemporaryClone(false);
		PotentialTable.setToUseSingletonArrayOfRemovedCellInDataPT(false);
		JunctionTree.setToUseSingletonListsInAbsorb(false);
	}

	/** True when all three buffers are off. */
	public static boolean buffersOff() {
		return !ProbabilisticTable.isToUseSingletonInstanceAsTemporaryClone()
				&& !PotentialTable.isToUseSingletonArrayOfRemovedCellInDataPT()
				&& !JunctionTree.isToUseSingletonListsInAbsorb();
	}
}
