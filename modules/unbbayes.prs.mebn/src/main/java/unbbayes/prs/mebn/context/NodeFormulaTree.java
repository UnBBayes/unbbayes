package unbbayes.prs.mebn.context;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.StateLink;


/**
 * Node of the tree of the formula. Have the information
 * about what type of things can replace it.  
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 */

public class NodeFormulaTree{
	
	private String name; 
	private String mnemonic; 
	private EnumType type;
	private EnumSubType subType; 
	private Object nodeVariable; 
	private ArrayList<NodeFormulaTree> children; 
	
	/**
	 * create a new node formula tree
	 * @param typeNode type of the node (what go to fill its)
	 * @param nodeVariable object that fill the node 
	 */
	public NodeFormulaTree(String _name, EnumType _type, EnumSubType _subType, Object _nodeVariable){
		name = _name; 
		type = _type; 
		subType = _subType; 
		nodeVariable = _nodeVariable;
		children = new ArrayList<NodeFormulaTree>(); 
	}
	
	/**
	 * The free variables of this formula: the ones that need an entity before the formula can be true or false. A variable that
	 * &#8704; or &#8707; binds isn't one inside it (#3548), so in <i>A(s) &#8743; &#8707;s B(s)</i> only the first s is free.
	 * {@link #getNamedNodes()} has the bound ones too.
	 */
	public Set<OrdinaryVariable> getVariableList(){
		
		Set<OrdinaryVariable> set = new HashSet<OrdinaryVariable>(); 
		
		switch(type){
		
		case OPERAND:
			switch(subType){
			
			case OVARIABLE:
				set.add(getVariable());
				break;
				
			case NODE:
				ResidentNodePointer node = (ResidentNodePointer)this.getNodeVariable(); 
				set.addAll(node.getOrdinaryVariableList()); 
			    break; 
			}
			
			break;
		
		}
		
		for(NodeFormulaTree child: this.getChildren()){
			set.addAll(child.getVariableList()); 
		}
		if (type == EnumType.QUANTIFIER_OPERATOR && !children.isEmpty()) {
			for (NodeFormulaTree bound : children.get(0).getChildren()) {
				set.remove(bound.getVariable());
			}
		}
		
		return set; 
	}
	
	/**
	 * For a formula that is gone: its resident nodes, their types and its variables stop knowing it (#3580). The formula itself
	 * keeps its arguments, because a node that was cut can still be pasted.
	 */
	public void forget() {
		if (nodeVariable instanceof ResidentNodePointer) {
			((ResidentNodePointer) nodeVariable).delete();
		}
		children.forEach(NodeFormulaTree::forget);
	}

	/**
	 * @param owner the node that gets the copy
	 * @return the same formula with its own pointers, which its resident nodes, their types and its variables know
	 */
	public NodeFormulaTree copy(Node owner) throws OVDontIsOfTypeExpected {
		Object what = nodeVariable;
		if (nodeVariable instanceof ResidentNodePointer) {
			ResidentNodePointer original = (ResidentNodePointer) nodeVariable;
			ResidentNodePointer pointer = new ResidentNodePointer(original.getResidentNode(), owner);
			for (int i = 0; i < Math.min(original.getNumberArguments(), pointer.getNumberArguments()); i++) {
				if (original.getArgument(i) != null) {
					pointer.addOrdinaryVariable(original.getArgument(i), i);
				}
			}
			what = pointer;
		}
		NodeFormulaTree copy = new NodeFormulaTree(name, type, subType, what);
		copy.mnemonic = mnemonic;
		for (NodeFormulaTree child : children) {
			copy.addChild(child.copy(owner));
		}
		return copy;
	}

	/**
	 * Shows the name that a resident node or a variable has now, wherever this formula names it (#3253, #3472).
	 * 
	 * @return whether it does
	 */
	public boolean updateName(Node node) {
		boolean names = nodeVariable == node || getVariable() == node || nodeVariable instanceof ResidentNodePointer
				&& ((ResidentNodePointer) nodeVariable).getResidentNode() == node;
		if (names) {
			name = node.getName();
		}
		for (NodeFormulaTree child : children) {
			names |= child.updateName(node);
		}
		return names;
	}
	
