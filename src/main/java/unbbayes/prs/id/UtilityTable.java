package unbbayes.prs.id;

import java.util.Arrays;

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
    
    /**
     * Keeps the largest cell over the states of a variable, in one pass over the table (#3531). It doesn't take the variable off the
     * list.
     * @param control the last index of the variables
     * @param index the variable
     * @param coord not used; a subclass can still override this method
     */
    protected void argMax(int control, int index, int coord[]) {
        int stride = factorsPT[index]; // how far apart two states of the variable are
        int block = stride * variableList.get(index).getStatesSize();
        int before = dataPT.size;
        int kept = 0; // never ahead of the cells that are read
        for (int start = 0; start < before; start += block) {
            for (int i = 0; i < stride; i++) {
                float largest = dataPT.data[start + i];
                for (int cell = start + i + stride; cell < start + block; cell += stride) {
                    largest = Math.max(largest, dataPT.data[cell]);
                }
                dataPT.data[kept++] = largest;
            }
        }
        dataPT.size = kept;
        Arrays.fill(dataPT.data, kept, before, 0);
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