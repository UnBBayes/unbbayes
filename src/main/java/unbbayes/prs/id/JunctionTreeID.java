package unbbayes.prs.id;



import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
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

	@Override
	public void initBeliefs() throws Exception {
		boolean isRestored = isInitialized();
		if (!isRestored) {
			told.clear();
		}
		super.initBeliefs();
		(isRestored ? told : toldWhenCompiled).clear();
		(isRestored ? told : toldWhenCompiled).putAll(isRestored ? toldWhenCompiled : told);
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
