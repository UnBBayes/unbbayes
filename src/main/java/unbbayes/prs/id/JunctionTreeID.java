package unbbayes.prs.id;



import java.util.ArrayList;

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
	 * True if a table read since {@link #initBeliefs()} has a combination of options under which the findings are impossible (#3520).
	 * More findings can't make it possible again: only {@link #initBeliefs()} does, which restores the tables.
	 */
	private transient boolean unevenOptions;

	@Override
	public void initBeliefs() throws Exception {
		unevenOptions = false;
		super.initBeliefs();
		tellCliques();
	}

	@Override
	public void consistency(Clique rootClique, boolean isToContinueOnEmptySep) throws Exception {
		super.consistency(rootClique, isToContinueOnEmptySep);
		tellCliques();
	}

	/** A combination that is impossible in one clique changes the scales in others, so all of them get the same answer. */
	private void tellCliques() {
		for (Clique clique : getCliques()) {
			readOptions(clique);
		}
		for (Clique clique : getCliques()) {
			clique.setUnevenOptions(unevenOptions);
		}
	}

	private void readOptions(Clique clique) {
		if (unevenOptions || !hasZero(clique.getProbabilityFunction())) {
			return;
		}
		PotentialTable choices = probabilitiesOfChoices(clique);
		unevenOptions = choices != null && hasZero(choices);
	}

	private static boolean hasZero(PotentialTable table) {
		for (int i = table.tableSize() - 1; i >= 0; i--) {
			if (table.getValue(i) == 0) {
				return true;
			}
		}
		return false;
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
        	return;
        }

        PotentialTable dummyTable = (PotentialTable) clique2.getUtilityTable().clone();
        dummyTable.directOpTab(clique2.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
        readOptions(clique2);
        if (unevenOptions) {
            ((UtilityTable) dummyTable).removeVariables(toDie, clique2.getProbabilityFunction());
        } else {
            for (int i = 0; i < toDie.size(); i++) {
                dummyTable.removeVariable(toDie.get(i));
            }
        }

        for (int i = separator.getUtilityTable().tableSize()-1; i >= 0; i--) {
            separator.getUtilityTable().setValue(i, dummyTable.getValue(i));
        }
        separator.getUtilityTable().directOpTab(separator.getProbabilityFunction(), PotentialTable.DIVISION_OPERATOR);
        dummyTable = (PotentialTable) separator.getUtilityTable().clone();
        dummyTable.directOpTab(originalSeparatorUtilityTable, PotentialTable.MINUS_OPERATOR);
        clique1.getUtilityTable().opTab(dummyTable, PotentialTable.PLUS_OPERATOR);
    }
}