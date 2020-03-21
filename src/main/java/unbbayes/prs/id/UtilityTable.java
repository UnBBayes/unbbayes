package unbbayes.prs.id;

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