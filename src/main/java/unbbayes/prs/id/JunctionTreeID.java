package unbbayes.prs.id;



import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.Separator;
import unbbayes.util.SetToolkit;

/**
 *  Classe que representa uma �rvore de Jun��o para Diagramas de Influencias.
 *
 *@author     Michael
 *@author     Rommel
 */
public class JunctionTreeID extends JunctionTree implements java.io.Serializable {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	/**
	 * For each two cliques with no node in common, the expected utility that was last told from one to the other. A table that has no
	 * node can't hold it. It is needed to tell only the difference the next time (#3531).
	 */
	private final Map<Separator, Double> told = new IdentityHashMap<Separator, Double>();

	/** {@link #told} as it was when the network was compiled, as the copies of the tables. */
	private final Map<Separator, Double> toldWhenCompiled = new IdentityHashMap<Separator, Double>();

	/** True in the pass that leaves the utilities alone; see {@link #propagate}. */
	private boolean isForProbabilities;

	@Override
	public void initBeliefs() throws Exception {
		boolean isRestored = isInitialized();
		if (!isRestored) {
			told.clear();
		}
		getCliques().forEach(clique -> clique.setProbabilitiesOfOptions(null));
		super.initBeliefs();
		(isRestored ? told : toldWhenCompiled).putAll(isRestored ? toldWhenCompiled : told);
	}

	/**
	 * While a decision is open, each of its options counts the same before the findings, and after them as much as it makes the
	 * findings probable. The probability of the findings and the chance nodes need that weight, but the expected utilities don't: an
	 * option can be so improbable that a float would lose it. So if findings depend on an open decision, there are two passes: one
	 * for the utilities, where each combination of options has its own scale, and one for the probabilities (#3488).
	 */
	@Override
	protected void propagate(Clique root, boolean isToContinueOnEmptySep) throws Exception {
		getCliques().forEach(clique -> clique.setProbabilitiesOfOptions(null));
		if (!isAnOpenDecisionBeforeFindings()) {
			super.propagate(root, isToContinueOnEmptySep);
			return;
		}
		Map<IRandomVariable, float[]> before = new IdentityHashMap<IRandomVariable, float[]>();
		for (Clique clique : getCliques()) {
			before.put(clique, cells(clique));
		}
		for (Separator separator : getSeparators()) {
			before.put(separator, cells(separator));
		}
		super.propagate(root, isToContinueOnEmptySep);
		boolean isLost = isEvidenceTooImprobable();
		for (Clique clique : getCliques()) {
			clique.setProbabilitiesOfOptions((PotentialTable) clique.getProbabilityFunction().clone());
		}
		before.forEach(this::putBack);
		isForProbabilities = true;
		try {
			super.propagate(root, isToContinueOnEmptySep);
		} finally {
			isForProbabilities = false;
		}
		if (isLost) {
			setTotalUnknown();
		}
	}

	private static float[] cells(IRandomVariable place) {
		PotentialTable table = (PotentialTable) place.getProbabilityFunction();
		return Arrays.copyOf(table.getValues(), table.tableSize());
	}

	private boolean isAnOpenDecisionBeforeFindings() {
		return getCliques().stream().flatMap(clique -> clique.getNodesList().stream()).distinct().anyMatch(node -> node instanceof DecisionNode
				&& !((DecisionNode) node).hasEvidence() && !MissingUtilities.findingsBelow((DecisionNode) node).isEmpty());
	}

	@Override
	protected float normalize(Clique clique) throws Exception {
		return isForProbabilities ? clique.normalizeTogether() : super.normalize(clique);
	}

   /**
    * Overrides the method in JunctionTree.
    *
    * @param clique1
    * @param clique2
    */
    protected void absorb(Clique clique1, Clique clique2) {    	
        Separator separator = getSeparator(clique1, clique2);
        super.absorb(clique1, clique2);
        if (isForProbabilities) {
        	return;
        }
//        clique1.absorb(clique2, separator.getPotentialTable());
        
        if (separator == null) {
        	return;
        }
        ArrayList<Node> toDie = SetToolkit.clone(clique2.getNodes());
        toDie.removeAll(separator.getNodes());

        PotentialTable originalSeparatorUtilityTable = (PotentialTable) separator.getUtilityTable().clone();
        if (originalSeparatorUtilityTable.tableSize() <= 0) {
        	tellExpectedUtility(clique1, clique2, separator);
        	return;
        }

        PotentialTable dummyTable = (PotentialTable) clique2.getUtilityTable().clone();
        dummyTable.directOpTab(clique2.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
        ((UtilityTable) dummyTable).removeVariables(toDie, clique2.getProbabilityFunction());

        for (int i = separator.getUtilityTable().tableSize()-1; i >= 0; i--) {
            separator.getUtilityTable().setValue(i, dummyTable.getValue(i));
        }
        separator.getUtilityTable().directOpTab(separator.getProbabilityFunction(), PotentialTable.DIVISION_OPERATOR);
        dummyTable = (PotentialTable) separator.getUtilityTable().clone();
        dummyTable.directOpTab(originalSeparatorUtilityTable, PotentialTable.MINUS_OPERATOR);
        clique1.getUtilityTable().opTab(dummyTable, PotentialTable.PLUS_OPERATOR);
    }

	/** The utilities add up, so what one part of the tree is worth is a number for every cell of the other. */
	private void tellExpectedUtility(Clique to, Clique from, Separator separator) {
		double now = OptionValues.expectedUtility(from);
		Double before = told.put(separator, now);
		PotentialTable utilities = to.getUtilityTable();
		for (int i = 0; i < utilities.tableSize(); i++) {
			utilities.setValue(i, (float) (utilities.getValue(i) + now - (before == null ? 0 : before)));
		}
	}
}
