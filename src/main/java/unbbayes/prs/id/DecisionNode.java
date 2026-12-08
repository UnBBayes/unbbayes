package unbbayes.prs.id;

import java.awt.Color;

import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.SetToolkit;

/**
 *  Variavel de decisao
 *
 *@author     Michael e Rommel
 */
public class DecisionNode extends TreeVariable implements java.io.Serializable, Cloneable {
	
    /**
	 * 
	 */
	private static final long serialVersionUID = -4746720812779139329L;
	
	private static Color color = Color.orange;
	
	/**
     * Constructs a DecisionNode with an incremented DrawElement.
     */
    public DecisionNode() {
      	//by young
		setColor(Color.orange);
    }
    
    public Object clone() {
    	DecisionNode cloned = new DecisionNode();
    	//by young
		cloned.setDescription(this.getDescription());
		cloned.setName(this.getName());
		cloned.setPosition(this.getPosition().getX(), this.getPosition().getY());
		cloned.setParents(SetToolkit.clone(parents));
		cloned.setChildren(SetToolkit.clone(this.getChildren()));
		cloned.setStates(SetToolkit.clone(states));
		cloned.setAdjacents(SetToolkit.clone(this.getAdjacents()));
		cloned.setSelected(this.isSelected());
        cloned.setExplanationDescription(this.getExplanationDescription());
        cloned.setPhrasesMap(this.getPhrasesMap());
        cloned.setInformationType(this.getInformationType());
        float[] marginais = new float[super.marginalList.length];
        System.arraycopy(super.marginalList, 0, marginais, 0, marginais.length);
        cloned.marginalList = marginais;
        
        return cloned;
    }
    
    
    public int getType() {
    	return DECISION_NODE_TYPE;    	
    }

    /**
     *  Get the node's color.
     *	@return The node's color.
     */
    //by young
	/** The decision or utility colour of the desktop (issue #964). */
	@Override
	public int getDefaultColorRGB() {
		return getStaticColor().getRGB();
	}

     public static Color getStaticColor() 
     {
         return color;
     }
    
    /**
     *  Set the node's color.
     *
     *@param rgb The node's RGB color.
     */
    //by young
   	 public static void setStaticColor(int rgb) {
   		 color = new Color(rgb);
    }
   	 
    protected void marginal() {
        marginalList = new float[getStatesSize()];
        PotentialTable auxTab = (PotentialTable)((Clique)cliqueAssociado).getUtilityTable().clone();
        auxTab.directOpTab((PotentialTable)cliqueAssociado.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
        int index = auxTab.indexOfVariable(this);
        for (int i = 0; i < cliqueAssociado.getProbabilityFunction().variableCount(); i++) {
            if (i != index) {
                auxTab.removeVariable(((PotentialTable)cliqueAssociado.getProbabilityFunction()).getVariableAt(i));
            }
        }

        if (hasEvidence()) {
            marginalList[getEvidence()] = auxTab.getValue(getEvidence());
        } else {
            int tableSize = auxTab.tableSize();
            for (int i = 0; i < tableSize; i++) {
                marginalList[i] = auxTab.getValue(i);
            }
        }
    }

	@Override
	public DecisionNode getClone() {
		DecisionNode cloned = new DecisionNode();
		super.clone(cloned);
		return cloned;
	}
    
}