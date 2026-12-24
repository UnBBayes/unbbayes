package unbbayes.prs.id;

import java.util.Collection;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;

/**
 * Utility Potential Table
 * @author Michael
 */
public class UtilityTable extends PotentialTable implements java.io.Serializable {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	
	
    public UtilityTable() {
    }

    /**
     * Returns a new instance of UtilityTable. Implements the abstract method from PotentialTable.
     * @return a new instance of UtilityTable.
     */
    public PotentialTable newInstance() {
        return new UtilityTable();
    }

    /**
     *  Retira a vari�vel da tabela. Utilizado tamb�m para marginaliza��o generalizada.
     *
     *@param  variavel  Variavel a ser retirada da tabela.
     */
    public void removeVariable(INode variavel) {
    	computeFactors();
        int index = variableList.indexOf(variavel);
        if (index < 0) {
        	return;	// do not attempt to remove something that does not exist.
        }
        if (variavel.getType() == Node.PROBABILISTIC_NODE_TYPE) {
//			sum(variaveis.size()-1, index, 0, 0);			
			sum(index);
        } else {        	
            DecisionNode decision = (DecisionNode) variavel;
            if (decision.hasEvidence()) {
                finding(variableList.size()-1, index, new int[variableList.size()], decision.getEvidence());
            } else {
                argMax(variableList.size()-1, index, new int[variableList.size()]);
            }
        }
        notifyModification();
        variableList.remove(index);
    }

	@Override
	public void removeVariable(INode variable, boolean normalize) {
		removeVariable(variable); 
	}
	
	/**
	 * Removes variables from a table of utilities that are multiplied by probabilities. The best option of a decision is chosen among
	 * those with a probability above 0: under another option the findings are impossible, so it has no expected utility. Its product
	 * is 0, which would be better than any negative utility (#3520).
	 * @param variables are removed in this order
	 * @param probabilities the probabilities in the product, cell by cell; not changed
	 */
	public void removeVariables(Collection<? extends INode> variables, PotentialTable probabilities) {
		PotentialTable left = null; // the probabilities without the variables that are gone; needed only for an open decision
		for (INode variable : variables) {
			if (variable.getType() == Node.DECISION_NODE_TYPE && !((DecisionNode) variable).hasEvidence()) {
				left = (PotentialTable) probabilities.clone();
				break;
			}
		}
		for (INode variable : variables) {
			boolean isChoice = left != null && variable.getType() == Node.DECISION_NODE_TYPE && !((DecisionNode) variable).hasEvidence();
			if (isChoice) {
				for (int i = tableSize() - 1; i >= 0; i--) {
					if (left.getValue(i) == 0) {
						setValue(i, Float.NEGATIVE_INFINITY);
					}
				}
			}
			removeVariable(variable);
			if (left != null) {
				left.removeVariable(variable);
			}
			if (isChoice) {
				for (int i = tableSize() - 1; i >= 0; i--) {
					if (getValue(i) == Float.NEGATIVE_INFINITY) {
						setValue(i, 0); // impossible under every option
					}
				}
			}
		}
	}

	/**
	 * This method just delegates to {@link #removeVariable(INode)},
	 * because {@link #removeVariable(INode)} is already implemented
	 * not to use logical removal.
	 * @see unbbayes.prs.bn.PotentialTable#purgeVariable(unbbayes.prs.INode, boolean)
	 */
	public void purgeVariable(INode variable, boolean normalize) {
		removeVariable(variable); 
	}
    
    protected void argMax(int control, int index, int coord[]) {
        if (control == -1) {
            int linearCoordToKill = getLinearCoord(coord);
            int linearCoordDestination = linearCoordToKill - coord[index]*factorsPT[index];
            float value = Math.max(dataPT.data[linearCoordDestination], dataPT.data[linearCoordToKill]);
            dataPT.data[linearCoordDestination] = value;
            dataPT.remove(linearCoordToKill);
            return;
        }

        int fim = (index == control) ? 1 : 0;
        Node node = variableList.get(control);
        for (int i = node.getStatesSize()-1; i >= fim; i--) {
            coord[control] = i;
            argMax(control-1, index, coord);
        }
    }

    /*
     * (non-Javadoc)
     * @see unbbayes.prs.bn.PotentialTable#getTemporaryClone()
     */
	public PotentialTable getTemporaryClone() {
		// TODO Auto-generated method stub
		return (PotentialTable) clone();
	}

}