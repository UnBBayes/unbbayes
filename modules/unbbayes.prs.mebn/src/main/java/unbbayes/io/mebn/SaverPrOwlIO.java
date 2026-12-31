package unbbayes.io.mebn;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Set;
import java.util.HashSet;
import java.text.MessageFormat;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.MutableTreeNode;

import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IMultiEntityNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.BooleanStateEntity;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.util.Debug;

import com.hp.hpl.jena.util.FileUtils;

import edu.stanford.smi.protege.util.MessageError;
import edu.stanford.smi.protegex.owl.ProtegeOWL;
import edu.stanford.smi.protegex.owl.jena.JenaOWLModel;
import edu.stanford.smi.protegex.owl.model.OWLDatatypeProperty;
import edu.stanford.smi.protegex.owl.model.OWLIndividual;
import edu.stanford.smi.protegex.owl.model.OWLModel;
import edu.stanford.smi.protegex.owl.model.OWLNamedClass;
import edu.stanford.smi.protegex.owl.model.OWLObjectProperty;
import edu.stanford.smi.protegex.owl.model.RDFResource;

/**
 * Save the MEBN structure in a file pr-owl. 
 * 
 * Version Pr-OWL: 1.05 (octuber, 2007)
 * (http://www.pr-owl.org/pr-owl.owl) 
 * 
 * @author Laecio Lima dos Santos
 * @version 1.6 10/28/2007
 * 
 * 
 * @author Shou Matsumoto
 * @version 07/17/2010 : added prefixes to MFrag and resident names.
 *
 */
public class SaverPrOwlIO extends PROWLModelUser{

	private HashMap<String, OWLIndividual> mapBuiltInOwlIndividual = new HashMap<String, OWLIndividual>();
	private HashMap<String, OWLIndividual> mapMetaEntity = new HashMap<String,OWLIndividual>();
	private HashMap<Entity, OWLIndividual> mapCategoricalStates = new HashMap<Entity, OWLIndividual>();
	private HashMap<ObjectEntity, OWLNamedClass> mapObjectEntityClasses = new HashMap<ObjectEntity, OWLNamedClass>(); 
	private HashMap<BooleanStateEntity, OWLIndividual> mapBooleanStatesEntity = new HashMap<BooleanStateEntity, OWLIndividual>(); 
	/** The entities' instances that were written, by name. */
	private final Map<String, OWLIndividual> mapEntityInstances = new HashMap<String, OWLIndividual>();
	
	private HashMap<MFrag, OWLIndividual> mapMFrag = new HashMap<MFrag, OWLIndividual>(); 
	private HashMap<OrdinaryVariable, OWLIndividual> mapOrdinaryVariable = new HashMap<OrdinaryVariable, OWLIndividual>();
	private HashMap<ContextNode, OWLIndividual> mapContext = new HashMap<ContextNode, OWLIndividual>();
	private HashMap<InputNode, OWLIndividual> mapGenerativeInput = new HashMap<InputNode, OWLIndividual>();
	private HashMap<ResidentNode, OWLIndividual> mapDomainResident = new HashMap<ResidentNode, OWLIndividual>(); 
	
	private ArrayList<ContextNode> auxContextNodeList = new ArrayList<ContextNode>();  
	
	private JenaOWLModel owlModel = null;	
	
	/* Constants */
	public static final String SCOPE_SEPARATOR = ".";

	/** The mark of a resident node that stands for a number (#2595); its type is in the .ubf file. */
	static final String IS_NUMBER = "isNumber";
	public static final String NUMBER_SEPARATOR = "_";

	/** Before the number of a name in the file that stands for another one, which something else in the file has (#3764). */
	static final String TAKEN_SEPARATOR = "__"; 
	public static final String META_ENTITY_SUFIX = "_Label"; 
	public static final String DECLARATIVE_DISTRO_SUFIX = "_Table"; 
	public static final String INNER_SUFIX = "_Inner";
	
	/** This is a prefix to be added to MFrag's names to avoid conflicts with other frames. */
	public static final String MFRAG_NAME_PREFIX = DOMAIN_MFRAG + SCOPE_SEPARATOR;
	/** This is a prefix to be added to Resident node's names to avoid conflicts with other frames. */
	public static final String RESIDENT_NAME_PREFIX = DOMAIN_RESIDENT + SCOPE_SEPARATOR;
	
	private MultiEntityBayesianNetwork mebn; 
	
