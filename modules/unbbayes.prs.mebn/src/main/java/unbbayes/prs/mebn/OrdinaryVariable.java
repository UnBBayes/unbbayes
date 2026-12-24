package unbbayes.prs.mebn;

import java.awt.Color;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.util.SerializablePoint2D;

/**
 * Ordinary Variables are place holders used in MFrag to refer to 
 * non-specific entities as arguments in given MFrag's RVs. As this OV has a 
 * Type, it has to represent a isA(Type) context node, therefore, it extends 
 * the Node class.
 * @see Node
 * @see Type
 * @see ContextNode
 */
public class OrdinaryVariable extends Node{
 
	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	private MFrag mFrag;
	
	private Type type; 
	
	/* 
	 * An OV can be used as argument in a resident node 
	 * or in a pointer to resident nodes (input nodes and context nodes). 
	 * The isOVariableOfList contains the nodes for the first case and the 
	 * isArgumentOfList for the latter. This lists are necessary to keep the 
	 * consistency when this OV is removed. 
	 */
	
	private List<INode> isOVariableOfList; 
	
	private List<ResidentNodePointer> isArgumentOfList; 
	
	/* draw begin */ 
	
	private static Color color = new Color(176, 252, 131); 
	
	private static final Point DEFAULT_MEBN_SIZE = new Point(100,20); 
	
	protected static SerializablePoint2D size = new SerializablePoint2D(
			DEFAULT_MEBN_SIZE.getX(), DEFAULT_MEBN_SIZE.getY());

	
	/* draw end */ 
	
    /**
     * Creates the OV with its given Type and name for the given MFrag. It also 
     * creates the respective isA(Type) context node.
     * @see Type
     * @see ContextNode
     */
	public OrdinaryVariable(String name, Type type, MFrag mFrag){
		
		this.name = name; 
		this.mFrag = (MFrag)mFrag; 
		
		this.type = type; 
		type.addUserObject(this);
		
		isOVariableOfList = new ArrayList<INode>(); 
		isArgumentOfList = new  ArrayList<ResidentNodePointer>(); 
		
    	/* draw */
	  	//by young
		setColor(new Color(176, 252, 131));
    	updateLabel(); 
    	size.x = 100;
    	size.y = 60; 
	}
	
	/**
	 * Method responsible for return the MFrag where the Ordinary 
	 * Variable are inside.
	 */	
	public MFrag getMFrag(){
		return mFrag; 
	}
	 
	/**
	 * Method responsible for return the name of the OV. 
	 */	
	public String getName(){
		return name; 
	
	}
	
	/**
	 * Turn the name of the Ordinary Variable 
	 * @param name The new name 
	 */
	public void setName(String name){
		this.name = name; 
	
	    for(INode node: isOVariableOfList){
	    	if(node instanceof IResidentNode){
	    		((IResidentNode)node).updateLabel(); 
	    	}
	    }
	}
	
	/**
	 * Set the type.  
	 * @param type the type of the ordinary variable.
	 */
	public void setValueType(Type _type){
		
		type.removeUserObject(this); 
		
		type = _type; 
		type.addUserObject(this); 
		
	}
	
	/**
	 * Method responsible for returning the type of the OV. 
	 */
	public Type getValueType(){
		return type; 
	}
	
	/**
	 * Add a node in the list of nodes (if the node already is in the list, 
	 * do nothing). 
	 * @param node Node to be added.
	 */
	public void addIsOVariableOfList(INode node){
	   if(!isOVariableOfList.contains(node)){
	      isOVariableOfList.add(node);
	   }
	}
	
	/**
	 * Remove a node of the IsOVariableList. 
	 * @param node Node to be removed.
	 */
	public void removeIsOVariableOfList(INode node){
		isOVariableOfList.remove(node);
	}
	
	public void addIsArgumentOfList(ResidentNodePointer pointer){
		if(!isArgumentOfList.contains(pointer)){
			isArgumentOfList.add(pointer); 
		}
	}
	
	protected void removeIsArgumentOfList(ResidentNodePointer pointer){
		isArgumentOfList.remove(pointer); 
	}	
	
	/**
	 * Remove the OV from the respective MFrag.
	 */
	public void removeFromMFrag(){
		mFrag = null; 
	}
	
	/**
	 * Delete the ordinary variable, removing it from the respective MFrag. A resident node that has it as an argument loses
	 * that argument, and so does every formula and input node that uses the resident node, in any MFrag (#3323).
	 */
	public void delete(){
		
    	mFrag.removeOrdinaryVariable(this); 
	    type.removeUserObject(this); 
	    
	    for(INode node: isOVariableOfList){
	    	if(node instanceof IResidentNode){
	    		IResidentNode resident = (IResidentNode) node;
	    		int index = resident.getOrdinaryVariableIndex(this); // before it goes
	    		resident.removeArgument(this);
	    		for (ResidentNodePointer pointer : resident.getAllResidentNodePointers()) {
	    			pointer.removeArgument(index);
	    		}
	    	}else{
	    		if(node instanceof InputNode){
	    			
	    		}
	    	}
	    }
	    
	    for(ResidentNodePointer pointer: this.isArgumentOfList){
	    	pointer.removeOrdinaryVariable(this);  	
	    }
	    
	    // the owner of a pointer in a nested formula isn't the context node that the window shows
	    MultiEntityBayesianNetwork model = mFrag.getMultiEntityBayesianNetwork();
	    if (model != null) {
	    	for (MFrag any : model.getDomainMFragList()) {
	    		for (ContextNode context : any.getContextNodeList()) {
	    			if (context.getFormulaTree() != null) {
	    				context.updateLabel();
	    			}
	    		}
	    	}
	    }
	    
	}
	
	/**
	 * Update the label of this node, representing the isA(Type) context node. 
	 * @see Type
	 * @see ContextNode  
	 */
    public String updateLabel(){
    	
    	String label; 
    	label = "isA(" + name + "," + type + ")"; 
    	setLabel(label);
    	
    	return label; 
    	
    }	
    
    /**
     * Returns the node's type, that is different from the OC Type.
     * @see Node#getType()
     */
 // Please, avoid using @Override annotation, since it makes interface extraction (refactor) very difficult,
	// because it supposes a inherited method is declared always inside a class, 
	// and fails if it becomes declared inside an interface.
//	@Override
	public int getType() {
		// TODO Auto-generated method stub
		return 0;
	}
	
	/**
	 * Two ordinary variables are equals if: <br>
	 * - Have the same name <br> 
	 * - Have the same type <br>
	 * - Have the same MFrag <br> 
	 */
	@Override
	public boolean equals(Object obj) {
		
		boolean result = false; 
		
		if (obj == this) {
			result = true;
		}else{
			if((obj != null)&&(obj instanceof OrdinaryVariable)){
				OrdinaryVariable node = (OrdinaryVariable) obj;
				
				if(node.getValueType()!=null){
					if(     (node.name.equals(this.name)) && 
							(node.getValueType().equals(this.getValueType()))){
						result = true;
					}
				}else{
					if(node.name.equals(this.name)){
						result = true;
					}					
				}
				
			}
		}
		
		return result; //obj == null && this != null 
		
	}
	

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.Node#hashCode()
	 */
	public int hashCode() {
		// superclass returns hash code of name. However, ordinary variable with same names are different variables if they are in different MFrags.
		return ((mFrag!=null)?(mFrag.getName()+"."):"" + name).hashCode();
	}
	
	 
	/**
	 * @see java.lang.Object#toString()
	 */
	@Override
	public String toString(){
		return ((mFrag!=null)?(mFrag.getName()+"."):"") + name; 
	}
	
}
 
