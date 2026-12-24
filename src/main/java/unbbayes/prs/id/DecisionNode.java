package unbbayes.prs.id;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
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
     * Adds an option and resizes the tables of the children that have one (utility and chance
     * nodes), as ProbabilisticNode.updateState does for a chance node (#908). Without this a
     * child's table keeps the old size, so its rows no longer match this node's options.
     * The resized cells hold copies of old ones: callers set them (the action layer resets them,
     * undo puts the saved values back).
     */
    public void appendState(String state) {
        List<Object[]> detached = detachFromChildTables();
        super.appendState(state);
        reattach(detached);
    }

    /** Removes the last option and resizes the children's tables, as {@link #appendState(String)}. */
    public void removeLastState() {
        if (getStatesSize() <= 1) {
            return;
        }
        List<Object[]> detached = detachFromChildTables();
        super.removeLastState();
        reattach(detached);
    }

    /**
     * Takes this node and the variables after it out of each child's table, to be put back in
     * the same order by {@link #reattach(List)} once the states have changed.
     *
     * @return for each child table, the table and the variables taken out
     */
    private List<Object[]> detachFromChildTables() {
        List<Object[]> ret = new ArrayList<Object[]>();
        for (Node child : getChildren()) {
            if (!(child instanceof IRandomVariable)
                    || !(((IRandomVariable) child).getProbabilityFunction() instanceof PotentialTable)) {
                continue;
            }
            PotentialTable table = (PotentialTable) ((IRandomVariable) child).getProbabilityFunction();
            int index = table.indexOfVariable(this);
            if (index < 0) {
                continue;
            }
            List<Node> removed = new ArrayList<Node>();
            for (int i = index; i < table.getVariablesSize(); i++) {
                removed.add((Node) table.getVariableAt(i));
            }
            for (int i = removed.size() - 1; i >= 0; i--) {
                table.removeVariable(removed.get(i), true);
            }
            ret.add(new Object[] { table, removed });
        }
        return ret;
    }

    /** Puts back what {@link #detachFromChildTables()} took out. */
    @SuppressWarnings("unchecked")
    private static void reattach(List<Object[]> detached) {
        for (Object[] entry : detached) {
            PotentialTable table = (PotentialTable) entry[0];
            for (Node variable : (List<Node>) entry[1]) {
                table.addVariable(variable);
            }
        }
    }

	/**
	 * Evidence on a decision either chooses an option or rules one out, "not this option" (#3675). Everything that calculates asks here
	 * which options are left, never {@link #getEvidence()}, which names the option in both cases.
	 * @return false for an option that the evidence on this decision rules out, or that isn't the chosen one
	 */
	public boolean isOpen(int option) {
		return !hasEvidence() || hasLikelihood() || (option == getEvidence()) != isNegativeFinding();
	}

	/** @return how many options the evidence on this decision leaves: all of them without evidence, and 1 for a decision that is made */
	public int countOpenOptions() {
		int count = 0;
		for (int option = 0; option < getStatesSize(); option++) {
			count += isOpen(option) ? 1 : 0;
		}
		return count;
	}

	/** @return true if the evidence on this decision leaves one option, chosen or because the others are ruled out */
	public boolean isMade() {
		return hasEvidence() && !hasLikelihood() && countOpenOptions() == 1;
	}

	/** @return the option of a decision that {@link #isMade()}; -1 for any other */
	public int getChoice() {
		for (int option = 0; isMade() && option < getStatesSize(); option++) {
			if (isOpen(option)) {
				return option;
			}
		}
		return -1;
	}

	/** The decision or utility colour of the desktop (issue #964). */
	@Override
	public int getDefaultColorRGB() {
		return getStaticColor().getRGB();
	}

    /**
     *  Get the node's color.
     *	@return The node's color.
     */
    //by young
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
   	 
    /** The expected utility of each option. See {@link OptionValues} for what the number of a later decision means. */
    protected void marginal() {
        marginalList = OptionValues.of(this);
    }

	@Override
	public DecisionNode getClone() {
		DecisionNode cloned = new DecisionNode();
		super.clone(cloned);
		return cloned;
	}
    
}