	/**
	 * The resident nodes and the ordinary variables that this formula names, the arguments of the resident nodes too, in the
	 * order of the formula. A model can be saved only while it has them all (#3242).
	 */
	public List<Node> getNamedNodes() {
		List<Node> named = new ArrayList<Node>();
		if (nodeVariable instanceof ResidentNodePointer) {
			ResidentNodePointer pointer = (ResidentNodePointer) nodeVariable;
			named.add(pointer.getResidentNode());
			for (OrdinaryVariable argument : pointer.getOrdinaryVariableArray()) {
				if (argument != null) {
					named.add(argument);
				}
			}
		} else if (getVariable() != null) {
			named.add(getVariable()); // also one that a quantifier binds: a file can't name a deleted one either (#3545)
		}
		for (NodeFormulaTree child : children) {
			named.addAll(child.getNamedNodes());
		}
		return named;
	}
	
	/**
	 * Recursivelly access nodes in this formula tree
	 * and returns those in which {@link #getNodeVariable()}
	 * are valid elements
	 * @return
	 */
	public Collection<NodeFormulaTree> getNodeVariableRecursive(){
		
		Set<NodeFormulaTree> set = new HashSet<NodeFormulaTree>(); 
		
		if (getNodeVariable() != null) {
			set.add(this);
		}
		
		// recursive calls to children
		for(NodeFormulaTree child: this.getChildren()){
			set.addAll(child.getNodeVariableRecursive()); 
		}
		
		return set; 
	}
	
	public Set<OrdinaryVariable> getExemplarList(){
		
		return null; 
	}
	
	/*
	 * Formulas validas: 
	 * 
	 * - Todas as formulas da lógica de primeira ordem desde que as variáveis 
	 *  estejam devidamente preenchidas. 
	 *  - Para formulas com váriaveis livres, apenas as no formato: 
	 *        Node(arguments) = Entity, 
	 *    onde a lista dos argumentos é corretamente informada. (uma pesquisa 
	 *    deverá retornar as entities que podem ser resultado desta fórmula).      
	 */
	public boolean isFormulaValida(){
		return true; 
	}
	
	public void addChild(NodeFormulaTree child){
		children.add(child); 
	}
	
	public void removeChild(NodeFormulaTree child){
		children.remove(child); 
	}
	
	public void removeAllChildren(){
		children.clear(); 
	}
	
	public List<NodeFormulaTree> getChildren(){
		return this.children; 
	}
	
	public String toString(){
		return name; 
	}
	
	public String getName(){
		return name; 
	}
	
	public void setName(String name){
		this.name = name; 
	}
	
	public EnumType getTypeNode(){
		return type; 
	}
	
	public void setTypeNode(EnumType _type){
		this.type = _type; 
	}
	
	public EnumSubType getSubTypeNode(){
		return subType; 
	}
	
	public void setSubTypeNode(EnumSubType _subType){
		this.subType = _subType; 
	}
	
	public Object getNodeVariable(){
		return nodeVariable; 
	}
	
	public void setNodeVariable(Object nodeVariable){
		this.nodeVariable = nodeVariable; 
	}
	
	/**
	 * @return the variable that this part is: an operand such as the <i>s</i> of s = st, or one that &#8704; or &#8707; binds;
	 *         null when it is something else. The classic formula editor makes an operand of a bound variable by pointing at the
	 *         part that binds it, and that one counts too
	 */
	public OrdinaryVariable getVariable() {
		Object variable = nodeVariable instanceof NodeFormulaTree ? ((NodeFormulaTree) nodeVariable).nodeVariable : nodeVariable;
		return variable instanceof OrdinaryVariable ? (OrdinaryVariable) variable : null;
	}

	/** @return the state or the entity's instance that this operand is, such as the <i>ST0</i> of s = ST0; null for anything else */
	public Entity getEntity() {
		Object entity = nodeVariable instanceof StateLink ? ((StateLink) nodeVariable).getState() : nodeVariable;
		return type == EnumType.OPERAND && entity instanceof Entity ? (Entity) entity : null;
	}