	/** Load resource file from this package */
	private ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.io.mebn.resources.IoMebnResources.class.getName());
	

		

	/**
	 * Save the mebn structure in an file pr-owl using the last OWLModel used by this object. If
	 * this is the first time (no previously used OWLModel), then it automatically creates a new OWLModel;
	 * @param file: where ontology will be saved
	 * @param mebn: the mebn structure
	 */
	public void saveMebn(File file, MultiEntityBayesianNetwork _mebn) throws IOException, IOMebnException{
		
		
		
		//Debug.setDebug(true);
	    mebn = _mebn; 	
	    checkFormulas(); // before anything is changed
	    checkThingTypes();
	    if (this.owlModel == null) {
	    	this.owlModel = ProtegeOWL.createJenaOWLModel();
			//this.setOWLModelToUse(this.owlModel);   // currently redundant, but extended classes may be not
			loadPrOwlModel((JenaOWLModel)owlModel); 
			Debug.println("-> Model pr-owl load sucess ");	
			// update owl model
			// the below code was moved to PrOwlIO
//			mebn.setStorageImplementor(new MEBNStorageImplementorDecorator(owlModel));
	    } 
				
		/* Definitions */
	
		saveMetaEntities();
		saveObjectEntitiesClasses(); 
		saveBooleanRVStates(); 
		saveCategoricalStates(); 
		saveBuiltInRV();  
		
		Debug.println("-> Definitions load sucess ");
		
		/* MTheory */
		
		saveMTheory(); 
		Debug.println("-> MTheory load sucess ");
		saveDomainResidentNodes(); 
		Debug.println("-> Domain Resident Nodes load sucess ");		
		
		saveEntityIndividuals(); // before the context nodes, whose formulas can name them
		Debug.println("-> Entity Individuals load sucess ");		
		try {
			saveContextNode(); 
		} finally {
			clearAuxiliaryLists(); // also after a failure: the nodes in them are not the model's
		}
		Debug.println("-> Context Node load sucess ");		
		saveGenerativeInputNode(); 
		Debug.println("-> Generative Input Node load sucess ");		
		
		/* saving */
		
		Collection<Object> errors = new ArrayList<Object>(); // Protege's MessageError
		owlModel.save(file.toURI(), FileUtils.langXMLAbbrev, errors);
		
		Debug.println("File saved with " + errors.size() + " errors.");
		if (!errors.isEmpty()) { // Protege doesn't throw when the file can't be written
			Object error = errors.iterator().next();
			Exception cause = error instanceof MessageError ? ((MessageError) error).getException() : null;
			throw cause == null ? new IOMebnException(error.toString()) : new IOMebnException(cause);
		}
		//Debug.setDebug(false);
	}	
	
	
	/**
	 * A formula can name a node or a variable that was deleted, and PR-OWL has no way to write that. The user gets the context
	 * node to repair (#3242); before, the message was "null value". The same goes for a part that PR-OWL can't write (#3545);
	 * before, it was left out, and the condition said something else when the model was opened again.
	 */
	/** Stops a save that needs Thing, the root of the entities, which this format doesn't write (#3764). */
	private void checkThingTypes() throws ConditionNotSavedException {
		ObjectEntity root = mebn.getObjectEntityContainer().getRootObjectEntity();
		Set<String> written = new HashSet<String>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			if (entity != root) {
				for (ObjectEntityInstance instance : entity.getInstanceList()) {
					written.add(instance.getName());
				}
			}
		}
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			for (OrdinaryVariable variable : mFrag.getOrdinaryVariableList()) {
				if (variable.getValueType() == root.getType()) {
					throw new ConditionNotSavedException(MessageFormat.format(resource.getString("VariableTypeNotWritten"),
							variable.getName(), mFrag.getName()));
				}
			}
			for (ContextNode contextNode : mFrag.getContextNodeList()) {
				String entity = findUnwrittenEntity(contextNode.getFormulaTree(), written);
				if (entity != null) {
					throw new ConditionNotSavedException(MessageFormat.format(resource.getString("EntityNotWritten"),
							mFrag.getName(), contextNode.getName(), entity));
				}
			}
		}
	}

	private String findUnwrittenEntity(NodeFormulaTree node, Set<String> written) {
		if (node == null) {
			return null;
		}
		if (node.getNodeVariable() instanceof ObjectEntityInstance
				&& !written.contains(((ObjectEntityInstance) node.getNodeVariable()).getName())) {
			return ((ObjectEntityInstance) node.getNodeVariable()).getName();
		}
		for (NodeFormulaTree child : node.getChildren()) {
			String entity = findUnwrittenEntity(child, written);
			if (entity != null) {
				return entity;
			}
		}
		return null;
	}

	private void checkFormulas() throws ConditionNotSavedException {
		Set<Object> inModel = new HashSet<Object>();
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			inModel.addAll(mFrag.getResidentNodeList());
			inModel.addAll(mFrag.getOrdinaryVariableList());
		}
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			for (ContextNode contextNode : mFrag.getContextNodeList()) {
				String deleted = findDeleted(contextNode.getFormulaTree(), inModel);
				if (deleted != null) {
					throw new ConditionNotSavedException(MessageFormat.format(resource.getString("DeletedNodeInFormula"),
							mFrag.getName(), contextNode.getName(), deleted));
				}
				NodeFormulaTree unknown = contextNode.getFormulaTree() == null ? null : findUnknown(contextNode.getFormulaTree(), true);
				if (unknown != null) {
					throw new ConditionNotSavedException(MessageFormat.format(resource.getString("ConditionNotWritten"),
							mFrag.getName(), contextNode.getName(), unknown.getName()));
				}
			}
		}
	}

	/** @return the name of a resident node or ordinary variable of the formula that isn't in the model, or null */
	private String findDeleted(NodeFormulaTree formula, Set<Object> inModel) {
		if (formula == null) {
			return null;
		}
		for (Node node : formula.getNamedNodes()) {
			if (!inModel.contains(node)) {
				return node.getName();
			}
		}
		return findDeletedEntity(formula);
	}

	/** @return the name of a state or an entity's instance of the formula that isn't in the model, or null */
	private String findDeletedEntity(NodeFormulaTree formula) {
		Entity entity = formula.getEntity();
		if (entity instanceof ObjectEntityInstance && !isInstanceInModel(entity.getName())
				|| entity instanceof CategoricalStateEntity
						&& !mebn.getCategoricalStatesEntityContainer().getListEntity().contains(entity)) {
			return entity.getName();
		}
		for (NodeFormulaTree child : formula.getChildren()) {
			String deleted = findDeletedEntity(child);
			if (deleted != null) {
				return deleted;
			}
		}
		return null;
	}

	/** Goes by the entities' lists, which are what is written. */
	private boolean isInstanceInModel(String name) {
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				if (instance.getName().equals(name)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * @param whole whether this is the whole condition: PR-OWL writes that as a node or an operator, never as a variable or a state
	 * @return the first part of the formula that the file can't have; null when there is none. A place that is still empty is no
	 *         such part: it comes back empty
	 */
	private static NodeFormulaTree findUnknown(NodeFormulaTree part, boolean whole) {
		boolean known;
		switch (part.getTypeNode()) {
		case SIMPLE_OPERATOR:
		case QUANTIFIER_OPERATOR:
			known = part.getNodeVariable() instanceof BuiltInRV;
			break;
		case OPERAND:
			Entity entity = part.getEntity();
			known = part.getNodeVariable() == null || part.getNodeVariable() instanceof ResidentNodePointer
					|| !whole && (part.getVariable() != null || entity instanceof BooleanStateEntity
							|| entity instanceof CategoricalStateEntity || entity instanceof ObjectEntityInstance);
			break;
		default:
			known = true;
		}
		if (!known) {
			return part;
		}
		for (NodeFormulaTree child : part.getChildren()) {
			NodeFormulaTree unknown = findUnknown(child, false);
			if (unknown != null) {
				return unknown;
			}
		}
		return null;
	}

	/**
	 * Save the mebn structure in an file pr-owl. 
	 * This is equivalent to calling setOWLModelToUse -> saveMebn.
	 * @param nameFile: name of the file pr-owl where the mebn structure will be save
	 * @param mebn: the mebn structure
	 * @param owlmodel: the pr-owl model (owl model w/ pr-owl definitions loaded) 
	 * to be updated and saved. If null, then a new instance will
	 * be created and properly loaded.
	 */
	public void saveMebn(File file, MultiEntityBayesianNetwork _mebn, OWLModel owlmodel) throws IOException, IOMebnException{
		this.setOWLModelToUse(owlmodel);
		this.saveMebn(file, _mebn);
		
	}
	
	
	
	/**
	 * Maps
	 * - mapMetaEntity
	 * 
	 * Instances
	 * - MetaEntity
	 * 
	 * Properties
	 * - hasUID
	 * - hasType (isTypeOf)
	 */
	protected void saveMetaEntities(){

		ArrayList<String> metaEntitiesDefault = new ArrayList<String>(); 
		OWLNamedClass metaEntityClass = owlModel.getOWLNamedClass(META_ENTITY); 
		
		
		/*----- First: MetaEntities of the original Pr-OWL upper-ontology -----*/
				
		Collection instances = metaEntityClass.getInstances(false); 
		
		OWLIndividual rootLabel = null;	// stores "TypeLabel" individual, which is root
		
		for(Object instance: instances){
			
			OWLIndividual metaEntityInstance = (OWLIndividual) instance;  
			mapMetaEntity.put(metaEntityInstance.getBrowserText(), metaEntityInstance); 
			metaEntitiesDefault.add(metaEntityInstance.getBrowserText());
			
			// Extract the extreme super-type label (the root type label)
			if (metaEntityInstance.getName().equals(TYPE_LABEL)) {
				rootLabel = metaEntityInstance;
			}
		}
		
		if (rootLabel == null){
			Debug.println("Error: the meta entity TypeLabel don't exists in the model");
			//TODO find a way to report the user when an error were found in the model file.
		}
		
		/*----- Second: MetaEntities create by the user -----*/
		
		List<String> listMetaEntities = mebn.getTypeContainer().getTypesNames(); 
		
		for(String state: listMetaEntities){
			
			if(mebn.getObjectEntityContainer().getRootObjectEntity().getType().getName().equals(state)) {
				continue;
			}

			if (!metaEntitiesDefault.contains(state)){
				   OWLIndividual stateIndividual = metaEntityClass.createOWLIndividual(state); 
				   
				   // hasType
				   stateIndividual.addPropertyValue(owlModel.getOWLObjectProperty("hasType"),rootLabel);
				   
				   //hasUID
				   stateIndividual.setPropertyValue(owlModel.getOWLDatatypeProperty("hasUID"), "!" + state); 
				   
				   mapMetaEntity.put(state, stateIndividual); 	
			}
		}	
	}
	
	/**
	 * Maps
	 * - mapBooleanStatesEntity
	 */
	protected void saveBooleanRVStates(){
		
		OWLNamedClass booleanRVStates = owlModel.getOWLNamedClass(BOOLEAN_STATE); 
	
		Collection instances = booleanRVStates.getInstances(false); 
		
		for(Object instance : instances){
			OWLIndividual stateOwl = (OWLIndividual)instance; 
			if(stateOwl.getBrowserText().equals("true")){
				mapBooleanStatesEntity.put(mebn.getBooleanStatesEntityContainer().getTrueStateEntity(), stateOwl); 
			}
			else{
				if(stateOwl.getBrowserText().equals("false")){
					mapBooleanStatesEntity.put(mebn.getBooleanStatesEntityContainer().getFalseStateEntity(), stateOwl); 
				}
				else{
					if(stateOwl.getBrowserText().equals("absurd")){
						mapBooleanStatesEntity.put(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity(), stateOwl); 
					}
				}
			}
		}
	}
	
	/**
	 * Maps
	 * - mapCategoricalStates
	 *
	 * Instances
	 * - CATEGORICAL_STATES
	 *
	 * Properties
	 * - hasType
	 * 
	 */
	protected void saveCategoricalStates(){
		OWLNamedClass categoricalStateClass = owlModel.getOWLNamedClass(CATEGORICAL_STATE); 
		
		OWLObjectProperty hasType = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasType"); 	
		OWLIndividual categoryLabel = mapMetaEntity.get(CATEGORY_LABEL); 
		
		for(CategoricalStateEntity entity: mebn.getCategoricalStatesEntityContainer().getListEntity()){
			if(entity.getName().equals("absurd")) continue; 
			// check if individual exists
			RDFResource taken = owlModel.getRDFResource(entity.getName());
			OWLIndividual categoricalStateIndividual = taken instanceof OWLIndividual
					&& ((OWLIndividual) taken).hasRDFType(categoricalStateClass)
					&& !mapCategoricalStates.containsValue(taken) // another state got this name, for one that was taken
					? (OWLIndividual) taken : null;
			if (categoricalStateIndividual == null && taken != null) {
				// a class or something else has this name in the file: the state gets another one there, and keeps its own
				categoricalStateIndividual = categoricalStateClass.createOWLIndividual(unusedName(individualName(entity.getName()), TAKEN_SEPARATOR));
				categoricalStateIndividual.setPropertyValue(owlModel.getOWLDatatypeProperty("hasUID"), "!" + entity.getName());
			} else if (categoricalStateIndividual == null) {
				// if this is a new individual,　create it
				categoricalStateIndividual = categoricalStateClass.createOWLIndividual(entity.getName()); 
			}
			categoricalStateIndividual.addPropertyValue(hasType, categoryLabel);
			mapCategoricalStates.put(entity, categoricalStateIndividual); 
			
			if (entity.getDescription() != null) {
				categoricalStateIndividual.addComment(entity.getDescription());
			}
			if (entity.getLabel() != null) {
				categoricalStateIndividual.addLabel(entity.getLabel(), null);
			}
		}
	}
	
	/**
	 * Maps
	 * - builtInRVMap
	 * 
	 * Instances
	 * - BuiltInRV
	 * 
	 * Properties
	 * - 
	 */
	protected void saveBuiltInRV(){

		OWLNamedClass builtInPr = owlModel.getOWLNamedClass(BUILTIN_RV); 
		
		Collection instances = builtInPr.getInstances(false); 
		
		for (OWLIndividual individualOne: (Collection<OWLIndividual>)instances){
			mapBuiltInOwlIndividual.put(individualOne.getBrowserText(), individualOne);
		}
	}
	
	/**
	 * Maps
	 * - mapObjectEntityClasses
	 * 
	 * Classes
	 * - ObjectEntity
	 * 		
	 */
	// Using List implementation in ObjectEntityContainer
//	protected void saveObjectEntitiesClasses(){
//		
//		//OWLNamedClass entityClass = owlModel.getOWLNamedClass("ObjectEntity"); 
//		OWLNamedClass entityClass = owlModel.getOWLNamedClass(OBJECT_ENTITY); 
//		
//		for(ObjectEntity entity: mebn.getObjectEntityContainer().getListEntity()){
//			// check if the entity class exists
//			OWLNamedClass newEntityClass = owlModel.getOWLNamedClass(entity.getName());
//			if (newEntityClass == null) {
//				// if it is a new entity class, create it
//				newEntityClass = owlModel.createOWLNamedSubclass(entity.getName(), entityClass); 	
//			}
//			mapObjectEntityClasses.put(entity, newEntityClass); 
//		}
//	}
	
	// Using Tree implementation in ObjectEntityContainer
	private void saveObjectEntityClass(OWLNamedClass entityClass, DefaultMutableTreeNode entityTreeNode){

		DefaultMutableTreeNode childEntityTreeNode;
		ObjectEntity childEntity;

		for (int i = entityTreeNode.getChildCount() ; i > 0; i--) {
			
			childEntityTreeNode = (DefaultMutableTreeNode) entityTreeNode.getChildAt(i - 1);
			childEntity = (ObjectEntity) childEntityTreeNode.getUserObject();
			
			// check if the entity class exists
			OWLNamedClass childEntityClass = owlModel.getOWLNamedClass(childEntity.getName());
			if (childEntityClass == null) {
				// if it is a new entity class, create it
				childEntityClass = owlModel.createOWLNamedSubclass(childEntity.getName(), entityClass); 	
			} else {
				childEntityClass.addSuperclass(entityClass);
			}
		
			mapObjectEntityClasses.put(childEntity, childEntityClass);
			
			saveObjectEntityClass(childEntityClass,childEntityTreeNode);
			
			// the explanation (comment and alternative label)
			if (childEntity.getDescription() != null) {
				childEntityClass.addComment(childEntity.getDescription());
			}
			if (childEntity.getLabel() != null) {
				childEntityClass.addLabel(childEntity.getLabel(), null);
			}
		}
	}
	
	// Using Tree implementation in ObjectEntityContainer
	protected void saveObjectEntitiesClasses(){
		
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) mebn.getObjectEntityContainer().getEntityTreeModel().getRoot();
		
		// Check if needs any modification in the getOWLNamedClass parameter.
		saveObjectEntityClass(owlModel.getOWLNamedClass(OBJECT_ENTITY), root);
	}

	
	/**
	 * Maps
	 * - mapMFrag
	 * - mapDomainResident
	 * - residentNodeListGeral
	 * - nodeMap
	 * - inputNodeListGeral
	 * - mapGenerativeInput
	 * - contextListGeral
	 * - mapContext
	 * - mapOrdinaryVariable
	 * 
	 * Instances
	 * - MTheory
	 * - Domain_MFrag
	 * - Domain_Res
	 * - Generative_input
	 * - OVariable
	 * 
	 * Properties
	 * - hasMFrag
	 * - hasResidentNode
	 * - hasInputNode
	 * - hasContextNode
	 * - hasNode (indirect)
	 * - hasOVariable
	 * - isSubsBy
	 * x hasExemplar
	 */
    protected void saveMTheory(){

		OWLNamedClass mTheoryClass = owlModel.getOWLNamedClass(MTHEORY); 
		// check if individual exists
		OWLIndividual mTheoryIndividual = owlModel.getOWLIndividual(mebn.getName());
		if (mTheoryIndividual == null) {
			// if this individual is new, create it
			mTheoryIndividual = mTheoryClass.createOWLIndividual(mebn.getName()); 
		}
		Debug.println("MTheory = " + mebn.getName());
		
		if(mebn.getDescription() != null){
			mTheoryIndividual.addComment(mebn.getDescription()); 
		}
		if(mebn.getLabel() != null){
			mTheoryIndividual.addLabel(mebn.getLabel(), null); 
		}
		
		/* hasMFrag */
		
		OWLObjectProperty hasMFragProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasMFrag"); 	
		List<MFrag> listDomainMFrag = mebn.getDomainMFragList(); 
		
		for(MFrag domainMFrag: listDomainMFrag){
			OWLNamedClass domainMFragClass = owlModel.getOWLNamedClass(DOMAIN_MFRAG); 
			Debug.println("Domain_MFrag = " + domainMFrag.getName());
			// check if individual exists.
			OWLIndividual domainMFragIndividual = owlModel.getOWLIndividual(this.MFRAG_NAME_PREFIX + domainMFrag.getName());
			if (domainMFragIndividual == null) {
				// if new, create it
				domainMFragIndividual = domainMFragClass.createOWLIndividual(this.MFRAG_NAME_PREFIX + domainMFrag.getName());
			}
			mapMFrag.put(domainMFrag, domainMFragIndividual); 
			mTheoryIndividual.addPropertyValue(hasMFragProperty, domainMFragIndividual); 
			
			if(domainMFrag.getDescription()!=null){
				domainMFragIndividual.addComment(domainMFrag.getDescription()); 
			}
			if(domainMFrag.getLabel() != null){
				domainMFragIndividual.addLabel(domainMFrag.getLabel(), null); 
			}
			
			/* hasResidentNode */
			OWLObjectProperty hasResidentNodeProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasResidentNode"); 	
			OWLNamedClass domainResClass = owlModel.getOWLNamedClass(DOMAIN_RESIDENT); 
			for(ResidentNode residentNode: domainMFrag.getResidentNodeList()){
				Debug.println("Domain_Res = " + residentNode.getName());	
				// check if individual exists
				OWLIndividual domainResIndividual = owlModel.getOWLIndividual(this.RESIDENT_NAME_PREFIX + residentNode.getName());
				if (domainResIndividual == null) {
					// if new, create it
					domainResIndividual = domainResClass.createOWLIndividual(this.RESIDENT_NAME_PREFIX + residentNode.getName());
				}
				domainMFragIndividual.addPropertyValue(hasResidentNodeProperty, domainResIndividual); 	
				mapDomainResident.put(residentNode, domainResIndividual); 
				
			}	
			
			/* hasInputNode */
			OWLObjectProperty hasInputNodeProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasInputNode"); 	
			OWLNamedClass generativeInputClass = owlModel.getOWLNamedClass(GENERATIVE_INPUT); 
			for(InputNode inputNode: domainMFrag.getInputNodeList()){
				Debug.println("Generative_input = " + inputNode.getName());
				// check if individuals exists
				OWLIndividual generativeInputIndividual = owlModel.getOWLIndividual(inputNode.getName());
				if (generativeInputIndividual == null) {
					// if new, create it
					generativeInputIndividual = generativeInputClass.createOWLIndividual(inputNode.getName());
				}
				domainMFragIndividual.addPropertyValue(hasInputNodeProperty, generativeInputIndividual); 		
				mapGenerativeInput.put(inputNode, generativeInputIndividual); 		
			}				
			
			/* hasContextNode */
			OWLObjectProperty hasContextNodeProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasContextNode"); 	
			OWLNamedClass contextClass = owlModel.getOWLNamedClass(CONTEXT_NODE); 
			for(ContextNode contextNode: domainMFrag.getContextNodeList()){
				// check if individuals exist
				OWLIndividual contextIndividual = owlModel.getOWLIndividual(contextNode.getName());
				if (contextIndividual == null) {
					// if new, create it
					contextIndividual = contextClass.createOWLIndividual(contextNode.getName());
				}
				domainMFragIndividual.addPropertyValue(hasContextNodeProperty, contextIndividual); 									
				mapContext.put(contextNode, contextIndividual); 	
			}				
			
			/* hasOVariable */
			OWLObjectProperty hasOVariableProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasOVariable"); 	
		    OWLNamedClass oVariableClass = owlModel.getOWLNamedClass(ORDINARY_VARIABLE); 
			OWLObjectProperty isSubsByProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("isSubsBy"); 	
			
			for(OrdinaryVariable oVariable: domainMFrag.getOrdinaryVariableList()){
				// Set variable name as "MFragName.OVName"
				OWLIndividual oVariableIndividual = owlModel.getOWLIndividual(
						  oVariable.getMFrag().getName() + SCOPE_SEPARATOR
							+ oVariable.getName() );
				if (oVariableIndividual == null) {
					oVariableIndividual = oVariableClass.createOWLIndividual(
								  oVariable.getMFrag().getName() + SCOPE_SEPARATOR
								+ oVariable.getName() );
				}
				domainMFragIndividual.addPropertyValue(hasOVariableProperty, oVariableIndividual); 		
				
				if (oVariable.getValueType() != null){
					oVariableIndividual.addPropertyValue(isSubsByProperty, mapMetaEntity.get(oVariable.getValueType().getName())); 
				}
				
				if(oVariable.getDescription() != null){
					oVariableIndividual.addComment(oVariable.getDescription()); 	
				}
				if(oVariable.getAlternativeLabel() != null){
					oVariableIndividual.addLabel(oVariable.getAlternativeLabel(), null); 	
				}
				
				mapOrdinaryVariable.put(oVariable, oVariableIndividual); 				
			}				
		}    	
    }
	
	/**
	 * Instances
	 * - DeclarativeDist
	 * 
	 * Properties
	 * - hasParent
	 * - hasInnerTerm
	 * - hasInputInstance
	 * - hasProbDist
	 * - hasDeclaration
	 */
    protected void saveDomainResidentNodes(){
    	
    	for(MFrag mfrag : mebn.getDomainMFragList()){
    		for (ResidentNode residentNode: mfrag.getResidentNodeList()){  
    			OWLIndividual domainResIndividual = mapDomainResident.get(residentNode);	
    			
    			/* has Argument */
    			Debug.println("Verifying arguments");
    			List<OrdinaryVariable> ordVariableList = residentNode.getOrdinaryVariableList(); 
    			int argumentNumber = 1; 
    			for(OrdinaryVariable argument: ordVariableList){
    				saveSimpleArgRelationship(argument, domainResIndividual, residentNode.getName(), argumentNumber);
    				argumentNumber++; 
    			}			
    			
    			/* has Parent */
    			Debug.println("Verifying parents");
    			OWLObjectProperty hasParentProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasParent"); 				
    			
    			for(ResidentNode residentNodeFather: residentNode.getResidentNodeFatherList()){
    				OWLIndividual residentNodeFatherIndividual = mapDomainResident.get(residentNodeFather); 
    				domainResIndividual.addPropertyValue(hasParentProperty, residentNodeFatherIndividual);
    			}
    			
    			for(InputNode inputNodeFather: residentNode.getParentInputNodesList()){
    				OWLIndividual inputNodeFatherIndividual = mapGenerativeInput.get(inputNodeFather); 
    				domainResIndividual.addPropertyValue(hasParentProperty, inputNodeFatherIndividual);
    			}		
    			
    			/* has possible values */
    			Debug.println("Verifying possible values");
    			saveResidentPossibleValues(domainResIndividual, residentNode); 	        
    			if (residentNode.getNumber() != null || residentNode.isNumberWithoutType()) {
    				// no states: MEBN 1.25.0 and older then refuse a question, and never answer it wrongly (#2595)
    				OWLDatatypeProperty isNumber = owlModel.getOWLDatatypeProperty(IS_NUMBER);
    				domainResIndividual.setPropertyValue(isNumber != null ? isNumber : owlModel.createOWLDatatypeProperty(IS_NUMBER), Boolean.TRUE);
    			}
    			
    			/* has Input Instance */
    			Debug.println("Verifying input instances");
    			OWLObjectProperty hasInputInstanceProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasInputInstance"); 	
    			for(InputNode inputInstance: residentNode.getInputInstanceFromList()){
    				OWLIndividual inputInstanceIndividual = mapGenerativeInput.get(inputInstance);
    				if (inputInstanceIndividual != null) {
    					domainResIndividual.addPropertyValue(hasInputInstanceProperty, inputInstanceIndividual);
    				}
    			}	
    			
    			/* hasProbDist */
    			Debug.println("Verifying probability distros");
    			OWLObjectProperty hasProbDist = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasProbDist");
    			OWLNamedClass declarativeDist = owlModel.getOWLNamedClass(DECLARATIVE_PROBABILITY_DISTRIBUTION);
    			// check if individual exists
    			OWLIndividual declarativeDistThisNode = owlModel.getOWLIndividual(residentNode.getName() + DECLARATIVE_DISTRO_SUFIX);
				if (declarativeDistThisNode == null) {
					// if new, create it
					declarativeDistThisNode = declarativeDist.createOWLIndividual(residentNode.getName() + DECLARATIVE_DISTRO_SUFIX); 
				}
    			OWLDatatypeProperty hasDeclaration = owlModel.getOWLDatatypeProperty("hasDeclaration"); 
    			if(residentNode.getTableFunction() != null){
    				declarativeDistThisNode.addPropertyValue(hasDeclaration, residentNode.getTableFunction()); 
    				domainResIndividual.addPropertyValue(hasProbDist, declarativeDistThisNode); 
    			}
    			
    			if(residentNode.getDescription() != null){
    			   domainResIndividual.addComment(residentNode.getDescription()); 
    			}
    			if(residentNode.getAlternativeLabel() != null){
    				domainResIndividual.addLabel(residentNode.getAlternativeLabel(), null); 
    			}
    		} 	
    	} 
    }

	/**
	 * Properties
	 * - hasPossibleValues
	 * - isGloballyExclusive
	 *
	 * @param residentNodeIndividual Individual that is the node in the PowerLoom structure. 
	 * @param node Resident Node of the MEBN structure
	 */
	protected void saveResidentPossibleValues(OWLIndividual residentNodeIndividual, IResidentNode node){

		/* categoricalRVStates */
		
		OWLObjectProperty hasPossibleValues = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasPossibleValues"); 	
		OWLObjectProperty isGloballyExclusive = (OWLObjectProperty)owlModel.getOWLObjectProperty("isGloballyExclusive"); 	
		
		for(StateLink stateLink: node.getPossibleValueLinkList()){
			
			Entity state = stateLink.getState(); 
			if(state instanceof CategoricalStateEntity){
				OWLIndividual owlState = mapCategoricalStates.get(state); 
				residentNodeIndividual.addPropertyValue(hasPossibleValues, owlState);
				if(stateLink.isGloballyExclusive()){
					owlState.addPropertyValue(isGloballyExclusive, residentNodeIndividual); 
				}
			}
			else{
				if(state instanceof BooleanStateEntity){
					OWLIndividual owlState = mapBooleanStatesEntity.get(state); 
					residentNodeIndividual.addPropertyValue(hasPossibleValues, owlState); 
					if(stateLink.isGloballyExclusive()){
						owlState.addPropertyValue(isGloballyExclusive, residentNodeIndividual); 
					}
				}
				else{
					if(state instanceof ObjectEntity){
						OWLIndividual owlState =  mapMetaEntity.get(((ObjectEntity)state).getType().getName()); 
						residentNodeIndividual.addPropertyValue(hasPossibleValues, owlState);
						if(stateLink.isGloballyExclusive()){
							owlState.addPropertyValue(isGloballyExclusive, residentNodeIndividual); 
						}
					}else{
						Debug.print("Error: Invalid State - " + state.getName()); 
					}
				}/* else */
			}/* else */		
		}
	}
    
    /**
     * Save one simple argument relationship of a node. A simple argument is only
     * fill with a ordinary variable. 
     * 
	 * Instances
	 * - SimpleArgRelationship
	 * 
	 * Properties
	 * - hasArgument
	 * - hasArgNumber
	 * - hasArgTerm
     * 
     * @param argument the ordinary variable that is the argument (null is accept)
     * @param individual The individual where this is a argument
     * @param name The name of the node where this is a argument
     * @param argNumber The number of this argument in the list of arguments of the node.
     */
    protected void saveSimpleArgRelationship(OrdinaryVariable argument, OWLIndividual individual, String name, int argNumber){
    	
    	OWLObjectProperty hasArgumentProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgument"); 	
		OWLNamedClass argumentClass = owlModel.getOWLNamedClass(SIMPLE_ARGUMENT_RELATIONSHIP); 
		OWLIndividual argumentIndividual = argumentClass.createOWLIndividual(name + NUMBER_SEPARATOR + argNumber);
		individual.addPropertyValue(hasArgumentProperty, argumentIndividual); 		
			
		OWLObjectProperty hasArgTerm = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgTerm"); 
		if(argument != null){
		   OWLIndividual oVariableIndividual = getOrdinaryVariableIndividual(argument); 
		   argumentIndividual.addPropertyValue(hasArgTerm, oVariableIndividual); 
		}
		
		OWLDatatypeProperty hasArgNumber = (OWLDatatypeProperty )owlModel.getOWLDatatypeProperty("hasArgNumber");
		argumentIndividual.setPropertyValue(hasArgNumber, argNumber);
		
    }
    

    /**
     * Finds the individual of an ordinary variable by its full name, "MFragName.OVName", which is the individual's name in the file.
     * The map of the variables isn't enough: two variables of the same name and type are equal there if the names of their MFrags have
     * one hash code, such as "Aa_MFrag" and "BB_MFrag", and then it has only the individual of the last one (#3946).
     * 
     * @param variable an ordinary variable that was written already
     * @return its individual. If the file has none of that name, such as when a subclass gives it another name, what the map says.
     */
    private OWLIndividual getOrdinaryVariableIndividual(OrdinaryVariable variable){
    	if(variable.getMFrag() != null){
    		OWLIndividual individual = owlModel.getOWLIndividual(
    				variable.getMFrag().getName() + SCOPE_SEPARATOR + variable.getName());
    		if(individual != null){
    			return individual;
    		}
    	}
    	return mapOrdinaryVariable.get(variable);
    }

    /**
     * Pre-conditions: run after loadDomainResidentNode. 
     */
    protected void saveGenerativeInputNode(){
    	
    	for(MFrag mfrag : mebn.getDomainMFragList()){
    		for (InputNode generativeInputNode: mfrag.getInputNodeList()){  
    			OWLIndividual generativeInputNodeIndividual = mapGenerativeInput.get(generativeInputNode);	
    			
    			/* has Argument */
    			if (generativeInputNode.getInputInstanceOf() != null){
    				if(generativeInputNode.getInputInstanceOf() instanceof IResidentNode){
    					ResidentNodePointer pointer = generativeInputNode.getResidentNodePointer(); 
    					OrdinaryVariable[] ovArray = pointer.getOrdinaryVariableArray(); 
    					for(int i = 0; i < ovArray.length; i++){
    						saveSimpleArgRelationship(
    								ovArray[i], 
    								generativeInputNodeIndividual, 
    								generativeInputNode.getName(), 
    								i + 1); 
    					}
    				}
    				else{
    					//TODO instanceof BuiltInRV
    				}
    			}
    			
    			/* has Possible Values */
    			
    			if (generativeInputNode.getInputInstanceOf() != null){
    				if(generativeInputNode.getInputInstanceOf() instanceof IResidentNode){
    					IResidentNode residentNode = (IResidentNode)generativeInputNode.getInputInstanceOf(); 
    					for(Entity state: residentNode.getPossibleValueList()){
    						saveInputPossibleValues(generativeInputNodeIndividual, residentNode); 
    					}
    				}
    				else{
    					//TODO Built-in don't checked... 
    				}
    			}
    			
    			if(generativeInputNode.getDescription() != null){
    				generativeInputNodeIndividual.addComment(generativeInputNode.getDescription()); 
    			}
    			if(generativeInputNode.getAlternativeLabel() != null){
    				generativeInputNodeIndividual.addLabel(generativeInputNode.getAlternativeLabel(), null); 
    			}
    		}
    	}
    	
    }
    
	/**
	 * Instances
	 * - CategoricalRVStates
	 * 
	 * Properties
	 * - hasType
	 * - hasPossibleValues
	 * 
	 * @param nodeIndividual
	 * @param node
	 */
	protected void saveInputPossibleValues(OWLIndividual nodeIndividual, IResidentNode node){

		/* categoricalRVStates */
		//OWLNamedClass categoricalRVStatesClass = owlModel.getOWLNamedClass(CATEGORICAL_STATE); 
		//OWLIndividual categoryLabel = mapMetaEntity.get("CategoryLabel"); 		
		//OWLObjectProperty hasType = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasType"); 	
		
		OWLObjectProperty hasPossibleValues = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasPossibleValues"); 	
		
		for(Entity state: node.getPossibleValueList()){
			if(state instanceof CategoricalStateEntity){
				 /* N�o cria estados categ�ricos... apenas procura o estado j� criado para um n� residente. */
				OWLIndividual stateIndividual = mapCategoricalStates.get(state); 
				nodeIndividual.addPropertyValue(hasPossibleValues, stateIndividual);
			}
			else{
				if(state instanceof BooleanStateEntity){
					nodeIndividual.addPropertyValue(hasPossibleValues, mapBooleanStatesEntity.get(state)); 
				}
				else{
					if(state instanceof ObjectEntity){
						nodeIndividual.addPropertyValue(hasPossibleValues, mapMetaEntity.get(((ObjectEntity)state).getType().getName())); 		
					}else{
						Debug.print("Error: Invalid State - " + state.getName()); 
					}
				}
			}
		}
	}
	
    
    /**
     * Load the context nodes from the MEBN structure for the PR-OWL structure. 
     */
    protected void saveContextNode(){
    	
    	for(MFrag mfrag: mebn.getDomainMFragList()){
    		for (ContextNode contextNode: mfrag.getContextNodeList()){
    			
    			OWLIndividual contextNodeIndividual = mapContext.get(contextNode);	
    			NodeFormulaTree formulaNode = contextNode.getFormulaTree(); 
    			if (formulaNode != null){
    				saveContextNodeFormula(formulaNode, contextNodeIndividual, contextNode); 
    			}		
    			saveContextPossibleValues(contextNodeIndividual, contextNode);
    			
    			if(contextNode.getDescription()!=null){
    				contextNodeIndividual.addComment(contextNode.getDescription()); 
    			}
    			if(contextNode.getAlternativeLabel() !=null){
    				contextNodeIndividual.addLabel(contextNode.getAlternativeLabel(), null); 
    			}
        		
    		}		
    	}
    }
    
    /**
     * Save a category state how one Arg Relationship of a node. 
     *
	 * Instances
	 * - ArgRelationship
	 * 
	 * Properties
	 * - hasArgument
	 * - hasArgTerm
	 * - hasArgNumber
     *
     * @param argument
     * @param individual
     * @param name Name of the node
     * @param argNumber
     */
    protected void saveCategoricalStateArgRelationship(CategoricalStateEntity argument, OWLIndividual individual, String name, int argNumber){
    	
    	OWLObjectProperty hasArgumentProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgument"); 	
		OWLNamedClass argumentClass = owlModel.getOWLNamedClass(ARGUMENT_RELATIONSHIP); 
		OWLIndividual argumentIndividual = argumentClass.createOWLIndividual(name + NUMBER_SEPARATOR + argNumber);
		individual.addPropertyValue(hasArgumentProperty, argumentIndividual); 		
			
		OWLObjectProperty hasArgTerm = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgTerm"); 
		if(argument != null){
		   OWLIndividual categoricalStateIndividual = mapCategoricalStates.get(argument); 
		   argumentIndividual.addPropertyValue(hasArgTerm, categoricalStateIndividual); 
		}
			
		OWLDatatypeProperty hasArgNumber = (OWLDatatypeProperty )owlModel.getOWLDatatypeProperty("hasArgNumber");
		argumentIndividual.setPropertyValue(hasArgNumber, argNumber);
		
    }
    
    /**
     * Save a boolean how one Arg Relationship of a node. 
     *
	 * Instances
	 * - ArgRelationship
	 * 
	 * Properties
	 * - hasArgument
	 * - hasArgTerm
	 * - hasArgNumber
     *
     * @param argument
     * @param individual
     * @param name Name of the node
     * @param argNumber
     */
    protected void saveBooleanArgRelationship(BooleanStateEntity argument, OWLIndividual individual, String name, int argNumber){
    	
    	OWLObjectProperty hasArgumentProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgument"); 	
		OWLNamedClass argumentClass = owlModel.getOWLNamedClass(ARGUMENT_RELATIONSHIP); 
		OWLIndividual argumentIndividual = argumentClass.createOWLIndividual(name + NUMBER_SEPARATOR + argNumber);
		individual.addPropertyValue(hasArgumentProperty, argumentIndividual); 		
			
		OWLObjectProperty hasArgTerm = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgTerm"); 
		if(argument != null){
		   OWLIndividual booleanStateIndividual = mapBooleanStatesEntity.get(argument); 
		   argumentIndividual.addPropertyValue(hasArgTerm, booleanStateIndividual); 
		}
			
		OWLDatatypeProperty hasArgNumber = (OWLDatatypeProperty )owlModel.getOWLDatatypeProperty("hasArgNumber");
		argumentIndividual.setPropertyValue(hasArgNumber, argNumber);
		
    }    
    
    /**
     * 
     * @param individual
     * @param node
     * @param argNumber
     * @param root
     */
    protected void saveBuiltInArgRelationship(OWLIndividual individual, MultiEntityNode node, int argNumber, NodeFormulaTree root){
    	
    	OWLObjectProperty hasArgumentProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgument"); 	
		OWLNamedClass argumentClass = owlModel.getOWLNamedClass(ARGUMENT_RELATIONSHIP); 
		OWLIndividual argumentIndividual = argumentClass.createOWLIndividual(node.getName() + NUMBER_SEPARATOR + argNumber);
		individual.addPropertyValue(hasArgumentProperty, argumentIndividual); 		
			
		OWLDatatypeProperty hasArgNumber = (OWLDatatypeProperty )owlModel.getOWLDatatypeProperty("hasArgNumber");
		argumentIndividual.setPropertyValue(hasArgNumber, argNumber);
		
		OWLNamedClass contextNodeClass = owlModel.getOWLNamedClass(CONTEXT_NODE); 
		String innerContextName = node.getName() + NUMBER_SEPARATOR + argNumber + INNER_SUFIX; 
		OWLIndividual innerContextNode = contextNodeClass.createOWLIndividual(innerContextName); 
		
		ContextNode contextAux = new ContextNode(innerContextName, (MFrag)node.getMFrag()); 
		auxContextNodeList.add(contextAux); 
		
		OWLObjectProperty isInnerTermOf = (OWLObjectProperty)owlModel.getOWLObjectProperty("isInnerTermOf"); 	
		innerContextNode.addPropertyValue(isInnerTermOf, individual); 
		
		OWLObjectProperty isContextNodeIn = (OWLObjectProperty)owlModel.getOWLObjectProperty("isContextNodeIn"); 	
		innerContextNode.addPropertyValue(isContextNodeIn, mapMFrag.get(node.getMFrag())); 
		
		saveContextNodeFormula(root, innerContextNode, contextAux); 
		
		OWLObjectProperty hasArgTerm = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgTerm"); 
		argumentIndividual.addPropertyValue(hasArgTerm, innerContextNode); 
		
    }       
    
    /**
     * Save a SimpleArgRelationship without ordinary variable set. 
     * 
     * @param individual
     * @param name The name of the node that has the argument. 
     * @param argNumber
     */
    protected void saveEmptySimpleArgRelationship(OWLIndividual individual, String name, int argNumber){
    	
    	OWLObjectProperty hasArgumentProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgument"); 	
		OWLNamedClass argumentClass = owlModel.getOWLNamedClass(SIMPLE_ARGUMENT_RELATIONSHIP); 
		OWLIndividual argumentIndividual = argumentClass.createOWLIndividual(name + "_" + argNumber);
		individual.addPropertyValue(hasArgumentProperty, argumentIndividual); 		
			
		OWLDatatypeProperty hasArgNumber = (OWLDatatypeProperty )owlModel.getOWLDatatypeProperty("hasArgNumber");
		argumentIndividual.setPropertyValue(hasArgNumber, argNumber);
		
    }

    /**
     * Save a argument where the term is a Resident Node. 
     * The strucuture of Pr-OWL for this save is: 
     * 
     * 01 - Is create a ArgRelationship where the name is NodeName_ArgNumber
     * 02 - The argument is setted how a argument of the individual (original context node)
     * 03 - Is create a context node Inner Term with the name NodeName_ArgNumber_inner
     * 04 - The inner term is setted how inner term of the individual (original context node)
     * 05 - The inner term is setted how context node of the MFrag of the original context node
     * 06 - The possible values of the inner term is setted how the possible values of the resident node
     * 07 - The arguments of the inner term is setted how the arguments of the residentNode (recursively for this method). 
     * 08 - The inner term is setted how the argument element of the ArgRelationship create in the first step.  
     * 
     * @param argument The pointer for the resident node that is the argument
     * @param individual The individual where this is a argument
     * @param node The name of the node where this is a argument
     * @param argNumber The number of this argument in the list of arguments of the node.
     */
    protected void saveResidentNodeArgRelationship(ResidentNodePointer argument, OWLIndividual individual, MultiEntityNode node, int argNumber){
    	
    	OWLObjectProperty hasArgumentProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgument"); 	
		OWLNamedClass argumentClass = owlModel.getOWLNamedClass(ARGUMENT_RELATIONSHIP); 
		OWLIndividual argumentIndividual = argumentClass.createOWLIndividual(unusedName(node.getName() + "_" + argNumber, TAKEN_SEPARATOR));
		individual.addPropertyValue(hasArgumentProperty, argumentIndividual); 		
			
		OWLDatatypeProperty hasArgNumber = (OWLDatatypeProperty )owlModel.getOWLDatatypeProperty("hasArgNumber");
		argumentIndividual.setPropertyValue(hasArgNumber, argNumber);
		
		OWLNamedClass contextNodeClass = owlModel.getOWLNamedClass(CONTEXT_NODE); 
		OWLIndividual innerContextNode = contextNodeClass.createOWLIndividual(unusedName(node.getName() + "_" + argNumber + "_inner", TAKEN_SEPARATOR)); 
		
		OWLObjectProperty isInnerTermOf = (OWLObjectProperty)owlModel.getOWLObjectProperty("isInnerTermOf"); 	
		innerContextNode.addPropertyValue(isInnerTermOf, individual); 
		
		OWLObjectProperty isContextNodeIn = (OWLObjectProperty)owlModel.getOWLObjectProperty("isContextNodeIn"); 	
		innerContextNode.addPropertyValue(isContextNodeIn, mapMFrag.get(node.getMFrag())); 
		
		OWLObjectProperty isContextInstanceOf = (OWLObjectProperty)owlModel.getOWLObjectProperty("isContextInstanceOf"); 	
		innerContextNode.addPropertyValue(isContextInstanceOf, mapDomainResident.get(argument.getResidentNode())); 
		
		//Save the possible values
		//saveHasPossibleValueProperty(innerContextNode, argument.getResidentNode()); 
		saveResidentPossibleValues(innerContextNode, (IResidentNode)argument.getResidentNode()); 
		
        //Save the arguments
		OrdinaryVariable[] oVariableArray = argument.getOrdinaryVariableArray(); 
		for(int i = 0; i < oVariableArray.length; i++){
			if(oVariableArray[i] == null){
				this.saveEmptySimpleArgRelationship(innerContextNode, innerContextNode.getName(), i + 1); 
			}
			else{
				this.saveSimpleArgRelationship(oVariableArray[i], innerContextNode, innerContextNode.getName(), i + 1); 
			}
		}
		
		OWLObjectProperty hasArgTerm = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasArgTerm"); 
		argumentIndividual.addPropertyValue(hasArgTerm, innerContextNode); 
		
    }   
    
    /**
     * Create the PR-OWL structure for the formula of a context node. 
     * 
     * @param _formulaNode Root of the tree of the formula
     * @param contextNodeIndividual Protege individual for the context node
     * @param contextNode Context node from the MEBN structure
     */
    protected void saveContextNodeFormula(NodeFormulaTree _formulaNode, OWLIndividual contextNodeIndividual, ContextNode contextNode){
    	
    	NodeFormulaTree formulaNode = _formulaNode; 
    	
    	if((formulaNode.getTypeNode() == EnumType.SIMPLE_OPERATOR)||
    			(formulaNode.getTypeNode() == EnumType.QUANTIFIER_OPERATOR)){
    		
    		if(formulaNode.getNodeVariable() instanceof BuiltInRV){
    			
    			//Step 1: Built-In
    			OWLObjectProperty isContextInstanceOf = (OWLObjectProperty)owlModel.getOWLObjectProperty("isContextInstanceOf");
    			OWLIndividual builtInIndividual = mapBuiltInOwlIndividual.get(((BuiltInRV)(formulaNode.getNodeVariable())).getName()); 
    			contextNodeIndividual.setPropertyValue(isContextInstanceOf, builtInIndividual); 	
    			
    			//Step 2: Arguments. In the Pr-Owl the first argument have the number 1.
    			int argNumber = 0; 
    			for(NodeFormulaTree child: argumentsOf(formulaNode)){
    				argNumber++; 					
    				saveOperand(child, contextNodeIndividual, contextNode, argNumber);
    			}
    			
    		}
    		else{ //don't is a built-in... 
    			
    		}
    		
    	}
    	else{ //don't is a enumType.OPERANDO
    		if((formulaNode.getTypeNode() == EnumType.OPERAND)&&
	    			(formulaNode.getSubTypeNode() == EnumSubType.NODE)){
				
				OWLObjectProperty isContextInstanceOf = (OWLObjectProperty)owlModel.getOWLObjectProperty("isContextInstanceOf"); 	
				ResidentNodePointer pointer = (ResidentNodePointer)formulaNode.getNodeVariable(); 
				contextNodeIndividual.addPropertyValue(isContextInstanceOf, mapDomainResident.get(pointer.getResidentNode())); 
				
				//Save the possible values
				saveResidentPossibleValues(contextNodeIndividual, pointer.getResidentNode()); 
				
		        //Save the arguments
				OrdinaryVariable[] oVariableArray = pointer.getOrdinaryVariableArray(); 
				for(int i = 0; i < oVariableArray.length; i++){
					if(oVariableArray[i] == null){
						this.saveEmptySimpleArgRelationship(contextNodeIndividual, contextNodeIndividual.getName(), i + 1); 
					}
					else{
						this.saveSimpleArgRelationship(oVariableArray[i], contextNodeIndividual, contextNodeIndividual.getName(), i + 1); 
					}
				}
				
			}else{
				
			}
    	}
    }
    
    /**
     * The arguments of an operator, in the order in which the file has them. The variables that a quantifier binds come first, one
     * argument for each, and its formula is the last one (#3545): &#8704;(s, st) F has the arguments s, st and F. A quantifier
     * without variables gets one empty argument for them, as in the files of earlier versions.
     */
    private static List<NodeFormulaTree> argumentsOf(NodeFormulaTree operator) {
    	if (operator.getTypeNode() != EnumType.QUANTIFIER_OPERATOR) {
    		return operator.getChildren();
    	}
    	List<NodeFormulaTree> arguments = new ArrayList<NodeFormulaTree>();
    	NodeFormulaTree empty = new NodeFormulaTree("", EnumType.OPERAND, EnumSubType.NOTHING, null);
    	NodeFormulaTree formula = empty;
    	for (NodeFormulaTree child : operator.getChildren()) {
    		if (child.getTypeNode() == EnumType.VARIABLE_SEQUENCE) {
    			arguments.addAll(child.getChildren());
    		} else {
    			formula = child;
    		}
    	}
    	if (arguments.isEmpty()) {
    		arguments.add(empty);
    	}
    	arguments.add(formula);
    	return arguments;
    }

    /** Saves one argument of an operator: a formula, a node, a variable, a state or an entity's instance; or a place still empty. */
    private void saveOperand(NodeFormulaTree operand, OWLIndividual individual, ContextNode contextNode, int argNumber) {
    	if (operand.getTypeNode() == EnumType.SIMPLE_OPERATOR || operand.getTypeNode() == EnumType.QUANTIFIER_OPERATOR) {
    		saveBuiltInArgRelationship(individual, contextNode, argNumber, operand);
    	} else if (operand.getVariable() != null) {
    		saveSimpleArgRelationship(operand.getVariable(), individual, contextNode.getName(), argNumber);
    	} else if (operand.getNodeVariable() instanceof ResidentNodePointer) {
    		saveResidentNodeArgRelationship((ResidentNodePointer) operand.getNodeVariable(), individual, contextNode, argNumber);
    	} else if (operand.getEntity() instanceof CategoricalStateEntity && operand.getEntity().getName().equals("absurd")) {
    		// saveCategoricalStates leaves this one to the boolean states
    		saveBooleanArgRelationship(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity(), individual, contextNode.getName(), argNumber);
    	} else if (operand.getEntity() instanceof CategoricalStateEntity) {
    		saveCategoricalStateArgRelationship((CategoricalStateEntity) operand.getEntity(), individual, contextNode.getName(), argNumber);
    	} else if (operand.getEntity() instanceof BooleanStateEntity) {
    		saveBooleanArgRelationship((BooleanStateEntity) operand.getEntity(), individual, contextNode.getName(), argNumber);
    	} else if (operand.getEntity() instanceof ObjectEntityInstance) {
    		saveEntityInstanceArgRelationship((ObjectEntityInstance) operand.getEntity(), individual, contextNode.getName(), argNumber);
    	} else {
    		saveEmptySimpleArgRelationship(individual, contextNode.getName(), argNumber); // checkFormulas let only empty ones pass
    	}
    }

    /**
     * Saves an entity's instance, such as the ST0 of s = ST0, as an argument of a context node (#3545). The individual is the one
     * that {@link #saveEntityIndividuals()} wrote.
     */
    protected void saveEntityInstanceArgRelationship(ObjectEntityInstance argument, OWLIndividual individual, String name, int argNumber) {
    	OWLIndividual argumentIndividual = owlModel.getOWLNamedClass(ARGUMENT_RELATIONSHIP)
    			.createOWLIndividual(name + NUMBER_SEPARATOR + argNumber);
    	individual.addPropertyValue(owlModel.getOWLObjectProperty("hasArgument"), argumentIndividual);
    	argumentIndividual.addPropertyValue(owlModel.getOWLObjectProperty("hasArgTerm"), mapEntityInstances.get(argument.getName()));
    	argumentIndividual.setPropertyValue(owlModel.getOWLDatatypeProperty("hasArgNumber"), argNumber);
    }
	
	/**
	 * Save the possible values of a node. 
	 * 
	 * @param individual The individual owl for the node
	 * @param node The node that have the possible values
	 */
	protected void saveContextPossibleValues(OWLIndividual individual, IMultiEntityNode node){
		/*has possible values */
		OWLObjectProperty hasPossibleValuesProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasPossibleValues"); 	
		for(Entity possibleValue: node.getPossibleValueList()){
			if(possibleValue instanceof CategoricalStateEntity)
			individual.addPropertyValue(hasPossibleValuesProperty, this.mapCategoricalStates.get(possibleValue)); 
			else{ //boolean states entity
				individual.addPropertyValue(hasPossibleValuesProperty, this.mapBooleanStatesEntity.get(possibleValue)); 
			}
		}
	}
	
	protected void clearAuxiliaryLists(){
		
		for(ContextNode context: auxContextNodeList){
			context.delete(); 
		}
		auxContextNodeList.clear();
		
	}
	
	/**
	 * Maps:
	 * 	- mapObjectEntityClasses
	 * 
	 * this method expect all other OWL structures from the MFrag was previously build
	 *  - basically, ObjectEntity and MetaEntity are sufficient
	 *  
	 *  Currently, it does some redundant data access (since other methods already
	 *  accesses those data), but correcting it would be a major
	 *  refactor work to solve this problem.
	 */
	protected void saveEntityIndividuals() {
		OWLIndividual individual = null;
		OWLNamedClass currentOWLEntity = null;
		Map<ObjectEntityInstance, String> names = individualNames();
		Map<String, OWLIndividual> written = new HashMap<String, OWLIndividual>();
		// extracts all entities found inside this MTheory
		for (ObjectEntity entity : this.mebn.getObjectEntityContainer().getListEntity()) {
			currentOWLEntity = this.mapObjectEntityClasses.get(entity);
			 if (currentOWLEntity != null) {
				 // create OWL individuals for each object entity instance found for that entity
				 for ( ObjectEntityInstance entityInstance : entity.getInstanceList()) {
					individual = written.get(names.get(entityInstance));
					if (individual != null) { // the same individual of two entities, as PR-OWL 2 allows (#3764)
						if (!individual.hasRDFType(currentOWLEntity)) {
							individual.addRDFType(currentOWLEntity);
						}
						continue;
					}
					individual = currentOWLEntity.createOWLIndividual(names.get(entityInstance)); 
					written.put(names.get(entityInstance), individual);
					mapEntityInstances.put(entityInstance.getName(), individual);
					// fill required properties (hasType and hasUID)
					individual.addPropertyValue( owlModel.getOWLObjectProperty("hasType"),
												 this.mapMetaEntity.get(entityInstance.getType().getName()));
					individual.addPropertyValue( owlModel.getOWLDatatypeProperty("hasUID"),"!" + entityInstance.getName());

					// the explanation (comment and alternative label)
					if (entityInstance.getDescription() != null) {
						individual.addComment(entityInstance.getDescription());
					}
					if (entityInstance.getLabel() != null) {
						individual.addLabel(entityInstance.getLabel(), null);
					}
				}
			 }
		}
	}

	/**
	 * The name in the file of an entity's instance. It is the instance's own name if XML allows that. XML allows no digit at the start,
	 * no space and few signs, and the library that reads the file changed such names by itself: 9 came back as _9 (#3264). The name
	 * that the user typed is in hasUID, after a "!".
	 *
	 * @param name the instance's name
	 * @return a name that is read as it was written; two instances can have the same one, see {@link #individualNames()}
	 */
	static String individualName(String name) {
		String allowed = name.replaceAll("[^\\p{L}\\p{N}_.\\-]", "_");
		boolean canStart = !allowed.isEmpty() && (allowed.charAt(0) == '_' || Character.isLetter(allowed.charAt(0)));
		return canStart ? allowed : "_" + allowed;
	}

	/**
	 * @param individual the name of an individual in a file
	 * @param name       the name that its hasUID has
	 * @return whether the individual got its name from this one, so that hasUID isn't what is left of an older name
	 */
	static boolean isIndividualOf(String individual, String name) {
		String expected = individualName(name);
		return individual.equals(expected) || numbered(individual, expected + TAKEN_SEPARATOR)
				|| !expected.equals(name) && numbered(individual, expected + NUMBER_SEPARATOR); // only a changed name can get this number
	}

	private static boolean numbered(String individual, String start) {
		return individual.startsWith(start) && individual.substring(start.length()).matches("[0-9]+");
	}

	/** @return the name if nothing in the file has it yet, else the name, the separator and the first free number */
	private String unusedName(String name, String separator) {
		String free = name;
		for (int i = 2; owlModel.getRDFResource(free) != null; i++) {
			free = name + separator + i;
		}
		return free;
	}

	/** Gives each instance a name of its own in the file: 9 and _9 became one instance, without a message (#3264). */
	private Map<ObjectEntityInstance, String> individualNames() {
		Map<ObjectEntityInstance, String> names = new IdentityHashMap<ObjectEntityInstance, String>();
		Set<String> used = new HashSet<String>();
		List<ObjectEntityInstance> others = new ArrayList<ObjectEntityInstance>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				// these keep their name, wherever they are in the list, unless a state or a node has it
				if (individualName(instance.getName()).equals(instance.getName()) && owlModel.getRDFResource(instance.getName()) == null) {
					names.put(instance, instance.getName());
					used.add(instance.getName());
				} else {
					others.add(instance);
				}
			}
		}
		Map<String, String> given = new HashMap<String, String>(); // one name for one thing, though two entities list it
		for (ObjectEntityInstance instance : others) {
			if (given.containsKey(instance.getName())) {
				names.put(instance, given.get(instance.getName()));
				continue;
			}
			String first = individualName(instance.getName()), name = first;
			String separator = first.equals(instance.getName()) ? TAKEN_SEPARATOR : NUMBER_SEPARATOR;
			for (int i = 2; used.contains(name) || owlModel.getRDFResource(name) != null; i++) {
				name = first + separator + i;
			}
			names.put(instance, name);
			given.put(instance.getName(), name);
			used.add(name);
		}
		return names;
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.IProtegeOWLModelUser#getLastOWLModel()
	 */
	public OWLModel getLastOWLModel() {
		return this.owlModel;
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.IProtegeOWLModelUser#setOWLModelToUse(edu.stanford.smi.protegex.owl.model.OWLModel)
	 */
	public void setOWLModelToUse(OWLModel model) throws IOMebnException {
		JenaOWLModel jenamodel = null;
		try{
			jenamodel = (JenaOWLModel)model;
		} catch (ClassCastException cce) {
			// this class only works with JenaOWLModel
			return;
		}
		this.owlModel = jenamodel;
	}


	/**
	 * @return the mapBuiltInOwlIndividual
	 */
	protected HashMap<String, OWLIndividual> getMapBuiltInOwlIndividual() {
		return mapBuiltInOwlIndividual;
	}


	/**
	 * @param mapBuiltInOwlIndividual the mapBuiltInOwlIndividual to set
	 */
	protected void setMapBuiltInOwlIndividual(
			HashMap<String, OWLIndividual> mapBuiltInOwlIndividual) {
		this.mapBuiltInOwlIndividual = mapBuiltInOwlIndividual;
	}


	/**
	 * @return the mapMetaEntity
	 */
	protected HashMap<String, OWLIndividual> getMapMetaEntity() {
		return mapMetaEntity;
	}


	/**
	 * @param mapMetaEntity the mapMetaEntity to set
	 */
	protected void setMapMetaEntity(HashMap<String, OWLIndividual> mapMetaEntity) {
		this.mapMetaEntity = mapMetaEntity;
	}


	/**
	 * @return the mapCategoricalStates
	 */
	protected HashMap<Entity, OWLIndividual> getMapCategoricalStates() {
		return mapCategoricalStates;
	}


	/**
	 * @param mapCategoricalStates the mapCategoricalStates to set
	 */
	protected void setMapCategoricalStates(
			HashMap<Entity, OWLIndividual> mapCategoricalStates) {
		this.mapCategoricalStates = mapCategoricalStates;
	}


	/**
	 * @return the mapObjectEntityClasses
	 */
	protected HashMap<ObjectEntity, OWLNamedClass> getMapObjectEntityClasses() {
		return mapObjectEntityClasses;
	}


	/**
	 * @param mapObjectEntityClasses the mapObjectEntityClasses to set
	 */
	protected void setMapObjectEntityClasses(
			HashMap<ObjectEntity, OWLNamedClass> mapObjectEntityClasses) {
		this.mapObjectEntityClasses = mapObjectEntityClasses;
	}


	/**
	 * @return the mapBooleanStatesEntity
	 */
	protected HashMap<BooleanStateEntity, OWLIndividual> getMapBooleanStatesEntity() {
		return mapBooleanStatesEntity;
	}


	/**
	 * @param mapBooleanStatesEntity the mapBooleanStatesEntity to set
	 */
	protected void setMapBooleanStatesEntity(
			HashMap<BooleanStateEntity, OWLIndividual> mapBooleanStatesEntity) {
		this.mapBooleanStatesEntity = mapBooleanStatesEntity;
	}


	/**
	 * @return the mapMFrag
	 */
	protected HashMap<MFrag, OWLIndividual> getMapMFrag() {
		return mapMFrag;
	}


	/**
	 * @param mapMFrag the mapMFrag to set
	 */
	protected void setMapMFrag(HashMap<MFrag, OWLIndividual> mapMFrag) {
		this.mapMFrag = mapMFrag;
	}


	/**
	 * @return the mapOrdinaryVariable
	 */
	protected HashMap<OrdinaryVariable, OWLIndividual> getMapOrdinaryVariable() {
		return mapOrdinaryVariable;
	}


	/**
	 * @param mapOrdinaryVariable the mapOrdinaryVariable to set
	 */
	protected void setMapOrdinaryVariable(
			HashMap<OrdinaryVariable, OWLIndividual> mapOrdinaryVariable) {
		this.mapOrdinaryVariable = mapOrdinaryVariable;
	}


	/**
	 * @return the mapContext
	 */
	protected HashMap<ContextNode, OWLIndividual> getMapContext() {
		return mapContext;
	}


	/**
	 * @param mapContext the mapContext to set
	 */
	protected void setMapContext(HashMap<ContextNode, OWLIndividual> mapContext) {
		this.mapContext = mapContext;
	}


	/**
	 * @return the mapGenerativeInput
	 */
	protected HashMap<InputNode, OWLIndividual> getMapGenerativeInput() {
		return mapGenerativeInput;
	}


	/**
	 * @param mapGenerativeInput the mapGenerativeInput to set
	 */
	protected void setMapGenerativeInput(
			HashMap<InputNode, OWLIndividual> mapGenerativeInput) {
		this.mapGenerativeInput = mapGenerativeInput;
	}


	/**
	 * @return the mapDomainResident
	 */
	protected HashMap<ResidentNode, OWLIndividual> getMapDomainResident() {
		return mapDomainResident;
	}


	/**
	 * @param mapDomainResident the mapDomainResident to set
	 */
	protected void setMapDomainResident(
			HashMap<ResidentNode, OWLIndividual> mapDomainResident) {
		this.mapDomainResident = mapDomainResident;
	}


	/**
	 * @return the auxContextNodeList
	 */
	protected ArrayList<ContextNode> getAuxContextNodeList() {
		return auxContextNodeList;
	}


	/**
	 * @param auxContextNodeList the auxContextNodeList to set
	 */
	protected void setAuxContextNodeList(ArrayList<ContextNode> auxContextNodeList) {
		this.auxContextNodeList = auxContextNodeList;
	}


	/**
	 * @return the owlModel
	 */
	protected JenaOWLModel getOwlModel() {
		return owlModel;
	}


	/**
	 * @param owlModel the owlModel to set
	 */
	protected void setOwlModel(JenaOWLModel owlModel) {
		this.owlModel = owlModel;
	}


	/**
	 * @return the mebn
	 */
	protected MultiEntityBayesianNetwork getMebn() {
		return mebn;
	}


	/**
	 * @param mebn the mebn to set
	 */
	protected void setMebn(MultiEntityBayesianNetwork mebn) {
		this.mebn = mebn;
	}


	/**
	 * @return the resource
	 */
	public ResourceBundle getResource() {
		return resource;
	}


	/**
	 * @param resource the resource to set
	 */
	public void setResource(ResourceBundle resource) {
		this.resource = resource;
	}
	
	
	
	
}