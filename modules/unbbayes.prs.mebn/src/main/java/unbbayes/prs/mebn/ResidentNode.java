package unbbayes.prs.mebn;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.exception.ArgumentNodeAlreadySetException;
import unbbayes.prs.mebn.exception.OVariableAlreadyExistsInArgumentList;
import unbbayes.util.Debug;

/**
 * This class represents a resident node.
 */
public class ResidentNode extends MultiEntityNode 
         implements IRandomVariable, IResidentNode {
	
	private boolean isToLimitQuantityOfParentsInstances = false;
	
	private static final long serialVersionUID = 1L;

	private List<OrdinaryVariable> ordinaryVariableList; 
	
	private List<ResidentNodePointer> listPointers; 

	private List<InputNode> inputInstanceFromList;
	
	private List<InputNode> parentInputNodeList;
	 
	/**
	 * List of parents of this node
	 */
	private List<ResidentNode> residentNodeParentList;
	 
	/**
	 * List of children of this node
	 */
	private List<ResidentNode> residentNodeChildList;
	 
	private List<RandomVariableFinding> randomVariableFindingList; 
	
	private MFrag mFrag;

	private String tableFunction;
	
	private String tableFunctionSyntax = "UnBBayes";
	
	/** 
	 * TODO the possible values (states) of this class does not conform to unbbayes.prs.Node and
	 * even {@link MultiEntityNode} sometimes,
	 *  mainly on methods for state (and size) retrieval, because states in unbbayes.prs.Node
	 *  is represented as string and in this class it is represented as StateLink. Methods
	 *  updating possibleValueList should also update super.states in order to archive such
	 *  compatibility or this class should overwrite  methods in Node.
	 */
	private List<StateLink> possibleValueList; 

	/** null for a node with states */
	private NodeNumber number;

	/** see {@link #isNumberWithoutType()} */
	private boolean isNumberWithoutType;
	
	//Graphics informations 
	
//	private static Color color = new Color(254, 250, 158); 	
	
	
	private int typeOfStates = CATEGORY_RV_STATES; 
	
	private ICompiler compiler = null;
	
	private int internalIdentificator = Integer.MIN_VALUE;
	
	private Collection<IResidentNode> equivalentNodes = new HashSet<>();
	
	/**
	 * @deprecated DON'T USE THIS CONSTRUCTOR! IS ONLY TEMPORARY FOR CLEAR THE TESTS.
	 * Use {@link #ResidentNode(String, MFrag)} instead.
	 */
	protected ResidentNode(){}
	
	public ResidentNode(String name, MFrag mFrag){
		super(); 
		setListPointers(new ArrayList<ResidentNodePointer>()); 
		setOrdinaryVariableList(new ArrayList<OrdinaryVariable>()); 
        this.setMFrag(mFrag); 
		
		setInputInstanceFromList(new ArrayList<InputNode>()); 
		setParentInputNodeList(new ArrayList<InputNode>());
		setResidentNodeFatherList(new ArrayList<ResidentNode>());	
		setResidentNodeChildList(new ArrayList<ResidentNode>());	
		setRandomVariableFindingList(new ArrayList<RandomVariableFinding>()); 
		setPossibleValueLinkList(new ArrayList<StateLink>()); 
		
		setName(name); 
//		updateLabel();	// updateLabel is already called within setName, so no need to call twice
		//by young
		setColor(new Color(254, 250, 158));
		
		// now, the resident node stores what kind of compiler the user has chosen to compile CPT
		this.compiler = Compiler.getInstance(this);
	}
	
	

	
	//------------------------GRAPHICS METHODS----------------------------------
	
	/**
     *  Gets all domain resident node's color.
     *
     * @return The color of all domain resident node's color.
     */
	//by young
   // public static Color getColor() {
    //    return color;
    //}

    /**
     *  Sets the new color for all domain resident node.
     *
     * @return The new color of all domain resident node in RGB.
     */
    //by young
//	public static void setColor(int c) {
 //       color = new Color(c);
  //  }	
    
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#updateLabel()
	 */
	
	//by young
    public String updateLabel(){
    	
    	List<OrdinaryVariable> ordinaryVariableList = getOrdinaryVariableList();
    	
    	String newLabel = name;
    	
    	String mFragName = "";
    	MFrag mfrag = getMFrag();
    	if (mfrag != null) {
    		mFragName = mfrag.getName();
    	}
    	// remove prefix/namespace if present
    	if (newLabel.startsWith(mFragName + SaverPrOwlIO.SCOPE_SEPARATOR)) {
    		newLabel = newLabel.replaceFirst(mFragName + "\\" + SaverPrOwlIO.SCOPE_SEPARATOR, "");
    	}
    	
    	newLabel += "("; 
    	
    	for(OrdinaryVariable ov: ordinaryVariableList ){
    		newLabel = newLabel + ov.getName() + ", "; 
    	}
    	
        // retirar a virgula desnecessaria caso ela exista
    	if(ordinaryVariableList.size() > 0){
    	   newLabel = newLabel.substring(0, newLabel.length() - 2); 
    	}
    	
    	newLabel = newLabel + ")"; 
    	
    	setLabel(newLabel); 
    	
    	/* referencias a este label */
    	
    	for(InputNode inputNode: getInputInstanceFromList()){
    		inputNode.updateLabel(); 
    	}
    	
    	return newLabel;
    	
    }
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#setName(java.lang.String)
	 */
	public void setName(String name){
		
		// check if we should add prefix to name
//		if (isToAutoPrefix()) {
//			// extract mfrag, then the mtheory
//			MFrag mfrag = getMFrag();
//			if (mfrag != null) {
//				MultiEntityBayesianNetwork mtheory = mfrag.getMultiEntityBayesianNetwork();
//				if (mtheory != null) {
//					// check if name already exists
//					if (mtheory.getNamesUsed().contains(name)) {
//						// if so, automatically add prefix (name of mfrag)
//						name = mfrag.getName() + unbbayes.io.mebn.SaverPrOwlIO.SCOPE_SEPARATOR  + name;
//					}
//				}
//			}
//		}
		
		super.setName(name); 
		updateLabel(); 
		
	}
    
    
	
//	/**
//	 * Delegate to {@link #getMFrag()}
//	 */
//	public boolean isToAutoPrefix() {
//		// get the MFrag
//		MFrag mfrag = getMFrag();
//		if (mfrag != null) {
//			return mfrag.isToAutoPrefix();
//		}
//		return false;
//	}

	public ResidentNode clone(){
		ResidentNode cloned = new ResidentNode(this.getName(), this.getMFrag());
		cloned.setAdjacents(this.getAdjacents());
		cloned.setChildren(this.getChildren());
		cloned.setDescription(this.getDescription());
		cloned.setExplanationDescription(this.getExplanationDescription());
		cloned.setOrdinaryVariableList(this.getOrdinaryVariableList());
		cloned.setNumber(this.getNumber());
		cloned.setNumberWithoutType(this.isNumberWithoutType());
//		cloned.
		return cloned;
	}
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getProbabilityFunction()
	 */
	public PotentialTable getProbabilityFunction() {
		return null;
	}
    
	
	
	
	
	//------------------------ SETS E GETS ----------------------------------

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getMFrag()
	 */
	public MFrag getMFrag(){
		return mFrag; 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getTableFunction()
	 */
	public String getTableFunction(){
		return tableFunction; 
	}
	
	
	
	
	
	//------------------------ LISTS ----------------------------------
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#setTableFunction(java.lang.String)
	 */
	public void setTableFunction(String table){
		tableFunction = table;
		if (this.getCompiler() != null) {
			this.getCompiler().init(tableFunction);
		}
	}
	
    /* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#addResidentNodePointer(unbbayes.prs.mebn.ResidentNodePointer)
	 */
    public void addResidentNodePointer(ResidentNodePointer pointer){
		getListPointers().add(pointer); 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#removeResidentNodePointer(unbbayes.prs.mebn.ResidentNodePointer)
	 */
	public void removeResidentNodePointer(ResidentNodePointer pointer){
		getListPointers().remove(pointer); 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#addResidentNodeChild(unbbayes.prs.mebn.ResidentNode)
	 */
	
	public void addResidentNodeChild(ResidentNode newChild){
		
		// do insertion sort. Find index to insert
		int index = 0;
		// search first index greater than or equal to new value
		for (; index < residentNodeChildList.size(); index++) {
			ResidentNode currentChild = residentNodeChildList.get(index);
			if (currentChild == null || currentChild.getName() == null) {
				break;
			}
			if (currentChild.getName().compareTo(newChild.getName()) >= 0) {
				break;
			}
		}
		
		// immediately insert before it
		residentNodeChildList.add(index, newChild);
		
		newChild.addResidentNodeParent(this); 
		
	}		
	
	/**
	 * @see <code>addResidentNodeChild</code> 
	 * @param newParent
	 */
	private void addResidentNodeParent(ResidentNode newParent){

		// do insertion sort. Find index to insert
		int index = 0;
		// search first index greater than or equal to new value
		for (; index < residentNodeParentList.size(); index++) {
			ResidentNode currentParent = residentNodeParentList.get(index);
			if (currentParent == null || currentParent.getName() == null) {
				break;
			}
			if (currentParent.getName().compareTo(newParent.getName()) >= 0) {
				break;
			}
		}
		
		// immediately insert before it
		residentNodeParentList.add(index, newParent);
		
	}
	
	/**
	 * @deprecated use {@link #addInputNodeParent(InputNode)} instead
	 */
	protected void addInputNodeFather(InputNode parent) {
		this.addInputNodeParent(parent);
	}
	
	/**
	 * Add a node in the list of input nodes fathers of this node. In the node 
	 * father add this node in the list of child resident nodes.  
	 * @param parent
	 */
	protected void addInputNodeParent(InputNode newParent){

		// do insertion sort. Find index to insert
		int index = 0;
		// search first index greater than or equal to new value
		for (; index < parentInputNodeList.size(); index++) {
			InputNode currentParent = parentInputNodeList.get(index);
			if (currentParent == null || currentParent.getName() == null) {
				break;
			}
			if (currentParent.getName().compareTo(newParent.getName()) >= 0) {
				break;
			}
		}
		
		// immediately insert before it
		parentInputNodeList.add(index, newParent);
		
	}	 
	
	protected void addInputInstanceFromList(InputNode instance){
		getInputInstanceFromList().add(instance);
	}
	

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getResidentNodeFatherList()
	 */
	public List<ResidentNode> getResidentNodeFatherList(){
		return this.residentNodeParentList; 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getParentInputNodesList()
	 */
	public List<InputNode> getParentInputNodesList(){
		return this.parentInputNodeList;
	}	
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getResidentNodeChildList()
	 */
	public List<ResidentNode> getResidentNodeChildList(){
		return this.residentNodeChildList; 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getInputInstanceFromList()
	 */
	public List<InputNode> getInputInstanceFromList(){
		return this.inputInstanceFromList; 
	}	
	
	/**
	 * Don't use this method! Use removeResidentNodeChildList
	 */
	private void removeResidentNodeFather(ResidentNode node){
		getResidentNodeFatherList().remove(node); 
	}
	
	/** Takes this very node off the list of parents, and not an equal one (#3513). */
	protected void removeInputNodeFatherList(InputNode node){
		MFrag.removeThis(getParentInputNodesList(), node);
	}	
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#removeResidentNodeChildList(unbbayes.prs.mebn.ResidentNode)
	 */
	public void removeResidentNodeChildList(ResidentNode node){
		getResidentNodeChildList().remove(node);
		node.removeResidentNodeFather(this); 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#removeInputInstanceFromList(unbbayes.prs.mebn.InputNode)
	 */
	public void removeInputInstanceFromList(InputNode node){
		// this very node: another one that says the same is equal, and has to stay in the list (#3384)
		if (getInputInstanceFromList().removeIf(one -> one == node)) {
			// the following code initiates an infinite loop when inputInstanceFromList does not contain node...
			// that's why I included a test to avoid such situation...
			try{
				node.setInputInstanceOf((ResidentNode)null); 
			}
			catch(Exception e){
				e.printStackTrace(); 
			}
		}
	}		
	
	
	/*
	 * FINDINGS METHODS
	 */
	
	/**
	 * Adds a finding; the same one again changes nothing.
	 * @throws IllegalArgumentException if this node is a number and can't have the value, or has states and the value is a number (#2595).
	 *             The message is for the user
	 */
	public void addRandomVariableFinding(RandomVariableFinding finding) {
		String refusal = NumberFindings.refusal(this, finding.getState());
		if (refusal != null) {
			throw new IllegalArgumentException(refusal);
		}
		if (randomVariableFindingList == null) {
			randomVariableFindingList = new ArrayList<RandomVariableFinding>();
		}
		// avoid duplicates
		if (!randomVariableFindingList.contains(finding)) {
			randomVariableFindingList.add(finding); 
		}
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#removeRandomVariableFinding(unbbayes.prs.mebn.RandomVariableFinding)
	 */
	public void removeRandomVariableFinding(RandomVariableFinding finding){
		getRandomVariableFindingList().remove(finding); 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#containsRandomVariableFinding(unbbayes.prs.mebn.RandomVariableFinding)
	 */
	public boolean containsRandomVariableFinding(RandomVariableFinding finding){
		return getRandomVariableFindingList().contains(finding); 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#cleanRandomVariableFindingList()
	 */
	public void cleanRandomVariableFindingList(){
		getRandomVariableFindingList().clear(); 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getRandomVariableFindingList()
	 */
	public List<RandomVariableFinding> getRandomVariableFindingList() {
		return randomVariableFindingList;
	}
	
	
	
	
	/*-------------------------- ARGUMENTS ----------------------------------*/
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#addArgument(unbbayes.prs.mebn.OrdinaryVariable, boolean)
	 */
	public void addArgument(OrdinaryVariable ov, boolean addArgument) throws ArgumentNodeAlreadySetException, 
	OVariableAlreadyExistsInArgumentList{
		
		if(getOrdinaryVariableList().contains(ov)){
			throw new OVariableAlreadyExistsInArgumentList(); 
		}
		else{
			int position = getOrdinaryVariableList().size();
			
			getOrdinaryVariableList().add(ov); 
			ov.addIsOVariableOfList(this); 
			
			//update the argument list
			if(addArgument){
				Argument argument = new Argument("", this); 
				argument.setArgNumber(position + 1);
				argument.setOVariable(ov); 
				this.addArgument(argument); 
			}
			
			// the formulas and input nodes that use this node keep their arguments, and get an empty one for the new one (#3406)
			for (ResidentNodePointer pointer : getAllResidentNodePointers()) {
				pointer.addArgument(ov.getValueType());
			}
			
			updateLabel(); 
			updateFormulaLabels();
		}
	}
	
	/** Shows this node's arguments again in the formulas that use it. */
	private void updateFormulaLabels() {
		boolean inFormula = false;
		for (ResidentNodePointer pointer : listPointers) {
			inFormula |= !(pointer.getOwnerNode() instanceof InputNode);
		}
		MultiEntityBayesianNetwork model = getMFrag() == null ? null : getMFrag().getMultiEntityBayesianNetwork();
		if (!inFormula || model == null) {
			return;
		}
		// the owner of a pointer in a nested formula isn't the context node that the window shows
		for (MFrag any : model.getDomainMFragList()) {
			for (ContextNode context : any.getContextNodeList()) {
				if (context.getFormulaTree() != null) {
					context.updateLabel();
				}
			}
		}
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#removeArgument(unbbayes.prs.mebn.OrdinaryVariable)
	 */
	public void removeArgument(OrdinaryVariable ov){
		
		int index = getOrdinaryVariableIndex(ov); // before it goes
		getOrdinaryVariableList().remove(ov);

		int indexOfArgumentRemoved = 0; 
		for(Argument argument: super.getArgumentList()){
			if(argument.getOVariable() == ov){
				indexOfArgumentRemoved = argument.getArgNumber(); 
				super.removeArgument(argument); 
				break;  
			}
		}
		
		//Update the position of the arguments
		//This can be simplified with the ordenation of the list of arguments
		//how a pre-requisite
		for(Argument argument: super.getArgumentList()){
			if(argument.getArgNumber() > indexOfArgumentRemoved){
				argument.setArgNumber(argument.getArgNumber() - 1); 
			}
		}
		
		// every formula and input node that uses this node loses the same argument, in any MFrag (#3323, #3406)
		for (ResidentNodePointer pointer : getAllResidentNodePointers()) {
			pointer.removeArgument(index);
		}
		
		updateLabel(); 
		updateFormulaLabels();
	}
	
	/**
	 * Puts an argument at another place in the list. The formulas, input nodes and findings that use this node keep what they say: each
	 * of their values goes with its argument. Tables name the arguments, so they don't change.
	 *
	 * @param from the argument's place now, from 0
	 * @param to   its new place; the arguments in between move by one
	 * @throws IndexOutOfBoundsException if there is no such place
	 */
	public void moveArgument(int from, int to) {
		List<OrdinaryVariable> variables = getOrdinaryVariableList();
		if (from < 0 || from >= variables.size() || to < 0 || to >= variables.size()) {
			throw new IndexOutOfBoundsException(from + " to " + to + " of " + variables.size());
		}
		moveWithin(variables, from, to);
		for (Argument argument : getArgumentList()) {
			for (int i = 0; i < variables.size(); i++) {
				if (argument.getOVariable() == variables.get(i)) {
					argument.setArgNumber(i + 1);
				}
			}
		}
		sortArguments();
		for (ResidentNodePointer pointer : getAllResidentNodePointers()) {
			pointer.moveArgument(from, to);
		}
		for (RandomVariableFinding finding : getRandomVariableFindingList()) {
			if (finding.getArguments().length == variables.size()) { // one with another number of values fits no order
				moveWithin(Arrays.asList(finding.getArguments()), from, to);
			}
		}
		updateLabel();
		updateFormulaLabels();
	}

	/** Moves one element; the size of the list stays, so the list can be a view of an array. */
	static <T> void moveWithin(List<T> list, int from, int to) {
		Collections.rotate(list.subList(Math.min(from, to), Math.max(from, to) + 1), from < to ? -1 : 1);
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#containsArgument(unbbayes.prs.mebn.OrdinaryVariable)
	 */
	public boolean containsArgument(OrdinaryVariable ov){
		return getOrdinaryVariableList().contains(ov); 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getOrdinaryVariableList()
	 */
	public List<OrdinaryVariable> getOrdinaryVariableList(){
		return ordinaryVariableList; 
	}
	
	/**
	 * This method is equivalent to {@link #getOrdinaryVariableList()}
	 * @see unbbayes.prs.mebn.MultiEntityNode#getOrdinaryVariablesInArgument()
	 * @see #getOrdinaryVariableList()
	 */
	public List<OrdinaryVariable> getOrdinaryVariablesInArgument() {
		List<OrdinaryVariable> list = getOrdinaryVariableList();
		if (list == null) {
			return Collections.emptyList();
		}
		return list;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getOrdinaryVariableByName(java.lang.String)
	 */
	public OrdinaryVariable getOrdinaryVariableByName(String name){
		for(OrdinaryVariable ov: getOrdinaryVariableList()){
			if(ov.getName().equals(name)){
				return ov; 
			}
		}
		return null; 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getOrdinaryVariableIndex(unbbayes.prs.mebn.OrdinaryVariable)
	 */
	public int getOrdinaryVariableIndex(OrdinaryVariable ov){
		for(int i= 0; i < getOrdinaryVariableList().size(); i++){
			if(getOrdinaryVariableList().get(i).equals(ov)){
				return i; 
			}
		}
		return -1; 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getOrdinaryVariableByIndex(int)
	 */
	public OrdinaryVariable getOrdinaryVariableByIndex(int index){
		
		if((index < 0 )||(index > getOrdinaryVariableList().size())){
			return null; 
		}else{
			return getOrdinaryVariableList().get(index); 
		}
		
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getOrdinaryVariablesOrdereables()
	 */
	public List<OrdinaryVariable> getOrdinaryVariablesOrdereables(){
		
		List<OrdinaryVariable> ovOrdereableList = new ArrayList<OrdinaryVariable>();
		ObjectEntityContainer oeConteiner = this.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer();
		
		for(OrdinaryVariable ov: this.getOrdinaryVariableList()){
			ObjectEntity oe = oeConteiner.getObjectEntityByType(ov.getValueType()); 
			if(oe.isOrdereable()){
				ovOrdereableList.add(ov);
			}
		}
		
		return ovOrdereableList;
	}
	
	
	
	
	/*-------------------------- STATES ----------------------------------*/
	
	/**
	 * @see IResidentNode#BOOLEAN_RV_STATES
	 * @see IResidentNode#CATEGORY_RV_STATES
	 * @see IResidentNode#OBJECT_ENTITY
	 * 
	 * @see unbbayes.prs.mebn.IResidentNode#getTypeOfStates()
	 */
	@Override
	public int getTypeOfStates() {
		return typeOfStates;
	}

	/**
	 * @see IResidentNode#BOOLEAN_RV_STATES
	 * @see IResidentNode#CATEGORY_RV_STATES
	 * @see IResidentNode#OBJECT_ENTITY
	 * @see unbbayes.prs.mebn.IResidentNode#setTypeOfStates(int)
	 */
	@Override
	public void setTypeOfStates(int typeOfStates) {
		this.typeOfStates = typeOfStates;
	}
	
	
	/**
	 * @return what the node has in place of states if it stands for a number (#2595), or null if it is a node with states.
	 * A number has no possible values, so code that goes through them must ask this first.
	 */
	public NodeNumber getNumber() {
		return number;
	}

	/**
	 * Makes this node a number, or with null a node with states again, which has none yet.
	 * @throws IllegalStateException if the node still has states: remove them first
	 */
	public void setNumber(NodeNumber number) {
		if (number != null && !possibleValueList.isEmpty()) {
			throw new IllegalStateException(getName() + " has states, so it can't be a number.");
		}
		this.number = number;
		this.isNumberWithoutType = false;
	}

	/**
	 * @return whether the file of the model says that this node is a number, but not which one: only its .owl file was there. It has no
	 * states and no {@link #getNumber()}, so no question can be answered until it gets one of them.
	 */
	public boolean isNumberWithoutType() {
		return isNumberWithoutType;
	}

	/** For the file formats: see {@link #isNumberWithoutType()}. */
	public void setNumberWithoutType(boolean isNumberWithoutType) {
		this.isNumberWithoutType = isNumberWithoutType && number == null;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#addPossibleValueLink(unbbayes.prs.mebn.entity.Entity)
	 */
	public StateLink addPossibleValueLink(Entity newValue){
		if (number != null) {
			throw new IllegalStateException(getName() + " is a number, so it can't have states.");
		}
		isNumberWithoutType = false;
		
		// link to add
		StateLink value = new StateLink(newValue);
		
		// find index to insert, based on insertion sort
		int index = -1;
		if (newValue  == null) {
			// add at the end
			index = possibleValueList.size();
		} else {
			// search first index greater than new value
			for (index = 0; index < possibleValueList.size(); index++) {
				StateLink currentLink = possibleValueList.get(index);
				if (currentLink == null
						|| currentLink.getState() == null) {
					break;
				}
				if (newValue.compareTo(currentLink.getState()) <= 0) {
					break;
				}
			}
		}
		
		// immediately insert before it
		possibleValueList.add(index, value);
		return value; 
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.MultiEntityNode#addPossibleValue(unbbayes.prs.mebn.entity.Entity)
	 */
	public void addPossibleValue(Entity possibleValue){
		this.addPossibleValueLink(possibleValue);
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#removePossibleValueByName(java.lang.String)
	 */
	public void removePossibleValueByName(String possibleValue){
		
		for(StateLink value : possibleValueList){
			if (value.getState().getName().equals(possibleValue)){
				possibleValueList.remove(value);
				return; 
			}
		}
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#removeAllPossibleValues()
	 */
	public void removeAllPossibleValues(){
		possibleValueList.clear(); 
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#existsPossibleValueByName(java.lang.String)
	 */
	public boolean existsPossibleValueByName(String possibleValue){
		
		for(StateLink value : possibleValueList){
			if (value.getState().getName().equals(possibleValue)){
				return true; 
			}
		}
		
		return false; 
	}	
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#hasPossibleValue(unbbayes.prs.mebn.entity.Entity)
	 */
	public boolean hasPossibleValue(Entity entity) {
		for(StateLink value : possibleValueList){
			if (value.getState() == entity){
				return true; 
			}
		}
		return false;
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getPossibleValueByName(java.lang.String)
	 */
	public StateLink getPossibleValueByName(String possibleValue){
		for(Entity value : this.getPossibleValueListIncludingEntityInstances()){
			if (value.getName().equalsIgnoreCase(possibleValue)){
				/* 
				 * TODO since this.getPossibleValueListIncludingEntityInstances() searches for 
				 * StateLink (but converts it to Entity) and the code below turns it back to StateLink again,
				 * we might optimize this.
				 */
				return new StateLink(value); 
			}
		}
		
		return null;
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getPossibleValueLinkList()
	 */
	public List<StateLink> getPossibleValueLinkList(){
		return possibleValueList; 
	}
	
	/**
	 * setter for possibleValueList.
	 * @param possibleValueList
	 * @see #getPossibleValueLinkList()
	 */
	public void setPossibleValueLinkList(List<StateLink> possibleValueList){
		this.possibleValueList = possibleValueList ; 
		this.sortPossibleValueLinkList();
	}
	
	/**
	 * Simply forces {@link #possibleValueList} to be
	 * sorted by the natural order of the {@link StateLink#getState()}
	 */
	protected void sortPossibleValueLinkList() {
		if (this.possibleValueList != null) {
			Collections.sort(this.possibleValueList, new Comparator<StateLink>() {
				public int compare(StateLink o1, StateLink o2) {
					if (o1 == null && o2 == null) {
						return 0;
					} else if (o1.getState() == null && o2.getState() == null) {
						return 0;
					} else if (o1 == null || o1.getState() == null) {
						// leave nulls to the end
						return 1;
					} else if (o2 == null || o2.getState() == null) {
						// leave nulls to the end
						return -1;
					} else {
						return o1.getState().compareTo(o2.getState());
					}
				}
			});
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.MultiEntityNode#getPossibleValueList()
	 */
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getPossibleValueList()
	 */
	@Override
	public List<Entity> getPossibleValueList() {
		// TODO optimize this
		List<Entity> ret = new ArrayList<Entity>();
		for (StateLink link : this.possibleValueList) {
			ret.add(link.getState());
		}
		return ret;
	}
	
	
	
    /* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getPossibleValueIndex(java.lang.String)
	 */
	@Override
	public int getPossibleValueIndex(String stateName) {
		int index = 0;
		for (Entity entity : this.getPossibleValueListIncludingEntityInstances()) {
			if (entity.getName().equalsIgnoreCase(stateName)) {
				return index;
			}
			index++;
		}
		return -1;
	}

	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getPossibleValueListIncludingEntityInstances()
	 */
	public List<Entity> getPossibleValueListIncludingEntityInstances() {
		List<Entity> ret = new ArrayList<Entity>();
		for (StateLink link : this.possibleValueList) {
			Entity state = link.getState();
			if (state instanceof ObjectEntity) {
				// TODO the above "instanceof" is a serious indication of a refactoring necessity
				ret.addAll(((ObjectEntity)state).getInstanceList());
			} else {
				ret.add(state);
			}
		}
		
		// make sure it's sorted by the natural order of entities
		Collections.sort(ret);
		
		return ret;
	}
	
	
	/*-------------------------- GENERAL METHODS ----------------------------------*/
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#delete()
	 */
    @Override
	public void delete(){
		
		while(!getOrdinaryVariableList().isEmpty()){
			getOrdinaryVariableList().remove(0).removeIsOVariableOfList(this); 
		}
		
		while(!getInputInstanceFromList().isEmpty()){
			getInputInstanceFromList().remove(0).setInputInstanceOf(); 
		}
		
		// the arcs from input nodes are taken from the MFrag, and not from the list of parents: two input nodes that say the same are
		// equal, so taking one off that list can take the other
		for (Edge arc : new ArrayList<Edge>(getMFrag().getEdges())) {
			if (arc.getDestinationNode() == this && arc.getOriginNode() instanceof InputNode) {
				getMFrag().removeEdge(arc);
			}
		}
		
		while(!getParentInputNodesList().isEmpty()){
			getParentInputNodesList().remove(0).removeResidentNodeChild(this); 
		}
		
		while(!getResidentNodeFatherList().isEmpty()){
			ResidentNode father = getResidentNodeFatherList().get(0); 
			father.removeResidentNodeChildList(this); 
			getMFrag().removeEdgeByNodes(father, this);
		}
		
		while(!getResidentNodeChildList().isEmpty()){
			ResidentNode child = getResidentNodeChildList().get(0); 
			this.removeResidentNodeChildList(child);
			getMFrag().removeEdgeByNodes(this, child); 
		}
		
		getMFrag().removeResidentNode(this); 
		
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#toString()
	 */
	public String toString() {
		return getLabel();
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#getCompiler()
	 */
	public ICompiler getCompiler() {
		if (this.compiler == null) {
			ICompiler comp = Compiler.getInstance(this);
			this.setCompiler(comp);
			return comp;
		}
		return compiler;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#setCompiler(unbbayes.prs.mebn.compiler.ICompiler)
	 */
	public void setCompiler(ICompiler compiler) {
		this.compiler = compiler;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.MultiEntityNode#hasPossibleValue(java.lang.String)
	 */
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.IResidentNode#hasPossibleValue(java.lang.String)
	 */
	@Override
	public boolean hasPossibleValue(String stateName) {
		for(StateLink value : this.getPossibleValueLinkList()){
			if (value.getState() != null && stateName.equals(value.getState().getName())){
				return true; 
			}
		}
		return false;
	}

	/**
	 * @param listPointers the listPointers to set
	 */
	protected void setListPointers(List<ResidentNodePointer> listPointers) {
		this.listPointers = listPointers;
	}

	/**
	 * @return the listPointers
	 */
	protected List<ResidentNodePointer> getListPointers() {
		return listPointers;
	}
	
	@Override
	public List<ResidentNodePointer> getAllResidentNodePointers() {
		return new ArrayList<>(listPointers);
	}

	/**
	 * @param ordinaryVariableList the ordinaryVariableList to set
	 */
	public void setOrdinaryVariableList(List<OrdinaryVariable> ordinaryVariableList) {
		this.ordinaryVariableList = ordinaryVariableList;
	}
	
	/**
	 * @param mFrag the mFrag to set
	 */
	protected void setMFrag(MFrag mFrag) {
		this.mFrag = mFrag;
	}


	/**
	 * @param inputInstanceFromList the inputInstanceFromList to set
	 */
	protected void setInputInstanceFromList(List<InputNode> inputInstanceFromList) {
		this.inputInstanceFromList = inputInstanceFromList;
	}

	/**
	 * @param parentInputNodeList the parentInputNodeList to set.
	 * List will be sorted by name.
	 */
	protected void setParentInputNodeList(List<InputNode> parentInputNodeList) {
		this.parentInputNodeList = parentInputNodeList;
		// sort by name;
		Collections.sort(this.parentInputNodeList, new Comparator<InputNode>() {
			public int compare(InputNode node1, InputNode node2) {
				return node1.getName().compareTo(node2.getName());
			}
		});
	}


	/**
	 * @param residentParentList the residentNodeParentList to set.
	 * List will be sorted by name.
	 */
	protected void setResidentNodeFatherList(List<ResidentNode> residentParentList) {
		this.residentNodeParentList = residentParentList;
		// sort by name;
		Collections.sort(this.residentNodeParentList, new Comparator<ResidentNode>() {
			public int compare(ResidentNode node1, ResidentNode node2) {
				return node1.getName().compareTo(node2.getName());
			}
		});
	}

	/**
	 * @param residentNodeChildList the residentNodeChildList to set
	 */
	protected void setResidentNodeChildList(List<ResidentNode> residentNodeChildList) {
		this.residentNodeChildList = residentNodeChildList;
		// sort by name;
		Collections.sort(this.residentNodeChildList, new Comparator<ResidentNode>() {
			public int compare(ResidentNode node1, ResidentNode node2) {
				return node1.getName().compareTo(node2.getName());
			}
		});
	}

	/**
	 * @param randomVariableFindingList the randomVariableFindingList to set
	 */
	protected void setRandomVariableFindingList(
			List<RandomVariableFinding> randomVariableFindingList) {
		this.randomVariableFindingList = randomVariableFindingList;
	}

	/**
	 * @return 
	 * If this value is true, the following behavior will happen at the SSBN generator. <br/>
	 * If a node is going to have too many parents, and the LPD of node can be represented as a chain like the following network: <br/>
	 * Suppose E is a boolean OR: <br/>
	 * Parents: A B C D	<br/>
	 * Child: E                  <br/>
	 *                      <br/>
	 * It may be represented as:<br/>
	 *  <br/>
	 * A B <br/>
	 * | / <br/>
	 * Y C <br/>
	 * | / <br/>
	 * X D <br/>
	 * | / <br/>
	 * E <br/>
	 *              <br/><br/>
	 * Note: X and Y have the same LPD of E (they are also boolean OR) <br/>
	 * <br/>                                    
	 * This value indicates the maximum quantity of parents for nodes
	 * E, X and Y in the above example.
	 */
	public boolean isToLimitQuantityOfParentsInstances() {
		return isToLimitQuantityOfParentsInstances;
	}

	/**
	 * @param isToLimit : 
	 * If this value is true, the following behavior will happen at the SSBN generator. <br/>
	 * If a node is going to have too many parents, and the LPD of node can be represented as a chain like the following network: <br/>
	 * Suppose E is a boolean OR: <br/>
	 * Parents: A B C D	<br/>
	 * Child: E                  <br/>
	 *                      <br/>
	 * It may be represented as:<br/>
	 *  <br/>
	 * A B <br/>
	 * | / <br/>
	 * Y C <br/>
	 * | / <br/>
	 * X D <br/>
	 * | / <br/>
	 * E <br/>
	 *              <br/><br/>
	 * Note: X and Y have the same LPD of E (they are also boolean OR) <br/>
	 * <br/>                                    
	 * This value indicates the maximum quantity of parents for nodes
	 * E, X and Y in the above example.
	 */
	public void setToLimitQuantityOfParentsInstances(boolean isToLimit) {
		if (isToLimit && this.getPossibleValueByName("true") == null) {
			throw new IllegalStateException("Limitation on quantity of parents available only for boolean nodes.");
		}
		this.isToLimitQuantityOfParentsInstances = isToLimit;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IRandomVariable#getInternalIdentificator()
	 */
	public int getInternalIdentificator() {
		return internalIdentificator;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IRandomVariable#setInternalIdentificator(int)
	 */
	public void setInternalIdentificator(int internalIdentificator) {
		this.internalIdentificator = internalIdentificator;
	}

	@Override
	public boolean addEquivalentNode(IResidentNode node) {
		
		// basic assertions
		if (node == null) {
			return false;
		}
		
		// do not allow self reference
		if (node == this) {
			return false;
		}
		
		boolean ret = false;
		if (!hasEquivalentNode(node)) {
			// actually insert the node
			ret = getEquivalentNodes().add(node);
		}
		
		
		if (!node.hasEquivalentNode(this)) {
			// recursive loop shall eventually end, because we added the node before recursive call
			boolean recursive = node.addEquivalentNode(this);
			ret = recursive || ret;
		}
		
		return ret;
	}
	
	@Override
	public boolean removeEquivalentNode(IResidentNode node) {
		
		// basic assertions
		if (node == null) {
			return false;
		}
		
		// do not allow self reference
		if (node == this) {
			return false;
		}
		
		boolean ret = false;
		if (hasEquivalentNode(node)) {
			// actually remove the node
			ret = getEquivalentNodes().remove(node);
		}
		
		
		if (node.hasEquivalentNode(this)) {
			// recursive loop shall eventually end, because we removed the node before recursive call
			boolean recursive = node.removeEquivalentNode(this);
			ret = recursive || ret;
		}
		
		return ret;
	}
	
	@Override
	public boolean hasEquivalentNode(IResidentNode node) {
		return getEquivalentNodes().contains(node);
	}
	
	@Override
	public void clearEquivalentNodes() {
		
		// iterate on new collection, because original collection will be changed
		for (IResidentNode node : new HashSet<>(getEquivalentNodes())) {
			// this should also remove the reference from node to this
			removeEquivalentNode(node);
		}
		
		// just to make sure
		getEquivalentNodes().clear();
	}
	
	@Override
	public Collection<IResidentNode> getAllEquivalentNodes() {
		return new HashSet<>(equivalentNodes);
	}
	
	/**
	 * @return the equivalentNodes:
	 * these are other resident nodes that should be 
	 * considered as equivalent to this node, in
	 * terms of node polymorphism.
	 */
	protected Collection<IResidentNode> getEquivalentNodes() {
		return equivalentNodes;
	}

	/**
	 * @param equivalentNodes :
	 * these are other resident nodes that should be 
	 * considered as equivalent to this node, in
	 * terms of node polymorphism.
	 */
	protected void setEquivalentNodes(Collection<IResidentNode> equivalentNodes) {
		this.equivalentNodes = equivalentNodes;
	}

	@Override
	public ResidentNode asResidentNode() {
		return this;
	}

	/**
	 * @return a label specifying type of syntax of LPD script.
	 * Default is "UnBBayes".
	 * This is a placeholder to identify the syntax of LPD script
	 * (because PR-OWL supports potentially multiple syntaxes),
	 * so that we can delegate to proper compiler.
	 * @see #getTableFunction()
	 */
	public String getTableFunctionSyntax() {
		return tableFunctionSyntax;
	}

	/**
	 * @param tableFunctionSyntax :
	 * a label specifying type of syntax of LPD script.
	 * Default is "UnBBayes".
	 * This is a placeholder to identify the syntax of LPD script
	 * (because PR-OWL supports potentially multiple syntaxes),
	 * so that we can delegate to proper compiler.
	 * @see #getTableFunction()
	 */
	public void setTableFunctionSyntax(String tableFunctionSyntax) {
		this.tableFunctionSyntax = tableFunctionSyntax;
	}
	

	/**
	 * Obtains all aliases of the specified resident node by visiting the
	 * {@link IResidentNode#getAllEquivalentNodes()} recursively and transitively.
	 * 
	 * @param resident : node to consider
	 * @return : all transitive aliases of resident node
	 */
	@Override
	public Collection<IResidentNode> getAllEquivalentNodesTransitive() {
		Set<IResidentNode> aliases = new HashSet<>();
		fillAliasesRecursive(this, aliases);
		aliases.remove(this); // do not include the node itself
		return aliases;
	}

	/**
	 * Recursively access aliases of the resident node.
	 * 
	 * @param resident : the node to consider.
	 * @param aliases  : input/output argument which will be filled with
	 *                 transitive/recursive aliases of resident node
	 */
	protected void fillAliasesRecursive(IResidentNode resident, Set<IResidentNode> aliases) {

		// basic assertions
		if (resident == null) {
			return;
		}
		if (aliases == null) {
			Debug.println(getClass(), "No output argument for aliases was provided.");
			return;
		}

		for (IResidentNode alias : resident.getAllEquivalentNodes()) {
			if (alias == resident) {
				continue; // ignore reference to self
			}
			if (!aliases.contains(alias)) {

				// Make sure they have same number of arguments,
				// TODO make sure possible values are also "compatible"
				// (in terms of type hierarchy)
				if (resident.getOrdinaryVariableList().size() == alias.getOrdinaryVariableList().size()) {
					aliases.add(alias);
				} else {
					Debug.println(getClass(), "Ignoring alias with incompatible argument size: " + alias);
				}

				this.fillAliasesRecursive(alias, aliases);
			}
		}

	}

	/**
	 * Finds the first node in {@link #getAllEquivalentNodesTransitive()}
	 * containing no namespace.
	 * If no such node is found, returns this instance.
	 */
	@Override
	public IResidentNode getMainEquivalentNode() {
		
		// if this node has no namespace, return it immediately
		if (isMainEquivalentNode()) {
			return this;
		}
		
		// find equivalent (alias) nodes
		for (IResidentNode alias : getAllEquivalentNodesTransitive()) {
			if (alias.isMainEquivalentNode()) {
				// return the 1st node with no namespace
				return alias;
			}
		}
		
		// no node found. Return current instance.
		return this;
	}

	@Override
	public boolean isMainEquivalentNode() {
		try {
			return !this.getName().startsWith(getMFrag().getName() + SaverPrOwlIO.SCOPE_SEPARATOR);
		} catch (Exception e) {}
		
		return false;
	}
	
}