	/**
	 * Tells whether nothing is missing in this formula and its parts (#3545). An operand can be missing because the user hasn't
	 * filled it in yet, or because an earlier version of UnBBayes didn't write it to the file. Such a formula says nothing about
	 * the entities, so it is neither true nor false.
	 *
	 * @return false when an operand, an argument of a node, or the variables of &#8704; or &#8707; are missing
	 */
	public boolean isComplete() {
		switch (type) {
		case OPERAND:
			if (nodeVariable instanceof ResidentNodePointer) {
				for (OrdinaryVariable argument : ((ResidentNodePointer) nodeVariable).getOrdinaryVariableArray()) {
					if (argument == null) {
						return false;
					}
				}
				return ((ResidentNodePointer) nodeVariable).getResidentNode() != null;
			}
			return getVariable() != null || getEntity() != null;
		case VARIABLE:
			return getVariable() != null;
		case VARIABLE_SEQUENCE:
			return !children.isEmpty() && areComplete(children);
		case SIMPLE_OPERATOR:
		case QUANTIFIER_OPERATOR:
			return nodeVariable instanceof BuiltInRV && children.size() == ((BuiltInRV) nodeVariable).getNumOperandos()
					&& areComplete(children);
		default: // nothing was chosen yet
			return false;
		}
	}

	private static boolean areComplete(List<NodeFormulaTree> parts) {
		for (NodeFormulaTree part : parts) {
			if (!part.isComplete()) {
				return false;
			}
		}
		return true;
	}

	public String getMnemonic() {
		return mnemonic;
	}
	
	public void setMnemonic(String mnemonic) {
		this.mnemonic = mnemonic;
	}
	
	/**
	 * M�todo utilizado para se obter a forma textual da f�rmula 
	 * representada por este n�. Funciona recursivamente, chamando
	 * o mesmo m�todo para obter as formulas dos operandos. 
	 */
	public String getFormulaViewText(){
		
		switch(type){
		
		case OPERAND:
			switch(subType){
			
			case NODE: 
				ResidentNodePointer pointer = (ResidentNodePointer)nodeVariable;
				String returnName = name + "(";
				int numberAguments = pointer.getNumberArguments(); 
				for(int i = 0; i < numberAguments - 1; i++){
					if(pointer.getArgument(i) != null){
						//TODO Find a better way to do this. 
					   String name = pointer.getArgument(i).getName();
					   if(name.contains("#")){
							int index = name.indexOf("#"); 
							name = name.substring(index + 1); 
							returnName+=name; 
						}else{
							returnName+=name;
						}
//					   returnName+= pointer.getArgument(i).getName();
					} else {
						returnName+= "\u2026"; // so that one sees that it is missing
					}
					returnName+= ","; 
				}
				if(numberAguments > 0){
					if(pointer.getArgument(numberAguments - 1) != null){	
						//TODO Find a better way to do this. 
						   String name = pointer.getArgument(numberAguments - 1).getName();
						   if(name.contains("#")){
								int index = name.indexOf("#"); 
								name = name.substring(index + 1); 
								returnName+=name; 
							}else{
								returnName+=name;
							}
//					    returnName+= pointer.getArgument(numberAguments - 1).getName(); // without ","
					} else {
						returnName+= "\u2026";
					}
				}
				return returnName + ")"; 
	
			default: 
				//TODO Find a better way to do this
				if(name.contains("#")){
					int index = name.indexOf("#"); 
					name = name.substring(index + 1); 
				}
				return name; 
			}
			
		case SIMPLE_OPERATOR: 
			
			if(children.size() == 2){
				return "( " + children.get(0).getFormulaViewText() + " " + mnemonic + " " + children.get(1).getFormulaViewText() + " )" ;
			}
			else{
				if(children.size() == 1){
					return "( " + mnemonic + " " + children.get(0).getFormulaViewText() + " )"; 
				}
				else return " "; 
			}
			
		case QUANTIFIER_OPERATOR:
			
			String formula = ""; 
			
			formula+= "( " + mnemonic; 
			
			// exemplar list
			
			formula+= "( "; 
			NodeFormulaTree exemplarList = children.get(0); 
			int exemplarListSize = exemplarList.getChildren().size(); 
			for(int i = 0; i< exemplarListSize; i++){
				formula+= exemplarList.getChildren().get(i).getName();
				if(i < exemplarListSize - 1) formula+= ","; 
			}
			if(exemplarListSize == 0) formula+= "\u2026"; // so that one sees that they are missing
			formula+= " )"; 
			
			// formula 
			
			formula+= children.get(1).getFormulaViewText(); 
			
			formula+= ")"; 
			
			return formula;
			
		default: 
			return " "; 
		
		}
	}	
	
}