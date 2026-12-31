package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import java.io.File;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import unbbayes.io.mebn.SafeSave;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.apache.log4j.Logger;
import org.semanticweb.owlapi.model.AddAxiom;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLIndividual;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObject;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChange;
import org.semanticweb.owlapi.model.OWLOntologyChangeListener;
import org.semanticweb.owlapi.model.OWLOntologyStorageException;
import org.semanticweb.owlapi.model.OWLProperty;
import org.semanticweb.owlapi.model.PrefixManager;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.reasoner.InferenceType;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.search.EntitySearcher;
import org.semanticweb.owlapi.vocab.OWLRDFVocabulary;

import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.gui.mebn.extension.OWLPropertyViewerPanel;
import unbbayes.io.exception.UBIOException;
import unbbayes.io.mebn.PROWLModelUser;
import unbbayes.io.mebn.prowl2.owlapi.DefaultPROWL2ModelUser;
import unbbayes.io.mebn.prowl2.owlapi.INonPROWLClassExtractor;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.prowl2.owlapi.IOWLClassExpressionParserFacade;
import unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser;
import unbbayes.io.mebn.prowl2.owlapi.ManchesterOWLExpressionParserFacade;
import unbbayes.io.mebn.prowl2.owlapi.NonPROWL2ClassExtractorImpl;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.BooleanStateEntity;
import unbbayes.prs.mebn.entity.BooleanStatesEntityContainer;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.entity.exception.CategoricalStateDoesNotExistException;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.SearchResult;
import unbbayes.prs.mebn.prowl2.DefaultMappingArgumentExtractor;
import unbbayes.prs.mebn.prowl2.IMappingArgumentExtractor;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.entity.ontology.owlapi.OWLReasonerInfo;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.exception.OVInstanceFaultException;
import unbbayes.util.Debug;

/**
 * This knowledge base delegates inference to {@link OWLReasoner}.
 * This class reuses {@link OWLReasoner} from {@link MultiEntityBayesianNetwork#getStorageImplementor()} if necessary (when no reasoner is provided).
 * The ability to specify a reasoner will make users able to call this Knowledge Base no matter what kind of {@link MultiEntityBayesianNetwork#getStorageImplementor()}
 * is provided. This aspect must be dealt with caution, because it means that changing a reasoner of {@link MultiEntityBayesianNetwork#getStorageImplementor()}
 * would not change the reasoner of this class.
 * @author Shou Matsumoto
 * TODO optimize search using cache.
 *
 */
public class OWL2KnowledgeBase implements KnowledgeBase, IOWLClassExpressionParserFacade, IPROWL2ModelUser {
	
	private Logger logger = Logger.getLogger(getClass());

	private List<IClearKBCommand> clearKBCommandList = new ArrayList<OWL2KnowledgeBase.IClearKBCommand>();
	
	private OWLReasoner defaultOWLReasoner = null;
	
	private MultiEntityBayesianNetwork defaultMEBN;
	
	private IMEBNMediator defaultMediator;
	
	private IOWLClassExpressionParserFacade owlClassExpressionParserDelegator;
	
	private IPROWL2ModelUser prowlModelUserDelegator;
	
	private long maximumBuzyWaitingCount = 20;
	
	private long sleepTimeWaitingReasonerInitialization = 1000;
	
	private INonPROWLClassExtractor nonPROWLClassExtractor;

	private Map<ResidentNode, IRI> residentNodeCache;

	private Map<Entity, IRI> entityCache;

	private Map<ResidentNode, Map<Collection<OVInstance>, StateLink>> findingCache;

	private Map<String, List<String>> typeToIndividualsCache;

	private Map<ResidentNode, Collection<RandomVariableFinding>> residentNodeFindingCache;

	private boolean isToResetCache = true;

	private Map<String, OWLClassExpression> expressionCache;

	private Map<ContextNode, Map<Collection<OVInstance>, SearchResult>> searchContextCache;
	
	/**
	 * This is the default instance of {@link #getMappingArgumentExtractor()}.
	 */
	public IMappingArgumentExtractor DEFAULT_MAPPING_ARGUMENT_EXTRACTOR = DefaultMappingArgumentExtractor.newInstance();
	
	private IMappingArgumentExtractor mappingArgumentExtractor = DEFAULT_MAPPING_ARGUMENT_EXTRACTOR;
	

	private InferenceType[] defaultPrecomputedInferenceTypes = {
			InferenceType.CLASS_HIERARCHY,
			InferenceType.CLASS_ASSERTIONS,
			InferenceType.DISJOINT_CLASSES,
			InferenceType.OBJECT_PROPERTY_HIERARCHY,
			InferenceType.OBJECT_PROPERTY_ASSERTIONS,
			InferenceType.DATA_PROPERTY_ASSERTIONS
		};

	private boolean ignoreOWLThingInRDFType = false;

	private boolean isMakeAllIndividualsDifferent = true;

	/**
	 * The default constructor is only visible in order to allow inheritance
	 * @deprecated use {@link #getInstance(OWLReasoner, MultiEntityBayesianNetwork, IMEBNMediator)} instead
	 */
	protected OWL2KnowledgeBase() {
		super();
		try {
			this.initialize();
		} catch (Exception e) {
			getLogger().warn("Eager load/initialization failed. Postponing...", e);
		}
	}
	
	/**
	 * Constructor method initializing fields
	 * @param reasoner : explicitly sets the value of {@link #getDefaultOWLReasoner()}; If null, {@link #getDefaultOWLReasoner()} will be extracted from {@link MultiEntityBayesianNetwork#getStorageImplementor()}
	 * of {@link #getDefaultMEBN()}.
	 * @param mebn : this value will be set to {@link #setDefaultMEBN(MultiEntityBayesianNetwork)}
	 * @param mediator : this value will be set to {@link #setDefaultMediator(IMEBNMediator)}
	 * @return
	 */
	public static KnowledgeBase getInstance(OWLReasoner reasoner, MultiEntityBayesianNetwork mebn, IMEBNMediator mediator) {
		OWL2KnowledgeBase ret = new OWL2KnowledgeBase();
		ret.setDefaultOWLReasoner(reasoner);
		ret.setDefaultMediator(mediator);
		ret.setDefaultMEBN(mebn);
		return ret;
	}
	
	/**
	 * Initialize default values
	 */
	protected void initialize() {
		// initialize some commands to be executed on clearKnowledgeBase()
		// add getNonPROWLClassExtractor().resetNonPROWLClassExtractor() to the commands to be executed on clearKnowledgeBase()
		this.getClearKBCommandList().add(new IClearKBCommand() {
			public void doCommand() {
				if (getNonPROWLClassExtractor() != null) {
					// clear the non-prowl class extractor.
					getNonPROWLClassExtractor().resetNonPROWLClassExtractor();
				}
			}
			// the extractor is a cache that refills on demand: nothing to undo, and nothing wrong (#2179)
			public void undoCommand() {getLogger().debug("There is no undo for resetNonPROWLClassExtractor()");}
		});
		
		// add resetCache() to the commands to be executed on clearKnowledgeBase()
		this.getClearKBCommandList().add(new IClearKBCommand() {
			public void doCommand() {
				resetCache();
			}
			// the cache refills on demand: nothing to undo, and nothing wrong (#2179)
			public void undoCommand() {getLogger().debug("There is no undo for resetCache();");}
		});
		
		this.setProwlModelUserDelegator(DefaultPROWL2ModelUser.getInstance());
		this.setNonPROWLClassExtractor(NonPROWL2ClassExtractorImpl.getInstance());
		this.resetCache();
	}
	
	/**
	 * This is just a call to {@link #getInstance(null, MultiEntityBayesianNetwork, IMEBNMediator)}
	 */
	public static KnowledgeBase getInstance(MultiEntityBayesianNetwork mebn, IMEBNMediator mediator) {
		return getInstance(null, mebn, mediator);
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#clearKnowledgeBase()
	 */
	public void clearKnowledgeBase() {
		if (this.getTypeToIndividualsCache() != null) {
			this.getTypeToIndividualsCache().clear();
		}
		// needs to clear following cache
//		if (getResidentNodeCache() != null) {
//			getResidentNodeCache().clear();
//		}
//
//		if (getEntityCache() != null) {
//			
//		}
//
//		private Map<ResidentNode, Map<Collection<OVInstance>, StateLink>> findingCache;
//
//		private Map<String, List<String>> typeToIndividualsCache;
//
//		private Map<ResidentNode, Collection<RandomVariableFinding>> residentNodeFindingCache;
//
//		private boolean isToResetCache = true;
//
//		private Map<String, OWLClassExpression> expressionCache;

//		private Map<ContextNode, Map<Collection<OVInstance>, SearchResult>> searchContextCache;
		
		
		// execute commands inserted from other classes (they are inserted as instances of IClearKBCommand)
		if (this.getClearKBCommandList() != null) {
			for (IClearKBCommand command : this.getClearKBCommandList()) {
				try {
					command.doCommand();
				} catch (Exception e) {
					getLogger().warn("Failed to clear knowledge base. This may add garbage to the model...", e);
				}
			}
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#clearFindings()
	 */
	public void clearFindings() {
		
		
		if (this.getNonPROWLClassExtractor() != null) {
			// clear the non-prowl class extractor.
			this.getNonPROWLClassExtractor().resetNonPROWLClassExtractor();
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#createGenerativeKnowledgeBase(unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	public void createGenerativeKnowledgeBase(MultiEntityBayesianNetwork mebn) {
		this.setDefaultMEBN(mebn);
//		this.setDefaultOWLReasoner(null); // this setting forces the delegation of OWL reasoners
		if (this.getNonPROWLClassExtractor() != null) {
			// clear the non-prowl class extractor.
			this.getNonPROWLClassExtractor().resetNonPROWLClassExtractor();
		}
		
		
		for(ObjectEntity entity: mebn.getObjectEntityContainer().getListEntity()){
			createEntityDefinition(entity);
		}
		
		for(MFrag mfrag: mebn.getDomainMFragList()){
			for(ResidentNode resident: mfrag.getResidentNodeList()){
				createRandomVariableDefinition(resident);
			}
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#createEntityDefinition(unbbayes.prs.mebn.entity.ObjectEntity)
	 */
	@SuppressWarnings("deprecation")
	public void createEntityDefinition(ObjectEntity entity) {
		// ignore null elements
		if (entity == null) {
			getLogger().warn("Entity == null");
			return;
		}
		
		// check cache
		if (this.getEntityCache() != null) {
			if (this.getEntityCache().get(entity) != null) {
				getLogger().debug(entity + " is cached already.");
				return;
			}
		}
		
		// if no reasoner was found, we cannot do anything...
		if (this.getDefaultOWLReasoner() == null) {
			throw new IllegalStateException("A reasoner was called in " + this.getClass().getName() + "#createEntityDefinition(ObjectEntity), but no reasoner was specified.");
		}
		// Extract the IRI of the entity
		IRI iri = null;
		if (this.getDefaultMEBN() != null 
				&& this.getDefaultMEBN() instanceof IRIAwareMultiEntityBayesianNetwork) {
			iri = ((IRIAwareMultiEntityBayesianNetwork)this.getDefaultMEBN()).getIriMap().get(entity);
		}
		// create a new IRI if nothing was extracted
		if (iri == null) {
			getLogger().debug("No iri found for " + entity.getName() + ". Creating a new one from name.");
			iri = IRI.create(this.getDefaultOWLReasoner().getRootOntology().getOntologyID().getOntologyIRI().toString() + '#' + entity.getName());
		}
		getLogger().debug("IRI of entity " + entity + " = " + iri);
		
		// create a new OWL class if it does not exist
		if (!this.getDefaultOWLReasoner().getRootOntology().containsClassInSignature(iri, true)) {
			// create the new class
			OWLClass owlClass = this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLClass(iri);
			// extract the owl:Thing class, which will be the only superclass of the new class
			OWLClass thing = this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLThing();
			// indicate that new class is subclass of owl:Thing
			OWLAxiom subClassOfThingAxiom = this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLSubClassOfAxiom(owlClass, thing);
			// add new class (add axiom)
			AddAxiom addAxiom = new AddAxiom(this.getDefaultOWLReasoner().getRootOntology(), subClassOfThingAxiom);
			// commit changes (it will only update the ontology's java object, not the file)
			this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().applyChange(addAxiom);
		}
		
		// make sure the IRI gets mapped
		IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(this.getDefaultMEBN(), entity, iri);
		
		// put to cache
		if (this.getEntityCache() != null) {
			this.getEntityCache().put(entity, iri);
		}

	}
	
	/**
	 * This method cleans all internal cache.
	 * Use this method if you find out that the cache contains old elements that should be removed.
	 */
	public void resetCache() {
		if (!isToResetCache()) {
			getLogger().debug("isToResetCache == false. Ignoring request for resetting cache.");
			return;
		}
		try {
			this.setResidentNodeCache(new HashMap<ResidentNode, IRI>());
		} catch (Throwable t) {
			getLogger().warn("Error when calling setResidentNodeCache(). Ignoring request...", t);
		}
		try {
			this.setEntityCache(new HashMap<Entity, IRI>());
		} catch (Throwable t) {
			getLogger().warn("Error when calling setEntityCache(). Ignoring request...", t);
		}
		try {
			this.setFindingCache(new HashMap<ResidentNode, Map<Collection<OVInstance>,StateLink>>());
		} catch (Throwable t) {
			getLogger().warn("Error when calling setFindingCache(). Ignoring request...", t);
		}
		try {
			this.setTypeToIndividualsCache(new HashMap<String, List<String>>());
		} catch (Throwable t) {
			getLogger().warn("Error when calling setTypeToIndividualsCache(). Ignoring request...", t);
		}
		try {
			this.setResidentNodeFindingCache(new HashMap<ResidentNode, Collection<RandomVariableFinding>>());
		} catch (Throwable t) {
			getLogger().warn("Error when calling setResidentNodeFindingCache(). Ignoring request...", t);
		}
		try {
			// disable cache for owl class expressions
//			this.setExpressionCache(null);
			this.setExpressionCache(new HashMap<String, OWLClassExpression>());
		} catch (Throwable t) {
			getLogger().warn("Error when calling setExpressionCache(). Ignoring request...", t);
		}
		try {
			this.setSearchContextCache(new HashMap<ContextNode, Map<Collection<OVInstance>,SearchResult>>());
		} catch (Throwable t) {
			getLogger().warn("Error when calling setSearchContextCache(). Ignoring request...", t);
		}
		
		// disable cache reset. Re-Enable it only when explicitly stated
		// Note: setDefaultMEBN sets a listener that invokes setIsToResetCache(true) when ontology is changed
		this.setIsToResetCache(false);
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#createRandomVariableDefinition(unbbayes.prs.mebn.ResidentNode)
	 */
	public void createRandomVariableDefinition(ResidentNode resident) {
		
		// initial assertion
		if (resident == null) {
			getLogger().warn("There was an attempt to create a random variable definition for a null resident node...");
			return;
		}
		
		// check cache
		if (this.getResidentNodeCache() != null) {
			if (this.getResidentNodeCache().get(resident) != null) {
				// the resident node is already cached.
				getLogger().debug( resident + " is cached already.");
				return;
			}
		}
		
		if (this.getDefaultOWLReasoner() == null) {
			throw new IllegalStateException("No reasoner found");
		}
		
		// This method creates object or data properties for resident nodes that are not present in the original OWL2 ontology
		// This is just to make sure that all resident nodes has its correspondent owl property in a OWL2 ontology
		
		IRI iri = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(this.getDefaultMEBN(), resident); // we always use the default MEBN instead of the one linked to resident node.
		if (iri == null) {
			getLogger().debug("The IRI is not registered. Creating new one...");
			// generate IRI "automagically"
			iri = IRI.create(this.getOntologyPrefixManager(this.getDefaultOWLReasoner().getRootOntology()).getDefaultPrefix() + resident.getName());
			getLogger().debug("The new IRI for the OWL property related to node " + resident + " is " + iri);
			
			// extract factory
			OWLDataFactory factory = this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getOWLDataFactory();
			
			// prepare variables to hold owl property
			OWLProperty property = null;				// this is the property to be added
			OWLAxiom addPropertyAxiom = null; 			// this is an axiom to add property into to ontology
			OWLAxiom rangeAxiom = null;					// this is an axiom to set property's range

			// generate the correspondent owl property
			if (resident.getArgumentList() != null 
					&& resident.getArgumentList().size() <= 1
					&& resident.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES) {	// TODO stop using integer codes
				// if there was only 1 argument and node type is boolean, use datatype property
				property = factory.getOWLDataProperty(iri);
				// generate axiom that adds property to ontology
				addPropertyAxiom = factory.getOWLSubDataPropertyOfAxiom(property.asOWLDataProperty(), factory.getOWLTopDataProperty());
				// set boolean as range
				rangeAxiom = factory.getOWLDataPropertyRangeAxiom(property.asOWLDataProperty(), factory.getBooleanOWLDatatype());
			} else {
				// the default is to use object property
				property = factory.getOWLObjectProperty(iri);
				// generate axiom that adds property to ontology
				addPropertyAxiom = factory.getOWLSubObjectPropertyOfAxiom(property.asOWLObjectProperty(), factory.getOWLTopObjectProperty());
				// TODO constrain range
			}
			
			// TODO constrain domain using the 1st argument
			
			// add property to ontology and apply change
			this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().addAxiom(this.getDefaultOWLReasoner().getRootOntology(), addPropertyAxiom);
			
			// add range to property and apply change
			if (rangeAxiom != null) {
				this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().addAxiom(this.getDefaultOWLReasoner().getRootOntology(), rangeAxiom);
			}
			
			Debug.println(this.getClass(), "Added property " + property + " to ontology in order to represent the deterministic side of " + resident);
			
			// if everything goes OK, register IRI into mebn
			IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(this.getDefaultMEBN(), resident, iri);
		} else {
			// the IRI is already registered
			Debug.println(this.getClass(), "The IRI is already registered.");
		}
		
		// put to cache
		if (this.getResidentNodeCache() != null) {
			this.getResidentNodeCache().put(resident, iri);
		}
		
		Debug.println(this.getClass(), "The IRI " + iri + " of node " + resident + "is registered in MEBN " + resident.getMFrag().getMultiEntityBayesianNetwork());
		
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#insertEntityInstance(unbbayes.prs.mebn.entity.ObjectEntityInstance)
	 */
	@SuppressWarnings("deprecation")
	public void insertEntityInstance(ObjectEntityInstance entityInstance) {
		// initial assertion
		if (entityInstance == null) {
			Debug.println(this.getClass(), "Attempted to add null object entity instance. Ignoring....");
			return;
		}
		
		Debug.println(this.getClass(), "Entity finding: " + entityInstance.getName());
		
		// extract owl factory in advance
		OWLDataFactory factory = this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getOWLDataFactory();
		
		// only create new instance if it does not exist yet, but we can check it only if MEBN was set.
		
		// extract IRI to check if instance exists
		IRI iri = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(this.getDefaultMEBN(), entityInstance);
		if (iri == null) {
			Debug.println(this.getClass(),"No IRI found for entity instance. Generating new one...");
			
			// assertion
			if (this.getDefaultOWLReasoner() == null) {
				// this KB works only if reasoner is set
				throw new IllegalStateException("No OWL reasoner found.");
			}
			
			// create IRI of owl individual
			iri = IRI.create(this.getOntologyPrefixManager(this.getDefaultOWLReasoner().getRootOntology()).getDefaultPrefix() + entityInstance.getName());
			
			// if everything went OK, register entity instance in the MEBN
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(this.getDefaultMEBN(), entityInstance, iri);
		} else {
			Debug.println(this.getClass(),"Entity instance is already defined. Avoiding re-insertion to another place... " + iri);
			return;
		}
		
//		if (!this.getDefaultOWLReasoner().getRootOntology().containsIndividualInSignature(iri, true)) {
			// crate owl individual if it does not exist
			
			OWLIndividual individual = factory.getOWLNamedIndividual(iri);
			
			// obtain class to add individual. Use the same of the related object entity
			OWLClass entityClass = null;
			IRI classIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(this.getDefaultMEBN(), entityInstance.getInstanceOf());
			if (classIRI == null || !this.getDefaultOWLReasoner().getRootOntology().containsClassInSignature(classIRI,true)) {		
				// try using abbreviated IRI in order to extract the class of this individual
				entityClass = factory.getOWLClass(entityInstance.getInstanceOf().getName(), this.getOntologyPrefixManager(this.getDefaultOWLReasoner().getRootOntology()));
				classIRI = entityClass.getIRI();
				Debug.println(this.getClass(), "Could not find proper class for individual " + individual + ". Class set to " + entityClass);
			} else {
				// this.getDefaultOWLReasoner().getRootOntology().containsClassInSignature(classIRI) == true, so class exists
				entityClass = factory.getOWLClass(classIRI);
				Debug.println(this.getClass(), "The class of individual " + individual + " is " + entityClass);
			}
			
			// asserting the class of the new individual
			OWLAxiom classAssertionAxiom = factory.getOWLClassAssertionAxiom(entityClass, individual);
			
			// add axiom and apply change
			this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().addAxiom(this.getDefaultOWLReasoner().getRootOntology(), classAssertionAxiom);
//		}
		
		Debug.println(this.getClass(), "The entity instance " + entityInstance.getName() + " is pointing to OWL individual " + iri);
		
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#insertRandomVariableFinding(unbbayes.prs.mebn.RandomVariableFinding)
	 */
	@SuppressWarnings("deprecation")
	public void insertRandomVariableFinding( RandomVariableFinding randomVariableFinding) {
		// TODO make this method smaller by creating multiple protected template methods
//		return;
		// initial assertion
		if (randomVariableFinding == null) {
			Debug.println(this.getClass(), "Attempted to add null as random variable finding");
			return;	// just ignore
		}
		
		// check if the number of arguments is compatible (this version does not support OWL properties representing n-ary relationships with n > 2 or n < 1)
//		if ((randomVariableFinding.getArguments() == null)
//				|| (randomVariableFinding.getArguments().length > 2)
//				|| (randomVariableFinding.getArguments().length < 1)) {
//			throw new IllegalArgumentException("This version does not support findings with " + randomVariableFinding.getArguments().length + " argument(s) yet.");
//		}
		
		// extract the instance of MEBN we are working with
		MultiEntityBayesianNetwork mebn = getDefaultMEBN();
		
		// extract the IRI of the related OWL property
		IRI iri = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(mebn, randomVariableFinding.getNode());
		
		// verify if MEBN contains IRI definition of the OWL property related to this resident node
		if (iri == null) {
			throw new IllegalStateException(mebn + " does not specify the OWL property's IRI for resident node " + randomVariableFinding);
		}
		
		// check if the currently managed ontology contains the extracted owl property's IRI 
		if (!this.getDefaultOWLReasoner().getRootOntology().containsObjectPropertyInSignature(iri, true) 
				&& !this.getDefaultOWLReasoner().getRootOntology().containsDataPropertyInSignature(iri, true) ) {
			if (supportsRDFType() && iri.equals(OWLRDFVocabulary.RDF_TYPE.getIRI())) {
				insertTypeRandomVariableFinding(randomVariableFinding, iri);
				return;
			} else {
				throw new IllegalStateException("Ontology " + this.getDefaultOWLReasoner().getRootOntology().getOntologyID().getOntologyIRI() + " does not provide property " + iri);
			}
		}
		
		
		// extract the data factory to obtain the owl property
		OWLDataFactory factory = this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getOWLDataFactory();
		
		// this variable will hold the axioms to be added to ontology (this axiom will represent a particular owl triple "argument -> property -> value" )
		Set<OWLAxiom> axiomsToInclude = new HashSet<OWLAxiom>();
		
		// TODO check if we should also add negative axioms (because OWL has open-world assumption, but our SSBN algorithm assumes closed-world assumptions at few points)
//		OWLAxiom negativeAxiom = null;	// because OWL uses open-world assumption, we should sometimes add a negative axiom to make sure the opposite never happens
		
		
		// extract the IRI of the subject of OWL property (which is the 1st argument)
		IRI subjectIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, randomVariableFinding.getArguments()[0]);
		if (subjectIRI == null ) {
			throw new IllegalStateException("The MTheory" + mebn + " does not provide the IRI of object entity individual " + randomVariableFinding.getArguments()[0]);
		}
		if (!this.getDefaultOWLReasoner().getRootOntology().containsIndividualInSignature(subjectIRI, true)) {
			throw new IllegalStateException("Ontology " + this.getDefaultOWLReasoner().getRootOntology() + " does not provide individual " + subjectIRI);
		}
		
		// extract the actual owl individual that represents the subject (1st argument of resident node finding)
		OWLIndividual subject = factory.getOWLNamedIndividual(subjectIRI);
		if (subject == null) {
			// this is unlikely to happen, but some factory implementations may return null individuals...
			throw new IllegalStateException("Unable to extract OWL individual with IRI " + subjectIRI);
		}
		
		// verify if we should use data property (boolean node with 1 argument) or object property (default)
		if(randomVariableFinding.getNode().getTypeOfStates() == IResidentNode.BOOLEAN_RV_STATES) {
			
			// this finding may be a data property (if node has only 1 argument) or a non-functional property (if it represents relationships between 2 individuals)
			if (randomVariableFinding.getArguments().length <= 1) {
				
				// This is a data property relating an individual to a boolean value
				OWLDataProperty property = factory.getOWLDataProperty(iri);
				
				// create data property assertion to insert a particular boolean value as property range
				Boolean value = true; // assume that boolean findings are either true or false (there is no finding for absurd)
				if("false".equalsIgnoreCase(randomVariableFinding.getState().getName()) || randomVariableFinding.getState().getName().endsWith("false")){
					// actually, false findings are less likely to happen (that's why we are comparing to "false" instead of "true")
					value = false;
				} 
				
				axiomsToInclude.add(factory.getOWLDataPropertyAssertionAxiom(property.asOWLDataProperty(), subject, value));
				
				
			} else if (randomVariableFinding.getArguments().length == 2) { // there are 2 arguments: this is a non-functional relation between 2 individuals
				// extract object property
				OWLObjectProperty property = factory.getOWLObjectProperty(iri);
				
				// extract the object (range, or the second argument)
				IRI objectIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, randomVariableFinding.getArguments()[1]);
				if (objectIRI == null ) {
					throw new IllegalStateException("MEBN " + mebn + " does not provide the IRI of object entity individual " + randomVariableFinding.getArguments()[1]);
				}
				if (!this.getDefaultOWLReasoner().getRootOntology().containsIndividualInSignature(objectIRI, true)) {
					throw new IllegalStateException("Ontology " + this.getDefaultOWLReasoner().getRootOntology() + " does not provide individual " + objectIRI);
				}
				
				// extract the actual owl individual that represents the range (2nd argument of resident node finding)
				OWLIndividual object = factory.getOWLNamedIndividual(objectIRI);
				if (object == null) {
					// this is unlikely to happen, but some factory implementations may return null individuals...
					throw new IllegalStateException("Could not extract OWL individual with IRI " + objectIRI);
				}
				
				// create object property assertion to relate 2 individuals. 
				if(randomVariableFinding.getState().getName().equalsIgnoreCase("false")){
					// in this case, the axiom should be negative (it makes explicit that the relationship does not happen at all)
					axiomsToInclude.add(factory.getOWLNegativeObjectPropertyAssertionAxiom(property.asOWLObjectProperty(), subject, object));
				} else {
					// in this case, the axiom should be positive (it makes explicit that the relationship happens - this case happens in most cases)
					axiomsToInclude.add(factory.getOWLObjectPropertyAssertionAxiom(property.asOWLObjectProperty(), subject, object));
				}
			} else {
				// TODO add support for owl data properties
				// this is a n-ary relationship represented as a boolean with 3 or more arguments.
				
				// extract the manager that will control prefixes of individuals to be created in ontology
				PrefixManager prefixManager = getOntologyPrefixManager(getDefaultOWLReasoner().getRootOntology());
				
				// build a name for an OWL individual which will represent the n-tuple. 
				// N-tuple with n>2 needs an individual to hold multiple OWL property assertions, because by default OWL property assertions relate 2 individuals only.
				// Therefore, we are creating a stub individual to use N OWL property assertions in order to indicate that the individuals related to this stub
				// are related by an n-tuple relationship.
				StringBuilder nTupleName = new StringBuilder(FINDING_PREFIX + randomVariableFinding.getNode().getName().toUpperCase() + "_");
				// append the arguments
				for (ObjectEntityInstance findingArgument : randomVariableFinding.getArguments()) {
					// use uppercase by default
					nTupleName.append(findingArgument.getName().toUpperCase() + "_");
				}
				// append the state of the node. At this point, the name should be ending at "_", so there is no need to append additional "_"
				// use uppercase by default
				nTupleName.append(randomVariableFinding.getState().getName().toUpperCase());
				
				// extract the OWL individual with this name. We don't care if it exists already or not.
				OWLNamedIndividual nTupleIndividual = factory.getOWLNamedIndividual(nTupleName.toString(), prefixManager);
				
				// set of axioms for this n-tuple
				Collection<OWLAxiom> nTupleAxioms = new ArrayList<>();		
				
				// make sure the individual is an owl:Thing
				nTupleAxioms.add(factory.getOWLClassAssertionAxiom(factory.getOWLThing(), nTupleIndividual));
				
				// extract the main object property. At least one argument should be mapped to it, but if there is some unmapped argument, we'll use this as the default
				OWLObjectProperty mainProperty = factory.getOWLObjectProperty(iri);
				
				int numArgumentsMappedWithMainProperty = 0;	// this will count how many arguments were using (mapped with) the main property.
				
				// extract the list of arguments and sort it by argument number
				List<Argument> argumentList = new ArrayList<>(randomVariableFinding.getNode().getArgumentList());
				Collections.sort(argumentList, (arg1, arg2) -> arg1.getArgNumber() - arg2.getArgNumber());
				
				// extract the OWL properties associated with each argument by isSubjectIn and isObjectOf
				// TODO check that at least one argument is mapped to the owl property specified by definesUncertaintyOf, and all arguments are mapped
				for (int i = 0; i < argumentList.size(); i++) {
					Argument argument = argumentList.get(i);
					
					// extract the IRI of the value of current argument (not the argument itself)
					IRI argumentValueIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, randomVariableFinding.getArguments()[i]);	// argument of node and finding are supposedly synchronized by index
					
					
					
					OWLObjectProperty propertyToUse = mainProperty;		// by default arguments with no mapping will be using mainProperty
					subject = nTupleIndividual;							// by default, the n-tuple individual is the subject of the property assertion
					OWLIndividual object = factory.getOWLNamedIndividual(argumentValueIRI);	// consider by default that the argument is the object
					
					// extract the properties mapped with this argument
					Collection<IRI> owlPropertiesObjectOf = IRIAwareMultiEntityBayesianNetwork.getIsObjectFromMEBN(mebn, argument);
					Collection<IRI> owlPropertiesSubjectIn = IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(mebn, argument);
					if (owlPropertiesObjectOf != null && !owlPropertiesObjectOf.isEmpty()) {
						// check consistency
						if (owlPropertiesSubjectIn != null && !owlPropertiesSubjectIn.isEmpty()) {
							// this argument is double-mapped (both as object of and subject in)
							Debug.println("The argument " + argument + " of node " + randomVariableFinding 
									+ " is mapped  both as object of " + owlPropertiesObjectOf
									+ ", and subject in " + owlPropertiesSubjectIn);
							// ignore and just prioritize isObjectOf
						}
						Iterator<IRI> iterator = owlPropertiesObjectOf.iterator();
						propertyToUse = factory.getOWLObjectProperty(iterator.next());
						if (iterator.hasNext()) {
							// this argument is mapped twice
							Debug.println("The argument " + argument + " of node " + randomVariableFinding 
									+ " is mapped  multiple times as object of " + owlPropertiesObjectOf);
						}
						// there is no need to change the subject and object, because the argument is the object and the tuple is the subject already
					} else if (owlPropertiesSubjectIn != null && !owlPropertiesSubjectIn.isEmpty()) {
						Iterator<IRI> iterator = owlPropertiesSubjectIn.iterator();
						propertyToUse = factory.getOWLObjectProperty(iterator.next());
						if (iterator.hasNext()) {
							// this argument is mapped twice
							Debug.println("Argument " + argument + " of node " + randomVariableFinding 
									+ " is mapped  multiple times as subject in " + owlPropertiesSubjectIn);
						}
						subject = object; // the subject is the argument
						object = nTupleIndividual;	// the object is the tuple 
					}
					
					if (propertyToUse == null
							|| subject == null
							|| object == null) {
						Debug.println("Could not find valid mapping for argument " + argument + " in " + randomVariableFinding);
						nTupleAxioms.clear();			// we should not add this ntuple
						break; // ignore this finding
					}
					
					if (propertyToUse.getIRI().equals(mainProperty.getIRI())) {
						// we found an argument which is mapped to mainProperty
						numArgumentsMappedWithMainProperty++;
					}
					
					nTupleAxioms.add(factory.getOWLObjectPropertyAssertionAxiom(propertyToUse.asOWLObjectProperty(), subject, object));
				}
				
				// check consistency
				if (numArgumentsMappedWithMainProperty != 1) {
					// the number of arguments 
					Debug.println("There were " + numArgumentsMappedWithMainProperty + " mappings to OWL property " + mainProperty + " in " + randomVariableFinding);
					nTupleAxioms.clear();	// we should not add this ntuple
				}
				
				// add the axioms of this n-tuple to axioms to be included in ontology
				axiomsToInclude.addAll(nTupleAxioms);
				
			}
		} else if (randomVariableFinding.getArguments().length <= 1) { 
			// extract object property
			OWLObjectProperty property = factory.getOWLObjectProperty(iri);
			
			// This seems to be a random variable with "functional" format ( e.g. F(x) = y ) )
			Debug.println(this.getClass(), "Property " + property + " seems to be a function from " + subject + " to " + randomVariableFinding.getState());
			
			// extract the object (value)
			IRI objectIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, randomVariableFinding.getState());
			if (objectIRI == null ) {
				throw new IllegalStateException("MEBN " + mebn + " does not provide the IRI of categorical entity " + randomVariableFinding.getState());
			}
			if (!this.getDefaultOWLReasoner().getRootOntology().containsIndividualInSignature(objectIRI, true)) {
				throw new IllegalStateException("Ontology " + this.getDefaultOWLReasoner().getRootOntology() + " does not provide individual " + objectIRI);
			}
			
			// extract the actual owl individual that represents the range (2nd argument of resident node finding)
			OWLIndividual object = factory.getOWLNamedIndividual(objectIRI);
			if (object == null) {
				// this is unlikely to happen, but some factory implementations may return null individuals...
				throw new IllegalStateException("Could not extract OWL individual with IRI " + objectIRI);
			}
			
			axiomsToInclude.add(factory.getOWLObjectPropertyAssertionAxiom(property.asOWLObjectProperty(), subject, object));
			
			// Note: if property is really functional, then the negative axioms should be automatically inferred by reasoner
		} else {
			// this is a functional n-ary relation (the node is a function with 2 or more arguments)
			// TODO add support for owl data properties
			
			// extract the manager that will control prefixes of individuals to be created in ontology
			PrefixManager prefixManager = getOntologyPrefixManager(getDefaultOWLReasoner().getRootOntology());
			
			// build a name for an OWL individual which will represent the n-tuple. 
			// N-tuple with n>2 needs an individual to hold multiple OWL property assertions, because by default OWL property assertions relate 2 individuals only.
			// Therefore, we are creating a stub individual to use N OWL property assertions in order to indicate that the individuals related to this stub
			// are related by an n-tuple relationship.
			StringBuilder nTupleName = new StringBuilder(FINDING_PREFIX + randomVariableFinding.getNode().getName().toUpperCase() + "_");
			// append the arguments
			for (ObjectEntityInstance findingArgument : randomVariableFinding.getArguments()) {
				// use uppercase by default
				nTupleName.append(findingArgument.getName().toUpperCase() + "_");
			}
			// append the state of the node. At this point, the name should be ending at "_", so there is no need to append additional "_"
			// use uppercase by default
			nTupleName.append(randomVariableFinding.getState().getName().toUpperCase());
			
			// extract the OWL individual with this name. We don't care if it exists already or not.
			OWLNamedIndividual nTupleIndividual = factory.getOWLNamedIndividual(nTupleName.toString(), prefixManager);
			
			// set of axioms for this n-tuple
			Collection<OWLAxiom> nTupleAxioms = new ArrayList<OWLAxiom>();

			// make sure the individual is an owl:Thing
			nTupleAxioms.add(factory.getOWLClassAssertionAxiom(factory.getOWLThing(), nTupleIndividual));

			// extract the main object property. At least one argument should be mapped to it, but if there is some unmapped argument, we'll use this as the default
			OWLObjectProperty mainProperty = factory.getOWLObjectProperty(iri);

			// extract the list of arguments and sort it by argument number
			List<Argument> argumentList = new ArrayList<>(randomVariableFinding.getNode().getArgumentList());
			Collections.sort(argumentList, (arg1, arg2) -> arg1.getArgNumber() - arg2.getArgNumber());
			
			// extract the OWL properties associated with each argument by isSubjectIn and isObjectOf
			for (int i = 0; i < argumentList.size(); i++) {
				Argument argument = argumentList.get(i);
				
				// extract the IRI of the value of current argument (not the argument itself)
				IRI argumentValueIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, randomVariableFinding.getArguments()[i]);	// argument of node and finding are supposedly synchronized by index
				
				
				OWLObjectProperty propertyToUse = mainProperty;		// by default arguments with no mapping will be using mainProperty
				subject = nTupleIndividual;							// by default, the n-tuple individual is the subject of the property assertion
				OWLIndividual object = factory.getOWLNamedIndividual(argumentValueIRI);	// consider by default that the argument is the object
				
				// extract the properties mapped with this argument
				Collection<IRI> owlPropertiesObjectOf = IRIAwareMultiEntityBayesianNetwork.getIsObjectFromMEBN(mebn, argument);
				Collection<IRI> owlPropertiesSubjectIn = IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(mebn, argument);
				if (owlPropertiesObjectOf != null && !owlPropertiesObjectOf.isEmpty()) {
					// check consistency
					if (owlPropertiesSubjectIn != null && !owlPropertiesSubjectIn.isEmpty()) {
						// this argument is double-mapped (both as object of and subject in)
						Debug.println("Argument " + argument + " of node " + randomVariableFinding 
								+ " is mapped  both as object of " + owlPropertiesObjectOf
								+ ", and subject in " + owlPropertiesSubjectIn);
						// ignore and just prioritize isObjectOf
					}
					Iterator<IRI> iterator = owlPropertiesObjectOf.iterator();
					propertyToUse = factory.getOWLObjectProperty(iterator.next());
					if (iterator.hasNext()) {
						// this argument is mapped twice
						Debug.println("Argument " + argument + " of node " + randomVariableFinding 
								+ " is mapped  multiple times as object of " + owlPropertiesObjectOf);
					}
					// there is no need to change the subject and object, because the argument is the object and the tuple is the subject already
				} else if (owlPropertiesSubjectIn != null && !owlPropertiesSubjectIn.isEmpty()) {
					Iterator<IRI> iterator = owlPropertiesSubjectIn.iterator();
					propertyToUse = factory.getOWLObjectProperty(iterator.next());
					if (iterator.hasNext()) {
						// this argument is mapped twice
						Debug.println("Argument " + argument + " of node " + randomVariableFinding 
								+ " is mapped  multiple times as subject in " + owlPropertiesSubjectIn);
					}
					subject = object; // the subject is the argument
					object = nTupleIndividual;	// the object is the tuple 
				}
				
				if (propertyToUse == null
						|| subject == null
						|| object == null) {
					Debug.println("Could not find valid mapping for argument " + argument + " in " + randomVariableFinding);
					nTupleAxioms.clear();			// we should not add this ntuple
					break; // ignore this finding
				}
				
				if (propertyToUse.getIRI().equals(mainProperty.getIRI())) {
					// we found an argument which is mapped to mainProperty. This should not happen in arguments (because main property is reserved for the state of the node)
					Debug.println("Argument " + argument + " in " + randomVariableFinding 
							+ " is mapped to a property specified in " + DEFINESUNCERTAINTYOF + ". Property = " + mainProperty);
					nTupleAxioms.clear();			// we should not add this ntuple
					break; // ignore this finding
				}
				
				nTupleAxioms.add(factory.getOWLObjectPropertyAssertionAxiom(propertyToUse.asOWLObjectProperty(), subject, object));
			}	// end of for
			
			// extract the IRI of the owl individual which represents the state of this finding
			IRI objectIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, randomVariableFinding.getState());
			// extract the owl individual from this IRI
			OWLNamedIndividual object = null;
			if (objectIRI != null) {
				object = factory.getOWLNamedIndividual(objectIRI);
			} else {
				// create a new one if it did not exist
				object = factory.getOWLNamedIndividual(randomVariableFinding.getState().getName(), prefixManager);
				objectIRI = object.getIRI();
				IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, randomVariableFinding.getState(), objectIRI);
			}
			
			// add axiom to connect tuple with the state of the node;
			nTupleAxioms.add(factory.getOWLObjectPropertyAssertionAxiom(mainProperty.asOWLObjectProperty(), nTupleIndividual, object));
			
			// add the axioms of this n-tuple to axioms to be included in ontology
			axiomsToInclude.addAll(nTupleAxioms);
		}
		
		// add axioms and apply changes
		if (!axiomsToInclude.isEmpty()) {
			addFindingAxioms(randomVariableFinding, axiomsToInclude);
			Debug.println(this.getClass(), "Added finding " + randomVariableFinding + " to property " + iri + " and subject " + subject);
		} else {
			Debug.println(this.getClass(), "No axiom could be generated from random variable finding " + randomVariableFinding);
		}

	}

	/** Adds to the ontology what states a finding. */
	protected void addFindingAxioms(RandomVariableFinding finding, Set<OWLAxiom> axioms) {
		this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().addAxioms(this.getDefaultOWLReasoner().getRootOntology(), axioms);
	}

	/**
	 * Insert a type assertion that is represented by this
	 * {@link RandomVariableFinding}. Currently, only the
	 * {@link OWLRDFVocabulary#RDF_TYPE} is supported
	 * 
	 * @param randomVariableFinding : the finding specification. The 1st argument is
	 *                              assumed to be the individual, and the 2nd
	 *                              argument is assumed to be the type (which may be
	 *                              a punning of OWL individual and OWL class).
	 * @param rdfTypeIRI            : current implementation only supports
	 *                              {@link OWLRDFVocabulary#RDF_TYPE}
	 * 
	 * @see #supportsRDFType()
	 * @see #getDefaultMEBN()
	 * @see #getDefaultOWLReasoner()
	 */
	public void insertTypeRandomVariableFinding(RandomVariableFinding randomVariableFinding, IRI rdfTypeIRI) {

		if (!supportsRDFType()) {
			Debug.println(getClass(), "Skipping finding to a type property: " + rdfTypeIRI);
			return;
		}
		if (!rdfTypeIRI.equals(OWLRDFVocabulary.RDF_TYPE.getIRI())) {
			throw new UnsupportedOperationException("Unsupported type IRI: " + rdfTypeIRI);
		}
		if (randomVariableFinding.getArguments().length < 1
				|| randomVariableFinding.getNode().getArgumentList().isEmpty()) {
			throw new UnsupportedOperationException(
					"Expected some argument in random variable finding: " + randomVariableFinding);
		}

		// extract the data factory to obtain the owl property
		OWLReasoner reasoner = this.getDefaultOWLReasoner();
		OWLOntology ontology = reasoner.getRootOntology();
		OWLDataFactory factory = ontology.getOWLOntologyManager()
				.getOWLDataFactory();

		// extract the instance of MEBN we are working with
		MultiEntityBayesianNetwork mebn = getDefaultMEBN();

		// check if 1st argument is a type in "subject -> rdf:type -> type"
		Collection<IRI> isObjectFrom = IRIAwareMultiEntityBayesianNetwork.getIsObjectFromMEBN(mebn,
				randomVariableFinding.getNode().getArgumentList().get(0));
		boolean isArg1Type =
				// if there is no mapping, then arg1 is the subject (individual)
				(isObjectFrom != null)
						// if there is a mapping indicating that arg1 is an object, then it is a type
						&& isObjectFrom.stream().anyMatch(iri -> iri.equals(rdfTypeIRI));

		// extract the IRIs of the subject (individual) and class (type)...

		// extract the IRI of the 1st parameter (1st argument)
		IRI param1IRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn,
				randomVariableFinding.getArguments()[0]);

		// extract the IRI of the 2nd parameter (argument 2 or return value)
		IRI param2IRI = null;
		if (randomVariableFinding.getArguments().length >= 2) {
			// the parameter is the 2nd argument
			param2IRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn,
					randomVariableFinding.getArguments()[1]);
		} else if (randomVariableFinding.getState() != null) {
			// use the return value as the parameter
			param2IRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, randomVariableFinding.getState());
			if (param2IRI == null) {
				// retry by searching an object entity instance
				ObjectEntityInstance instance = mebn.getObjectEntityContainer()
						.getEntityInstanceByName(randomVariableFinding.getState().getName());
				if (instance == null) {
					param2IRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, instance);
				}
			}
			if (param2IRI == null) {
				// retry by searching a categorical entity
				try {
					CategoricalStateEntity instance = mebn.getCategoricalStatesEntityContainer()
							.getCategoricalState(randomVariableFinding.getState().getName());
					if (instance == null) {
						param2IRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, instance);
					}
				} catch (CategoricalStateDoesNotExistException e) {
					Debug.println(getClass(), randomVariableFinding.getState() + " is not a categorical entity.", e);
				}
			}
		} // else there is no argument nor value to extract

		// one of the parameter is a class (type), another is an individual (subject)
		IRI classIRI = null;
		IRI subjectIRI = null;
		if (isArg1Type) {
			// the 1st argument is the type,
			classIRI = param1IRI;
			// either the 2nd argument or the return value is the subject
			subjectIRI = param2IRI;
		} else {
			// the 1st argument is the subject,
			subjectIRI = param1IRI;
			// either the 2nd argument or the return value is the type
			classIRI = param2IRI;
		}

		// some assertions
		if (classIRI == null) {
			throw new IllegalStateException("The MTheory" + mebn + " does not provide the IRI of class/type assertion "
					+ randomVariableFinding);
		}
		// skip owl:Thing because it is always implicitly asserted
		if (factory.getOWLThing().getIRI().equals(classIRI)) {
			Debug.println(getClass(), "Skipping an assertion to owl:Thing: " + randomVariableFinding);
			return;
		}
		if (classIRI.toString().startsWith(PROWL2_NAMESPACEURI)) {
			Debug.println(getClass(),
					"Skipping an assertion of an Object entity to pr-owl2 type: " + randomVariableFinding);
			return;
		}
		if (subjectIRI == null) {
			throw new IllegalStateException("The MTheory" + mebn
					+ " does not provide the IRI of object entity individual of the class/type assertion "
					+ randomVariableFinding);
		}
		if (!this.getDefaultOWLReasoner().getRootOntology().containsIndividualInSignature(subjectIRI,
				Imports.INCLUDED)) {
			throw new IllegalStateException("Ontology " + this.getDefaultOWLReasoner().getRootOntology().getOntologyID().getOntologyIRI()
					+ " does not provide individual " + subjectIRI + ". The random variable finding was: " + randomVariableFinding);
		}

		// extract the actual owl individual that represents the subject
		OWLIndividual subject = factory.getOWLNamedIndividual(subjectIRI);
		if (subject == null) {
			// this is unlikely to happen, but some factory implementations may return null
			throw new IllegalStateException("Unable to extract OWL individual with IRI " + subjectIRI);
		}
		
		// insert the type assertion if it is not asserted yet
		OWLClass classToAssert = factory.getOWLClass(classIRI);
		if (!reasoner.getTypes(subject.asOWLNamedIndividual(), false).containsEntity(classToAssert)) {
			ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLClassAssertionAxiom(
					// this class IRI can be a punning of OWL class & individual
					classToAssert, subject));
		}
	}

	/**
	 * In this implementation, saving the ontology and saving the findings are the same operation. So,
	 * this method just calls {@link #saveFindings(MultiEntityBayesianNetwork, File)}
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#saveGenerativeMTheory(unbbayes.prs.mebn.MultiEntityBayesianNetwork, java.io.File)
	 * @see #saveFindings(MultiEntityBayesianNetwork, File)
	 */
	public void saveGenerativeMTheory(MultiEntityBayesianNetwork mebn, File file) {
//		this.saveFindings(mebn, file);
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#saveFindings(unbbayes.prs.mebn.MultiEntityBayesianNetwork, java.io.File)
	 */
	public void saveFindings(MultiEntityBayesianNetwork mebn, File file) {
		Debug.println(this.getClass(), "Attempting to save knowledge base of " + mebn);
		
		// clear garbage
		clearKnowledgeBase();

		// refill definitions
		for(ObjectEntity entity: mebn.getObjectEntityContainer().getListEntity()){
			this.createEntityDefinition(entity);
		}
		for(MFrag mfrag: mebn.getDomainMFragList()){
			for(ResidentNode resident: mfrag.getResidentNodeList()){
				this.createRandomVariableDefinition(resident);
			}
		}
		
		// re-insert removed entity instances
//		for(ObjectEntityInstance instance: mebn.getObjectEntityContainer().getListEntityInstances()){
//			 this.insertEntityInstance(instance); 
//		}
		// iterate on object entities instead of mebn.getObjectEntityContainer().getListEntityInstances()
		// because we may need to assert multiple classes for each instance
		// (instance may have multiple different types)
		for(ObjectEntity entity: mebn.getObjectEntityContainer().getListEntity()){
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				this.insertEntityInstance(instance); 
			}
		}

		// re-insert findings
		// TODO use a map instead of cubic search
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (IResidentNode residentNode : mfrag.getResidentNodeList()) {
				for (RandomVariableFinding finding : residentNode.getRandomVariableFindingList()) {
					this.insertRandomVariableFinding(finding);
				}
			}
		}

		// open-world assumption of DL causes problems when solving negations 
		// (i.e., the Boolean NOT operator).
		// some of the problems can be avoided if individuals are explicitly disjoint.
		if (isMakeAllIndividualsDifferent()) {
			IPROWL2ModelUser.makeAllIndividualsDifferent(this.getDefaultOWLReasoner().getRootOntology());
		}

		if (file == null) {
			try {
				saveOverItsFile(this.getDefaultOWLReasoner().getRootOntology());
			} catch (OWLOntologyStorageException | IOException e) {
				OWLReasoner reasoner = this.getDefaultOWLReasoner();
				if (reasoner != null) {
					throw new IllegalArgumentException("Could not save current ontology: " + reasoner.getRootOntology(),
							e);
				} else {
					throw new IllegalArgumentException("Could not save current ontology. Associated reasoner was null.",
							e);
				}
			}
		} else {
			// this code should only be called if this.supportsLocalFile(false) == true
			// warn programmer that this is an unexpected operation...
			Debug.println("WARNING: attempting to save ontology as different file " + file
					+ ". This may cause synchronization problems between the deterministic and probabilistic parts of the ontology.");
			try {
				this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager()
						.saveOntology(this.getDefaultOWLReasoner().getRootOntology(), IRI.create(file));
			} catch (OWLOntologyStorageException e) {
				throw new RuntimeException(e);
			}
		}
	}

	/** Saves an ontology where it came from. The old file stays if writing fails, as with File &gt; Save. */
	private static void saveOverItsFile(OWLOntology ontology) throws OWLOntologyStorageException, IOException {
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		IRI document = manager.getOntologyDocumentIRI(ontology);
		if (!"file".equals(document.getScheme())) {
			manager.saveOntology(ontology);
			return;
		}
		ByteArrayOutputStream content = new ByteArrayOutputStream();
		manager.saveOntology(ontology, content);
		SafeSave.write(new File(document.toURI()), content.toByteArray());
	}

	/**
	 * This method reloads and synchronizes the reasoner instead of doing the actual loading of OWL ontologies.
	 * This is in order to provide the a feature for synchronizing the reasoner using a button for loading KB from file.
	 * This method will invoke {@link #syncReasoner(OWLReasoner, boolean)}
	 * for {@link #getDefaultOWLReasoner()}
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#loadModule(java.io.File, boolean)
	 */
	public void loadModule(File file, boolean findingModule) throws UBIOException {
		// ignore findingModule because the interface does not specify what it is...
		
		// ignore file
		
		// resync reasoner if not synchronized already
		// false := do not resync if synchronized already
		this.syncReasoner(getDefaultOWLReasoner(), false);	
		
		// TODO make sure all individuals in same class hierarchy are disjoint
		
		// TODO reload Object entities to MEBN
	}
	

	/**
	 * Forces an OWL reasoner to sync
	 * with  {@link #getDefaultPrecomputedInferenceTypes()}
	 * as configuration.
	 * @param reasoner : reasoner to sync
	 * @param force: if true, this will force resync regardless of whether preprocessing was already performed
	 * @see #loadModule(File, boolean)
	 * @see #getDefaultPrecomputedInferenceTypes()
	 */
	public void syncReasoner(OWLReasoner reasoner, boolean force) {
		
		if (!force 
				&& isSynchronized(reasoner)) {
			getLogger().debug("Attempted to sync a reasoner which is already synchronized.");
			return;
		}
		
		reasoner.flush();
		
//		reasoner.precomputeInferences(InferenceType.values());	// sync everything
		
		// only synchronize elements that we use
		reasoner.precomputeInferences(getDefaultPrecomputedInferenceTypes());
	};

	/**
	 * @param reasoner 
	 * @return true if reasoner is initialized
	 * @see #syncReasoner(OWLReasoner)
	 * @see #getDefaultPrecomputedInferenceTypes()
	 */
	public boolean isSynchronized(OWLReasoner reasoner) {
		// we are assuming that #syncReasoner is used for sync, so check same pre-computed set
		int numPrecomputedInferences = 0;
		for (InferenceType inferenceType : getDefaultPrecomputedInferenceTypes()) {
			if (reasoner.isPrecomputed(inferenceType)) {
				numPrecomputedInferences++;
			}
		}
		// consider it synchronized if the majority of the inference types were precomputed
		return numPrecomputedInferences > (getDefaultPrecomputedInferenceTypes().length/2f);
	}

	/**
	 * TODO looks like the SSBN algorithm is not using this method at all... Check if this is required for backward compatibility...
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#existEntity(java.lang.String)
	 */
	public boolean existEntity(String name) {
		
		// check if we can parse name of entity as expression
		try {
			return this.parseExpression(name).asOWLClass().isOWLClass();
		} catch (Exception e) {
			Debug.println(getClass(), "Unable to parse " + name + " as class expresion. Retrying by checking cache of IRIs...");
		}
		
		// let's try the IRI cache (the IRIs stored in mebn)
		try {
			// TODO stop using exhaustive search (well.. at least this is linear...)
			for (IRI iri : ((IRIAwareMultiEntityBayesianNetwork)this.getDefaultMEBN()).getIriMap().values()) {
				try {
					String iriString = iri.toString();
					if (iriString.substring(iriString.lastIndexOf('#') + 1).equals(name)) {	// should we ignore case?
						// because the string after # is the name of the OWL object, then if it matches we found it.
						return true;
					}
				} catch (Exception e) {
					Debug.println(getClass(), "Error looking for fragment in IRI", e);
					continue;
				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Error when searing ontologies IRIs", e);
		}
		
		// nothing found
		return false;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#searchFinding(unbbayes.prs.mebn.ResidentNode, java.util.Collection)
	 */
	@SuppressWarnings("deprecation")
	public StateLink searchFinding(ResidentNode resident, Collection<OVInstance> listArguments) {
		
		// initial assertions
		if (resident == null) {
			// it is impossible to search a finding if no variable is provided
			Debug.println(this.getClass(), "Attempted to search finding for null resident node.");
			return null;
		}
		if (resident.getArgumentList() == null || listArguments == null) {
			throw new IllegalArgumentException("This knowledge base cannot handle resident nodes with null arguments. Resident node = " + resident);
		}
		
		// check cache
		if (this.getFindingCache() != null) {
			Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
			if (cachedFindings != null) {
				// there is a finding for resident, but the arguments may be different. Check if there is a finding for that arguments
				Optional<StateLink> valueOfFinding = this.getValueFromMapWithCollectionAsKey(cachedFindings, listArguments);
				if (valueOfFinding != null) {
					// found in cache
					Debug.println(getClass(), resident + " is cached and its value is " + (valueOfFinding.isPresent()?"non-null":"null"));
					// return null if cache was explicitly null
					return valueOfFinding.orElse(null);
				} // else value was not in cache
			}
		}
		
		if (resident.getArgumentList().size() != listArguments.size()) {
			throw new IllegalArgumentException("Findings of " + resident + " should have " + resident.getArgumentList().size() + " arguments.");
		}
		
		// from now on, resident.getArgumentList().size() == listArguments.size()
		if (listArguments.size() <= 0) {
			// This version cannot represent resident nodes with no arguments
			throw new IllegalArgumentException("This knowledge base cannot handle resident nodes with 0 arguments. Resident node = " + resident);
		}
		
//		if (listArguments.size() > 2) {
//			// This version cannot handle findings for resident nodes with more than 2 arguments
////			throw new IllegalArgumentException("This knowledge base cannot handle resident nodes repesenting n-ary relationships with n > 2. Resident node = " + resident);
//			Debug.println(this.getClass(), "This knowledge base cannot handle resident nodes repesenting n-ary relationships with n > 2. Resident node = " + resident);
//			return null;
//		}
		
		// extract reasoner and ontology
		OWLReasoner reasoner = this.getDefaultOWLReasoner();
		if (reasoner == null) {
			throw new IllegalStateException("No OWL reasoner provided.");
		}
		OWLOntology ontology = reasoner.getRootOntology();
		
		// extract IRI of the property pointed by the resident node
		IRI propertyIRI = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(this.getDefaultMEBN(), resident);
		if (propertyIRI == null) {
			throw new IllegalStateException(this.getDefaultMEBN() + " does not contain references to the OWL property related to resident node " + resident);
		}
		if (!ontology.containsObjectPropertyInSignature(propertyIRI, true)
				&& !ontology.containsDataPropertyInSignature(propertyIRI, true)) {
//			throw new IllegalStateException("Ontology " + ontology + " does not contain OWL property " + propertyIRI);
			Debug.println(getClass(), "Ontology " + ontology.getOntologyID().getOntologyIRI() + " does not contain OWL property " + propertyIRI);
			return null;
		}
		
		// extract the factory to obtain the owl property
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();
		
		// do different handling accordingly to number of parameters and type of the states of node
		if (listArguments.size() <= 1) {
			// this is either a functional format (e.g. F(x) = y) or a boolean data property
			
			if (resident.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES) {
				
				OWLNamedIndividual subject = null; // This variable holds the subject (the individual of the 1st argument)
				
				// Holy shit! The SSBN algorithm is discarding instances of ObjectEntityInstance and translating it to OVInstances with no references to the original!! 
				// So we lost the references to the original IRI!!
				// TODO fix the way SSBN algorithm is implemented, so that the OrdinaryVariableInstance is not discarded when OVInstance is created (e.g. use wrapper/adapter).
				// Note: queries by names can also be done, but in this case we have to perform 2 queries (i.e. test if true and test if false - because of open-world assumption)
				try {
					// look for the object entity instance
					ObjectEntityInstance entityInstance = this.getDefaultMEBN().getObjectEntityContainer().getEntityInstanceByName(listArguments.iterator().next().getEntity().getInstanceName());
					IRI subjectIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(this.getDefaultMEBN(), entityInstance);
					// TODO should we check if subject exists?
					subject = factory.getOWLNamedIndividual(subjectIRI);
				} catch (Exception e) {
					throw new IllegalStateException("Could not extract the subject of property " + propertyIRI + " from MEBN " + this.getDefaultMEBN(), e);
				}
				
				if (subject == null) {
					throw new IllegalStateException("Could not extract the subject of property " + propertyIRI + " from MEBN " + this.getDefaultMEBN());
				}
				
				// This is a property with 1 argument (subject) to a boolean value. Let's use data property to look for its value
				OWLDataProperty property = factory.getOWLDataProperty(propertyIRI);
				
				// search values using reasoner
				Set<OWLLiteral> booleanLiterals = reasoner.getDataPropertyValues(subject, property);
				if (booleanLiterals != null) {
					for (OWLLiteral owlLiteral : booleanLiterals) {
						try {
							// use only the first boolean value found
							// TODO what should we do if there are 2 or more values and OWL reasoner says it is OK?
							if (owlLiteral.isBoolean()) {
								StateLink link = resident.getPossibleValueByName(String.valueOf(owlLiteral.parseBoolean())); 
								if (link != null) {
									Debug.println(this.getClass(), "The value of  " + resident + " is " + link);
									// cache finding
									if (this.getFindingCache() != null) {
										Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
										if (cachedFindings == null) {
											cachedFindings = new HashMap<Collection<OVInstance>, StateLink>();
										}
										cachedFindings.put(listArguments, link);
										this.getFindingCache().put(resident, cachedFindings);
									}
									return link;
								}
							}
						} catch (Exception e) {
							Debug.println(this.getClass(), "Failed to convert value " + owlLiteral + " to a StateLink for resident node " + resident, e);
							continue;
						}
						Debug.println(this.getClass(), "Failed to convert value " + owlLiteral + " to a StateLink for resident node " + resident);
					}
				}
			} else {
				
				// This one has "functional" format (F(x) = y). Let's extract the property (the function "F" in F(x) = y).
				OWLObjectProperty property = factory.getOWLObjectProperty(propertyIRI);
				
				String expression = null;	// this variable will be filled with an expression to query the unknown variable
				
				// extract the isSubjectIn or isObjectIn relations
				Map<Argument, Map<OWLProperty, Integer>> argumentMappings = getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(resident, resident.getMFrag().getMultiEntityBayesianNetwork(), ontology);
				if (argumentMappings != null) {
					// extract the mapping of the only argument
					Map<OWLProperty, Integer> singleArgMap = argumentMappings.get(resident.getArgumentList().get(0));
					if (singleArgMap != null) {
						// checking consistency
						if (singleArgMap.size() != 1) {
							throw new IllegalArgumentException("Found " + singleArgMap.size() + " mappings to arguments of node " + resident);
						}
						if (!singleArgMap.keySet().iterator().next().equals(property)) {
							throw new IllegalArgumentException("Node " + resident + " is defining uncertainty of " + property 
									+ ", but its argument was mapped to owl property " + singleArgMap.keySet().iterator().next());
						}
						// at this pint, we know there are 1 argument and 1 mapping
						if (singleArgMap.values().iterator().next().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							expression = this.extractName(property) + " value " + listArguments.iterator().next().getEntity().getInstanceName();
						}	// if argument is either subject or unknown, then use default behavior
					} // Argument was not mapped with isSubjectIn or isObjectIn. Assume default
				}
				
				if (expression == null) {	// use default
					// create an expression that queries the value of "y" in F(x) = y (note: F is the property and x is the 1st argument)
					// this is done by just asking G(x) where G is the inverse of F
					expression = "inverse " + this.extractName(property) + " value " + listArguments.iterator().next().getEntity().getInstanceName();
					Debug.println(this.getClass(), "Expression: " + expression);
				}
				
				StateLink link = this.getEntityStateLinkFromExpression(expression, reasoner, resident);
				
				// cache finding
				if (this.getFindingCache() != null) {
					Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
					if (cachedFindings == null) {
						cachedFindings = new HashMap<Collection<OVInstance>, StateLink>();
					}
					cachedFindings.put(listArguments, link);
					this.getFindingCache().put(resident, cachedFindings);
				}
				return link;
			}
		} else if ((listArguments.size() == 2) && (resident.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES)) {
			// 2 arguments. This is a simple binary relationship
			
			// this is binary relationship, so let's use owl object property
			OWLObjectProperty property = factory.getOWLObjectProperty(propertyIRI);
			
			// extract the name of subject and object (i.e. the first and the second arguments respectively)
			String subjectName = null;
			String objectName = null;
			
			// Note that at this point we shall have only 2 arguments

			// extract the values of the arguments
			Iterator<OVInstance> it = listArguments.iterator();
			subjectName = it.next().getEntity().getInstanceName();
			objectName = it.next().getEntity().getInstanceName();
			
			
			// use subjectOf and objectOf in order to decide which one is subject and which one is object
			
			// extract the isSubjectIn or isObjectIn relations
			Map<Argument, Map<OWLProperty, Integer>> argumentMappings = getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(resident, resident.getMFrag().getMultiEntityBayesianNetwork(), ontology);
			if (argumentMappings != null) {
				// we know that at this point the resident node has 2 arguments (because the number of arguments in resident and number of entries in listArguments match)
				Map<OWLProperty, Integer> argMap1 = argumentMappings.get(resident.getArgumentList().get(0)); // extract the mapping of the 1st argument
				if (argMap1 != null) {
					// checking consistency
					if (argMap1.size() != 1) {
						throw new IllegalArgumentException("Found " + argMap1.size() + " mappings to 1st argument of node " + resident);
					}
					if (!argMap1.keySet().iterator().next().equals(property)) {
						throw new IllegalArgumentException("Node " + resident + " is defining uncertainty of " + property 
								+ ", but its 1st argument was mapped to owl property " + argMap1.keySet().iterator().next());
					}
					// at this point, we know there is 1 mapping to this argument
					if (argMap1.values().iterator().next().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
						// 1st argument is object, so swap the subjectName and objectName (because at this point the subject was assumed to be the 1st argument)
						String temp = objectName;
						objectName = subjectName;
						subjectName = temp;
					}	// if argument is either subject or unknown, then use default behavior
				} 
				Map<OWLProperty, Integer> argMap2 = argumentMappings.get(resident.getArgumentList().get(1)); // extract the mapping of the 2nd argument
				if (argMap2 != null) {
					// checking consistency
					if (argMap2.size() != 1) {
						throw new IllegalArgumentException("Found " + argMap2.size() + " mappings to 2nd argument of node " + resident);
					}
					if (!argMap2.keySet().iterator().next().equals(property)) {
						throw new IllegalArgumentException("Node " + resident + " is defining uncertainty of " + property 
								+ ", but its 2nd argument was mapped to owl property " + argMap2.keySet().iterator().next());
					}
					// at this point, we know there is 1 mapping to this argument
					if (argMap2.values().iterator().next().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
						// 2nd argument is subject, so swap the subjectName and objectName (because at this point the subject was assumed to be the 1st argument)
						String temp = objectName;
						objectName = subjectName;
						subjectName = temp;
					}	// if argument is either subject or unknown, then use default behavior
				}
			}
			
			
			// create an expression that returns the subject if the subject has a link to object. Empty otherwise
			String expressionToParse = "{" +  subjectName + "}" + " that " + this.extractName(property) + " value " + objectName ;
			Debug.println(this.getClass(), "Expression: " + expressionToParse);
			
			// because we are in open-world assumption, we must check if individuals "are" related, "never" related or "unknown"

			StateLink link = this.getBooleanStateLinkFromExpression(expressionToParse, reasoner, resident, true);
			if (link != null) {
				// cache finding
				if (this.getFindingCache() != null) {
					Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
					if (cachedFindings == null) {
						cachedFindings = new HashMap<Collection<OVInstance>, StateLink>();
					}
					cachedFindings.put(listArguments, link);
					this.getFindingCache().put(resident, cachedFindings);
				}
				
				return link;
			}

			// perform the second query to check if they are "never" related
			expressionToParse = "{" +  subjectName + "}" + " that not ( " + this.extractName(property) + " value " + objectName + " )" ;
			Debug.println(this.getClass(), "Expression: " + expressionToParse);

			link = this.getBooleanStateLinkFromExpression(expressionToParse, reasoner, resident, false);
			if (link != null) {
				// cache finding
				if (this.getFindingCache() != null) {
					Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
					if (cachedFindings == null) {
						cachedFindings = new HashMap<Collection<OVInstance>, StateLink>();
					}
					cachedFindings.put(listArguments, link);
					this.getFindingCache().put(resident, cachedFindings);
				}
			}
			return link;
			
			// ok, reasoner cannot say if it is either true or false
		} else if (resident.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES) {
			// this is a boolean n-ary relationship with n > 2
			
			// Extract the OWL object property pointed by definesUncertaintyOf.
			// At least 1 argument must be using it either in subjectIn or objectIn. 
			// If not, by default the 1st unspecified argument will be considered as the subject of this property
			OWLObjectProperty mainProperty = factory.getOWLObjectProperty(propertyIRI);
			
			// get the owl properties related (by subjectIn or objectIn) to the arguments of this node
			Map<Argument, Map<OWLProperty, Integer>> propertiesPerArgument = getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(resident, resident.getMFrag().getMultiEntityBayesianNetwork(), ontology);
			if (propertiesPerArgument == null || propertiesPerArgument.isEmpty()) {
				// a node with no arguments mapped to OWL properties cannot have findings anyway
				Debug.println(getClass(), "There is no mapping specified for n-ary relationship of node " + resident);
				return null;
			}
			if (propertiesPerArgument.size() != resident.getArgumentList().size()) {
				Debug.println(getClass(), "The n-ary relationship of node " + resident + " is not fully mapped to OWL properties.");
				return null;
			}
			
			// translate the mapping to a map of ordinary variables to properties, because listArguments uses ordinary variables as reference
			Map<OrdinaryVariable, Map<OWLProperty, Integer>> propertiesPerOV = new HashMap<OrdinaryVariable, Map<OWLProperty,Integer>>();
			for (Entry<Argument, Map<OWLProperty, Integer>> entry : propertiesPerArgument.entrySet()) {
				propertiesPerOV.put(entry.getKey().getOVariable(), entry.getValue());
			}
			
			// from the mapping, create an expression that returns the subject if the subject has a link to object.
			// example 1: inverse inv_MTI value Slow and inverse inv_MTI_RPT value Rpt2 and inverse inv_MTI_T value T1
			// example 2: MTI value Fast and MTI_RPT value Rpt1 and MTI_T value T1
			String expressionToParse = "";
			// Note: we already checked at the beginning of this method that listArgument.size() == resident.getArgumentList().size()
			for (Iterator<OVInstance> iterator = listArguments.iterator(); iterator.hasNext(); ) {
				// I'm using an explicit iterator, because expressionToParse shall include an "and" at the end of expression
				OVInstance argInstance = iterator.next();
				
				// if there is no valid mapping, use default (use the one in definesUncertaintyOf, and isSubjectIn)
				OWLProperty property = mainProperty;
				boolean isSubjectIn = true;
				// check if there is any argument without mapping. If not, use default behavior (use the property specified in definesUncertaintyOf)
				Map<OWLProperty, Integer> propertyMap = propertiesPerOV.get(argInstance.getOv());
				if (propertyMap != null) {
					// Note: the signature allows multiple mappings per argument, but here we use only 1 (the first one which is not IMappingArgumentExtractor.UNDEFINED_CODE). 
					for (Entry<OWLProperty, Integer> entry : propertyMap.entrySet()) {
						if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							isSubjectIn = false;
							property = entry.getKey();
							break;
						} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
							isSubjectIn = true;
							property = entry.getKey();
							break;
						} 
						// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
					}
				}
				
				expressionToParse += (isSubjectIn?"inverse ":"") + this.extractName(property) + " value " + argInstance.getEntity().getInstanceName();
				if (iterator.hasNext()) {
					// if this is not the last argument, we shall join expressions with an "and" operation
					expressionToParse += " and ";
				}
			}
			
			Debug.println(this.getClass(), "Expression: " + expressionToParse);
			
			// because we are in open-world assumption, we must check if individuals "are" related, "never" related or "unknown"

			StateLink link = this.getBooleanStateLinkFromExpression(expressionToParse, reasoner, resident, true);
			
			if (link != null) {
				// cache finding
				if (this.getFindingCache() != null) {
					Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
					if (cachedFindings == null) {
						cachedFindings = new HashMap<Collection<OVInstance>, StateLink>();
					}
					cachedFindings.put(listArguments, link);
					this.getFindingCache().put(resident, cachedFindings);
				}
				
				return link;
			}
			

			// perform the second query to check if they are "never" related
			expressionToParse = "not ( " + expressionToParse + " )";
			Debug.println(this.getClass(), "Expression: " + expressionToParse);

			link = this.getBooleanStateLinkFromExpression(expressionToParse, reasoner, resident, false);
			if (link != null) {
				// cache finding
				if (this.getFindingCache() != null) {
					Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
					if (cachedFindings == null) {
						cachedFindings = new HashMap<Collection<OVInstance>, StateLink>();
					}
					cachedFindings.put(listArguments, link);
					this.getFindingCache().put(resident, cachedFindings);
				}
			}
			return link;
			
		} else { 
			// this is a n-ary function, with 2 or more arguments and 1 non-boolean return type
			
			// Extract the OWL object property pointed by definesUncertaintyOf.
			// By default, this object property relates the n-ary object to the state of the resident node (we cannot specify the inverse).
			OWLObjectProperty mainProperty = factory.getOWLObjectProperty(propertyIRI);
			
			// get the owl properties related (by subjectIn or objectIn) to the arguments of this node
			Map<Argument, Map<OWLProperty, Integer>> propertiesPerArgument = getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(resident, resident.getMFrag().getMultiEntityBayesianNetwork(), ontology);
			if (propertiesPerArgument == null || propertiesPerArgument.isEmpty()) {
				// a node with no arguments mapped to OWL properties cannot have findings anyway
				Debug.println(getClass(), "There is no mapping specified for n-ary relationship of node " + resident);
				return null;
			}
			if (propertiesPerArgument.size() != resident.getArgumentList().size()) {
				Debug.println(getClass(), "The n-ary relationship of node " + resident + " is not fully mapped to OWL properties.");
				return null;
			}
			
			// translate the mapping to a map of ordinary variables to properties, because listArguments uses ordinary variables as reference
			Map<OrdinaryVariable, Map<OWLProperty, Integer>> propertiesPerOV = new HashMap<OrdinaryVariable, Map<OWLProperty,Integer>>();
			for (Entry<Argument, Map<OWLProperty, Integer>> entry : propertiesPerArgument.entrySet()) {
				propertiesPerOV.put(entry.getKey().getOVariable(), entry.getValue());
			}
			
			// from the mapping, create an expression that returns the subject if the subject has a link to object.
			// example 1: inverse MTI some  (MTI_RPT value Rpt1 and MTI_T value T1)
			// example 2: inverse MTI some  (inverse inv_MTI_RPT value Rpt2 and inverse inv_MTI_T value T1)
			String expressionToParse = "inverse " + this.extractName(mainProperty) + " some ( ";
			// Note: we already checked at the beginning of this method that listArgument.size() == resident.getArgumentList().size()
			for (Iterator<OVInstance> iterator = listArguments.iterator(); iterator.hasNext(); ) {
				// I'm using an explicit iterator, because expressionToParse shall not include an "and" at the end of expression
				OVInstance argInstance = iterator.next();
				
				OWLProperty property = null; // if there is no valid mapping, property will be null
				boolean isSubjectIn = true;
				
				// check if there is any argument without mapping. If not, use default behavior (use the property specified in definesUncertaintyOf)
				Map<OWLProperty, Integer> propertyMap = propertiesPerOV.get(argInstance.getOv());
				if (propertyMap != null) {
					// Note: the signature allows multiple mappings per argument, but here we use only 1 (the first one which is not IMappingArgumentExtractor.UNDEFINED_CODE). 
					for (Entry<OWLProperty, Integer> entry : propertyMap.entrySet()) {
						if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							isSubjectIn = false;
							property = entry.getKey();
							break;
						} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
							isSubjectIn = true;
							property = entry.getKey();
							break;
						} 
						// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
					}
				}
				if (property == null) {
					throw new IllegalArgumentException("Argument " + argInstance + " of " + resident + " has no mapping to OWL property.");
				}
				
				expressionToParse += (isSubjectIn?"inverse ":"") + this.extractName(property) + " value " + argInstance.getEntity().getInstanceName();
				if (iterator.hasNext()) {
					// if this is not the last argument, we shall join expressions with an "and" operation
					expressionToParse += " and ";
				}
			}
			expressionToParse += " )";
			
			Debug.println(this.getClass(), "Expression: " + expressionToParse);
			
			StateLink link = this.getEntityStateLinkFromExpression(expressionToParse, reasoner, resident);
			
			// cache finding
			if (this.getFindingCache() != null) {
				Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
				if (cachedFindings == null) {
					cachedFindings = new HashMap<Collection<OVInstance>, StateLink>();
				}
				cachedFindings.put(listArguments, link);
				this.getFindingCache().put(resident, cachedFindings);
			}
			
			// TODO In open-world assumption, do we need to perform a second query to check if they are "never" related?
			return link;
		}
		
		// nothing found
		Debug.println(this.getClass(), "No value for  " + resident + " found.");
		// cache finding
		if (this.getFindingCache() != null) {
			Map<Collection<OVInstance>, StateLink> cachedFindings = this.getFindingCache().get(resident);
			if (cachedFindings == null) {
				cachedFindings = new HashMap<Collection<OVInstance>, StateLink>();
			}
			cachedFindings.put(listArguments, null);
			this.getFindingCache().put(resident, cachedFindings);
		}
		return null;
	}

	/**
	 * This is used in {@link #searchFinding(ResidentNode, Collection)} in order to convert manchester-DL syntax formula to 
	 * {@link StateLink}, only for boolean nodes.
	 * @param expression: expression in manchester-DL syntax. If individuals matching this expression exists, then this method will
	 * return stateToReturn.
	 * @param reasoner: DL reasoner to be used for resolving the DL query. 
	 * @param resident : the resident node whose {@link StateLink} will be considered as being the finding. Must be boolean node.
	 * @param stateToReturn: the method will return {@link StateLink} representing this boolean value if any OWL individual matching
	 * expression is found. If null is passed, then it will be considered as being the special boolean state "absurd".
	 * @return a {@link StateLink} representing the boolean state stateToReturn. Null if no OWL individual matches expression.
	 */
	private StateLink getBooleanStateLinkFromExpression( String expressionToParse, OWLReasoner reasoner, ResidentNode resident, Boolean stateToReturn) {

		if (!getOWLIndividuals((expressionToParse), reasoner,reasoner.getRootOntology()).isEmpty()) {
			// they are related
			StateLink link = resident.getPossibleValueByName((stateToReturn==null)?"absurd":stateToReturn.toString()); 
			if (link != null) {
				Debug.println(this.getClass(), "The value of  " + resident + " is " + link);
				return link;
			} else {
				// TODO ask PR-OWL2 creator if it is OK if OWL says it is true, but PR-OWL says it does not handle such value
				System.err.println("Reasoner says that " + resident + " is true, but this resident node cannot handle such value...");
			}
		} 
		
		return null;
	}

	/**
	 * This is used in {@link #searchFinding(ResidentNode, Collection)} in order to convert manchester-DL syntax formula to 
	 * {@link StateLink}, only for non-boolean nodes.
	 * @param expression: expression in manchester-DL syntax
	 * @param reasoner: DL reasoner to be used for resolving the DL query
	 * @param resident : the resident node whose {@link StateLink} will be considered as being the finding. Must be non-boolean node.
	 * @return a {@link StateLink} representing the state of resident node.
	 * @see #getBooleanStateLinkFromExpression(String, OWLReasoner, ResidentNode)
	 */
	private StateLink getEntityStateLinkFromExpression(String expression, OWLReasoner reasoner, ResidentNode resident) {

		Collection<OWLIndividual> nodeSet = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
		if (nodeSet != null) {
			for (OWLIndividual individual: nodeSet) {
				try {
					// use only the first valid individual. Multiple-valued properties should be resolved in another method
					StateLink link = resident.getPossibleValueByName(this.extractName(individual));
					if (link != null) {
						Debug.println(this.getClass(), "The value of  " + resident + " is " + link);
						return link;
					}
				} catch (Exception e) {
					Debug.println(this.getClass(), "Failed to convert value " + individual + " to a StateLink for resident node " + resident, e);
					continue;
				}
				Debug.println(this.getClass(), "Failed to convert value " + individual + " to a StateLink for resident node " + resident);
			}
		}
		return null;
	}

	/**
	 * This method seems to be used when individuals of entities are queried (except
	 * when type is related to {@link TypeContainer#typeLabel}).
	 * So, the name in the interface is not very intuitive...
	 * @param type : this is the name of the class concatenated to "_label". If this value is set to {@link TypeContainer#typeLabel}'s name
	 * ({@link unbbayes.prs.mebn.entity.Type#getName()}),
	 * this method will return names of all available types (e.g. non-PR-OWL classes).
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#getEntityByType(java.lang.String)
	 * @see TypeContainer#typeLabel
	 * @deprecated the name of this method is likely to change in the near future
	 * @return names of individuals of a type, or names of classes if type is set to {@link TypeContainer#typeLabel}.{@link unbbayes.prs.mebn.entity.Type#getName()} 
	 */
	public List<String> getEntityByType(String type) {
		Set<String> ret = new HashSet<String>();
		
		// check cache
		if (this.getTypeToIndividualsCache() != null) {
			List<String> cache = this.getTypeToIndividualsCache().get(type);
			if (cache != null) {
				return cache;
			}
		}
		
		if (TypeContainer.typeBoolean.getName().equalsIgnoreCase(type)) {
			
			// if the required type is Boolean, return boolean values (which are known)
			ret.add("true");
			ret.add("false");
			ret.add("absurd");
			// assume we have all and only these 3 values as boolean values in the ontology
		} else if (TypeContainer.typeLabel.getName().equalsIgnoreCase(type)) {
			
			// if the required type is TypeLabel, return all Object entities and non-PR-OWL classes (note that we are interested now in classes, not individuals)
			Debug.println(this.getClass(), "getEntityByType was called for typeLabel...");
			
			// Note: a query on "Type" label is a request for what kinds of types (i.e. OWL classes) are available in this ontology.
			// If we want to query individuals, we must NOT use "Type" label as the argument!
			
			// Extracting object entities
			for (ObjectEntity objEntity : this.getDefaultMEBN().getObjectEntityContainer().getListEntity()) {
				ret.add(objEntity.getName());
			}
			
			// Extracting non-PR-OWL classes 
			this.getNonPROWLClassExtractor().getNonPROWLClasses(this.getDefaultOWLReasoner().getRootOntology())
				.forEach(nonPROWLClass -> ret.add(this.extractName(nonPROWLClass)));
			
			
		} else {	// the "default" case is usually the most common case
			// this is a query for individuals (e.g. categorical entities or individuals of a given type/class).
			
			// the values (individuals) are unknown unless we perform a query to reasoner, so let's obtain the reasoner
			OWLReasoner reasoner = this.getDefaultOWLReasoner();
			if (reasoner == null) {
				throw new IllegalStateException("No reasoner found");
			}
			
			// build the expression for reasoner
			String expression = null;
			if (TypeContainer.typeCategoryLabel.getName().equalsIgnoreCase(type)) {
				// priorize in-memory entities
				if (this.getDefaultMEBN() != null) {
					for (CategoricalStateEntity catState : this.getDefaultMEBN().getCategoricalStatesEntityContainer().getListEntity()) {
						ret.add(catState.getName());
					}
					if (!ret.isEmpty()) {
						return new ArrayList<String>(ret);
					}
				}
				// do search if no in-memory categorical entities could be found
				
				// the required type is CategoricalRVState. Build expression to extract individuals of CategoricalRVState and non-PR-OWL classes
				StringBuilder expressionBuilder = new StringBuilder(PROWLModelUser.CATEGORICAL_STATE);
				
				// Obtain non-PR-OWL classes so that we can create an expression using all of them
				this.getNonPROWLClassExtractor().getNonPROWLClasses(reasoner.getRootOntology())
					.forEach(nonPROWLClass -> expressionBuilder.append(" or " + this.extractName(nonPROWLClass)));
				
				expression = expressionBuilder.toString();
				
			} else {
				// find where is the suffix _label
				int indexOfLabel = type.lastIndexOf("_label");
				if (indexOfLabel < 0 || indexOfLabel >= type.length()) {
					Debug.println(this.getClass(), "Could not detect the required suffix \"_label\" from " + type);
					expression  = type;	// use type as default...
				} else {
					// remove _label from type name (that should result in a class name)
					expression = type.substring(0, indexOfLabel);
				}
			}
			
			Debug.println(this.getClass(),"Expression: " + expression);
			
			// do the query if expression exists
			if (expression != null && expression.trim().length() > 0) {
				for (OWLIndividual individual : getOWLIndividuals(expression, reasoner,reasoner.getRootOntology())) {
					ret.add(this.extractName(individual));	// add the name of instance to ret
				}
			}
		}
			
		Debug.println(this.getClass(), "Extracted entity individuals from " + type + ": " + ret);
		
		// convert set to list
		List<String> listToReturn = new ArrayList<String>(ret);
		
		// fill cache
		if (this.getTypeToIndividualsCache() != null) {
			this.getTypeToIndividualsCache().put(type, listToReturn);
		}
		
		return listToReturn;
	}

	/**
	 * Obtains OWL individuals from ontology.
	 * @param classExpression : filter for the search.
	 * @param reasoner : reasoner to be used
	 * @param rootOntology : ontology to search for
	 * @return collection of individuals satisfying class expression.
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	protected Collection<OWLIndividual> getOWLIndividuals(String expression, OWLReasoner reasoner,
			OWLOntology rootOntology) {
		if (expression.contains("rdf:type") && supportsRDFType()) {
			expression = expression.trim();
			if (expression.contains("inverse")) {
				// these are likely to be queries to owl classes (with punning)
				// extract factory to create punnings
				final OWLDataFactory factory = rootOntology.getOWLOntologyManager().getOWLDataFactory();
				if (expression.matches(
						"^(?:owl:)?(?:Thing\\s+that\\s+)?\\(*\\s*inverse\\s+rdf:type\\s+some\\s+(?:owl:)?Thing\\s*\\)*$")) {
					// owl:Thing that ( inverse rdf:type some owl:Thing )
					// return all classes as punned OWL individuals
					Collection<OWLIndividual> typePunning = reasoner.getSubClasses(
							// only consider subclasses of owl:Thing
							factory.getOWLThing(),
							// retrieve indirect subclasses too
							false).entities()
							// create individuals with same IRI of classes (punning)
							.map(type -> factory.getOWLNamedIndividual(type.getIRI())).collect(Collectors.toSet());

					// create respective entity instances
					try {
						createTypePunningEntityInstances(typePunning, getDefaultMEBN());
					} catch (TypeException e) {
						throw new UnsupportedOperationException(
								"Could not perform type punning when retrieving " + expression);
					}

					return typePunning;

				} else if (expression.matches(
						"^(?:[\\w\\d]+:)?(?:[\\w\\d]+\\s+that\\s+)?\\(*\\s*inverse\\s+rdf:type\\s+value\\s+(?:[\\w\\d]*:)?[\\w\\d]+\\s*\\)*$")) {
					// OWLCLASS that ( inverse rdf:type value INST )
					// extract the INST
					String inst = expression
							.replaceAll("(?:[\\w\\d]+:)?(?:[\\w\\d]+\\s+that\\s+)?\\(*\\s*inverse\\s+rdf:type\\s+value\\s+", "")
							.replaceAll("\\s*\\)*", "");
					// extract the OWL individual represented by INST
					ObjectEntityInstance entityInstance = getDefaultMEBN().getObjectEntityContainer().getEntityInstanceByName(inst);
					IRI instanceIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(getDefaultMEBN(), entityInstance);
					OWLNamedIndividual individual = factory.getOWLNamedIndividual(instanceIRI);
					// return classes of inst as punned OWL individuals
					Collection<OWLIndividual> typePunning = reasoner.getTypes(individual, false).entities()
							// ignore owl:Thing
							.filter(type -> !type.equals(factory.getOWLThing()))
							// create individuals with same IRI of classes (punning)
							.map(type -> factory.getOWLNamedIndividual(type.getIRI())).collect(Collectors.toSet());
					
					// retain those whose IRIs match with the instances of OWLCLASS
					// extract the OWLCLASS
					String entityExpression = expression
							.replaceAll("(?:\\s+that\\s+)?\\(*\\s*inverse\\s+rdf:type\\s+value\\s+(?:[\\w\\d]*:)?[\\w\\d]+\\s*\\)*$", "");
					if (!entityExpression.contains("Thing")) {
						// extract the OWL class represented by this name
						// and filter the types by such names/IRIs
						String entityName = entityExpression.replaceAll("^(?:[\\w\\d]+:)", "");
						ObjectEntity entity = getDefaultMEBN().getObjectEntityContainer()
								.getObjectEntityByName(entityName);
						IRI entityIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(getDefaultMEBN(), entity);
						Set<IRI> irisToInclude = reasoner.getInstances(factory.getOWLClass(entityIRI), false).entities()
								.filter(OWLIndividual::isNamed).map(ind -> ind.asOWLNamedIndividual().getIRI())
								.collect(Collectors.toSet());
						// filter the type punning
						typePunning = typePunning.stream().filter(OWLIndividual::isNamed)
								.filter(pun -> irisToInclude.contains(pun.asOWLNamedIndividual().getIRI()))
								.collect(Collectors.toSet());
					}
					
					if (typePunning.isEmpty()) {
						// if not type was found, use owl:Thing
						typePunning = Collections
								.singleton(factory.getOWLNamedIndividual(factory.getOWLThing().getIRI()));
					}
					
					
					// create respective entity instances
					try {
						createTypePunningEntityInstances(typePunning, getDefaultMEBN());
					} catch (TypeException e) {
						throw new UnsupportedOperationException(
								"Could not perform type punning when retrieving " + expression);
					}
					
					return typePunning;
				} else {
					throw new UnsupportedOperationException(
							"Unsupported 'inverse rdf:type' expression found: " + expression);
				}
			} else {
				Debug.println(getClass(), "Converting query '" + expression + "' to a query for types...");
				// "rdf:type some owl:Thing" is a query to anything that has a type.
				// "rdf:type some {a, b, c}" is a query to individuals with such type.
				if (isIgnoreOWLThingInRDFType()) {
					// Convert to a query to owl:Thing (but not including PR-OWL elements)
					StringBuilder nonProwlClasses = new StringBuilder();
					getNonPROWLClassExtractor().getNonPROWLClasses(rootOntology).forEach(
							owlClass -> nonProwlClasses.append(owlClass.asOWLClass().getIRI().getFragment() + "\t"));
					expression = expression.replaceAll("rdf:type\\s+(?:some|all)\\s+owl:Thing",
							nonProwlClasses.toString().trim().replaceAll("\\s", " or "));
				}
				// Convert to a query to the enumeration
				expression = expression.replaceAll("rdf:type\\s+(?:some|all)\\s+", "");
				// "rdf:type value MyEntity" is a query to individuals with type "MyEntity".
				// Convert to a query to such type
				expression = expression.replaceAll("rdf:type\\s+value\\s+", "");
			}
		}
		return (Collection) reasoner.getInstances(this.parseExpression(expression), false).entities()
				.collect(Collectors.toSet());
	}

	/**
	 * @return true if the reasoning implemented in this class supports 
	 * rdf:type.
	 * 
	 * @see #isIgnoreOWLThingInRDFType()
	 * @see #getOWLIndividuals(String, OWLReasoner, OWLOntology)
	 */
	public boolean supportsRDFType() {
		try {
			return Boolean.parseBoolean(
					getDefaultMEBN().getProperty(OWLPropertyViewerPanel.SHOW_RDF_TYPE_AS_PROPERTY).toString());
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * this method adds random variable findings to resident node (thus, the argument "resident" of this method is used for both Input and Output).
	 *  Actually, this method seems to be insignificant now, 
	 *  because the findings can be added directly to the deterministic ontology using protege panel.
	 *  ...But the SSBN algorithm seems to use informations obtained from this method instead of querying the knowledge base, 
	 *  so this method must be implemented anyway...
	 *  This method uses {@link #getResidentNodeCache()} for optimizations, so we must clear this cache if we want
	 *  to refresh the findings.
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#fillFindings(unbbayes.prs.mebn.ResidentNode)
	 * @deprecated : finding should be queried instead of statically filled in a collection inside the resident node. 
	 * Stop using in-memory findings and start querying the knowledge base each time we need (because the in-memory findings is deprecated)
	 * @param resident : {@link unbbayes.prs.mebn.ResidentNode#getRandomVariableFindingList()} will be filled.
	 * 
	 */
	public void fillFindings(ResidentNode resident) {
		
		// assertions
		if (resident == null) {
			Debug.println(this.getClass(), "Invalid attempt to call fillFindings to null.");
			return;
		}
		if (resident.getArgumentList() == null || resident.getArgumentList().size() <= 0) {
			Debug.println(this.getClass(), "Invalid attempt to search findings for node " + resident +  " with no arguments.");
			return;	// this knowledge base has no support for such findings, but that does not mean it should throw an exception...
		}
		
		// do not read again if it is already cached
		if (this.getResidentNodeFindingCache() != null) {
			if (this.getResidentNodeFindingCache().get(resident) != null) {
				return;
			}
		}
		
		// extract reasoner
		OWLReasoner reasoner = this.getDefaultOWLReasoner();
		if (reasoner == null) {
			throw new IllegalArgumentException("No reasoner found.");
		}
		
		// also extract the ontology to be used
		OWLOntology ontology = reasoner.getRootOntology();
		if (ontology == null) {
			throw new IllegalArgumentException("No ontology found.");
		}
		
		
		// extract the IRI of the owl property related to the resident node
		IRI propertyIRI = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(this.getDefaultMEBN(), resident);
//		if (propertyIRI == null 
//				|| ( !ontology.containsObjectPropertyInSignature(propertyIRI, true) 
//						&& !ontology.containsDataPropertyInSignature(propertyIRI, true) )) {
//			// there would be no finding for this resident node, because the property is not mapped to a resident node or the property does not exist at all
//			Debug.println(this.getClass(), this.getDefaultMEBN() + " contains an invalid link from node " + resident + " to OWL property " + propertyIRI);
//			return;	
//		}
		
		// extract the factory to obtain property and other OWL objects
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();
		
		// we need different treatment accordingly to different number of arguments and different node type (e.g. whether it is a boolean resident node or not)
		if (resident.getArgumentList().size() == 1) {
			// boolean node with 1 argument or categorical node with 1 argument
			if (resident.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES) {
				
				// boolean node with 1 argument: use (boolean) datatype property
				OWLDataProperty property = factory.getOWLDataProperty(propertyIRI);
				
				// create an expression that returns all individuals using that property as true
				// this explicit value check is necessary because OWLReasoner#getDataPropertyValues returns less elements that the query using expression
				// (e.g. if class has an restriction saying property value true, it is caught in expression query, but not caught in  OWLReasoner#getDataPropertyValues)
				String expression = this.extractName(property) + " value true";
				
				// execute query to obtain all individuals using that property as true
				for (OWLIndividual individual : getOWLIndividuals(expression, reasoner,ontology)) {
					try {
						// generate arguments (it should have only 1 argument if code reaches this point)...
						ObjectEntityInstance argument = resident.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getEntityInstanceByName(this.extractName(individual));
						// generate finding
						RandomVariableFinding finding = new RandomVariableFinding(
								resident, 
								Collections.singletonList(argument).toArray(new ObjectEntityInstance[1]), 
								resident.getPossibleValueByName("true").getState(), 
								this.getDefaultMEBN()
						);
						// add finding
						resident.addRandomVariableFinding(finding);
					} catch (Exception e) {
						// keep going on
						System.err.println("Error in " + individual + " -> " + property + " -> xsd:boolean");
						System.err.println("But the system will keep loading other findings.");
						Debug.println(getClass(), "Exception was", e);
					}
				}
				
				// create an expression that returns all individuals using that property as false
				// as once stated, this approach returns more elements than OWLReasoner#getDataPropertyValues
				expression = this.extractName(property) + " value false";
				
				// execute query to obtain all individuals using that property as false
				for (OWLIndividual individual : getOWLIndividuals(expression, reasoner,ontology)) {
					try {
						// generate arguments (it should have only 1 argument if code reaches this point)...
						ObjectEntityInstance argument = resident.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getEntityInstanceByName(this.extractName(individual));
						// generate finding
						RandomVariableFinding finding = new RandomVariableFinding(
								resident, 
								Collections.singletonList(argument).toArray(new ObjectEntityInstance[1]), 
								resident.getPossibleValueByName("false").getState(), 
								this.getDefaultMEBN()
						);
						// add finding
						resident.addRandomVariableFinding(finding);
					} catch (Exception e) {
						// keep going on
						System.err.println("Error in " + individual + " -> " + property + " -> xsd:boolean");
						System.err.println("But the system will keep loading other findings.");
						Debug.println(getClass(), "Exception was", e);
					}
				}
				
			} else if (ontology.containsDataPropertyInSignature(propertyIRI, true)) {
				// this property has a function-like format (i.e. F(x) = y) and y is a literal data (because this is an owl data property
				OWLDataProperty property = factory.getOWLDataProperty(propertyIRI);
				
				// create an expression that returns all individuals using that property
				String expression = this.extractName(property) + " some Literal";	// we assume Literal is the top data value
				
				// execute query to obtain all individuals using that property
				for (OWLIndividual subject : getOWLIndividuals(expression, reasoner,ontology)) {
					try {
						if (!subject.isNamed()) {
							Debug.println(getClass(), "This version cannot use anonymous OWL individuals in order to fill findings.");
							continue;
						}
						
						// generate argument (it should have only 1 argument if code reaches this point)...
						ObjectEntityInstance argument = resident.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getEntityInstanceByName(this.extractName(subject));
						// for each individual, extract the associated value and create resident node's finding
						for (OWLLiteral literal : reasoner.getDataPropertyValues(subject.asOWLNamedIndividual(), property)) {
							try {
								// generate finding
								RandomVariableFinding finding = new RandomVariableFinding(
										resident, 
										Collections.singletonList(argument).toArray(new ObjectEntityInstance[1]), 
										resident.getPossibleValueByName(this.extractName(literal)).getState(), 
										this.getDefaultMEBN()
								);
								// add finding
								resident.addRandomVariableFinding(finding);
							} catch (Exception e) {
								// keep going on
								System.err.println("Error in " + subject + " -> " + property + " -> " + literal);
								System.err.println("But the system will keep loading other findings.");
								Debug.println(getClass(), "Exception was", e);
							}
						}
					} catch (Exception e) {
						// keep going on
						System.err.println("Error in " + subject + " -> " + property +  " -> owl:Thing");
						System.err.println("But the system will keep loading other findings.");
						Debug.println(getClass(), "Exception was", e);
					}
				}
			} else {
				// Handle it as an object property by default.
				// Assume that this property has a function-like format 
				// (i.e. F(x) = y) and y is not a literal data (because this is an owl object property)
				OWLObjectProperty property = factory.getOWLObjectProperty(propertyIRI);
				
				// create an expression that returns all individuals using that property
				String expression = this.extractName(property) + " some owl:Thing";
				
				// execute query to obtain all individuals using that property
				for (OWLIndividual subject : getOWLIndividuals(expression, reasoner,ontology)) {
					try {
						if (!subject.isNamed()) {
							Debug.println(getClass(), "This version cannot use anonymous OWL individuals to fill findings.");
							continue;
						}
						// generate argument (it should have only 1 argument if code reaches this point)...
						ObjectEntityInstance argument = resident.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getEntityInstanceByName(this.extractName(subject));
						if (argument != null) {
							// for each individual, extract the associated value and create resident node's finding
							for (OWLNamedIndividual object : this.getObjectPropertyValues(reasoner, subject.asOWLNamedIndividual(), property)) {
								try {
									// generate finding
									RandomVariableFinding finding = new RandomVariableFinding(
											resident, 
											Collections.singletonList(argument).toArray(new ObjectEntityInstance[1]), 
											resident.getPossibleValueByName(this.extractName(object)).getState(), 
											this.getDefaultMEBN()
											);
									// add finding
									resident.addRandomVariableFinding(finding);
								} catch (Exception e) {
									// keep going on
									Debug.println("Error in " + subject + " -> " + property + " -> " + object);
									Debug.println("But the system will keep loading other findings of " + resident);
									Debug.println(getClass(), "Exception was", e);
								}
							}
						} else {
							Debug.println(getClass(), "No entity instance " + this.extractName(subject) + " was found.");
						}
					} catch (Exception e) {
						// keep going on
						Debug.println("Error in " + subject + " -> " + property +  " -> owl:Thing");
						Debug.println("But the system will keep loading other findings.");
						Debug.println(getClass(), "Exception was:", e);
					}
				}
			
			}
		} else if ((resident.getArgumentList().size() == 2) && (resident.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES)) {
			// boolean node with 2 arguments: this is representation of a arbitrary relation between two individuals
			OWLObjectProperty property = factory.getOWLObjectProperty(propertyIRI);
			
			// create an expression that returns all individuals using that property
			String expression = this.extractName(property) + " some owl:Thing";
			
			// execute query to obtain all positive individuals using that property
			for (OWLIndividual subject : getOWLIndividuals(expression, reasoner,ontology)) {
				try {
					if (!subject.isNamed()) {
						Debug.println(getClass(), "This version cannot use anonymous OWL individuals in order to fill findings.");
						continue;
					}
					
					// generate 1st argument 
					ObjectEntityInstance argument1 = resident.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getEntityInstanceByName(this.extractName(subject));

					// make sure the IRI is registered
					IRI argIRI = IRIAwareMultiEntityBayesianNetwork
							.getIRIFromMEBN(resident.getMFrag().getMultiEntityBayesianNetwork(), argument1);
					if (argIRI == null) {
						IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(
								resident.getMFrag().getMultiEntityBayesianNetwork(), argument1,
								subject.asOWLNamedIndividual().getIRI());
					}
					
					
					if (argument1 != null) {
						// for each individual, extract the associated value and create resident node's finding
						for (OWLNamedIndividual object : getObjectPropertyValues(reasoner, subject.asOWLNamedIndividual(), property)) {
							try {
								// generate the set of arguments to be added
								List<ObjectEntityInstance> arguments = new ArrayList<ObjectEntityInstance>();
								
								// the subject is allways the 1st argument
								arguments.add(argument1);
								
								// generate argument 2
								ObjectEntityInstance argument2 = resident.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getEntityInstanceByName(this.extractName(object));
								arguments.add(argument2);
								
								// make sure the IRI is registered
								argIRI = IRIAwareMultiEntityBayesianNetwork
										.getIRIFromMEBN(resident.getMFrag().getMultiEntityBayesianNetwork(), argument2);
								if (argIRI == null) {
									IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(
											resident.getMFrag().getMultiEntityBayesianNetwork(), argument2,
											object.getIRI());
								}
								
								// generate finding
								RandomVariableFinding finding = new RandomVariableFinding(
										resident, 
										arguments.toArray(new ObjectEntityInstance[2]), 
										resident.getPossibleValueByName("true").getState(), 
										this.getDefaultMEBN()
										);
								// add finding
								resident.addRandomVariableFinding(finding);
							} catch (Exception e) {
								// keep going on
								Debug.println("Error in " + subject + " -> " + property + " -> " + object);
								Debug.println("But the system will keep loading other findings.");
								Debug.println(getClass(), "Exception was", e);
							}
						}
					} else {
						Debug.println(getClass(), "No entity instance " + this.extractName(subject) + " was found.");
					}
				} catch (Exception e) {
					// keep going on
					Debug.println("Error in " + subject + " -> " + property +  " -> owl:Thing");
					Debug.println("But the system will keep loading other findings.");
					Debug.println(getClass(), "Exception was", e);
				}
			}
			
			// TODO find out an effective way to obtain negative findings
			Debug.println(getClass(), "Negative finding not supported yet - assertions that " + property + " will NOT happen will NOT be loaded in MEBN...");
		} else if (resident.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES) {
			// this is a n-ary relationship represented as a boolean node with more than 2 arguments

			// Extract the OWL object property pointed by definesUncertaintyOf.
			// At least 1 argument must be using it either in subjectIn or objectIn. 
			// If not, by default the 1st unspecified argument will be considered as the subject of this property
			OWLObjectProperty mainProperty = factory.getOWLObjectProperty(propertyIRI);
			
			// get the owl properties related (by subjectIn or objectIn) to the arguments of this node
			Map<Argument, Map<OWLProperty, Integer>> propertiesPerArgument = 
					getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(resident, resident.getMFrag().getMultiEntityBayesianNetwork(), ontology);
			if (propertiesPerArgument == null || propertiesPerArgument.isEmpty()) {
				// a node with no arguments mapped to OWL properties cannot have findings anyway
				Debug.println(getClass(), "There is no mapping specified for n-ary relationship of node " + resident);
				return;
			}
			if (propertiesPerArgument.size() != resident.getArgumentList().size()) {
				System.err.println("The n-ary relationship of node " + resident + " is not fully mapped to OWL properties.");
				return;
			}

			// Create expression that returns all n-tuples using the property
			// Example 1: MTI some Thing or MTI_RPT some Thing or MTI_T some Thing
			// Example 2: inverse inv_MTI some Thing or inverse inv_MTI_RPT or Thing and inverse inv_MTI_T or Thing
			String expressionToParse = "";
			// Note: we already checked at the beginning of this method that listArgument.size() == resident.getArgumentList().size()
			for (Iterator<Entry<Argument, Map<OWLProperty, Integer>>> iterator = propertiesPerArgument.entrySet().iterator(); iterator.hasNext(); ) {
				// I'm using an explicit iterator, because expressionToParse shall not include an "and" at the end of expression
				Entry<Argument, Map<OWLProperty, Integer>> argumentEntry = iterator.next();
				
				// if there is no valid mapping, use default (use the one in definesUncertaintyOf, and isObjectIn)
				OWLProperty property = mainProperty;
				boolean isSubjectIn = false;	// isSubjectIn = false means isObjectIn=true.
				// check if there is any argument without mapping. If not, use default behavior (use the property specified in definesUncertaintyOf)
				if (argumentEntry.getValue() != null) {
					// Note: the signature allows multiple mappings per argument, but here we use only 1 (the first one which is not IMappingArgumentExtractor.UNDEFINED_CODE). 
					for (Entry<OWLProperty, Integer> entry : argumentEntry.getValue().entrySet()) {
						if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							isSubjectIn = false;
							property = entry.getKey();
							break;
						} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
							isSubjectIn = true;
							property = entry.getKey();
							break;
						} 
						// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
					}
				}
				
				expressionToParse += (isSubjectIn?"inverse ":"") + this.extractName(property) + " some owl:Thing ";
				if (iterator.hasNext()) {
					// if this is not the last argument, we shall join expressions with an "or" operation
					expressionToParse += " and ";
					// Because we are also querying for negative findings, we are joining with OR instead of AND. 
					// This is because a query like "MTI some Thing" will not detect findings using "MTI" in negative property assertions.
				}
			}
			
			Debug.println(this.getClass(), "Expression: " + expressionToParse);
			
			// execute query to obtain all n-tuples using that property
			for (OWLIndividual tuple : getOWLIndividuals(expressionToParse, reasoner,ontology)) {
				// this individual is simply using any of the mapped properties. There is no guarantee that all properties are used, nor that one of them is the main property
				if (!tuple.isNamed()) {
					Debug.println(getClass(), "Current version cannot use anonymous OWL individuals in order to fill findings.");
					continue;
				}
				try {
					// This will be the list of instances of the arguments of the resident node
					List<ObjectEntityInstance> argumentInstancesList = new ArrayList<ObjectEntityInstance>();
					
					boolean isPositiveFinding = true;	// this will become false if we find a negative finding (an assertion for the random variable to be false)

					List<Argument> orderedArgumentsList = new ArrayList<>(resident.getArgumentList());
					// make sure we access arguments in correct order
					Collections.sort(orderedArgumentsList, new Comparator<Argument>() {
						/**  Will sort by {@link Argument#getArgNumber()} */
						public int compare(Argument arg1, Argument arg2) {
							return arg1.getArgNumber() - arg2.getArgNumber();
						}
					});
					
					// for each triple, extract associated values and create resident node's finding
					for (Argument argument : orderedArgumentsList) {	// use the correct ordering of arguments from resident node
					
						// note: we assume each tuple represents a single finding (i.e. an n-tuple relates only n entities, by using n OWL properties). 
						// Therefore, pick only 1 associated OWL object per argument.
						
						// if there is no valid mapping, use default (use the one in definesUncertaintyOf, and isObjectIn)
						OWLProperty property = mainProperty;
						boolean isSubjectIn = false; // isSubjectIn = false means isObjectIn=true.
						
						// pick the OWL property to query.
						for (Entry<OWLProperty, Integer> entry : propertiesPerArgument.get(argument).entrySet()) {
							if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
								isSubjectIn = false;
								property = entry.getKey();
								break;
							} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
								isSubjectIn = true;
								property = entry.getKey();
								break;
							} 
							// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
						}

						// If property is tagged as "subject", then entity is pointing to tuple (so use
						// inverse property to get entity).
						// If property is tagged as "object", then tuple is pointing to entity (so use
						// property to get entity directly)
						Collection<OWLNamedIndividual> entityOWLIndividuals = getObjectPropertyValues(reasoner,
								tuple.asOWLNamedIndividual(),
								isSubjectIn ? property.asOWLObjectProperty().getInverseProperty()
										: property.asOWLObjectProperty());
						if (entityOWLIndividuals != null && !entityOWLIndividuals.isEmpty()) {
							// as previously stated, we assume each tuple represents only 1 finding, 
							// so use only the 1st entity
							ObjectEntityInstance entityInstance = resident.getMFrag().getMultiEntityBayesianNetwork()
									.getObjectEntityContainer()
									.getEntityInstanceByName(this.extractName(entityOWLIndividuals.iterator().next()));
							argumentInstancesList.add(entityInstance);
						} else {
							// check if this tuple is declaring a negative finding.
							// a negative finding is supposedly a negative property assertion for the
							// mainProperty.
							// TODO use a inferred value instead of retrieving only the asserted ones
							Map<OWLObjectPropertyExpression, Collection<OWLIndividual>> negativeObjectPropertyValues = new TreeMap<OWLObjectPropertyExpression, Collection<OWLIndividual>>();
							for (OWLOntology loadedOntology : reasoner.getRootOntology().getOWLOntologyManager()
									.getOntologies()) {
								// collect negative finding declarations for this tuple, in loaded ontologies
								negativeObjectPropertyValues.putAll(
										EntitySearcher.getNegativeObjectPropertyValues(tuple, loadedOntology).asMap());
							}
							// extract the one defined by the mainProperty
							Collection<OWLIndividual> negativeFindings = negativeObjectPropertyValues.get(mainProperty);
							if (negativeFindings != null && !negativeFindings.isEmpty()) {
								isPositiveFinding = false; // this tuple is actually a negative finding
								// we also need to add this argument in the list of argument instances. Just use
								// the 1st (each tuple must declare only 1 finding)
								ObjectEntityInstance entityInstance = resident.getMFrag()
										.getMultiEntityBayesianNetwork().getObjectEntityContainer()
										.getEntityInstanceByName(this.extractName(negativeFindings.iterator().next()));
								argumentInstancesList.add(entityInstance);
							}
						}
						
					}

					// make sure we could fill all arguments of resident node from the n-tuple (i.e. check that n == number of arguments)
					if (argumentInstancesList.size() == resident.getArgumentList().size()) {
						// generate finding
						RandomVariableFinding finding = new RandomVariableFinding(
								resident, 
								argumentInstancesList.toArray(new ObjectEntityInstance[argumentInstancesList.size()]), 
								resident.getPossibleValueByName(Boolean.toString(isPositiveFinding)).getState(), // in "negative" finding, this will be set to "false". In normal finding, this is set to "true"
								this.getDefaultMEBN()
								);
						// add finding
						resident.addRandomVariableFinding(finding);
					} else {
						// print error message, but keep going on in order to load other findings
						System.err.println("Node " + resident + " has " + resident.getArgumentList().size() 
								+ " arguments, but found a finding represented as " + argumentInstancesList.size() + "-tuple: " + tuple);
					}
					
				} catch (Exception e) {
					// keep going on
					System.err.println("Error in tuple " + tuple);
					System.err.println("But the system will attempt to load other findings.");
					Debug.println(getClass(), "Exception was", e);
				}
			}
			
//			TODO negative findings of n-tuples should be queried like (((MTI some Thing) or (MTI_hasReport some Thing) or (MTI_hasTimeStep some Thing)) that MTI_hasReport value Rpt3)
//			and then queried _for negative property assertions;
			
			// Similarly, execute query to obtain all n-tuples of negative findings (those explicitly stating that the tuples won't happen)
			expressionToParse = "not ( " + expressionToParse + " )";
			Debug.println(this.getClass(), "Expression: " + expressionToParse);
			for (OWLIndividual tuple : getOWLIndividuals(expressionToParse, reasoner,ontology)) {
				if (!tuple.isNamed()) {
					Debug.println(getClass(), "Current version cannot use anonymous OWL individuals in order to fill findings.");
					continue;
				}
				// extract name (ID) of tuple object in advance
				String tupleName = this.extractName(tuple);
				try {
					// This will be the list of instances of the arguments of the resident node
					List<ObjectEntityInstance> argumentInstancesList = new ArrayList<ObjectEntityInstance>();
					
					
					// for each triple, extract associated values and create resident node's finding
					for (Entry<Argument, Map<OWLProperty, Integer>> propertyEntry : propertiesPerArgument.entrySet()) {
						// note: we assume each tuple represents a single finding (i.e. an n-tuple relates only n entities, by using n OWL properties). 
						// Therefore, pick only 1 associated OWL object per argument.
						
						// if there is no valid mapping, use default (use the one in definesUncertaintyOf, and isSubjectIn)
						OWLProperty property = mainProperty;
						boolean isSubjectIn = true;
						
						// pick the OWL property to query.
						for (Entry<OWLProperty, Integer> entry : propertyEntry.getValue().entrySet()) {
							if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
								isSubjectIn = false;
								property = entry.getKey();
								break;
							} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
								isSubjectIn = true;
								property = entry.getKey();
								break;
							} 
							// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
						}
						
						Collection<OWLIndividual> entityOWLIndividuals = null;
						if (isSubjectIn) {
							// If property is tagged as "subject", then entity is pointing to tuple (so use inverse property to get entity). 
							entityOWLIndividuals = getOWLIndividuals("not ( inverse " + this.extractName(property) + " value " + tupleName + " )", reasoner, ontology);
						} else {
							// If property is tagged as "object", then tuple is pointing to entity (so use property to get entity directly) 
							entityOWLIndividuals = getOWLIndividuals("not ( " + this.extractName(property) + " value " + tupleName + " )", reasoner, ontology);
						}
						if (entityOWLIndividuals != null && !entityOWLIndividuals.isEmpty()) {
							// as previously stated, we assume each tuple represents only 1 finding, so use only the 1st entity
							ObjectEntityInstance entityInstance = resident.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getEntityInstanceByName(this.extractName(entityOWLIndividuals.iterator().next()));
							if (entityInstance != null) {
								argumentInstancesList.add(entityInstance);
							} else {
								System.err.println("An equivalent entity was not found in current MEBN project: " + entityOWLIndividuals);
							}
						}
					}
					
					// make sure we could fill all arguments of resident node from the n-tuple (i.e. check that n == number of arguments)
					if (argumentInstancesList.size() == resident.getArgumentList().size()) {
						// generate finding
						RandomVariableFinding finding = new RandomVariableFinding(
								resident, 
								argumentInstancesList.toArray(new ObjectEntityInstance[argumentInstancesList.size()]), 
								resident.getPossibleValueByName("false").getState(), 			// this is the part that differs from "positive" finding
								this.getDefaultMEBN()
								);
						// add finding
						resident.addRandomVariableFinding(finding);
					} else {
						// print error message, but keep going on in order to load other findings
						Debug.println(getClass(), "Node " + resident + " has " + resident.getArgumentList().size() 
								+ " arguments, but found a finding represented as " + argumentInstancesList.size() + "-tuple: " + tuple);
					}
					
				} catch (Exception e) {
					// keep going on
					System.err.println("Error in tuple " + tuple);
					System.err.println("But the system will attempt to load other findings.");
					Debug.println(getClass(), "Exception was", e);
				}
			}
			
		} else {
			// this is a n-ary relationship represented as a function with more than 1 argument

			// Extract the OWL object property pointed by definesUncertaintyOf.
			// At least 1 argument must be using it either in subjectIn or objectIn. 
			// If not, by default the 1st unspecified argument will be considered as the subject of this property
			OWLObjectProperty mainProperty = factory.getOWLObjectProperty(propertyIRI);
			
			// get the owl properties related (by subjectIn or objectIn) to the arguments of this node
			Map<Argument, Map<OWLProperty, Integer>> propertiesPerArgument = 
					getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(resident, resident.getMFrag().getMultiEntityBayesianNetwork(), ontology);
			if (propertiesPerArgument == null || propertiesPerArgument.isEmpty()) {
				// a node with no arguments mapped to OWL properties cannot have findings anyway
				Debug.println(getClass(), "There is no mapping specified for n-ary relationship of node " + resident);
				return;
			}
			if (propertiesPerArgument.size() != resident.getArgumentList().size()) {
				System.err.println("The n-ary relationship of node " + resident + " is not fully mapped to OWL properties.");
				return;
			}

			// Create expression that returns all n-tuples using the property.
			// NOTE that the mainProperty (referenced by definesUncertaintyOf) by default is pointing to a possible state of resident node, 
			// so we do not use "inverse" for it in order to find the OWL instances which represents the n-tuples.
			// Example 1: MTI some Thing and MTI_RPT some Thing and MTI_T some Thing
			// Example 2: MTI some Thing and inverse inv_MTI_RPT some Thing and inverse inv_MTI_T some Thing
			String expressionToParse = this.extractName(mainProperty) + " some owl:Thing and ";
			// Note: we already checked at the beginning of this method that listArgument.size() == resident.getArgumentList().size()
			for (Iterator<Entry<Argument, Map<OWLProperty, Integer>>> iterator = propertiesPerArgument.entrySet().iterator(); iterator.hasNext(); ) {
				// I'm using an explicit iterator, because expressionToParse shall not include an "and" at the end of expression
				Entry<Argument, Map<OWLProperty, Integer>> argumentEntry = iterator.next();
				
				// if there is no valid mapping, use default (use the one in definesUncertaintyOf, and isSubjectIn)
				OWLProperty property = mainProperty;
				boolean isSubjectIn = true;
				// check if there is any argument without mapping. If not, use default behavior (use the property specified in definesUncertaintyOf)
				if (argumentEntry.getValue() != null) {
					// Note: the signature allows multiple mappings per argument, but here we use only 1 (the first one which is not IMappingArgumentExtractor.UNDEFINED_CODE). 
					for (Entry<OWLProperty, Integer> entry : argumentEntry.getValue().entrySet()) {
						if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							isSubjectIn = false;
							property = entry.getKey();
							break;
						} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
							isSubjectIn = true;
							property = entry.getKey();
							break;
						} 
						// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
					}
				}
				
				expressionToParse += (isSubjectIn?"inverse ":"") + this.extractName(property) + " some owl:Thing ";
				if (iterator.hasNext()) {
					// if this is not the last argument, we shall join expressions with an "and" operation
					expressionToParse += " and ";
				}
			}
			
			Debug.println(this.getClass(), "Expression: " + expressionToParse);
			
			// execute query to obtain all n-tuples that uses mainProperty
			for (OWLIndividual tuple : getOWLIndividuals(expressionToParse, reasoner,ontology)) {
				if (!tuple.isNamed()) {
					Debug.println(getClass(), "Current version cannot use anonymous OWL individuals in order to fill findings.");
					continue;
				}
				try {
					// This will be the list of instances of the arguments of the resident node
					List<ObjectEntityInstance> argumentInstancesList = new ArrayList<ObjectEntityInstance>();

					List<Argument> orderedArgumentsList = new ArrayList<>(resident.getArgumentList());
					// make sure we access arguments in correct order
					Collections.sort(orderedArgumentsList, new Comparator<Argument>() {
						/**  Will sort by {@link Argument#getArgNumber()} */
						public int compare(Argument arg1, Argument arg2) {
							return arg1.getArgNumber() - arg2.getArgNumber();
						}
					});
					
					// for each triple, extract associated values and create resident node's finding
					for (Argument argument : orderedArgumentsList) {	// use the correct ordering of arguments from resident node
						
						// note: we assume each tuple represents a single finding (i.e. an n-tuple relates only n entities, by using n OWL properties). 
						// Therefore, pick only 1 associated OWL object per argument.
						
						// if there is no valid mapping, use default (use the one in definesUncertaintyOf, and isSubjectIn)
						OWLProperty property = mainProperty;
						boolean isSubjectIn = true;
						
						// pick the OWL property to query.
						for (Entry<OWLProperty, Integer> entry : propertiesPerArgument.get(argument).entrySet()) {
							if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
								isSubjectIn = false;
								property = entry.getKey();
								break;
							} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
								isSubjectIn = true;
								property = entry.getKey();
								break;
							} 
							// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
						}
						
						// If property is tagged as "subject", then entity is pointing to tuple (so use inverse property to get entity). 
						// If property is tagged as "object", then tuple is pointing to entity (so use property to get entity directly) 
						Collection<OWLNamedIndividual> entityOWLIndividuals = getObjectPropertyValues(reasoner,
								tuple.asOWLNamedIndividual(),
								isSubjectIn ? property.asOWLObjectProperty().getInverseProperty()
										: property.asOWLObjectProperty());
						if (entityOWLIndividuals != null && !entityOWLIndividuals.isEmpty()) {
							// as previously stated, we assume each tuple represents only 1 finding, 
							// so use only the 1st entity
							ObjectEntityInstance entityInstance = resident.getMFrag().getMultiEntityBayesianNetwork()
									.getObjectEntityContainer().getEntityInstanceByName(
											this.extractName(entityOWLIndividuals.iterator().next()));
							argumentInstancesList.add(entityInstance);
						}
						
					}

					
					// make sure we could fill all arguments of resident node from the n-tuple (i.e. check that n == number of arguments)
					if (argumentInstancesList.size() == resident.getArgumentList().size()) {
						
						// extract the "possible state" related to the tuple, by using mainProperty
						Collection<OWLNamedIndividual> possibleStates = getObjectPropertyValues(reasoner, tuple.asOWLNamedIndividual(), mainProperty);
						
						String nameOfStateInOntology = null;			// name of the state specified by the tuple OWL individual
						StateLink possibleStateLink = null;				// corresponding entity in MEBN model
						
						// we assume there is only 1 tuple per finding, so we assume there is only 1 possible state associated with current tuple.
						if (!possibleStates.isEmpty()) {
							// so use 1st owl individual
							nameOfStateInOntology = this.extractName(possibleStates.iterator().next());
							possibleStateLink = resident.getPossibleValueByName(nameOfStateInOntology);	
						} else {
							Debug.println(getClass(), "Finding of node " + resident + " is not specifying any state: " + tuple);
						}
						
						if (possibleStateLink != null && possibleStateLink.getState() != null) {
							// generate finding
							RandomVariableFinding finding = new RandomVariableFinding(
									resident, 
									argumentInstancesList.toArray(new ObjectEntityInstance[argumentInstancesList.size()]), 
									possibleStateLink.getState(),
									this.getDefaultMEBN()
								);
							// add finding
							resident.addRandomVariableFinding(finding);
						} else {
							Debug.println(getClass(), "Finding of node " + resident + " is specifying an invalid state " + nameOfStateInOntology + " in tuple " + tuple);
						}
					} else {
						// print error message, but keep going on in order to load other findings
						System.err.println("Node " + resident + " has " + resident.getArgumentList().size() 
								+ " arguments, but found a finding represented as " + argumentInstancesList.size() + "-tuple: " + tuple);
					}
					
				} catch (Exception e) {
					// keep going on
					System.err.println("Error in tuple " + tuple);
					System.err.println("But the system will attempt to load other findings.");
					Debug.println(getClass(), "Exception was:", e);
				}
			}
		
			// TODO find out an effective way to obtain negative findings (negative findings are supported by BN, but SSBN compilation algorithm doesn't seem to be using it properly)
			Debug.println(getClass(), "Negative finding not supported yet - assertions that " + mainProperty + " will NOT happen is NOT being loaded...");
		
		}

		// cache everything
		if (this.getResidentNodeFindingCache() != null) {
			Collection<RandomVariableFinding> findings = new HashSet<RandomVariableFinding>();
			for (RandomVariableFinding finding : resident.getRandomVariableFindingList()) {
				findings.add(finding);
			}
			Debug.println(getClass(), "Caching findings for " + resident + ": " + findings);
			// this should cache empty collections as well (it will cache a notification that "nothing was found")
			this.getResidentNodeFindingCache().put(resident, findings);
		}
		
	}
	
	/**
	 * This method wraps {@link OWLReasoner#getObjectPropertyValues(OWLNamedIndividual, OWLObjectPropertyExpression)}
	 * @param reasoner
	 * @param individual
	 * @param property
	 * @return collection of individuals.
	 */
	public Collection<OWLNamedIndividual> getObjectPropertyValues(OWLReasoner reasoner, OWLNamedIndividual individual,
			OWLObjectPropertyExpression property) {
		
		// basic assertions
		if (reasoner == null || individual == null || property == null) {
			return Collections.emptyList();
		}
		
		// check some special cases (those that are not direct queries to individuals).
		if (property.isNamed() && property.getNamedProperty().getIRI().equals(OWLRDFVocabulary.RDF_TYPE.getIRI())
				&& supportsRDFType()) {
			// special case: there is a resident node associated with rdf:type.
			// automatically convert this query to a reasoning about its type
			// and represent type individuals with punnning
			// (individuals with same URI of classes).
			// extract the factory to create punning individuals (labels of owl classes)
			final OWLDataFactory factory = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory();
			if (property.getNamedProperty().equals(property)) {
				// this is querying for types of individuals without using an inverse operation.
				// query the types
				Collection<OWLNamedIndividual> typePunning = reasoner.getTypes(individual).entities()
						// ignore owl:Thing for now
						.filter(type -> !type.isOWLThing())
						// use punning to create individuals with same IRI of OWL classes
						.map(type -> factory.getOWLNamedIndividual(type.getIRI())).collect(Collectors.toSet());
				
				if (typePunning.isEmpty()) {
					// no effective type found.
					// return a punning to owl:Thing by default
					typePunning = Collections.singleton(factory.getOWLNamedIndividual(factory.getOWLThing().getIRI()));
				}
				
				// create respective entity instances
				try {
					createTypePunningEntityInstances(typePunning, getDefaultMEBN());
				} catch (TypeException e) {
					throw new UnsupportedOperationException(
							"Could not perform type punning when retrieving " + property + " -> " + individual);
				}
				
				return typePunning;
			} else {
				// this is querying for inverse of rdf:type
				// (i.e., querying for individuals with specific type).
				// extract the class identified by the individual's IRI
				OWLClass owlClass = factory.getOWLClass(individual.getIRI());
				return reasoner.getInstances(owlClass, false).entities().collect(Collectors.toSet());
			}
		}
		
		// common case: just returns the individuals associated with this object property
		return reasoner.getObjectPropertyValues(individual, property).entities().collect(Collectors.toSet());
	}
	

	/**
	 * Inserts to {@link MultiEntityBayesianNetwork} a set of owl individuals
	 * that were generated by punning the owl classes.
	 * The new instances will be added as instances of the top/root entity.
	 * 
	 * @param typePunning : collection of individuals that puns owl classes (have the same 
	 * IRI of owl classes).
	 * @param mebn : {@link MultiEntityBayesianNetwork} to insert entity instances.
	 * @throws TypeException 
	 * 
	 * @see #supportsRDFType()
	 * @see #getObjectPropertyValues(OWLReasoner, OWLNamedIndividual, OWLObjectPropertyExpression)
	 * @see #getOWLIndividuals(String, OWLReasoner, OWLOntology)
	 */
	protected void createTypePunningEntityInstances(Collection<? extends OWLIndividual> typePunning,
			MultiEntityBayesianNetwork mebn) throws TypeException {

		if (typePunning == null || mebn == null) {
			Debug.println(getClass(),
					"Attempted to create punning entity instances '" + typePunning + "' to MEBN " + mebn);
			return;
		}

		ObjectEntityContainer container = mebn.getObjectEntityContainer();
		ObjectEntity root = container.getRootObjectEntity();

		for (OWLIndividual owlIndividual : typePunning) {
			if (owlIndividual.isAnonymous()) {
				Debug.println(getClass(), "Ignoring anonymous type punning individual " + owlIndividual);
				continue;
			}
			ObjectEntityInstance instance = root
					.addInstance(owlIndividual.asOWLNamedIndividual().getIRI().getFragment());
			
			Debug.println(getClass(), "Creating punning of type: " + instance);
			try {
				container.addEntityInstance(instance);
			} catch (EntityInstanceAlreadyExistsException e) {
				// instance was already there.
				Debug.println(getClass(), "Type punning was already handled: " + instance);
			}
		}

	}

	/**
	 * This method returns false, because OWL knowledge base and the MEBN project itself should be stored in the
	 * same file (so, we'd better stop allowing user to save the knowledge base as a separate file).
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#supportsLocalFile(boolean)
	 * @return false.
	 */
	public boolean supportsLocalFile(boolean isLoad) {
//		if (isLoad) {
//			 this code was migrated to this.loadModule(file, findingModule)
//			this.getOWLModelManager().getOWLReasonerManager().classifyAsynchronously(this.getOWLModelManager().getReasonerPreferences().getPrecomputedInferences());
//			// maybe there would be some synchronization problems, because of protege's asynchronous initialization of reasoners. Let's wait until it becomes ready
//			for (long i = 0; i < this.getMaximumBuzyWaitingCount(); i++) {
//				// TODO Stop using buzy waiting!!!
//				if (ReasonerStatus.INITIALIZED.equals(this.getOWLModelManager().getOWLReasonerManager().getReasonerStatus())) {
//					// reasoner is ready now
//					break;
//				}
//				Debug.println(this.getClass(), "Waiting for reasoner initialization...");
//				try {
//					// sleep and try reasoner status after
//					Thread.sleep(this.getSleepTimeWaitingReasonerInitialization());
//				} catch (Throwable t) {
//					// a thread sleep should not break normal program flow...
//					Debug.println(getClass(), "Thread was interrupted", e);
//				}
//			}
//		} else {
//			 this code was migrated to saveGenerativeMTheory
//			try {
//				this.getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().saveOntology(this.getDefaultOWLReasoner().getRootOntology());
//			} catch (OWLOntologyStorageException e) {
//				throw new RuntimeException("Could not save current ontology.", e);
//			}
//		}
		return false;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#getSupportedLocalFileExtension(boolean)
	 */
	public String[] getSupportedLocalFileExtension(boolean isLoad) {
		return null;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#getSupportedLocalFileDescription(boolean)
	 */
	public String getSupportedLocalFileDescription(boolean isLoad) {
		return null;
	}
	

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#evaluateSingleSearchContextNodeFormula(unbbayes.prs.mebn.ContextNode, java.util.List)
	 */
	public List<String> evaluateSingleSearchContextNodeFormula(ContextNode context, List<OVInstance> ovInstances)throws OVInstanceFaultException {
		
		// delegate query to another method
		SearchResult result = this.evaluateSearchContextNodeFormula(context, ovInstances);
		
		// prepare list to return
		List<String> ret = new ArrayList<String>();
		if (result == null) {
			return ret;
		}
		
		// fill list
		for (String[] values : result.getValuesResultList()) {
			if (values == null) {
				continue;
			}
			for (int i = 0; i < values.length; i++) {
				if (values[i] != null) {
					ret.add(values[i]);
				}
			}
		}
		
		return ret;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#evaluateSearchContextNodeFormula(unbbayes.prs.mebn.ContextNode, java.util.List)
	 */
	public SearchResult evaluateSearchContextNodeFormula(ContextNode context,List<OVInstance> ovInstances) {
		// initial assertions
		if (context == null) {
			return null;
		}
		if (ovInstances == null) {
			// use empty list instead of null value to represent situations where no known instances are available
			ovInstances = new ArrayList<OVInstance>();
		}
		
		// not "nothing found": stops if the condition can't be asked here (#3583)
		ContextCondition condition = context.getFormulaTree() == null ? null : ContextCondition.of(context);
		if (condition != null && this.getDefaultMEBN() != null) {
			ContextCondition.checkEntities(context, ovInstances, this.getDefaultMEBN());
		}
		
		// check cache
		if (this.getSearchContextCache() != null && this.getSearchContextCache().containsKey(context)) {
			Map<Collection<OVInstance>, SearchResult> cache = this.getSearchContextCache().get(context);
			Optional<SearchResult> val = this.getValueFromMapWithCollectionAsKey(cache,ovInstances);
			if (val != null) {
				// key was found
				Debug.println(getClass(), context + " is cached. Search result is " + (val.isPresent()?"non-null":"null"));
				return val.orElse(null);
			} // else key was not found
		}
		
		// extract context node expression
		NodeFormulaTree formulaTree = (NodeFormulaTree) context.getFormulaTree(); 
		
		/*
		 * It seems that the expected format of SearchResult is:
		 * 		- SearchResult#getOrdinaryVariableSequence() contains only the unknown OVs;
		 * 		- ret.getValuesResultList() contains arrays which its index is synchronized with the SearchResult#getOrdinaryVariableSequence().
		 * 
		 * e.g.
		 * 
		 * 		SearchResult#getOrdinaryVariableSequence(): [starship , zone , time , report]
		 *      ret.getValuesResultList().get(0)		  :	["ST1"    , "Z1" , "T1" , "RPT1"]
		 *      ret.getValuesResultList().get(1)          :	["ST1"    , "Z2" , "T1" , "RPT1"]
		 *      ret.getValuesResultList().get(2)          :	["ST1"    , "Z1" , "T2" , "RPT1"]
		 *      ret.getValuesResultList().get(1)          :	["ST1"    , "Z2" , "T2" , "RPT1"]
		 *      ret.getValuesResultList().get(0)          : ["ST1"    , "Z1" , "T1" , "RPT2"]
		 *      ret.getValuesResultList().get(1)          :	["ST1"    , "Z2" , "T1" , "RPT2"]
		 *      ret.getValuesResultList().get(2)          :	["ST1"    , "Z1" , "T2" , "RPT2"]
		 *      ret.getValuesResultList().get(1)          :	["ST1"    , "Z2" , "T2" , "RPT2"]
		 *      (...)
		 */
		
		// solve formula tree normally 
		// (the last "true, false" means that we want to evaluate "formulaTree" instead of "not formulaTree" and we do not want the returned values
		// to contain ovInstances)
		SearchResult ret;
		if (condition != null && condition.isComparison() && !condition.isVariableEqualToSimpleNode()) {
			try {
				ret = condition.search(ovInstances, conditionFindings);
			} catch (RuntimeException e) {
				throw notAnswered(context, e);
			}
		} else {
			ret = this.solveFormulaTree(formulaTree, ovInstances, context, true, false);
		}
		
		// only return ret if it is valid
		if (ret == null || ret.getValuesResultList() == null || ret.getValuesResultList().isEmpty()) {
			// fill cache
			if (this.getSearchContextCache() != null) {
				Map<Collection<OVInstance>, SearchResult> cache = this.getSearchContextCache().get(context);
				if (cache == null) {
					cache = new HashMap<Collection<OVInstance>, SearchResult>();
				}
				cache.put(ovInstances, null);
				this.getSearchContextCache().put(context, cache);
			}
			return null;
		} else {
			// fill cache
			if (this.getSearchContextCache() != null) {
				Map<Collection<OVInstance>, SearchResult> cache = this.getSearchContextCache().get(context);
				if (cache == null) {
					cache = new HashMap<Collection<OVInstance>, SearchResult>();
				}
				cache.put(ovInstances, ret);
				this.getSearchContextCache().put(context, cache);
			}
			return ret;
		}
	}

	/**
	 * This is the {@link Map#containsKey(Object)} method for a map having a collection as its keys.
	 * This is implemented because most maps relies on hash values for {@link Map#containsKey(Object)},
	 * which fails when key is a collection.
	 * This method uses the {@link Collection#equals(Object)} instead
	 * and does a linear search.
	 * @param <K>
	 * @param <V>
	 * @param map
	 * @param keyToFind
	 * @return null if key was not found. Empty {@link Optional} if key was found and value was null.
	 * {@link Optional} with {@link Optional#get()} being the value if the value was found.
	 */
	private <K, V> Optional<V> getValueFromMapWithCollectionAsKey(Map<Collection<K>, V> map, Collection<K> keyToFind) {
		for (Collection<K> keyInMap : map.keySet()) {
			if (keyToFind.equals(keyInMap)) {
				V val = map.get(keyInMap);
				// return a null object if key was found but value is null
				return Optional.ofNullable(val);
			}
		}
		// key not found.
		// Explicitly return null.
		// Note: this is different from returning empty optional obj.
		// We intentionally return null to indicate that no info was present
		// (returning an empty object means a different thing)
		return null;	
	}
	
//	/**
//	 * This is an object representing a null value.
//	 * This is used by {@link OWL2KnowledgeBase#getValueFromMapWithCollectionAsKey(Map, Collection)}
//	 * in order to distinguish a null value from a key which was not found.
//	 * @author Shou Matsumoto
//	 *
//	 */
//	protected static class NullObject {
//		private static final NullObject INSTANCE = new NullObject();
//		private NullObject(){}
//		public static NullObject getInstance() {return INSTANCE;}
//		public String toString() {return "null";}
//	}

	
	/**
	 * This is a recursive method that evaluates formulaTree and fills knownSearchResults. 
	 * @param formulaTree : the expression to evaluate
	 * @param knownValues : these are known values of ordinary variables. This is an Input/Output argument that holds the evaluated values.
	 * It seems that the expected format of SearchResult is: <br />
	 * 		- SearchResult#getOrdinaryVariableSequence() contains only the unknown OVs;<br />
	 * 		- ret.getValuesResultList() contains arrays which its index is synchronized with the SearchResult#getOrdinaryVariableSequence().<br />
	 * e.g.<br />
	 * 		SearchResult#getOrdinaryVariableSequence(): [starship , zone , time , report]<br />
	 *      ret.getValuesResultList().get(0)		  :	["ST1"    , "Z1" , "T1" , "RPT1"]<br />
	 *      ret.getValuesResultList().get(1)          :	["ST1"    , "Z2" , "T1" , "RPT1"]<br />
	 *      ret.getValuesResultList().get(2)          :	["ST1"    , "Z1" , "T2" , "RPT1"]<br />
	 *      ret.getValuesResultList().get(1)          :	["ST1"    , "Z2" , "T2" , "RPT1"]<br />
	 *      ret.getValuesResultList().get(0)          : ["ST1"    , "Z1" , "T1" , "RPT2"]<br />
	 *      ret.getValuesResultList().get(1)          :	["ST1"    , "Z2" , "T1" , "RPT2"]<br />
	 *      ret.getValuesResultList().get(2)          :	["ST1"    , "Z1" , "T2" , "RPT2"]<br />
	 *      ret.getValuesResultList().get(1)          :	["ST1"    , "Z2" , "T2" , "RPT2"]<br />
	 *      (...)
	 * @param isToSolveAsPositiveOperation : if set to false, then "not(formulaTree)" will be evaluated.
	 * @param isToAddKnownValuesToSearchResult : if true, the values in knownValues will be added to the returned value.
	 * @return false if this kind of expression cannot be solved by this knowledge base. True otherwise.
	 * TODO check if the format of SearchResult is really sufficient to solve any kind of SSBN generation. This is because maybe there should be
	 *      some way to synchronize the order with the ones from the knownValues (which is not included in the knownSearchResults as we analyzed
	 *      the {@link unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator}.
	 */
	protected SearchResult solveFormulaTree(NodeFormulaTree formulaTree, List<OVInstance> knownValues,  ContextNode context, 
			boolean isToSolveAsPositiveOperation, boolean isToAddKnownValuesToSearchResult) {
		// initial assertion
		if (formulaTree == null) {
			// we cannot evaluate a null formula...
			return null;
		}
		try {

			// extract what ordinary variables we should search (i.e. they do not have values specified in ovInstances)
//			OrdinaryVariable missingOV[] = context.getOVFaultForOVInstanceSet(knownValues).toArray(new OrdinaryVariable[context.getOVFaultForOVInstanceSet(knownValues).size()]); 
			
			// the following types of formulas are the most used ones:
			// 1. ov1 = ov2
			// 2. not (ov1 = ov2)
			// 3. booleanNode(<1 or 2 arguments>)
			// 4. not booleanNode(<1 or 2 arguments>)
			// 5. ov = nonBooleanNode(<1 argument>)
			// 5.1. const = nonBooleanNode(<1 argument>)
			// 6. nonBooleanNode(<1 argument>) = ov
			// 6.1. nonBooleanNode(<1 argument>) = const
			// 7. not (ov = nonBooleanNode(<1 argument>))
			// 8. not (nonBooleanNode(<1 argument>) = ov)
			// 9. ov = nonBooleanNode(<2+ argument>)
			// 9.1. const = nonBooleanNode(<2+ argument>)
			// 10. nonBooleanNode(<2+ argument>) = ov
			// 10.1. nonBooleanNode(<2+ argument>) = const
			// 10.2. not (nonBooleanNode(<2+ argument>) = const)
			// 11. booleanNode(<3+ arguments>)
			// 12. not booleanNode(<3+ arguments>)
			// TODO implement other types of formulas.
			
			// thus, the top level operand/operator must be equalsTo, not or a node
			if (!( (formulaTree.getNodeVariable() instanceof ResidentNode) || (formulaTree.getNodeVariable() instanceof ResidentNodePointer))
					&& !(formulaTree.getNodeVariable() instanceof BuiltInRVEqualTo)
					&& !(formulaTree.getNodeVariable() instanceof BuiltInRVNot)) {
				System.err.println("This version is unable to handle context nodes not starting with \"=\", not, or some node.");
				return null;
			}
			
			// now, we check if it is one of the 8 possible cases...
			
			// 1. ov1 = ov2 (or when one of it is a constant)
			try {
				if (formulaTree.getNodeVariable() instanceof BuiltInRVEqualTo
						&& (formulaTree.getChildren().get(0).getSubTypeNode().equals(EnumSubType.OVARIABLE)
								|| formulaTree.getChildren().get(0).getSubTypeNode().equals(EnumSubType.ENTITY))
						&& (formulaTree.getChildren().get(1).getSubTypeNode().equals(EnumSubType.OVARIABLE)
								|| formulaTree.getChildren().get(1).getSubTypeNode().equals(EnumSubType.ENTITY))) {
//					System.err.println((isToSolveAsPositiveOperation?"":"not") + " ov1 = ov2 is not implemented yet...");
					return this.solveFormulaTreeOV1EqualsOV2(formulaTree.getChildren().get(0),
							formulaTree.getChildren().get(1), knownValues, context, isToSolveAsPositiveOperation,
							isToAddKnownValuesToSearchResult);
				}
			} catch (Exception e) {
				if (e instanceof ConditionNotAnsweredException) {
					throw (ConditionNotAnsweredException) e; // not "nothing found" (#3583)
				}
				Debug.println(this.getClass(), "Could not check arguments of " + formulaTree, e);
			}
			
			// 3. booleanNode(<1 or 2 arguments>)
			// or 11. booleanNode(<3+ arguments>) 
			try {
				if ( (formulaTree.getNodeVariable() instanceof ResidentNodePointer)  		// this is a (resident) node
							&& (formulaTree.getNodeVariable() != null)
							&& (((ResidentNodePointer)formulaTree.getNodeVariable()).getResidentNode() != null)
							&& (((ResidentNodePointer)formulaTree.getNodeVariable()).getResidentNode().getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES)	// this is a boolean node
//							&& (((ResidentNodePointer)formulaTree.getNodeVariable()).getResidentNode().getArgumentList().size() <= 2) // number of arguments
						) {		
					try {
						return this.solveFormulaTreeBooleanNode(formulaTree, knownValues, context, isToSolveAsPositiveOperation, isToAddKnownValuesToSearchResult);
					} catch (Exception e) {
						throw notAnswered(context, e);
					}
				}
			} catch (Exception e) {
				if (e instanceof ConditionNotAnsweredException) {
					throw (ConditionNotAnsweredException) e; // not "nothing found" (#3583)
				}
				Debug.println(this.getClass(), "Could not check arguments of " + formulaTree, e);
			}
			
			// 5. ov = nonBooleanNode(<1 argument>)
			// 5.1. const = nonBooleanNode(<1 argument>)
			// 9. ov = nonBooleanNode(<2+ argument>)
			// 9.1. const = nonBooleanNode(<2+ argument>)
			try {
				if ((formulaTree.getNodeVariable() instanceof BuiltInRVEqualTo)	// =
						&& (formulaTree.getChildren().get(0).getSubTypeNode().equals(EnumSubType.OVARIABLE) || formulaTree.getChildren().get(0).getSubTypeNode().equals(EnumSubType.ENTITY))	// ov || const
						&& (formulaTree.getChildren().get(1).getNodeVariable() instanceof ResidentNodePointer )	// nonBooleanNode
						&& (((ResidentNodePointer)formulaTree.getChildren().get(1).getNodeVariable()).getResidentNode().getTypeOfStates() != ResidentNode.BOOLEAN_RV_STATES)	// "nonBooleanNode" is not boolean node
//						&& (((ResidentNodePointer)formulaTree.getChildren().get(1).getNodeVariable()).getResidentNode().getArgumentList().size() == 1) 	// <1 argument>		
						) {	
					// solve this format asserting that "ov" is in the left side of the formula (formulaTree.getChildren().get(0) is the "ov")
					return this.solveFormulaTreeOVEqualsToNonBooleanNode(formulaTree.getChildren().get(0), formulaTree.getChildren().get(1), knownValues, context, isToSolveAsPositiveOperation, isToAddKnownValuesToSearchResult);
				}
			} catch (Exception e) {
				if (e instanceof ConditionNotAnsweredException) {
					throw (ConditionNotAnsweredException) e; // not "nothing found" (#3583)
				}
				Debug.println(this.getClass(), "Could not check arguments of " + formulaTree, e);
			}

			
			// 6. nonBooleanNode(<1 argument>) = ov
			// 6.1. nonBooleanNode(<1 argument>) = const
			// 10. nonBooleanNode(<2+ argument>) = ov
			// 10.1. nonBooleanNode(<2+ argument>) = const
			try {
				if ((formulaTree.getNodeVariable() instanceof BuiltInRVEqualTo)	// =
						&& ( formulaTree.getChildren().get(1).getSubTypeNode().equals(EnumSubType.OVARIABLE) || formulaTree.getChildren().get(1).getSubTypeNode().equals(EnumSubType.ENTITY))	// ov || const
						&& (formulaTree.getChildren().get(0).getNodeVariable() instanceof ResidentNodePointer )	// nonBooleanNode
						&& (((ResidentNodePointer)formulaTree.getChildren().get(0).getNodeVariable()).getResidentNode().getTypeOfStates() != ResidentNode.BOOLEAN_RV_STATES)	// "nonBooleanNode" is not boolean node
//						&& (((ResidentNodePointer)formulaTree.getChildren().get(0).getNodeVariable()).getResidentNode().getArgumentList().size() == 1) 	// <1 argument>		
						) {	
					// solve this format asserting that "ov" is in the right side of the formula (formulaTree.getChildren().get(1) is the "ov")
					return this.solveFormulaTreeOVEqualsToNonBooleanNode(formulaTree.getChildren().get(1), formulaTree.getChildren().get(0), knownValues, context, isToSolveAsPositiveOperation, isToAddKnownValuesToSearchResult);
				}
			} catch (Exception e) {
				if (e instanceof ConditionNotAnsweredException) {
					throw (ConditionNotAnsweredException) e; // not "nothing found" (#3583)
				}
				Debug.println(this.getClass(), "Could not check arguments of " + formulaTree, e);
			}
			
			
			
			// the "not" cases can be solved recursively by passing "not isToSolveAsPositiveOperation" as argument
			try {
				if (formulaTree.getNodeVariable() instanceof BuiltInRVNot) {
					// 2. not (ov1 = ov2)
					// 4. not booleanNode(<1 or 2 arguments>)
					// 7. not (ov = nonBooleanNode(<1 argument>))
					// 8. not (nonBooleanNode(<1 argument>) = ov)
					// 10.2. not (nonBooleanNode(<2+ argument>) = const)
					// 12. not booleanNode(<3+ arguments>)
					return this.solveFormulaTree(formulaTree.getChildren().get(0), knownValues, context, !isToSolveAsPositiveOperation, isToAddKnownValuesToSearchResult);
				}
			} catch (Exception e) {
				if (e instanceof ConditionNotAnsweredException) {
					throw (ConditionNotAnsweredException) e; // not "nothing found" (#3583)
				}
				Debug.println(this.getClass(), "Could not check arguments of " + formulaTree, e);
			}
		} catch (Exception e) {
			if (e instanceof ConditionNotAnsweredException) {
				throw (ConditionNotAnsweredException) e; // not "nothing found" (#3583)
			}
			Debug.println(this.getClass(), formulaTree.toString() + " cannot be solved even when the following ordinary variables are knwon: " + knownValues, e);
		}
		
		return null;
	}


	/**
	 * Solve formulas in the following format: booleanNode(<1 or more arguments>);
	 * CAUTION: because OWL reasoners assumes open-world assumption, the "not" operator can retrieve less values than you may expect
	 * (because unless you explicitly say that "not booleanNode(<1 or more arguments>)" is valid, OWL reasoners will not consider that two individuals are different).
	 * This is called inside {@link #solveFormulaTree(NodeFormulaTree, List, ContextNode, boolean, boolean)}
	 * @param formulaTreeBooleanNode : this is a subtree of the top formula (which uses composite pattern), and it represents the "booleanNode" in booleanNode(<1 or 2 arguments>);
	 * @param knownValues : the known OV values (values in this list will not be queried to KB)
	 * @param isToSolveAsPositiveOperation : if set to false, not(booleanNode(<1 or more arguments>)) will be evaluated instead. 
	 * @param isToAddKnownValuesToSearchResult : if true, the values in knownValues will be added to the returned value.
	 * @param context : the context node being evaluated
	 * @return the SearchResult or null if the formula could not be solved by this method.
	 */
	protected SearchResult solveFormulaTreeBooleanNode(
			NodeFormulaTree formulaTreeBooleanNode, List<OVInstance> knownValues,
			ContextNode context, boolean isToSolveAsPositiveOperation, boolean isToAddKnownValuesToSearchResult) {
		try {
			// initial assertion
			if (knownValues == null) {
				// consider null and empty in a same manner
				knownValues = new ArrayList<OVInstance>();
			}
			
			// extract what ordinary variables we should search (i.e. they do not have values specified in ovInstances)
			OrdinaryVariable missingOVArray[] = context.getOVFaultForOVInstanceSet(knownValues).toArray(
			                                		   new OrdinaryVariable[context.getOVFaultForOVInstanceSet(knownValues).size()]); 
			
			// instantiate a brand-new search result here, so that multiple queries to reasoner can append the results to this object...
			SearchResult knownSearchResults = null;
			if (isToAddKnownValuesToSearchResult) {
				// if we should add the known values to the search result, we should call the constructor of SearchResult
				// using an array containing both missingOVArray and the OVs of knownValues. So, let's create such array...
				List<OrdinaryVariable> missingAndKnownOVList = new ArrayList<OrdinaryVariable>(Arrays.asList(missingOVArray));
				// fill with the OVs in knownValues
				for (OVInstance knownValue : knownValues) {
					missingAndKnownOVList.add(knownValue.getOv());
				}
				// convert the missingAndKnownOVList to array and instantiate 
				knownSearchResults = new SearchResult(missingAndKnownOVList.toArray(new OrdinaryVariable[missingAndKnownOVList.size()]));
			} else {
				knownSearchResults = new SearchResult(missingOVArray);
			}
			
			// extract the resident node related to formulaTreeBooleanNode
			ResidentNode booleanResidentNode = ((ResidentNodePointer)formulaTreeBooleanNode.getNodeVariable()).getResidentNode();
			if (booleanResidentNode == null) {
				Debug.println(this.getClass(), formulaTreeBooleanNode + " should be a boolean node, but it is not related to any node...");
				return null;
			}
			
			// extract list of arguments from pointed boolean resident node
			List<Argument> argumentList = booleanResidentNode.getArgumentList();
			if (argumentList == null) {
				Debug.println(this.getClass(), booleanResidentNode + " has no arguments...");
				return null;
			}
			
			// use a clone, so that original is kept
			argumentList = new ArrayList<>(argumentList);	
			// sort a by arg number
			Collections.sort(argumentList, new Comparator<Argument>() {
				public int compare(Argument arg1, Argument arg2) {
					return arg1.getArgNumber() - arg2.getArgNumber();
				}
			});
			
			// assertion: we can only treat boolean nodes with 1 or more variables
			if (argumentList.size() < 1) {
				Debug.println(this.getClass(), "This KB cannot handle variables with no arguments: " + booleanResidentNode);
				return null;
			}
			
			
			// extract reasoner
			OWLReasoner reasoner = this.getDefaultOWLReasoner();
			
			// extract IRI of the object property related to booleanNode
			IRI booleanNodeIRI = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(this.getDefaultMEBN(),booleanResidentNode);
			if (booleanNodeIRI == null) {
				Debug.println(this.getClass(), booleanResidentNode + " Has no related OWL property. This KB can only solve findings that has a reference to \"definesUncertaintyOf\"");
				return null;
			}
			
			// extract the property by checking existence
			OWLProperty booleanNodeProperty = null;
			if (reasoner.getRootOntology().containsDataPropertyInSignature(booleanNodeIRI, Imports.INCLUDED)) {
				// this is a data property
				booleanNodeProperty = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLDataProperty(booleanNodeIRI);
			} else {
				// consider it as an object property
				// even if it is a rdf property (which can be annotations)
				booleanNodeProperty = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLObjectProperty(booleanNodeIRI);
			}
			
			// convert the array of missing ordinary variables to a list
			List<OrdinaryVariable> missingOV = new ArrayList<OrdinaryVariable>(Arrays.asList(missingOVArray));
			
			// expression of the query
			String expression = "";
			
			// there are only these possible cases:
			// case 1 . Immediate case -- booleanNode has only 1 argument, and argument1OV is known. In OWL, this is a boolean data property assertion.
			// case 2 . booleanNode has only 1 argument, and argument1OV is unknown. In OWL, this is a boolean data property assertion.
			// case 3. there are only 2 arguments, and both are unknown;
			// case 4. 2nd argument is known and 1st argument is unknown;
			// case 5. 1st is known and 2nd is unknown;
			// case 6. this is an n-tuple with n > 2 (so, there are 3 or more arguments)
			
			// extract the possible values of OV if it is unknown
			Collection<OWLIndividual> resultOfQuery = new HashSet<OWLIndividual>();
			
			// extract the ordinary variable of the 1st argument. It's going to be used in cases 1-5
			// extract by argument number (this is a number starting from 1), because the list of argument may not be in correct order
			OrdinaryVariable argument1OV = ((ResidentNodePointer)formulaTreeBooleanNode.getNodeVariable()).getArgument(0);// booleanResidentNode.getArgumentNumber(1).getOVariable();
			
			// extract the object entity related to the type of argument 1 (this is necessary because we cannot directly navigate from OV's type to an Entity...)
			Entity argument1Entity = this.getDefaultMEBN().getObjectEntityContainer().getObjectEntityByType(argument1OV.getValueType());
			
			// check cases 1 and 2
			if (argumentList.size() == 1) {	// NOTE: we did a check to assure originalArgumentList.size() >= 1
				// booleanNode has only 1 argument - in OWL, this is represented as a (boolean) data property assertion
				// note: we are not checking if argument is object or subject in property, because this is a data property with 1 argument, so argument has to be the subject
				if (!missingOV.contains(argument1OV)) {
					// case 1 . Immediate case -- booleanNode has only 1 argument, and argument1OV is known. In OWL, this is a boolean data property assertion.
					
					// extract the value of argument
					OVInstance ovInstanceOfArg1 = null;
					for (OVInstance instance : knownValues) {
						if (instance.getOv().equals(argument1OV)) {
							ovInstanceOfArg1 = instance;
							break;
						}
					}
					// check if it is valid
					if (ovInstanceOfArg1 == null || ovInstanceOfArg1.getEntity() == null) {
						Debug.println(getClass(), argument1OV + " is not set as \"missing\", but could not find an actual value for it.");
						return null;
					}
					
					// extract name ovInstanceOfArg1, so that we can build the query
					String instanceName = ovInstanceOfArg1.getEntity().getInstanceName();
					if (instanceName == null || instanceName.trim().length() <= 0) {
						Debug.println(getClass(), argument1OV + " is not set as \"missing\", but could not find an actual value for it.");
						return null;
					}
					
					// the expression is something like "{<instanceName>} that <booleanNodeProperty> value true"
					expression = "{" + instanceName + "}" 				
								+ " that " 										
								+ this.extractName(booleanNodeProperty) 
								+ " value "
								+ (isToSolveAsPositiveOperation?"true":"false");
					
					// just check if there is a data property assertion. If no, return null. If yes, return knownSearchResults as is
					if (getOWLIndividuals(expression, reasoner,reasoner.getRootOntology()).isEmpty()) {
						return null;	// context node must fail
					} else {
						// fill knownSearchResults with known values
						String[] resultToAdd = new String[knownSearchResults.getOrdinaryVariableSequence().length];
						for (OVInstance knownValue : knownValues) {
							// find the index of knownValue.getOv() in knownSearchResults.getOrdinaryVariableSequence(), and set knownValue.getEntity() as the value in that index
							int indValue = Arrays.asList(knownSearchResults.getOrdinaryVariableSequence()).indexOf(knownValue.getOv());
							if (indValue >= 0) {
								resultToAdd[indValue] = knownValue.getEntity().getInstanceName();
							}
						}
						knownSearchResults.addResult(resultToAdd);
						return knownSearchResults;	// the context node can be resolved (value = true) with no modification (no search is needed at all)
					}
				} else {
					// case 2 . booleanNode has only 1 argument, and argument1OV is unknown. In OWL, this is a boolean data property assertion.
					// query all individuals having boolean
					// the expression is something like "<EntityName> that <booleanNodeProperty> value true"
					expression = argument1Entity.getName() 
								+ " that " 										
								+ this.extractName(booleanNodeProperty) 
								+ " value "
								+ (isToSolveAsPositiveOperation?"true":"false");
					// do query
					return this.buildSearchResultFromExpression(
//								booleanResidentNode,
								expression, 
								reasoner, 
								isToAddKnownValuesToSearchResult, 
								knownValues, 
								knownSearchResults.getOrdinaryVariableSequence(), 
								argument1OV 
							);
				}
			}
			
			// there are more than 1 argument, so it cannot be a data property assertion. 
			// Make sure the property referenced by definesUncertaintyOf is really an object property, instead of data property.
			if (!booleanNodeProperty.isObjectPropertyExpression()) {
				Debug.println(this.getClass(), booleanResidentNode + " contains more than 1 argument, but " + booleanNodeProperty + " is not an object property...");
				return null;
			}
			
			// check cases 3, 4, 5 (this is not a n-tuple with n > 2 yet).
			if (argumentList.size() == 2) {

				// extract the ordinary variable argument2OV (the ov of the 2nd argument)
				OrdinaryVariable argument2OV = null;	// if node have only 1 argument, this value should be set to null
				// The node may have only 1 argument... Check it
				if (argumentList.size() > 1) {
					// extract by argument number (this is a number starting from 1), because the list of argument may not be in correct order
					argument2OV = ((ResidentNodePointer)formulaTreeBooleanNode.getNodeVariable()).getArgument(1);// booleanResidentNode.getArgumentNumber(2).getOVariable();
				}
				
				
				// extract the object entity related to the type of argument 2 (this is necessary because we cannot directly navigate from OV's type to an Entity...)
				Entity argument2Entity = null;
				if (argument2OV != null) {
					argument2Entity = this.getDefaultMEBN().getObjectEntityContainer().getObjectEntityByType(argument2OV.getValueType());
				}
				

				// extract the isSubjectIn or isObjectIn relations
				Map<Argument, Map<OWLProperty, Integer>> argumentMappings = getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(
							booleanResidentNode, 
							booleanResidentNode.getMFrag().getMultiEntityBayesianNetwork(), 
							reasoner.getRootOntology()
						);
				
				if (argumentMappings != null) {
					// we know that at this point the resident node has 2 arguments
					Map<OWLProperty, Integer> argMap1 = argumentMappings.get(argumentList.get(0)); // extract the mapping of the 1st argument
					if (argMap1 != null) {
						// checking consistency
						if (argMap1.size() != 1) {
							throw new IllegalArgumentException("Found " + argMap1.size() + " mappings to 1st argument of node " + booleanResidentNode);
						}
						if (!argMap1.keySet().iterator().next().equals(booleanNodeProperty)) {
							throw new IllegalArgumentException("Node " + booleanResidentNode + " is defining uncertainty of " + booleanNodeProperty 
									+ ", but its 1st argument was mapped to owl property " + argMap1.keySet().iterator().next());
						}
						// at this point, we know there is 1 mapping to this argument
						if (argMap1.values().iterator().next().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							// 1st argument is object, so swap the argumentOV1/argument2OV and argumentEntity1/argument2Entity (because at this point the subject was assumed to be the 1st argument)
							OrdinaryVariable tempOV = argument1OV;
							argument1OV = argument2OV;
							argument2OV = tempOV;
							Entity tempEntity = argument1Entity;
							argument1Entity = argument2Entity;
							argument2Entity = tempEntity;
						}	// if argument is either subject or unknown, then use default behavior
					} 

					Map<OWLProperty, Integer> argMap2 = argumentMappings.get(argumentList.get(1)); // extract the mapping of the 2nd argument
					if (argMap2 != null) {
						// checking consistency
						if (argMap2.size() != 1) {
							throw new IllegalArgumentException("Found " + argMap2.size() + " mappings to 2nd argument of node " + booleanResidentNode);
						}
						if (!argMap2.keySet().iterator().next().equals(booleanNodeProperty)) {
							throw new IllegalArgumentException("Node " + booleanResidentNode + " is defining uncertainty of " + booleanNodeProperty 
									+ ", but its 2nd argument was mapped to owl property " + argMap2.keySet().iterator().next());
						}
						// at this point, we know there is 1 mapping to this argument
						if (argMap2.values().iterator().next().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
							// 2nd argument is subject, so swap the argumentOV1/argument2OV and argumentEntity1/argument2Entity (because at this point the subject was assumed to be the 1st argument)
							OrdinaryVariable tempOV = argument1OV;
							argument1OV = argument2OV;
							argument2OV = tempOV;
							Entity tempEntity = argument1Entity;
							argument1Entity = argument2Entity;
							argument2Entity = tempEntity;
						}	// if argument is either object or unknown, then use default behavior
					}
				}
				
				// ov to be queried
				OrdinaryVariable queryOV = null; // this value may be either argument1OV or argument2OV
				// ov not to be queried (it is a known value)
				OrdinaryVariable knownOV = null; // this value may be either ov or argumentOV
				// entity to be queried
				Entity queryEntity = null; // this value may be either ovEntity or argumentEntity
				
				// check case 3: there are only 2 arguments, and both are unknown;
				if (missingOV.contains(argument1OV) && missingOV.contains(argument2OV)) {
					// first, query the arguments that is associated to some entity by the owl property
					// the expression is something like "<OWLClassName> that (<OWLPropertyName> some <OWLClassName>)"
					expression = argument1Entity.getName() 				
							+ " that ( " 										
							+ this.extractName(booleanNodeProperty) 
							+ " some "
							+ argument2Entity.getName()
							+ " ) ";
					
					// do query
					resultOfQuery = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
					
					// Basically, we do recursive call to this method 
					// adding the resultOfQuery to the known values and then concatenate the results of the recursive calls
					
					// add the query results (values of argument 1) to knownSearchResults if the query has returned something
					if (resultOfQuery != null && !resultOfQuery.isEmpty()) {
						
						// extract the names of the returned individuals
						
						// perform multiple recursive queries after adding the returned individual as a known value, 
						// and then concatenate results to this SearchResult
						SearchResult concatenatedSearchResult = null;
						for (OWLIndividual individualOfOV : resultOfQuery) {
							// extract name
							String name = this.extractName(individualOfOV);
							
							// create the updated known value's list (all original known values + result of query)
							List<OVInstance> updatedKnownValuesList = new ArrayList<OVInstance>(knownValues);
							
							// add the results of the query to the updated list
							OVInstance instance = OVInstance.getInstance(argument1OV, LiteralEntityInstance.getInstance(name, argument1Entity.getType()));
							if (!updatedKnownValuesList.contains(instance)) {
								updatedKnownValuesList.add(instance);	// avoid redundancy
							}
							
							// do a recursive query that returns all the values of "ov" (assuming that the argumentOV is known now) and contains the known values in search result
							// TODO optimize (e.g. avoid recursivity)
							SearchResult recursiveResult = this.solveFormulaTreeBooleanNode(formulaTreeBooleanNode, updatedKnownValuesList, context, isToSolveAsPositiveOperation, true);
							// concatenate recursiveResult to concatenatedSearchResult
							if (concatenatedSearchResult == null) {
								// this is the first time concatenatedSearchResult is updated. Initialize it
								concatenatedSearchResult = recursiveResult;
							} else {	// this is not the 1st time concatenatedSearchResult is updated
								// update content of concatenatedSearchResult using the results of the recursive call
								for (String[] recursiveResults : recursiveResult.getValuesResultList()) {
									// CAUTION! the order of OVs in recursiveResult.getValuesResultList() and concatenatedSearchResult.getValuesResultList() are assumed to be the same
									// TODO reorder recursiveResults before adding it to concatenatedSearchResult, so that the ordering of OVs matches.
									concatenatedSearchResult.addResult(recursiveResults);
								}
							}
						}
						
						return concatenatedSearchResult;
					}
					
					// no argumentOV uses the OWLProperty in the ontology, so it is obvious that there is no related ov either 
					// (i.e. if there is no domain, there would be no image as well)
					Debug.println(this.getClass(), booleanNodeProperty + " has no individuals in its domain.");
					return null;
					
				} else if (missingOV.contains(argument1OV)) {
					// case 4. 2nd argument is known and 1st argument is unknown;
					queryOV = argument1OV;	// we must query the argument 1...
					knownOV = argument2OV;	// based on the value of argument 2 (which is known)
					queryEntity = argument1Entity;
				} else {
					// case 5. 1st is known and 2nd is unknown;
					queryOV = argument2OV;
					knownOV = argument1OV;
					queryEntity = argument2Entity;
				}

				// cases 4 and 5 can be evaluated in a similar way.
				
				// extract from the "knownValues" the values related to the known ov. Let's keep the order...
				List<OVInstance> knownOVValues = new ArrayList<OVInstance>();
				for (OVInstance knownValue : knownValues) {
					if (knownOV.equals(knownValue.getOv())) {
						// add all occurrences of knownOV (usually, there is only 1 occurrence, but it is not for sure)
						knownOVValues.add(knownValue);
					}
				}
				
				// because the result knownSearchResults must have synchronized indexes in their arrays 
				// (i.e. knownSearchResults.getOrdinaryVariableSequence()[i] is for knownSearchResults.getValuesResultList().get(x)[i])
				// we cannot perform 1 query that retrieves all elements with the desired order (because the reasoner returns a set, not a list)
				// thus, we must query n times (n is the number of argument's known values)
				for (OVInstance knownValue : knownOVValues) {
					// extract the possible values of ov. Append "not" to expression if isToSolveAsPositiveOperation == false
					// the expression is something like "<OWLClassName> that [not] ([inverse] <OWLPropertyName> value <OWLIndividualName>)"
					expression = queryEntity.getName() 				
					+ " that " 										
					+ (isToSolveAsPositiveOperation?" ( ":"not ( ") 
					// if the query is for the argument, we query the domain of property. If not, we query the image of the property 
					// (in this case, we use "inverse OWLProperty value knownValue" to tell that the domain of that property must be the knownValue)
					+ (queryOV.equals(argument1OV)?"":" inverse ")	// if queryOV is the range, then add inverse
					+ this.extractName(booleanNodeProperty) 
					+ " value "
					+ knownValue.getEntity().getInstanceName()
					+ " ) ";
					
					// do query
					SearchResult auxSearchResult = this.buildSearchResultFromExpression(
//														booleanResidentNode,
														expression, 	// expression for query
														reasoner, 		// owl reasoner to use
														isToAddKnownValuesToSearchResult, 	// if the returned result should also include the known values
														knownValues, 	// the values (OV and individuals) currently known
														knownSearchResults.getOrdinaryVariableSequence(),	// the order of OVs in the returned results 
														queryOV, 	// ov being queried
														knownValue	// known OV and its value
													);
					if (auxSearchResult != null && auxSearchResult.getValuesResultList() != null) {
						// append auxSearchResult to knownSearchResults
						for (String[] result : auxSearchResult.getValuesResultList()) {
							knownSearchResults.addResult(result);
						}
					}
				}
				
				return knownSearchResults;
				
			} else {
				// this is the case when the boolean resident node represents a n-tuple with n > 2,
				// so they need special treatment, because OWL properties are tuples relating one instance to another instance (or datatype), so
				// triples, quaduples, quintuples, etc. needs to be simulated by a individual which represents the tuple (like an entry in table-based entity-relationship
				// database in which there is a table whose entries are references to actual entities).
				// Extract such tuple objects here.
				return this.buildNTupleSearchResultFromNode(
						booleanResidentNode,
						booleanNodeProperty,
						isToSolveAsPositiveOperation,
						reasoner, 
//						isToAddKnownValuesToSearchResult, 
						knownValues, 
						knownSearchResults.getOrdinaryVariableSequence(), 
						null
					);
			}	// end of else
			
			
		} catch (Exception e) {
			throw notAnswered(context, e);
		}
	}

	/**
	 * 
	 * @param residentNode
	 * @param nodeProperty
	 * @param isToSolveAsPositiveOperation
	 * @param reasoner
	 * @param knownValues
	 * @param ordinaryVariableSequence
	 * @param possibleStateOV
	 */
	private SearchResult buildNTupleSearchResultFromNode(
			ResidentNode residentNode, OWLProperty nodeProperty,
			boolean isToSolveAsPositiveOperation, OWLReasoner reasoner,
			List<OVInstance> knownValues,
			OrdinaryVariable[] ordinaryVariableSequence, OVConstantWrapper possibleStateOVWrapper) {
		
		// this is how to get a value of some argument (example is t of MTI(rpt,t), where rpt = RPT1)
		// inverse MTI_hasTimeStep some ((MTI some Thing) that MTI_hasReport value RPT1)
		// if MTI is a predicate (e.g. MTI(rpt,t,speed)::boolean), and speed is object of OWL property MTI, then 
		// inverse MTI_hasTimeStep some ((MTI some Speed) that MTI_hasReport value RPT1)
		
		// this is how to get a value of a function
		// inverse MTI some ((MTI some Thing) that MTI_hasReport value Rpt1)
		// So the part (MTI some Thing) returns findings of MTI, the part "that MTI_hasReport value Rpt1" adds restrictions, and "inverse MTI some" extracts the value you want
		
		SearchResult ret = new SearchResult(ordinaryVariableSequence);
	
		String expression = "";
		// check if this resident node is a predicate (boolean) or function (non-boolean)
		if (!isBoolean(residentNode)) {
			// If defineUncertaintyOf == MTI, and known values are MTI_RPT == Rpt1 (and we don't know), then the query should look like:
			// MTI some Thing and MTI_RPT value Rpt1
			// for negative findings, it would be: not (MTI value Fast) and not (MTI_RPT value Rpt1)
			expression = isToSolveAsPositiveOperation?(this.extractName(nodeProperty) + " some owl:Thing and "):"";
		}
		
		// obtain a mapping from arguments of resident node to OWL properties
		// also convert the mapping to a mapping from respective ordinary variable to OWL properties, 
		// because knownValues is actually a list of instances of ordinary variables, not instances of arguments
		Map<String, Map<OWLProperty, Integer>> ovNameToOWLPropertyMap = new HashMap<String, Map<OWLProperty,Integer>>();
		for (Entry<Argument, Map<OWLProperty, Integer>> entry : getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(residentNode, residentNode.getMFrag().getMultiEntityBayesianNetwork(), reasoner.getRootOntology()).entrySet()) {
			ovNameToOWLPropertyMap.put(entry.getKey().getOVariable().getName(), entry.getValue());
		}
		
		// also check if knownValues is only specifying 1 value per OV
		Map<OrdinaryVariable, List<OVInstance>> instancesPerOVMap = new HashMap<OrdinaryVariable, List<OVInstance>>();
		for (OVInstance knownValue : knownValues) {
			List<OVInstance> list = instancesPerOVMap.get(knownValue.getOv());
			if (list == null) {
				list = new ArrayList<OVInstance>();
			}
			list.add(knownValue);
			instancesPerOVMap.put(knownValue.getOv(), list);
		}
		boolean hasOVWithMultipleValues = false;
		for (List<OVInstance> values : instancesPerOVMap.values()) {
			if (values.size() > 1) {
				hasOVWithMultipleValues = true;
				break;
			}
		}
		
		// check if possibleStateOV is known. If so, we need to change the initial portion of expression to satisfy that the nodeProperty must be at that value
		if (possibleStateOVWrapper != null
				&& (possibleStateOVWrapper.isOV() 
				&& instancesPerOVMap.containsKey(possibleStateOVWrapper.asOV()) 
				&& !instancesPerOVMap.get(possibleStateOVWrapper.asOV()).isEmpty())) {
			expression = "";	// reset expression
			if (!isToSolveAsPositiveOperation) {
				expression += " not ( ";
			}
			expression += this.extractName(nodeProperty) + " value " + instancesPerOVMap.get(possibleStateOVWrapper.asOV()).get(0);
			if (!isToSolveAsPositiveOperation) {
				expression += " ) ";
			}
			expression += " and ";
		}
		
		// use iterators, because we want to append "and" to expression only if there is next element.
		List<Iterator<OVInstance>> iterators = Collections.emptyList();
		if (hasOVWithMultipleValues) {
			// TODO iterate over combinations of possible values if there are more than 1 value for the same OV.
			// For example, if ov1 = {a,b} and ov2={c}, then iterate on [a,c], and then [b,c]. 
			// That is, create an iterator for [a,c], then another iterator for [a,c], and then just include them in the list "iterators"
			throw new UnsupportedOperationException("Current version of KB only allows an ordinary variable to have only 1 known value.");
		} else {
			// iterate only on OVs that are used by this node
			ArrayList<OVInstance> relevantOVValues = new ArrayList<>(knownValues.size());
			for (OVInstance knownValue : knownValues) {
				// ovNameToOWLPropertyMap contains the names of the relevant OVs
				if (ovNameToOWLPropertyMap.containsKey(knownValue.getOv().getName())) {
					relevantOVValues.add(knownValue);
				}
			}
			iterators = Collections.singletonList(relevantOVValues.iterator());
		}
	
		for (Iterator<OVInstance> iterator : iterators) {
			
			while ( iterator.hasNext() ) {
				OVInstance knownValue = iterator.next();
				
				Map<OWLProperty, Integer> argumentMap = ovNameToOWLPropertyMap.get(knownValue.getOv().getName());
				if (argumentMap == null) {
					throw new RuntimeException("Unexpected ov " + knownValue + " found when querying " + residentNode);
				}
				
				if (!isToSolveAsPositiveOperation) {
					expression += " not ( ";
				}
				
				// extract the property related to current OV.
				for (Entry<OWLProperty, Integer> entry : argumentMap.entrySet()) {
					// only consider the 1st valid entry
					if (entry.getValue() == IMappingArgumentExtractor.OBJECT_CODE) {
						// if the argument is an object (instead of subject) of the property, then constrain the value of the property directly
						expression += this.extractName(entry.getKey()) +  " value " + knownValue.getEntity().getInstanceName();
						break;
					} else if (entry.getValue() == IMappingArgumentExtractor.SUBJECT_CODE) {
						// if argument is subject, then constrain the value of the inverse property
						expression += " inverse " + this.extractName(entry.getKey()) +  " value " + knownValue.getEntity().getInstanceName();
						break;
					} // other values are invalid anyway, so ignore
				}
				
				if (!isToSolveAsPositiveOperation) {
					expression += " ) ";
				}
				
				if (iterator.hasNext()) {
					expression += " and ";
				}
				
			}
			
			// check if we could build the expression correctly
			if (expression.isEmpty()) {
				Debug.println(getClass(), "Could not build search expression for resident node " + residentNode);
				Debug.println(getClass(), "Retrieving results from 'ResidentNode#getRandomVariableFindingList'...");
				// extract the list of findings
				List<RandomVariableFinding> findings = residentNode.getRandomVariableFindingList();
				if (findings != null) {
					// fill return object with entries from the finding object
					for (RandomVariableFinding finding : findings) {
						String[] value = new String[ordinaryVariableSequence.length];
						for (int ovIndex = 0; ovIndex < ordinaryVariableSequence.length; ovIndex++) {
							// extract the index of current ov in resident node
							OrdinaryVariable ovInResident = residentNode
									.getOrdinaryVariableByName(ordinaryVariableSequence[ovIndex].getName());
							int indexInResident = residentNode
									.getOrdinaryVariableIndex(ovInResident);
							// find the value of the ov in the finding
							if (indexInResident >= 0) {
								// found entry in the finding
								ObjectEntityInstance inst = finding.getArguments()[indexInResident];
								value[ovIndex] = inst.getInstanceName();
							} else {
								// use any from instancesPerOVMap
								value[ovIndex] = instancesPerOVMap.get(ordinaryVariableSequence[ovIndex]).stream()
										.map(ovInstance -> ovInstance.getEntity().getInstanceName()).findAny()
										.orElse(null);
							}
						}
						ret.addResult(value);
					}
				}
			} else {
				// do query
				SearchResult result = this.buildNTupleSearchResultFromExpression(
						residentNode,	// node being evaluated
						expression, 	// expression for query
						reasoner, 		// owl reasoner to use
//						isToAddKnownValuesToSearchResult, 	// if the returned result should also include the known values
						instancesPerOVMap, 	// the values (OV and individuals) currently known
						ret.getOrdinaryVariableSequence(),	// the order of OVs in the returned results 
						possibleStateOVWrapper		// the OV whose value will be filled with possible state of resident node, instead of arguments.
						);
				
				// append to final results
				for (String[] values : result.getValuesResultList()) {
					ret.addResult(values);
				}
			}
			
			
		}	// end of for each iterator
		
		return ret;
	}

//	/**
//	 * {@link #buildSearchResultFromExpression(String, OWLReasoner, boolean, List, OrdinaryVariable[], List, OVInstance...)}
//	 * @deprecated use {@link #buildSearchResultFromExpression(String, OWLReasoner, boolean, List, OrdinaryVariable[], List, OVInstance...)} instead
//	 */
//	protected SearchResult buildSearchResultFromExpression(ResidentNode resident, String expression, OWLReasoner reasoner, boolean isToAddKnownValuesToSearchResult,
//			List<OVInstance> knownValues, OrdinaryVariable[] orderOfOrdinaryVariables, OrdinaryVariable queryOV, OVInstance ... matchingKnownValues) {
//		return this.buildSearchResultFromExpression(resident, expression, reasoner, isToAddKnownValuesToSearchResult, knownValues, orderOfOrdinaryVariables, Collections.singletonList(queryOV), matchingKnownValues);
//	}
//	
//	/**
//	 *  This method is used in methods for querying OV values 
//	 * (e.g. {@link #solveFormulaTreeBooleanNode(NodeFormulaTree, List, ContextNode, boolean, boolean)})
//	 * by using an Manchester-OWL syntax query for querying "queryOV".
//	 * @param resident : node being evaluated. This is used by {@link #getMappingArgumentExtractor()} if we are querying n-tuples with n > 2
//	 * @param expression : if queryOVs has size 1, then this must be Manchester-OWL syntax for querying queryOVs. If its size is more than 1,
//	 * then this expression must query for n-tuple individuals related to queryOVs.
//	 * @param reasoner : owl reasoner to be used for executing expression 
//	 * @param isToAddKnownValuesToSearchResult : tells whether to add the knownValues to the returned SearchResult
//	 * @param knownValues : values of OVs that are already solved
//	 * @param orderOfOrdinaryVariables : tells the order of ovs in the returned SearchResult
//	 * @param queryOVs : the OVs to be looked for. If more than one, the expresion must be a query for n-tuples related to these ovs. If
//	 * the size is one, the expression must be a query for this OV.
//	 * @param matchingKnownValues : values in knownValues which should match to queryOV. This is necessary in DL queries because
//	 * DL queries usually returns individuals instead of matching individuals (i.e. instead of returning sets like {{Ind1,IndA}; {Ind2,IndB}}, 
//	 * it can only return whether {Ind1, Ind2} or {IndA, IndB} or their combinations. Because of this,
//	 * it is hard to query matching tuples - e.g. pairs. 
//	 * By using this parameter, we can force the values in the returning result to "match" the values in matchingKnownValues. 
//	 * That is, the returned values will virtually represent the following tuples: 
//	 * {{result1,matchingKnownValues[0], matchingKnownValues[1]} ; {result2 ,matchingKnownValues[0],matchingKnownValues[1]} ; ... }.
//	 * Consequently, by iterating on different values of matchingKnownValues, we can simulate/emulate queries that returns "matches" (tuples) instead
//	 * of mere individuals.
//	 * @return SearchResult built from the execution of expression in reasoner
//	 */
//	protected SearchResult buildSearchResultFromExpression(ResidentNode resident, String expression, OWLReasoner reasoner, boolean isToAddKnownValuesToSearchResult,
//			List<OVInstance> knownValues, OrdinaryVariable[] orderOfOrdinaryVariables, List<OrdinaryVariable> queryOVs, OVInstance ... matchingKnownValues) {
//		// this variable will be returned
//		SearchResult ret = null;
//		
////		// We assume matchingKnownValues has only 1 or 0 elements, because no n-ary relationship is implemented...
////		OVInstance knownValue = null;
////		if (matchingKnownValues != null && matchingKnownValues.length > 0) {
////			knownValue = matchingKnownValues[0];	// use only the 1st argument
////		}
////		
////		// extract known OV if knownValue != null
////		OrdinaryVariable knownOV = ((knownValue == null)?null:(knownValue.getOv()));
//		
//		// do query
//		Collection<OWLIndividual> tuples = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
//		
//		// add the query results of ov's possible values to knownSearchResults if the query has returned something
//		if (tuples != null && !tuples.isEmpty()) {
//			// prepare return
//			ret = new SearchResult(orderOfOrdinaryVariables);
//			
//			
//			
//			// make sure knownSearchResults is not null and empty
////			if (knownSearchResults.getValuesResultList() == null || knownSearchResults.getValuesResultList().size() > 0) {
////				System.out.println("There is a synchronization problem: the search result should be empty at this moment, but it was filled... It is going to be overwritten.");
////				return null;
////			}
//			
//			List<OrdinaryVariable> orderOfOrdinaryVariablesList = Arrays.asList(orderOfOrdinaryVariables);
//			// obtain the index in knownSearchResults where we should add the extracted names
//			List<Integer> indexesOfNewValues = new ArrayList<Integer>(queryOVs.size());
//			boolean hasValidIndex = false;				// will become true if some OV is in orderOfOrdinaryVariablesList
//			for (OrdinaryVariable ov : queryOVs) {
//				int index = orderOfOrdinaryVariablesList.indexOf(ov);
//				if (index >= 0) {
//					hasValidIndex = true;	// indicate that we need to fill searchresult with new value
//				}
//				indexesOfNewValues.add(index);
//			}
//			
//			// obtain the index in knownSearchResults where we should add the known values
//			// (this index will be used only if isToAddKnownValuesToSearchResult == true)
//			// it must work even when knownOV == null
//			List<Integer> indexesOfKnownValues = new ArrayList<Integer>(matchingKnownValues.length);
//			for (OVInstance ovInstance : matchingKnownValues) {
//				indexesOfKnownValues.add(orderOfOrdinaryVariablesList.indexOf(ovInstance.getOv()));
//			}
//			
//			// update knownSearchResults if the index is valid
//			if (hasValidIndex) {
//				
//				getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(selectedNode, mebn, ontology)
//				
//				// extract the names of the returned individuals
//				List<String> returnedIndividualNames = new ArrayList<String>();
//				for (OWLIndividual entityIndividualOrTuple : tuples) {
//					
//					// If n-tuple has n<=2, then this is the name of the entity queried.
//					// If n-tuple has n>2, then this is the name of the tuple.
//					String individualName = this.extractName(entityIndividualOrTuple);
//					
//					// create array representing the result
//					String[] result = new String[orderOfOrdinaryVariables.length];
//					// fill the result
//					for (int i = 0; i < result.length; i++) {
//						if (indexesOfNewValues.contains(i)) {
//							if (resi) {
//								
//							}
//						}
//						if (i == indexOfNewValue) {
//							// this is the ex. unknown value (ex. because it is known after the query)
//							result[i] = individualName;
//						} else if (isToAddKnownValuesToSearchResult
//								&& i == indexOfKnownValue) {
//							// this is and was a known value. We add it to the result only if isToAddKnownValuesToSearchResult = true
//							result[i] = ((knownValue != null)?knownValue.getEntity().getInstanceName():null);
//							// note that if a known value has no associated "ex." unknown value, it is not added to result[i]
//							// (because in such case, returnedIndividualNames is empty and this loop will not be called at all)
//						} else {
//							// this is an untreated ov. Usually, we can ignore such ovs, but let's fill it with a default value (from knownValues, if it is known)
//							// check if knownSearchResults.getOrdinaryVariableSequence()[i] is in knownValues
//							OVInstance untreatedKnownValue = null;
//							for (OVInstance ovi : knownValues) {
//								if (ovi.getOv().equals(orderOfOrdinaryVariables[i])) {
//									untreatedKnownValue = ovi;
//									break;
//								}
//							}
//							if (untreatedKnownValue != null) {
//								result[i] = untreatedKnownValue.getEntity().getInstanceName();
//							} else {
//								// this is really, really an unknown value...
//								result[i] = null;
//							}
//						}
//					}
//					ret.addResult(result);
//				}
//			}
//		}
//		return ret;
//	}
	
	/**
	 * Simply checks whether the resident node is a boolean node or not
	 * 
	 * @param residentNode
	 * @return true if resident node contains boolean entity states
	 * @see BooleanStatesEntityContainer
	 * @see MultiEntityBayesianNetwork#getBooleanStatesEntityContainer()
	 */
	public boolean isBoolean(ResidentNode residentNode) {
		try {

			// prepare the true/false boolean states for comparison
			BooleanStatesEntityContainer booleanContainer = residentNode.getMFrag().getMultiEntityBayesianNetwork()
					.getBooleanStatesEntityContainer();
			BooleanStateEntity booleanTrue = booleanContainer.getTrueStateEntity();
			BooleanStateEntity booleanFalse = booleanContainer.getFalseStateEntity();

			// check if possible states of this node include the above values
			Collection<Entity> possibleValueList = new HashSet<>(residentNode.getPossibleValueList());
			return possibleValueList.contains(booleanTrue) && possibleValueList.contains(booleanFalse);

		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to check if " + residentNode + " is Boolean. Considering non-boolean by default...", e);
		}

		return false;
	}

	/**
	 * @param resident : the node which represents the n-tuples being queried by expression. {@link OWLProperty} in {@link #getMappingArgumentExtractor()}
	 * will be then used to query each values of OVs.
	 * @param expression : manchester syntax query for n-tuples
	 * @param reasoner : owl DL reasoner to be used to query the n-tuple owl instances.
	 * @param instancesPerOVMap : values assumed to be known.
	 * @param orderOfOrdinaryVariables : ordering of ordinary variables to be considered in the returned result. See {@link SearchResult}.
	 * @param possibleStateOV: OV in ordinaryVariableSequence whose value will be filled with possible states of resident node (instead of being filled with values of resident's arguments).
	 * @return an instance of {@link SearchResult} filled with results of query "expression". The ordinary variables will be sorted accordingly to ordinaryVariableSequence.
	 */
	private SearchResult buildNTupleSearchResultFromExpression( ResidentNode resident, String expression, OWLReasoner reasoner, 
//	* @param isToAddKnownValuesToSearchResult : if true, the results will include values in knownValues
//			boolean isToAddKnownValuesToSearchResult,
			Map<OrdinaryVariable, List<OVInstance>> instancesPerOVMap, OrdinaryVariable[] orderOfOrdinaryVariables, OVConstantWrapper possibleStateOVWrapper) {
		
		// this variable will be returned
		SearchResult ret = null;
		
		// do query for n-tuples
		Collection<OWLIndividual> tuples = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
		
		// add the query results of ov's possible values to knownSearchResults if the query has returned something
		if (tuples != null && !tuples.isEmpty()) {
			// prepare return
			ret = new SearchResult(orderOfOrdinaryVariables);
			
			// extract IRI and the OWL property related to resident node by "defineUncertaintyOf"
			IRI booleanNodeIRI = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(this.getDefaultMEBN(),resident);
			OWLProperty mainProperty = null;
			if (booleanNodeIRI == null) {
				throw new IllegalArgumentException(resident + " Has no related OWL property. This KB can only solve findings that has a reference to \"definesUncertaintyOf\"");
			} else {
				// extract the property by checking existence
				if (reasoner.getRootOntology().containsObjectPropertyInSignature(booleanNodeIRI, Imports.INCLUDED)) {
					// this is an object property
					mainProperty = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLObjectProperty(booleanNodeIRI);
				} else if (reasoner.getRootOntology().containsDataPropertyInSignature(booleanNodeIRI, Imports.INCLUDED)) {
					// this is a data property
					mainProperty = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLDataProperty(booleanNodeIRI);
				} else {
					throw new IllegalArgumentException("\"definesUncertaintyOf\" " + resident + " is " + booleanNodeIRI + ", which is not an OWL property.");
				}
			}
			
			// extract the mapping from arguments to owl properties, so that we can extract the values related to the tuples we found
			Map<Argument, Map<OWLProperty, Integer>> owlPropertiesOfArgumentsOfSelectedNode = getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(resident, resident.getMFrag().getMultiEntityBayesianNetwork(), reasoner.getRootOntology());
			// we need a mapping from OV to properties, instead of argument to properties, so convert.
			Map<String, Map<OWLProperty, Integer>> ovNameToPropertyMap = new HashMap<String, Map<OWLProperty,Integer>>();
			if (owlPropertiesOfArgumentsOfSelectedNode != null) {
				for (Entry<Argument, Map<OWLProperty, Integer>> entry : owlPropertiesOfArgumentsOfSelectedNode.entrySet()) {
					ovNameToPropertyMap.put(entry.getKey().getOVariable().getName(), entry.getValue());
				}
			}
			
			// extract the related entities (OWL instances) from the tuples
			for (OWLIndividual tuple : tuples) {
				
				// TODO allow n-tuples to use anonymous owl individual
				if (!tuple.isNamed()) {
					Debug.println(getClass(), "Found anonymous n-tuple individual related to resident node " + resident + ": " + tuple);
					continue;
				}
				
				// TODO make sure result is initialized with null
				String[] result = new String[orderOfOrdinaryVariables.length];
				
				// extract the entity for each ov
				for (int i = 0; i < orderOfOrdinaryVariables.length; i++) {
					OrdinaryVariable ov = orderOfOrdinaryVariables[i];
					
					// check if this OV is known
					if (instancesPerOVMap.containsKey(ov) && !instancesPerOVMap.get(ov).isEmpty()) {
						// if there are multiple values for this ov, use the 1st
						result[i] = instancesPerOVMap.get(ov).get(0).getEntity().getInstanceName();
						// TODO handle cases when there are multiple known values for this ov.
						continue;
					}
					
					// extract the 1st valid property mapped in propertyMapping
					OWLProperty property = mainProperty;	// default value is mainProperty -- the one related to definesUncertaintyOf
					boolean isSubject = false;				// by default, entity is an object/range (not a subject/domain) of the mapped property.
					for (Entry<OWLProperty, Integer> entry : ovNameToPropertyMap.get(ov.getName()).entrySet()) {
						if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							property = entry.getKey();
							isSubject = false;
							break;
						} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
							property = entry.getKey();
							isSubject = true;
							break;
						} else {
							System.err.println("Unknown type of mapping. Argument " + ov + " of node " + resident + " is mapped to " + entry.getKey());
						}
					}
					
					if (property == null) {
						System.err.println("Unable to extract mapping for OV " + ov + " of node " + resident + ", but will keep loading other findings.");
						continue;
					}
					
					// query the entity. 
					if (isSubject) {
						// we need to use inverse property
						Collection<OWLIndividual> owlIndividuals = getOWLIndividuals(extractName(property) + " value " + extractName(tuple), reasoner, reasoner.getRootOntology());
						// We assume each tuple is using one property only once, so extract only the 1st individual
						if (owlIndividuals != null && !owlIndividuals.isEmpty()) {
							result[i] = this.extractName(owlIndividuals.iterator().next());
						}
					} else {
						// we can query the property directly
						if (property.isDataPropertyExpression()) {
							Set<OWLLiteral> dataPropertyValues = reasoner.getDataPropertyValues(tuple.asOWLNamedIndividual(), property.asOWLDataProperty());
							if (dataPropertyValues != null && !dataPropertyValues.isEmpty() ) {
								result[i] = dataPropertyValues.iterator().next().getLiteral();
							}
						} else {
							Collection<OWLNamedIndividual> owlIndividuals = getObjectPropertyValues(reasoner, tuple.asOWLNamedIndividual(), property.asOWLObjectProperty());
							if (owlIndividuals != null && !owlIndividuals.isEmpty()) {
								// just use 1 representative element
								result[i] = this.extractName(owlIndividuals.iterator().next());
							}
						}
					}
					
				}
				
				// the above for loop will also handle the following case, so it was commented out
				// if we are querying a non-boolean resident node (possibleStateOV is non-null), query the main property and set to possibleStateOV
//				if (possibleStateOV != null) {
//					NodeSet<OWLNamedIndividual> states = reasoner.getObjectPropertyValues(tuple.asOWLNamedIndividual(), mainProperty.asOWLObjectProperty());
//					if (states != null && !states.isEmpty()) {
//						// search the correct index to insert obtained value
//						for (int i = 0; i < orderOfOrdinaryVariables.length; i++) {
//							if (orderOfOrdinaryVariables[i].equals(possibleStateOV)) {
//								// again, we assume each tuple is using the same property only once
//								result[i] = this.extractName(states.getFlattened().iterator().next());
//								// we assume there are no duplicates
//								break;	 // TODO check for duplicates
//							}
//						}
//					}	
//				}
				
				ret.addResult(result);
				
			}	// end of for each tuple
			
		}	// end of if tuple is not empty
		
		return ret;
	}

	/**
	 * This method is used in methods for querying OV values 
	 * (e.g. {@link #solveFormulaTreeBooleanNode(NodeFormulaTree, List, ContextNode, boolean, boolean)})
	 * by using an Manchester-OWL syntax query for querying "queryOV".
	 * @param expression : Manchester-OWL syntax for querying queryOV 
	 * @param reasoner : owl reasoner to be used for executing expression 
	 * @param isToAddKnownValuesToSearchResult : tells whether to add the knownValues to the returned SearchResult
	 * @param knownValues : values of OVs that are already solved
	 * @param orderOfOrdinaryVariables : tells the order of ovs in the returned SearchResult
	 * @param queryOV : the OV to be looked for. The expression must be a query for this OV.
	 * @param matchingKnownValues : values in knownValues which should match to queryOV. This is necessary in DL queries because
	 * DL queries usually returns individuals instead of matching individuals (i.e. instead of returning sets like {{Ind1,IndA}; {Ind2,IndB}}, 
	 * it can only return whether {Ind1, Ind2} or {IndA, IndB} or their combinations. Because of this,
	 * it is hard to query matching tuples - e.g. pairs. 
	 * By using this parameter, we can force the values in the returning result to "match" the values in matchingKnownValues. 
	 * That is, the returned values will virtually represent the following tuples: 
	 * {{result1,matchingKnownValues[0], matchingKnownValues[1]} ; {result2 ,matchingKnownValues[0],matchingKnownValues[1]} ; ... }.
	 * Consequently, by iterating on different values of matchingKnownValues, we can simulate/emulate queries that returns "matches" (tuples) instead
	 * of mere individuals.
	 * 
	 * @return SearchResult built from the execution of expression in reasoner
	 */
	protected SearchResult buildSearchResultFromExpression(String expression, OWLReasoner reasoner, boolean isToAddKnownValuesToSearchResult,
			List<OVInstance> knownValues, OrdinaryVariable[] orderOfOrdinaryVariables, OrdinaryVariable queryOV, OVInstance ... matchingKnownValues) {
		// this variable will be returned
		SearchResult ret = null;
		
		// We assume matchingKnownValues has only 1 or 0 elements, because no n-ary relationship is implemented...
		// TODO implement n-ary relationship
		OVInstance knownValue = null;
		if (matchingKnownValues != null && matchingKnownValues.length > 0) {
			knownValue = matchingKnownValues[0];	// use only the 1st argument
		}
		
		// extract known OV if knownValue != null
		OrdinaryVariable knownOV = ((knownValue == null)?null:(knownValue.getOv()));
		
		// do query
		Collection<OWLIndividual> resultOfQuery = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
		
		// add the query results of ov's possible values to knownSearchResults if the query has returned something
		if (resultOfQuery != null && !resultOfQuery.isEmpty()) {
			// prepare return
			ret = new SearchResult(orderOfOrdinaryVariables);
			
			// extract the names of the returned individuals
			List<String> returnedIndividualNames = new ArrayList<String>();
			for (OWLIndividual individualOfOV : resultOfQuery) {
				returnedIndividualNames.add(this.extractName(individualOfOV));
			}
			
			// make sure knownSearchResults is not null and empty
//			if (knownSearchResults.getValuesResultList() == null || knownSearchResults.getValuesResultList().size() > 0) {
//				System.out.println("There is a synchronization problem: the search result should be empty at this moment, but it was filled... It is going to be overwritten.");
//				return null;
//			}
			
			// obtain the index in knownSearchResults where we should add the extracted names
			int indexOfNewValue = Arrays.asList(orderOfOrdinaryVariables).indexOf(queryOV);
			
			// obtain the index in knownSearchResults where we should add the known values
			// (this index will be used only if isToAddKnownValuesToSearchResult == true)
			int indexOfKnownValue = Arrays.asList(orderOfOrdinaryVariables).indexOf(knownOV);	// it must work even when knownOV == null
			
			// update knownSearchResults if the index is valid
			if (indexOfNewValue >= 0) {
				// create several string arrays. If its index is indexOfNewValue, then its value will be one of the result of query
				for (String individualName : returnedIndividualNames) {
					// create array representing the result
					String[] result = new String[orderOfOrdinaryVariables.length];
					// fill the result
					for (int i = 0; i < result.length; i++) {
						if (i == indexOfNewValue) {
							// this is the ex. unknown value (ex. because it is known after the query)
							result[i] = individualName;
						} else if (isToAddKnownValuesToSearchResult
								&& i == indexOfKnownValue) {
							// this is and was a known value. We add it to the result only if isToAddKnownValuesToSearchResult = true
							result[i] = ((knownValue != null)?knownValue.getEntity().getInstanceName():null);
							// note that if a known value has no associated "ex." unknown value, it is not added to result[i]
							// (because in such case, returnedIndividualNames is empty and this loop will not be called at all)
						} else {
							// this is an untreated ov. Usually, we can ignore such ovs, but let's fill it with a default value (from knownValues, if it is known)
							// check if knownSearchResults.getOrdinaryVariableSequence()[i] is in knownValues
							OVInstance untreatedKnownValue = null;
							for (OVInstance ovi : knownValues) {
								if (ovi.getOv().equals(orderOfOrdinaryVariables[i])) {
									untreatedKnownValue = ovi;
									break;
								}
							}
							if (untreatedKnownValue != null) {
								result[i] = untreatedKnownValue.getEntity().getInstanceName();
							} else {
								// this is really, really an unknown value...
								result[i] = null;
							}
						}
					}
					ret.addResult(result);
				}
			}
		}
		return ret;
	}

	
	/**
	 * A data transfer object and wrapper that represents either 
	 * an ordinary variable or an entity (constant)
	 * 
	 * @author cardialfly
	 */
	public class OVConstantWrapper {
		private final Object wrapped;

		public OVConstantWrapper(OrdinaryVariable ov) {
			super();
			this.wrapped = ov;
		}
		public OVConstantWrapper(ObjectEntityInstance constant) {
			super();
			this.wrapped = constant;
		}
		public OVConstantWrapper(CategoricalStateEntity constant) {
			super();
			this.wrapped = constant;
		}
		public OVConstantWrapper(OVInstance constant) {
			super();
			this.wrapped = constant;
		}
		public OVConstantWrapper(Object obj) {
			if (!(obj instanceof OrdinaryVariable)
					&& !(obj instanceof ObjectEntityInstance)
					&& !(obj instanceof OVInstance)
					&& !(obj instanceof CategoricalStateEntity)) {
				throw new IllegalArgumentException(obj.toString());
			}
			this.wrapped = obj;
		}
		public boolean isOV() {
			return wrapped instanceof OrdinaryVariable
					|| wrapped instanceof OVInstance;
		}
		public boolean isCategorical() {
			return wrapped instanceof CategoricalStateEntity;
		}
		public boolean isInstance() {
			return wrapped instanceof ObjectEntityInstance;
		}
		public OrdinaryVariable asOV() {
			if (wrapped instanceof OrdinaryVariable) {
				return (OrdinaryVariable) wrapped;
			} else if (wrapped instanceof OVInstance) {
				return ((OVInstance) wrapped).getOv();
			}
			return null;
		}
		public Entity asEntity() {
			if (isCategorical() || isInstance()) {
				return (Entity) wrapped;
			}
			return null;
		}
		
		public String getName() {
			if (isOV()) {
				return asOV().getName();
			} else if (isCategorical() || isInstance()) {
				return ((Entity) wrapped).getName();
			}
			return null;
		}
		
		public String getValue() {
			if (isOV()) {
				if (wrapped instanceof OVInstance) {
					return ((OVInstance) wrapped).getEntity().getInstanceName();
				} else {
					// no value for uninstantiated OV
					return "";
				}
			}
			return getName();
		}
		
		public Entity getTypeEntity() {
			if (isOV()) {
				return getDefaultMEBN().getObjectEntityContainer().getObjectEntityByType((asOV()).getValueType());
			} else if (isInstance()) {
				return ((ObjectEntityInstance) wrapped).getInstanceOf();
			} else if (isCategorical()) {
				return (CategoricalStateEntity) wrapped;
			}
			return null;
			
		}
		@Override
		public int hashCode() {
			return wrapped.hashCode();
		}
		@Override
		public boolean equals(Object obj) {
			return wrapped.equals(obj);
		}
		@Override
		public String toString() {
			return wrapped.toString();
		}
		
	}

	/**
	 * Solve formulas in the following format:
	 * ov1 = ov2; ov1 = const2; const1 = ov2; const1 = const2.
	 * CAUTION: because OWL reasoners assumes open-world assumption, the "not" operator can retrieve less values than you may expect
	 * (because unless you explicitly say that "not (individual1 = individual2)" is valid, OWL reasoners will not consider that two individuals are different).
	 * This is called inside {@link #solveFormulaTree(NodeFormulaTree, List, ContextNode, boolean, boolean)}.
	 * The ovs can be a const
	 * @param formulaTreeLeft : this is a subtree of the top formula (which uses composite pattern), and it represents the "ov1" in ov1 = ov2
	 * @param formulaTreeRight : this is a subtree of the top formula (which uses composite pattern), and it represents the "ov2" in ov1 = ov2
	 * @param knownValues : the known OV values (values in this list will not be queried to KB)
	 * @param isToSolveAsPositiveOperation : if set to false, ov != nonBooleanNode(arg) will be evaluated instead. 
	 * @param isToAddKnownValuesToSearchResult : if true, the values in knownValues will be added to the returned value.
	 * @param context : the context node being evaluated
	 * @return the SearchResult or null if the formula could not be solved by this method.
	 */
	protected SearchResult solveFormulaTreeOV1EqualsOV2( NodeFormulaTree formulaTreeLeft, NodeFormulaTree formulaTreeRight,
			List<OVInstance> knownValues, ContextNode context,
			boolean isToSolveAsPositiveOperation, boolean isToAddKnownValuesToSearchResult) {

		try {
			if (knownValues == null) {
				// consider null and empty in a same manner
				knownValues = new ArrayList<>();
			}
			
			// extract what ordinary variables we should search (i.e. they do not have values specified in ovInstances)
			OrdinaryVariable[] missingOVArray = context.getOVFaultForOVInstanceSet(knownValues).toArray(
			                                		   new OrdinaryVariable[context.getOVFaultForOVInstanceSet(knownValues).size()]); 
			
			// instantiate a brand-new search result here, so that multiple queries to reasoner can append the results to this object...
			SearchResult knownSearchResults = null;
			if (isToAddKnownValuesToSearchResult) {
				// if we should add the known values to the search result, we should call the constructor of SearchResult
				// using an array containing both missingOVArray and the OVs of knownValues. So, let's create such array...
				List<OrdinaryVariable> missingAndKnownOVList = new ArrayList<OrdinaryVariable>(Arrays.asList(missingOVArray));
				// fill with the OVs in knownValues
				for (OVInstance knownValue : knownValues) {
					missingAndKnownOVList.add(knownValue.getOv());
				}
				// convert the missingAndKnownOVList to array and instantiate 
				knownSearchResults = new SearchResult(missingAndKnownOVList.toArray(new OrdinaryVariable[missingAndKnownOVList.size()]));
			} else {
				knownSearchResults = new SearchResult(missingOVArray);
			}
			
			// extract the ordinary variable ov1
			OVConstantWrapper left = new OVConstantWrapper(formulaTreeLeft.getNodeVariable());
			
			// extract the ordinary variable of the argument (only 1) of nonBooleanNode
			OVConstantWrapper right = new OVConstantWrapper(formulaTreeRight.getNodeVariable());
			
			// extract the object entity related to the type of ov1 (this is necessary because we cannot directly navigate from OV's type to an Entity...)
//			Entity leftEntity = this.getDefaultMEBN().getObjectEntityContainer().getObjectEntityByType(left.getValueType());
//			Entity leftEntity = left.getTypeEntity();
			
			// extract the object entity related to the type of ov2 (this is necessary because we cannot directly navigate from OV's type to an Entity...)
//			Entity rightEntity = this.getDefaultMEBN().getObjectEntityContainer().getObjectEntityByType(right.getValueType());
//			Entity rightEntity = right.getTypeEntity();
			
			// extract reasoner
			OWLReasoner reasoner = this.getDefaultOWLReasoner();
			
			// convert the array of missing ordinary variables to a list
//			List<OrdinaryVariable> missingOV = new ArrayList<OrdinaryVariable>(Arrays.asList(knownSearchResults.getOrdinaryVariableSequence()));
			List<OrdinaryVariable> missingOV = new ArrayList<OrdinaryVariable>(Arrays.asList(missingOVArray));
			
			// expression of the query
			String expression = "";
			
			// extract the possible values of OV if it is unknown
			Collection<OWLIndividual> resultOfQuery = new HashSet<OWLIndividual>();
			
			// ov to be queried
			OVConstantWrapper query = null; // this value may be either ov1 or ov2
			// ov not to be queried (it is a known value)
			OVConstantWrapper known = null; // this value may be either ov1 or ov2
			// entity to be queried
//			Entity queryEntity = null; // this value may be either ov1Entity or ov2Entity
			
			// there are 3 possible cases:
			// case 1 (special case). both ov1 and ov2 are unknown;
			// case 2. only ov1 is unknown;
			// case 3. only ov2 is unknown;
			// case 4 (special case). both are known;
			boolean isBothKnown = false;
			if (left.isOV() && missingOV.contains(left.asOV()) && right.isOV() && missingOV.contains(right.asOV())) {
				// case 1 (special case). both ov1 and ov2 are unknown;
				// first, query the individuals of ov1 that are also of ov2's type
				// the expression is something like "<OWLClassName> that <OWLClassName>"
				expression = left.getTypeEntity().getName() 				
				+ " that " 										
				+ right.getTypeEntity().getName();
				
				// do query
				resultOfQuery = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
				
				// Basically, we do recursive call to this method (solveFormulaTreeOV1EqualsOV2)
				// adding the resultOfQuery to the known values and then concatenate the results of the recursive calls
				
				// add the query results of ov2's possible values to knownSearchResults if the query has returned something
				if (resultOfQuery != null && !resultOfQuery.isEmpty()) {
					SearchResult ret = null;	// this variable will contain all results of the iterative recursive queries
					// iterate on results
					for (OWLIndividual individualOfOV : resultOfQuery) {
						// extract the name of the returned individual
						String name = this.extractName(individualOfOV);
						// create the updated known value's list (which is the all original known values + the result of the query)
						List<OVInstance> updatedKnownValuesList = new ArrayList<OVInstance>(knownValues);
						// the results of the query are individuals of the ov1
						OVInstance instance = OVInstance.getInstance(left.asOV(), LiteralEntityInstance.getInstance(name, left.getTypeEntity().getType()));
						if (!updatedKnownValuesList.contains(instance)) {
							updatedKnownValuesList.add(instance);	// avoid redundancy
						}
						// do a recursive query that returns all the values of "ov2" (assuming that the ov1 is known now) and contains the known values in search result
						SearchResult recursiveResult = this.solveFormulaTreeOVEqualsToNonBooleanNode(formulaTreeLeft, formulaTreeRight, updatedKnownValuesList, context, isToSolveAsPositiveOperation, true);
						// append recursiveResult to ret. 
						if (ret == null) {
							// this is the first time we update ret. Initialize it
							ret = recursiveResult;
						} else {
							// We assume recursiveResult.getOrdinaryVariableSequence() and .getOrdinaryVariableSequence() are synchronized
							// TODO make sure recursiveResult.getOrdinaryVariableSequence() and .getOrdinaryVariableSequence() are synchronized
							for (String[] valueToAppend : recursiveResult.getValuesResultList()) {
								// we do not need to check duplicates - there are no duplicates on recursive calls for different values of "knownValues"
								ret.addResult(valueToAppend);	
							}
						}
					}
					
					return ret;
					
				}
			
				// no argumentOV uses the OWLProperty in the ontology, so it is obvious that there is no related ov either 
				// (i.e. if there is no domain, there would be no image as well)
				Debug.println(this.getClass(), left + " and " + right + " have no common individuals, probably because of incompatible types.");
				return null;
			} else if (left.isOV() && missingOV.contains(left.asOV())) {
				// case 2. only ov1 is unknown;
				query = left;
				known = right;
//				queryEntity = leftEntity;
			} else if (right.isOV() && missingOV.contains(right.asOV())) {
				// case 3. only ov2 is unknown;
				query = right;
				known = left;
//				queryEntity = rightEntity;
			} else {
				// case 4 (special case). both are known;
				// nothing to query
				query = left;
				known = right;
//				queryEntity = null;
				// let known hold one of the known values
				if (!left.isOV()) {
					query = right;
					known = left;
				}
				isBothKnown = true;
			}
			
			// cases 2 and 3 can be evaluated in a similar way.
			
			// extract from the "knownValues" the values related to the unknown ov. Let's keep the order...
			List<String> knownOVValues = new ArrayList<>();
			if (isBothKnown) {
				// known is already holding a known value, so retrieve the other (the query)
				// will search for values equivalent to both simultaneously
				for (OVInstance knownValue : knownValues) {
					if (query.isOV()
							&& query.asOV().equals(knownValue.getOv())) {
						knownOVValues.add(knownValue.getEntity().getInstanceName());
					}
				}
			} else {
				// will search for values equivalent to known OV
				for (OVInstance knownValue : knownValues) {
					if (known.isOV()
							&& known.asOV().equals(knownValue.getOv())) {
						knownOVValues.add(knownValue.getEntity().getInstanceName());
					}
				}
				// append constants
				if (known.isCategorical() || known.isInstance()) {
					knownOVValues.add(known.getValue());
				}
			}
			
			// because the result knownSearchResults must have synchronized indexes in their arrays 
			// (i.e. knownSearchResults.getOrdinaryVariableSequence()[i] is for knownSearchResults.getValuesResultList().get(x)[i])
			// we cannot perform 1 query that retrieves all elements with the desired order (because the reasoner returns a set, not a list)
			// thus, we must query n times (n is the number of known values)
			for (String knownValue : knownOVValues) {
				if (isBothKnown) {
					// tautologies like "x = x" or "x = a" (with x known as a)
					expression = " { "
							+ known.getValue()
							+ " } "
							+ " that " 										
							+ (isToSolveAsPositiveOperation?"":" not ") 
							+ " { "
							+ knownValue
							+ " } ";
				} else {
					// extract the possible values of the unknown OV. Append "not" to expression if isToSolveAsPositiveOperation == false
					// the expression is something like "<OWLClassName> that [not] {<known individual>}"
					expression = query.getTypeEntity().getName() 				
							+ " that " 										
							+ (isToSolveAsPositiveOperation?"":" not ") 
							+ " { "
							+ knownValue
							+ " } ";
				}
				
				// do query
				resultOfQuery = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
				
				// add the query results of ov's possible values to knownSearchResults if the query has returned something
				if (resultOfQuery != null && !resultOfQuery.isEmpty()) {
					
					// extract the names of the returned individuals
					List<String> returnedIndividualNames = new ArrayList<String>();
					for (OWLIndividual individualOfOV : resultOfQuery) {
						returnedIndividualNames.add(this.extractName(individualOfOV));
					}
					
					// make sure knownSearchResults is not null and empty
					if (knownSearchResults.getValuesResultList() == null || knownSearchResults.getValuesResultList().size() > 0) {
						System.err.println("There is a synchronization problem: the search result should be empty at this moment, but it was filled... It is going to be overwritten.");
						return null;
					}
					
					// obtain the index in knownSearchResults where we should add the extracted names
					int indexOfNewValue = -1;
					if (query.isOV()) {
						indexOfNewValue = Arrays.asList(knownSearchResults.getOrdinaryVariableSequence()).indexOf(query.asOV());
					}
					
					// obtain the index in knownSearchResults where we should add the known values
					// (this index will be used only if isToAddKnownValuesToSearchResult == true)
					int indexOfKnownValue = -1;
					if (known.isOV()) {
						indexOfKnownValue = Arrays.asList(knownSearchResults.getOrdinaryVariableSequence()).indexOf(known.asOV());
					}
					
					// update knownSearchResults
					// create several string arrays. If its index is indexOfNewValue, then its value will be one of the result of query
					for (String individualName : returnedIndividualNames) {
						// create array representing the result
						String[] result = new String[knownSearchResults.getOrdinaryVariableSequence().length];
						// fill the result
						for (int i = 0; i < result.length; i++) {
							if (i == indexOfNewValue) {
								// this is the ex. unknown value (ex. because it is known after the query)
								result[i] = individualName;
							} else if (isToAddKnownValuesToSearchResult
									&& i == indexOfKnownValue) {
								// this is and was a known value. We add it to the result only if isToAddKnownValuesToSearchResult = true
								result[i] = knownValue;
								// note that if a known value has no associated "ex." unknown value, it is not added to result[i]
								// (because in such case, returnedIndividualNames is empty and this loop will not be called at all)
							} else {
								// this is an untreated ov
//									System.err.println("The OV " + knownSearchResults.getOrdinaryVariableSequence()[i] + " was not correclty handled... ");
								// check if knownSearchResults.getOrdinaryVariableSequence()[i] is in knownValues
								OVInstance untreatedKnownValue = null;
								for (OVInstance ovi : knownValues) {
									if (ovi.getOv().equals(knownSearchResults.getOrdinaryVariableSequence()[i])) {
										untreatedKnownValue = ovi;
										break;
									}
								}
								if (untreatedKnownValue != null) {
									result[i] = untreatedKnownValue.getEntity().getInstanceName();
								} else {
									// this is really an unknown value...
									result[i] = null;
								}
							}
						}
						knownSearchResults.addResult(result);
					}
				}
			}
			
			return knownSearchResults;
		} catch (Exception e) {
			Debug.println(this.getClass(), "This method can only solve expressions like \"[not] ov1 = ov2\"", e);
		}
		
		return null;
	}

	/**
	 * This method solves a formula in the following format:
	 * ov = nonBooleanNode(args); or CONSTANT = nonBooleanNode(args);
	 * This is called inside {@link #solveFormulaTree(NodeFormulaTree, List, ContextNode, boolean, boolean)}
	 * @param treeRepresentingOVOrConstant : this is a subtree of the top formula (which uses composite pattern), and it represents the "ov" in ov = nonBooleanNode(args)
	 * @param treeRepresentingNonBooleanNode : this is a subtree of the top formula (which uses composite pattern), and it represents the "nonBooleanNode(args)" in ov = nonBooleanNode(args)
	 * @param knownValues : the known OV values (values in this list will not be queried to KB)
	 * @param isToSolveAsPositiveOperation : if set to false, ov != nonBooleanNode(arg) will be evaluated instead. 
	 * @param isToAddKnownValuesToSearchResult : if true, the values in knownValues will be added to the returned value.
	 * @param context : the context node being evaluated
	 * @return the SearchResult or null if the formula could not be solved by this method.
	 */
	protected SearchResult solveFormulaTreeOVEqualsToNonBooleanNode( NodeFormulaTree treeRepresentingOVOrConstant, NodeFormulaTree treeRepresentingNonBooleanNode , 
			List<OVInstance> knownValues, ContextNode context, boolean isToSolveAsPositiveOperation, boolean isToAddKnownValuesToSearchResult) {
		try {

			if (knownValues == null) {
				// consider null and empty in a same manner
				knownValues = new ArrayList<OVInstance>();
			}
			
			// extract what ordinary variables we should search (i.e. they do not have values specified in ovInstances)
			OrdinaryVariable missingOVArray[] = context.getOVFaultForOVInstanceSet(knownValues).toArray(
			                                		   new OrdinaryVariable[context.getOVFaultForOVInstanceSet(knownValues).size()]); 
			
			// TODO extract current arguments instead of the pointed argument
			// extract the ordinary variable ov
//			OrdinaryVariable ov = null;
//			if (treeRepresentingOVOrConstant.getNodeVariable() instanceof OrdinaryVariable) {
//				ov = (OrdinaryVariable)treeRepresentingOVOrConstant.getNodeVariable();
//			} 
			OVConstantWrapper ovWrapper = new OVConstantWrapper(treeRepresentingOVOrConstant.getNodeVariable());
			
			// extract the ordinary variable of the argument (only 1) of nonBooleanNode
			// use current OV instead of using an OV from the original Resident Node
//			OrdinaryVariable argumentOV = ((ResidentNodePointer)treeRepresentingNonBooleanNode.getNodeVariable()).getArgument(0); //((ResidentNodePointer)treeRepresentingNonBooleanNode.getNodeVariable()).getResidentNode().getArgumentList().get(0).getOVariable();
			OVConstantWrapper argumentOVWrapper = new OVConstantWrapper(((ResidentNodePointer)treeRepresentingNonBooleanNode.getNodeVariable()).getArgument(0)); 
			
			// extract the object entity related to the type of ov (this is necessary because we cannot directly navigate from OV's type to an Entity...)
//			Entity ovEntity = null;
//			if (ov != null) {
//				ovEntity = this.getDefaultMEBN().getObjectEntityContainer().getObjectEntityByType(ov.getValueType());
//			} else {
//				// this should be a constant
//				ovEntity = (ObjectEntityInstance)treeRepresentingOVOrConstant.getNodeVariable();
//			}
			
			// extract the object entity related to the type of argumentOV (this is necessary because we cannot directly navigate from OV's type to an Entity...)
//			Entity argumentEntity = this.getDefaultMEBN().getObjectEntityContainer().getObjectEntityByType(argumentOV.getValueType());
			
			// extract reasoner
			OWLReasoner reasoner = this.getDefaultOWLReasoner();
			
			// extract the resident node used by the context node
			ResidentNode residentNode = ((ResidentNodePointer)treeRepresentingNonBooleanNode.getNodeVariable()).getResidentNode();
			
			// extract IRI of the object property related to nonBooleanNode
			IRI nonBooleanNodeIRI = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(this.getDefaultMEBN(), residentNode);
			if (!reasoner.getRootOntology().containsObjectPropertyInSignature(nonBooleanNodeIRI, Imports.INCLUDED)
					&& !nonBooleanNodeIRI.equals(OWLRDFVocabulary.RDF_TYPE.getIRI())
					&& !supportsRDFType()) {
				// this reasoner can only solve findings that has a reference to "definesUncertaintyOf"
				return null;
			}
			
			// extract the object property
			OWLObjectProperty nonBooleanNodeProperty = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLObjectProperty(nonBooleanNodeIRI);
			

			// instantiate the value to return now...
			SearchResult knownSearchResults = null;
			if (isToAddKnownValuesToSearchResult) {
				// if we should add the known values to the search result, we should call the constructor of SearchResult
				// using an array containing both missingOVArray and the OVs of knownValues. So, let's create such array...
				List<OrdinaryVariable> missingAndKnownOVList = new ArrayList<OrdinaryVariable>(Arrays.asList(missingOVArray));
				// fill with the OVs in knownValues
				for (OVInstance knownValue : knownValues) {
					missingAndKnownOVList.add(knownValue.getOv());
				}
				// convert the missingAndKnownOVList to array and instantiate 
				knownSearchResults = new SearchResult(missingAndKnownOVList.toArray(new OrdinaryVariable[missingAndKnownOVList.size()]));
			} else {
				knownSearchResults = new SearchResult(missingOVArray);
			}
			
			
			
			// convert the array of missing ordinary variables to a list
			List<OrdinaryVariable> missingOV = new ArrayList<OrdinaryVariable>(Arrays.asList(missingOVArray));
			
			
			// special case of n-tuples: ov = nonBooleanNode(<2+ arguments>)
			if ( ( residentNode.getTypeOfStates() == ResidentNode.CATEGORY_RV_STATES || residentNode.getTypeOfStates() == ResidentNode.OBJECT_ENTITY )
					&& residentNode.getArgumentList().size() >= 2) {
				// build the expression for search results of n-tuple findings
				return buildNTupleSearchResultFromNode(
						residentNode, 
						nonBooleanNodeProperty, 
						isToSolveAsPositiveOperation, 
						reasoner, 
						knownValues, 
						knownSearchResults.getOrdinaryVariableSequence(), 
						ovWrapper
						);
			}
			

			// extract the isSubjectIn or isObjectIn relations
			Map<Argument, Map<OWLProperty, Integer>> argumentMappings = getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(
						residentNode, 
						residentNode.getMFrag().getMultiEntityBayesianNetwork(), 
						reasoner.getRootOntology()
					);
			
			if (argumentMappings != null) {
				// we know that at this point the resident node has 1 argument
				Map<OWLProperty, Integer> argMap = argumentMappings.get(residentNode.getArgumentList().get(0)); // extract the mapping of the only argument
				if (argMap != null) {
					// checking consistency
					if (argMap.size() != 1) {
						throw new IllegalArgumentException("Found " + argMap.size() + " mappings to argument of node " + residentNode);
					}
					if (!argMap.keySet().iterator().next().equals(nonBooleanNodeProperty)) {
						throw new IllegalArgumentException("Node " + residentNode + " is defining uncertainty of " + nonBooleanNodeProperty 
								+ ", but its argument was mapped to owl property " + argMap.keySet().iterator().next());
					}
					// at this point, we know there is 1 mapping to this argument
					if (argMap.values().iterator().next().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
						// argument is object, so swap the argumentOV/ov and argumentEntity/ovEntity (because at this point the subject was assumed to be the argument)
						OVConstantWrapper temp = argumentOVWrapper;
						argumentOVWrapper = ovWrapper;
						ovWrapper = temp;
//						Entity tempEntity = argumentEntity;
//						argumentEntity = ovEntity;
//						ovEntity = tempEntity;
					}	// if argument is either subject or unknown, then use default behavior
				} 
			}
			
			
			// expression of the query
			String expression = "";
			
			// there are only 3 possible cases:
			// case 1 (special case). both ov and argumentOV are unknown;
			// case 2. only ov is unknown;
			// case 3. only argumentOV is unknown;
			
			// extract the possible values of OV if it is unknown
			Collection<OWLIndividual> resultOfQuery = new HashSet<OWLIndividual>();
			
			// ov to be queried
			OVConstantWrapper queryOV = null; // this value may be either ov or argumentOV
			// ov not to be queried (it is a known value)
			OVConstantWrapper knownOV = null; // this value may be either ov or argumentOV
			// entity to be queried
//			Entity queryEntity = null; // this value may be either ovEntity or argumentEntity
			
			boolean isBothKnown = false;
			if (ovWrapper.isOV() && missingOV.contains(ovWrapper.asOV()) && missingOV.contains(argumentOVWrapper.asOV())) {
				// case 1 (special case). both ov and argumentOV are unknown;
				// first, query the arguments that is associated to some entity by the owl property
				// the expression is something like "<OWLClassName> that (<OWLPropertyName> some <OWLClassName>)"
				expression = argumentOVWrapper.getTypeEntity().getName() 				
				+ " that ( " 										
				+ this.extractName(nonBooleanNodeProperty) 
				+ " some "
				+ ovWrapper.getTypeEntity().getName()
				+ " ) ";
				
				// do query
				resultOfQuery = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
				
				// Basically, we do recursive call to this method (solveFormulaTreeOVEqualsToNonBooleanNode1Argument)
				// adding the resultOfQuery to the known values and then concatenate the results of the recursive calls
				
				// add the query results of ov's possible values to knownSearchResults if the query has returned something
				if (resultOfQuery != null && !resultOfQuery.isEmpty()) {
					
					// extract the names of the returned individuals
//					List<String> returnedIndividualNames = new ArrayList<String>();
					
					// perform multiple recursive queries after adding the returned individual as a known value, 
					// and then concatenate results to this SearchResult
					SearchResult concatenatedSearchResult = null;
					for (OWLIndividual individualOfOV : resultOfQuery) {
						
//						returnedIndividualNames.add(this.extractName(individualOfOV));
						String name = this.extractName(individualOfOV);
						
						// create the updated known value's list (all original known values + result of query)
						List<OVInstance> updatedKnownValuesList = new ArrayList<OVInstance>(knownValues);
						
						// add the results of the query to the updated list
//						for (String name : returnedIndividualNames) {
//							// the results of the query are individuals of the argument OV
//							OVInstance instance = OVInstance.getInstance(argumentOV, LiteralEntityInstance.getInstance(name, argumentEntity.getType()));
//							if (!updatedKnownValuesList.contains(instance)) {
//								updatedKnownValuesList.add(instance);	// avoid redundancy
//							}
//						}
						OVInstance instance = OVInstance.getInstance(argumentOVWrapper.asOV(), LiteralEntityInstance.getInstance(name, argumentOVWrapper.getTypeEntity().getType()));
						if (!updatedKnownValuesList.contains(instance)) {
							updatedKnownValuesList.add(instance);	// avoid redundancy
						}

						// do a recursive query that returns all the values of "ov" (assuming that the argumentOV is known now) and contains the known values in search result
						// TODO optimize (e.g. avoid recursivity)
						SearchResult recursiveResult = this.solveFormulaTreeOVEqualsToNonBooleanNode(treeRepresentingOVOrConstant, treeRepresentingNonBooleanNode, updatedKnownValuesList, context, isToSolveAsPositiveOperation, true);
						// concatenate recursiveResult to concatenatedSearchResult
						if (concatenatedSearchResult == null) {
							// this is the first time concatenatedSearchResult is updated. Initialize it
							concatenatedSearchResult = recursiveResult;
						} else {	// this is not the 1st time concatenatedSearchResult is updated
							// update content of concatenatedSearchResult using the results of the recursive call
							for (String[] recursiveResults : recursiveResult.getValuesResultList()) {
								// CAUTION! the order of OVs in recursiveResult.getValuesResultList() and concatenatedSearchResult.getValuesResultList() are assumed to be the same
								// TODO reorder recursiveResults before adding it to concatenatedSearchResult, so that the ordering of OVs matches.
								concatenatedSearchResult.addResult(recursiveResults);
							}
						}
					}
					
					return concatenatedSearchResult;
				}
			
				// no argumentOV uses the OWLProperty in the ontology, so it is obvious that there is no related ov either 
				// (i.e. if there is no domain, there would be no image as well)
				Debug.println(this.getClass(), nonBooleanNodeProperty + " has no individuals in its domain.");
				return null;
				
			} else if (ovWrapper.isOV() && missingOV.contains(ovWrapper.asOV())) {
				// case 2. only ov is unknown;
				queryOV = ovWrapper;
				knownOV = argumentOVWrapper;
//				queryEntity = ovEntity;
			} else if (argumentOVWrapper.isOV() && missingOV.contains(argumentOVWrapper.asOV())) {
				// case 3. only argumentOV is unknown;
				queryOV = argumentOVWrapper;
				knownOV = ovWrapper;
//				queryEntity = argumentEntity;
			} else {
				// both are known
				isBothKnown = true;
				queryOV = argumentOVWrapper;
				knownOV = ovWrapper;
				if (ovWrapper.isOV()) {
					queryOV = ovWrapper;
					knownOV = argumentOVWrapper;
				}
				
			}
			
			// cases 2 and 3 can be evaluated in a similar way.
			
			// extract from the "knownValues" the values related to the unknown ov. Let's keep the order...
			List<OVInstance> knownOVValues = new ArrayList<OVInstance>();
			if (isBothKnown) {
				if (knownOV.isOV()) {
					for (OVInstance knownValue : knownValues) {
						if (knownOV.asOV().equals(knownValue.getOv())) {
							knownOVValues.add(knownValue);
						}
					}
				} else if (knownOVValues.isEmpty()) {
					// this is a categorical constant.
					// wrap a categorical value with stub ovinstance (with ov = null)
					knownOVValues.add(OVInstance.getInstance(null, LiteralEntityInstance.getInstance(knownOV.getValue(), TypeContainer.typeCategoryLabel)));
				}
				if (queryOV.isOV()) {
					// convert ov to its value found in knownOVValues
					for (OVInstance knownValue : knownValues) {
						if (queryOV.asOV().equals(knownValue.getOv())) {
							queryOV = new OVConstantWrapper(knownValue);
							break;
						}
					}
				}
			} else {
				if (knownOV.isOV()) {
					for (OVInstance knownValue : knownValues) {
						if (knownOV.asOV().equals(knownValue.getOv())) {
							knownOVValues.add(knownValue);
						}
					}
				} 
			}
			

			// because the result knownSearchResults must have synchronized indexes in their arrays 
			// (i.e. knownSearchResults.getOrdinaryVariableSequence()[i] is for knownSearchResults.getValuesResultList().get(x)[i])
			// we cannot perform 1 query that retrieves all elements with the desired order (because the reasoner returns a set, not a list)
			// thus, we must query n times (n is the number of argument's known values)
			for (OVInstance knownValue : knownOVValues) {
				if (isBothKnown) {
					expression = " { "
							+ queryOV.getValue()
							+ " } "
							+ " that " 										
							+ (isToSolveAsPositiveOperation?" ( ":"not ( ") 
							// if the query is for the argument, we query the domain of property. If not, we query the image of the property 
							// (in this case, we use "inverse OWLProperty value knownValue" to tell that the domain of that property must be the knownValue)
							+ ((queryOV.getName().equalsIgnoreCase(argumentOVWrapper.getName()))?"":" inverse ")	
							+ this.extractName(nonBooleanNodeProperty) 
							+ " value "
							+ knownValue.getEntity().getInstanceName()
							+ " ) ";
				} else {
					// extract the possible values of ov. Append "not" to expression if isToSolveAsPositiveOperation == false
					// the expression is something like "<OWLClassName> that [not] ([inverse] <OWLPropertyName> value <OWLIndividualName>)"
					expression = queryOV.getTypeEntity().getName() 				
							+ " that " 										
							+ (isToSolveAsPositiveOperation?" ( ":"not ( ") 
							// if the query is for the argument, we query the domain of property. If not, we query the image of the property 
							// (in this case, we use "inverse OWLProperty value knownValue" to tell that the domain of that property must be the knownValue)
							+ ((queryOV == argumentOVWrapper)?"":" inverse ")	
							+ this.extractName(nonBooleanNodeProperty) 
							+ " value "
							+ knownValue.getEntity().getInstanceName()
							+ " ) ";
				}
				
				// do query
				resultOfQuery = getOWLIndividuals(expression, reasoner,reasoner.getRootOntology());
				
				// add the query results of ov's possible values to knownSearchResults if the query has returned something
				if (resultOfQuery != null && !resultOfQuery.isEmpty()) {
					
					// extract the names of the returned individuals
					List<String> returnedIndividualNames = new ArrayList<String>();
					for (OWLIndividual individualOfOV : resultOfQuery) {
						returnedIndividualNames.add(this.extractName(individualOfOV));
					}
					
					// make sure knownSearchResults is not null and empty
					if (knownSearchResults.getValuesResultList() == null || knownSearchResults.getValuesResultList().size() > 0) {
						System.err.println("There is a synchronization problem: the search result should be empty at this moment, but it was filled... It is going to be overwritten.");
						return null;
					}
					
					// obtain the index in knownSearchResults where we should add the extracted names
					int indexOfNewValue = Arrays.asList(knownSearchResults.getOrdinaryVariableSequence()).indexOf(queryOV.asOV());
					
					// obtain the index in knownSearchResults where we should add the known values
					// (this index will be used only if isToAddKnownValuesToSearchResult == true)
					int indexOfKnownValue = Arrays.asList(knownSearchResults.getOrdinaryVariableSequence()).indexOf(knownOV.asOV());
					
					// update knownSearchResults if the index is valid
					if (indexOfNewValue >= 0) {
						// create several string arrays. If its index is indexOfNewValue, then its value will be one of the result of query
						for (String individualName : returnedIndividualNames) {
							// create array representing the result
							String[] result = new String[knownSearchResults.getOrdinaryVariableSequence().length];
							// fill the result
							for (int i = 0; i < result.length; i++) {
								if (i == indexOfNewValue) {
									// this is the ex. unknown value (ex. because it is known after the query)
									result[i] = individualName;
								} else if (isToAddKnownValuesToSearchResult
										&& i == indexOfKnownValue) {
									// this is and was a known value. We add it to the result only if isToAddKnownValuesToSearchResult = true
									result[i] = knownValue.getEntity().getInstanceName();
									// note that if a known value has no associated "ex." unknown value, it is not added to result[i]
									// (because in such case, returnedIndividualNames is empty and this loop will not be called at all)
								} else {
									// this is an untreated ov. Usually, we can ignore such ovs, but let's fill it with a default value (from knownValues, if it is known)
//									System.err.println("The OV " + knownSearchResults.getOrdinaryVariableSequence()[i] + " was not correclty handled... ");
									// check if knownSearchResults.getOrdinaryVariableSequence()[i] is in knownValues
									OVInstance untreatedKnownValue = null;
									for (OVInstance ovi : knownValues) {
										if (ovi.getOv().equals(knownSearchResults.getOrdinaryVariableSequence()[i])) {
											untreatedKnownValue = ovi;
											break;
										}
									}
									if (untreatedKnownValue != null) {
										result[i] = untreatedKnownValue.getEntity().getInstanceName();
									} else {
										// this is really an unknown value...
										result[i] = null;
									}
								}
							}
							knownSearchResults.addResult(result);
						}
					}
				}
			}
			
			return knownSearchResults;
			
		} catch (Exception e) {
			throw notAnswered(context, e);
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#evaluateMultipleSearchContextNodeFormula(java.util.List, java.util.List)
	 */
	public Map<OrdinaryVariable, List<String>> evaluateMultipleSearchContextNodeFormula(List<ContextNode> contextList, List<OVInstance> ovInstances) {

		// prepare list to return
		Map<OrdinaryVariable, List<String>> ret = new HashMap<OrdinaryVariable, List<String>>();
		
		// assertion
		if (contextList == null) {
			return ret;
		}
		
		
		for (ContextNode context : contextList) {
			
			// delegate query to another method
			SearchResult result = this.evaluateSearchContextNodeFormula(context, ovInstances);
			if (result == null) {
				continue;
			}
			
			// fill map
			OrdinaryVariable[] ovSequence = result.getOrdinaryVariableSequence();
			List<String[]> valuesResultList =  result.getValuesResultList();
			for (int i = 0; i < ovSequence.length; i++) {
				ret.put(ovSequence[i], new ArrayList<String>(Arrays.asList(valuesResultList.get(i))));
			}
		}
		
		return ret;
	}
	
	/** What {@link ContextCondition} asks this knowledge base for a comparison (#3583) */
	private final ContextCondition.Findings conditionFindings = new ContextCondition.Findings() {
		public String valueOf(ResidentNode node, List<OVInstance> arguments) {
			OWLReasoner reasoner = getDefaultOWLReasoner();
			IRI property = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(getDefaultMEBN(), node);
			if (property == null || !reasoner.getRootOntology().containsObjectPropertyInSignature(property, Imports.INCLUDED)
					&& !(supportsRDFType() && property.equals(OWLRDFVocabulary.RDF_TYPE.getIRI()))) {
				return null; // the ontology can't have a finding of it
			}
			StateLink finding = searchFinding(node, arguments);
			return finding == null ? null : finding.getState().getName();
		}
		
		public Collection<String> individualsOf(OrdinaryVariable variable) {
			return getEntityByType(variable.getValueType().getName());
		}
		
		public Collection<String> sameAs(String individual) {
			return names("{ " + individual + " }");
		}
		
		public boolean areDifferent(String individual, String other) {
			return !names("{ " + individual + " } that not { " + other + " }").isEmpty();
		}
		
		private Collection<String> names(String expression) {
			OWLReasoner reasoner = getDefaultOWLReasoner();
			Collection<String> names = new HashSet<String>();
			for (OWLIndividual individual : getOWLIndividuals(expression, reasoner, reasoner.getRootOntology())) {
				names.add(extractName(individual));
			}
			return names;
		}
	};
	
	/** @return the exception for a question that ended with an error, which isn't the same as "nothing found" (#3583) */
	private static ConditionNotAnsweredException notAnswered(ContextNode context, Exception e) {
		if (e instanceof ConditionNotAnsweredException) {
			return (ConditionNotAnsweredException) e;
		}
		return new ConditionNotAnsweredException(ConditionNotAnsweredException.Reason.QUERY_FAILED, context,
				e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), e);
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#evaluateContextNodeFormula(unbbayes.prs.mebn.ContextNode, java.util.List)
	 */
	public Boolean evaluateContextNodeFormula(ContextNode context, List<OVInstance> ovInstances) {
		if (context.getFormulaTree() != null) {
			ContextCondition condition = ContextCondition.of(context); // stops if this can't be asked here (#3583)
			if (condition.isComparison()) {
				List<OVInstance> known = ovInstances == null ? new ArrayList<OVInstance>() : ovInstances;
				if (!context.getOVFaultForOVInstanceSet(known).isEmpty()) {
					return this.evaluateSearchContextNodeFormula(context, known) != null;
				}
				try {
					return condition.holds(known, conditionFindings);
				} catch (RuntimeException e) {
					throw notAnswered(context, e);
				}
			}
		}
		Boolean ret = true;
		try {
			SearchResult result = this.solveFormulaTree(context.getFormulaTree(), ovInstances, context, true, true);
			if (result == null) {
//				ret = false;	// no result found
				ret = null;
			} else {
				ret = !result.getValuesResultList().isEmpty();
			}
		} catch (ConditionNotAnsweredException e) {
			throw e;
		} catch (Exception e) {
			Debug.println(getClass(), "Error during node context formula evalutation", e);
			ret = false;
		}
		Debug.println(this.getClass(), "Boolean evaluation of context node formula " + context + ovInstances + ". Returning value: " + ret);
		return ret;
	}
	
//	/**
//	 * @return a list of OWL reasoners (description logic reasoners) that can be used by this knowledge base and thus listed by
//	 * {@link unbbayes.gui.mebn.extension.kb.protege.OWL2KnowledgeBaseOptionPanelBuilder}.
//	 * This information will be used by {@link #buildOWLReasoner(OWLReasonerInfo)} in order to actually instantiate {@link OWLReasoner}.
//	 * @see ProtegeOWLReasonerInfoAdapter
//	 */
//	public List<OWLReasonerInfo> getAvailableOWLReasonersInfo() {
//
//		// extract MEBN
//		MultiEntityBayesianNetwork mebn = getDefaultMEBN();
//		
//		
//		// only create component if mebn is carring a protege storage implementor.
//		if (mebn == null 
//				|| mebn.getStorageImplementor() == null
//				|| !(mebn.getStorageImplementor() instanceof ProtegeStorageImplementorDecorator)) {
//			return null;
//		}
//		
//		// extract implementor (if code reaches here, storage implementor is not null)
//		ProtegeStorageImplementorDecorator protegeStorageImplementor = (ProtegeStorageImplementorDecorator)mebn.getStorageImplementor();
//		
//		// obtain reasoner info
//		Set<ProtegeOWLReasonerInfo> installedReasonerFactories = protegeStorageImplementor.getOWLEditorKit().getOWLModelManager().getOWLReasonerManager().getInstalledReasonerFactories();
//		if (installedReasonerFactories == null) {
//			return Collections.emptyList();
//		}
//		
//		// prepare the list to be returned
//		List<OWLReasonerInfo> ret = new ArrayList<OWLReasonerInfo>(installedReasonerFactories.size());
//		
//		// fill the list to be returned
//		for (ProtegeOWLReasonerInfo installedReasoner : installedReasonerFactories) {
//			// use an adapter to convert protege's interface to the desired interface 
//			ret.add(ProtegeOWLReasonerInfoAdapter.getInstance(installedReasoner));
//		}
//		
//		return ret;
//	}
	
	/**
	 * 
	 * @param reasonerInfo : information about a reasoner, listed in {@link #getAvailableOWLReasonersInfo()}.
	 * @return : an instance of {@link OWLReasoner} build from the information available in reasonerInfo.
	 */
	public OWLReasoner buildOWLReasoner(OWLReasonerInfo reasonerInfo){

		// extract MEBN in order to extract storage implementor
		MultiEntityBayesianNetwork mebn = getDefaultMEBN();
		if (mebn == null 
				|| mebn.getStorageImplementor() == null
				|| !(mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator)) {
			Debug.println(this.getClass(), "No Storage implementor to commit...");
			return null;
		}
		
		return ((IOWLAPIStorageImplementorDecorator)mebn.getStorageImplementor()).getOWLReasoner();
	}

	/**
	 * This is the reasoner to be used by this knowledge base in order to perform inference.
	 * If set to null, {@link #getDefaultOWLReasoner()} will begin returning an {@link OWLReasoner} extracted
	 * from {@link MultiEntityBayesianNetwork#getStorageImplementor()} of {@link #getDefaultMEBN()}.
	 * @return the defaultOWLReasoner
	 */
	public OWLReasoner getDefaultOWLReasoner() {
		if (defaultOWLReasoner == null) {
			// if reasoner is not available, use the one extracted from MEBN
			try {
				if (this.getDefaultMEBN() != null
						&& this.getDefaultMEBN().getStorageImplementor() != null 
						&& this.getDefaultMEBN().getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
					defaultOWLReasoner = ((IOWLAPIStorageImplementorDecorator)this.getDefaultMEBN().getStorageImplementor()).getOWLReasoner();
					Debug.println(this.getClass(), "Extracted reasoner from MEBN: " + defaultOWLReasoner);
				}
			} catch (Throwable t) {
				// it is OK, because we can try extracting the reasoner when KB methods are called and MEBN is passed as arguments
				Debug.println(this.getClass(), "Could not extract reasoner from mebn " + this.getDefaultMEBN(), t);
			}
			return defaultOWLReasoner;
		}
		return defaultOWLReasoner;
	}
	

	/**
	 * This is the reasoner to be used by this knowledge base in order to perform inference.
	 * If set to null, {@link #getDefaultOWLReasoner()} will begin returning an {@link OWLReasoner} extracted
	 * from {@link MultiEntityBayesianNetwork#getStorageImplementor()} of {@link #getDefaultMEBN()}.
	 * @param defaultOWLReasoner the defaultOWLReasoner to set
	 */
	public void setDefaultOWLReasoner(OWLReasoner defaultOWLReasoner) {
		this.defaultOWLReasoner = defaultOWLReasoner;
	}


	/**
	 * A {@link MultiEntityBayesianNetwork} to be used by this knowledge base.
	 * This value is initialized in {@link #createGenerativeKnowledgeBase(MultiEntityBayesianNetwork)}.
	 * Methods in this KB will use this MEBN instead of the ones obtainable from the arguments. This is useful
	 * if a MEBN component (e.g. a node) is linked to another MEBN, but informations about OWL specific elements
	 * are stored in "another" MEBN (in this case, this getter/setter should point to the "another" MEBN 
	 *  - the one containing OWL specific data - in order for KB to work).
	 * @return the defaultMEBN
	 */
	public MultiEntityBayesianNetwork getDefaultMEBN() {
		return defaultMEBN;
	}


	/**
	 * A {@link MultiEntityBayesianNetwork} to be used by this knowledge base.
	 * This value is initialized in {@link #createGenerativeKnowledgeBase(MultiEntityBayesianNetwork)}.
	 * Methods in this KB will use this MEBN instead of the ones obtainable from the arguments. This is useful
	 * if a MEBN component (e.g. a node) is linked to another MEBN, but informations about OWL specific elements
	 * are stored in "another" MEBN (in this case, this getter/setter should point to the "another" MEBN 
	 *  - the one containing OWL specific data - in order for KB to work).
	 * @param defaultMEBN the defaultMEBN to set
	 */
	public void setDefaultMEBN(MultiEntityBayesianNetwork defaultMEBN) {
		boolean hasChanged = false;
		if (this.defaultMEBN != defaultMEBN) {
			hasChanged = true;
		}
		this.defaultMEBN = defaultMEBN;
		
		// add listener that enables KB to reset cache if ontology was previously changed
		if (defaultMEBN != null
				&& ( getDefaultMEBN().getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator)) {
			try {
				((IOWLAPIStorageImplementorDecorator) getDefaultMEBN().getStorageImplementor()).getAdaptee()
						.getOWLOntologyManager().addOntologyChangeListener(new OWLOntologyChangeListener() {
							public void ontologiesChanged(List<? extends OWLOntologyChange> changes) {
								// tell to reset cache on next request
								setIsToResetCache(true);
							}
						});
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}

			if (hasChanged) {
				// reset default reasoner now that mebn has changed
				this.setDefaultOWLReasoner(null);
			}
		}
	}


	/**
	 * A {@link IMEBNMediator} to be used by this knowledge base if GUI or IO commands needs to be accessed.
	 * @return the defaultMediator
	 */
	public IMEBNMediator getDefaultMediator() {
		return defaultMediator;
	}


	/**
	 * A {@link IMEBNMediator} to be used by this knowledge base if GUI or IO commands needs to be accessed.
	 * @param defaultMediator the defaultMediator to set
	 */
	public void setDefaultMediator(IMEBNMediator defaultMediator) {
		this.defaultMediator = defaultMediator;
	}
	
//	/**
//	 * If this KB contains a {@link #getDefaultMEBN()} having {@link MultiEntityBayesianNetwork#getStorageImplementor()} an instance of 
//	 * {@link ProtegeStorageImplementorDecorator}, then it will extract an instance of {@link OWLModelManager} (the main access point
//	 * to Protege's classes) from it.
//	 * @return
//	 */
//	public OWLModelManager getOWLModelManager() {
//		try {
//			if (this.getDefaultMEBN() != null
//					&& this.getDefaultMEBN().getStorageImplementor() != null 
//					&& this.getDefaultMEBN().getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
//				return ((IOWLAPIStorageImplementorDecorator)this.getDefaultMEBN().getStorageImplementor()).getOWLEditorKit().getModelManager();
//			}
//		} catch (Throwable t) {
//			// it is OK, because we can try extracting the reasoner when KB methods are called and MEBN is passed as arguments
//			Debug.println(this.getClass(), "Could not extract reasoner from mebn " + this.getDefaultMEBN(), t);
//		}
//		return null;
//	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.ontology.protege.IOWLClassExpressionParserFacade#parseExpression(java.lang.String)
	 */
	public OWLClassExpression parseExpression(String expression) {
//		if (expression.contains(OWLRDFVocabulary.RDF_TYPE.getPrefixedName())) {
//			throw new UnsupportedOperationException("Invalid OWL expression: " + expression + ". "
//					+ OWLRDFVocabulary.RDF_TYPE.getPrefixedName() + " is not supported.");
//		}
		// check cache
		if (this.getExpressionCache() != null 
				&& this.getExpressionCache().containsKey(expression)) {
			Debug.println(getClass(), expression + " is in cache.");
			return this.getExpressionCache().get(expression);
		}
		if (this.getOwlClassExpressionParserDelegator() == null) {
			return null;
		}
		OWLClassExpression ret = this.getOwlClassExpressionParserDelegator().parseExpression(expression);
		// put to cache
		if (this.getExpressionCache() != null) {
			Debug.println(getClass(), "Inserting " + expression + " to cache of expressions.");
			this.getExpressionCache().put(expression, ret);
		}
		return ret;
	}

	/**
	 * It will lazily instantiate OWLClassExpressionParserFacade if none was specified.
	 * @return the owlClassExpressionParserDelegator
	 */
	public IOWLClassExpressionParserFacade getOwlClassExpressionParserDelegator() {
		if (owlClassExpressionParserDelegator == null) {
			// instantiate the default OWL expression parser
			try {
				// try using storage implementor
				owlClassExpressionParserDelegator = ManchesterOWLExpressionParserFacade.getInstance(((IOWLAPIStorageImplementorDecorator)this.getDefaultMEBN().getStorageImplementor()).getAdaptee());
			} catch (Exception e) {
				Debug.println(this.getClass(), "Could not extract storage implementor for " + this.getDefaultMEBN(), e);
				try {
					// OK. Access default reasoner
					owlClassExpressionParserDelegator = ManchesterOWLExpressionParserFacade.getInstance(this.getDefaultOWLReasoner().getRootOntology());
				} catch (Exception e2) {
					Debug.println(getClass(), "Error when trying to get Expression Parser", e2);
					throw new IllegalStateException(e2);
				}
			}
		}
		return owlClassExpressionParserDelegator;
	}

	/**
	 * @param owlClassExpressionParserDelegator the owlClassExpressionParserDelegator to set
	 */
	public void setOwlClassExpressionParserDelegator(
			IOWLClassExpressionParserFacade owlClassExpressionParserDelegator) {
		this.owlClassExpressionParserDelegator = owlClassExpressionParserDelegator;
	}

	/**
	 * Calls to {@link IPROWL2ModelUser} will be delegated to this object.
	 * @return the prowlModelUserDelegator
	 */
	public IPROWL2ModelUser getProwlModelUserDelegator() {
		return prowlModelUserDelegator;
	}

	/**
	 * Calls to {@link IPROWL2ModelUser} will be delegated to this object.
	 * @param prowlModelUserDelegator the prowlModelUserDelegator to set
	 */
	public void setProwlModelUserDelegator(
			IPROWL2ModelUser prowlModelUserDelegator) {
		this.prowlModelUserDelegator = prowlModelUserDelegator;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.IPROWL2ModelUser#getOntologyPrefixManager(org.semanticweb.owlapi.model.OWLOntology)
	 */
	public PrefixManager getOntologyPrefixManager(OWLOntology ontology) {
		// just delegate...
		if (this.getProwlModelUserDelegator() != null) {
			return this.getProwlModelUserDelegator().getOntologyPrefixManager(ontology);
		}
		return null;
	}

	/**
	 * This is the maximum ammount of time (cycles) we will buzy wait for reasoner synchronization.
	 * @return the maximumBuzyWaitingCount
	 */
	public long getMaximumBuzyWaitingCount() {
		return maximumBuzyWaitingCount;
	}

	/**
	 * 
	 * This is the maximum ammount of time (cycles) we will buzy wait for reasoner synchronization.
	 * @param maximumBuzyWaitingCount the maximumBuzyWaitingCount to set
	 */
	public void setMaximumBuzyWaitingCount(long maximumBuzyWaitingCount) {
		this.maximumBuzyWaitingCount = maximumBuzyWaitingCount;
	}

	/**
	 * This is the time in milliseconds this KB will wait for reasoner synchronization.
	 * @return the sleepTimeWaitingReasonerInitialization
	 */
	public long getSleepTimeWaitingReasonerInitialization() {
		return sleepTimeWaitingReasonerInitialization;
	}

	/**
	 * This is the time in milliseconds this KB will wait for reasoner synchronization.
	 * @param sleepTimeWaitingReasonerInitialization the sleepTimeWaitingReasonerInitialization to set
	 */
	public void setSleepTimeWaitingReasonerInitialization(
			long sleepTimeWaitingReasonerInitialization) {
		this.sleepTimeWaitingReasonerInitialization = sleepTimeWaitingReasonerInitialization;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.IPROWL2ModelUser#extractName(org.semanticweb.owlapi.model.OWLObject)
	 */
	public String extractName(OWLObject owlObject) {
		return this.getProwlModelUserDelegator().extractName(owlObject);
	}

	/**
	 * @return the nonPROWLClassExtractor
	 */
	public INonPROWLClassExtractor getNonPROWLClassExtractor() {
		return nonPROWLClassExtractor;
	}

	/**
	 * @param nonPROWLClassExtractor the nonPROWLClassExtractor to set
	 */
	public void setNonPROWLClassExtractor(
			INonPROWLClassExtractor nonPROWLClassExtractor) {
		this.nonPROWLClassExtractor = nonPROWLClassExtractor;
	}

	/**
	 * This is a cache for resident nodes loaded by this knowledge base.
	 * The IRI points to the element in the ontology managed by {@link #getDefaultOWLReasoner()}.
	 * @return the residentNodeCache
	 * @see #createRandomVariableDefinition(ResidentNode)
	 */
	protected Map<ResidentNode, IRI> getResidentNodeCache() {
		return residentNodeCache;
	}

	/**
	 * This is a cache for resident nodes loaded by this knowledge base.
	 * The IRI points to the element in the ontology managed by {@link #getDefaultOWLReasoner()}.
	 * @param residentNodeCache the residentNodeCache to set
	 * @see #createRandomVariableDefinition(ResidentNode)
	 */
	protected void setResidentNodeCache(
			Map<ResidentNode, IRI> residentNodeCache) {
		this.residentNodeCache = residentNodeCache;
	}

	/**
	 * This is a cache for entities loaded by this knowledge base.
	 * The IRI points to the element in the ontology managed by {@link #getDefaultOWLReasoner()}.
	 * @return the entityCache
	 * @see #createEntityDefinition(ObjectEntity)
	 */
	protected Map<Entity, IRI> getEntityCache() {
		return entityCache;
	}

	/**
	 * This is a cache for entities loaded by this knowledge base.
	 * The IRI points to the element in the ontology managed by {@link #getDefaultOWLReasoner()}.
	 * @param entityCache the entityCache to set
	 * @see #createEntityDefinition(ObjectEntity)
	 */
	protected void setEntityCache(Map<Entity, IRI> entityCache) {
		this.entityCache = entityCache;
	}

	/**
	 * This is a cache representing the following relationship:
	 * resident node -> arguments -> finding (the state).
	 * @return the findingCache
	 * @see #searchFinding(ResidentNode, Collection)
	 */
	protected Map<ResidentNode, Map<Collection<OVInstance>, StateLink>> getFindingCache() {
		return findingCache;
	}

	/**
	 * This is a cache representing the following relationship:
	 * resident node -> arguments -> finding (the state).
	 * @param findingCache the findingCache to set
	 * @see #searchFinding(ResidentNode, Collection)
	 */
	protected void setFindingCache(
			Map<ResidentNode, Map<Collection<OVInstance>, StateLink>> findingCache) {
		this.findingCache = findingCache;
	}

	/**
	 * This is a cache mapping a name of a type to individuals of 
	 * such type. It the type is set to {@link TypeContainer#typeLabel},
	 * then it will map a type label to all available types (i.e. OWL classes 
	 * that are not MEBN elements).
	 * @return the typeToIndividualsCache
	 * @see #getEntityByType(String)
	 */
	protected Map<String, List<String>> getTypeToIndividualsCache() {
		return typeToIndividualsCache;
	}

	/**
	 * This is a cache mapping a name of a type to individuals of 
	 * such type. It the type is set to {@link TypeContainer#typeLabel},
	 * then it will map a type label to all available types (i.e. OWL classes 
	 * that are not MEBN elements).
	 * @param typeToIndividualsCache the typeToIndividualsCache to set
	 * @see #getEntityByType(String)
	 */
	protected void setTypeToIndividualsCache(
			Map<String, List<String>> typeToIndividualsCache) {
		this.typeToIndividualsCache = typeToIndividualsCache;
	}

	/**
	 * A cache representing what resident nodes have had {@link ResidentNode#getRandomVariableFindingList()}
	 * filled by {@link #fillFindings(ResidentNode)}.
	 * @return the residentNodeFindingCache
	 * @see #fillFindings(ResidentNode)
	 */
	protected Map<ResidentNode, Collection<RandomVariableFinding>> getResidentNodeFindingCache() {
		return residentNodeFindingCache;
	}

	/**
	 * A cache representing what resident nodes have had {@link ResidentNode#getRandomVariableFindingList()}
	 * filled by {@link #fillFindings(ResidentNode)}.
	 * @param residentNodeFindingCache the residentNodeFindingCache to set
	 * @see #fillFindings(ResidentNode)
	 */
	protected void setResidentNodeFindingCache(
			Map<ResidentNode, Collection<RandomVariableFinding>> residentNodeFindingCache) {
		this.residentNodeFindingCache = residentNodeFindingCache;
	}
	
	/**
	 * Individuals of this class represents methods to be invoked when {@link OWL2KnowledgeBase#clearKnowledgeBase()}
	 * is invoked.
	 * @author Shou Matsumoto
	 * @see {@link OWL2KnowledgeBase#getClearKBCommandList()}
	 *
	 */
	public interface IClearKBCommand{
		public void doCommand();
		public void undoCommand();
	}

	/**
	 * This is a list of commmands to be executed by {@link #clearKnowledgeBase()}
	 * @return the clearKBCommandList
	 * @see #clearKnowledgeBase()
	 */
	public List<IClearKBCommand> getClearKBCommandList() {
		return clearKBCommandList;
	}

	/**
	 * This is a list of commmands to be executed by {@link #clearKnowledgeBase()}
	 * @param clearKBCommandList the clearKBCommandList to set
	 * @see #clearKnowledgeBase()
	 */
	public void setClearKBCommandList(List<IClearKBCommand> clearKBCommandList ) {
		
		this.clearKBCommandList = clearKBCommandList;
	}
	
	/**
	 * This method just calls {@link IClearKBCommand#undoCommand()} for all commands in
	 * {@link #getClearKBCommandList()}
	 */
	public void undoClearKnowledgeBase() {
		if (this.getClearKBCommandList() != null) {
			for (IClearKBCommand command : this.getClearKBCommandList()) {
				try {
					command.undoCommand();
				} catch (Exception e) {
					Debug.println(this.getClass(), e.getMessage(), e);
				}
			}
		}
	}
	
//	/**
//	 * This method adds a new commmand to be executed by {@link #clearKnowledgeBase()}
//	 * @param command
//	 * @see #clearKnowledgeBase()
//	 * @see #getClearKBCommandList()
//	 */
//	public void addClearKBCommand(IClearKBCommand command) {
//		if (this.getClearKBCommandList() == null) {
//			this.setClearKBCommandList(new ArrayList<OWL2KnowledgeBase.IClearKBCommand>());
//		}
//		this.getClearKBCommandList().add(command);
//	}

	/**
	 * If set to false, calls to {@link #resetCache()} will be ignored.
	 * {@link #setDefaultMEBN(MultiEntityBayesianNetwork)} will set a listener to invoke 
	 * {@link #setIsToResetCache(true)} when ontology is changed.
	 * @return the isToResetCache
	 */
	public boolean isToResetCache() {
		return isToResetCache;
	}

	/**
	 * If set to false, calls to {@link #resetCache()} will be ignored.
	 * {@link #setDefaultMEBN(MultiEntityBayesianNetwork)} will set a listener to invoke 
	 * {@link #setIsToResetCache(true)} when ontology is changed.
	 * @param isToResetCache the isToResetCache to set
	 */
	public void setIsToResetCache(boolean isToResetCache) {
//		Debug.println(getClass(),  "Requests for resetting cache is " + (isToResetCache ? "enabled" : "blocked"));
		this.isToResetCache = isToResetCache;
	}

	/**
	 * This is a cache for {@link #parseExpression(String)}.
	 * @return the expressionCache
	 */
	public Map<String, OWLClassExpression> getExpressionCache() {
		return expressionCache;
	}

	/**
	 * This is a cache for {@link #parseExpression(String)}
	 * @param expressionCache the expressionCache to set
	 */
	public void setExpressionCache(Map<String, OWLClassExpression> expressionCache) {
		this.expressionCache = expressionCache;
	}

	/**
	 * This is a cache for {@link #evaluateSearchContextNodeFormula(ContextNode, List)}
	 * @return the searchContextCache
	 */
	public Map<ContextNode, Map<Collection<OVInstance>, SearchResult>> getSearchContextCache() {
		return searchContextCache;
	}

	/**
	 * This is a cache for {@link #evaluateSearchContextNodeFormula(ContextNode, List)}
	 * @param searchContextCache the searchContextCache to set
	 */
	public void setSearchContextCache(
			Map<ContextNode, Map<Collection<OVInstance>, SearchResult>> searchContextCache) {
		this.searchContextCache = searchContextCache;
	}

	/**
	 * This object is used in order to handle the mappings (between OWL and MEBN) of arguments of nodes.
	 * The method {@link IMappingArgumentExtractor#getOWLPropertiesOfArgumentsOfSelectedNode(unbbayes.prs.INode, MultiEntityBayesianNetwork, OWLOntology)}
	 * is used for example in {@link #searchFinding(ResidentNode, Collection)} and {@link #evaluateSearchContextNodeFormula(ContextNode, List)} in order to get what
	 * OWL properties are referenced by objectIn or subjectIn.
	 * @return the mappingArgumentExtractor
	 */
	public IMappingArgumentExtractor getMappingArgumentExtractor() {
		return mappingArgumentExtractor;
	}

	/**
	 *  This object is used in order to handle the mappings (between OWL and MEBN) of arguments of nodes.
	 * The method {@link IMappingArgumentExtractor#getOWLPropertiesOfArgumentsOfSelectedNode(unbbayes.prs.INode, MultiEntityBayesianNetwork, OWLOntology)}
	 * is used for example in {@link #searchFinding(ResidentNode, Collection)} and {@link #evaluateSearchContextNodeFormula(ContextNode, List)} in order to get what
	 * OWL properties are referenced by objectIn or subjectIn.
	 * @param mappingArgumentExtractor the mappingArgumentExtractor to set
	 */
	public void setMappingArgumentExtractor(IMappingArgumentExtractor mappingArgumentExtractor) {
		this.mappingArgumentExtractor = mappingArgumentExtractor;
	}

	/**
	 * @return the logger
	 */
	public Logger getLogger() {
		return logger;
	}

	/**
	 * @param logger the logger to set
	 */
	public void setLogger(Logger logger) {
		this.logger = logger;
	}

	/**
	 * @return the types of inferences
	 * to be synchronized in {@link #syncReasoner(OWLReasoner, boolean)}.
	 * Use less elements for faster synchronization, but less accurate
	 * reasoning.
	 */
	public InferenceType[] getDefaultPrecomputedInferenceTypes() {
		return defaultPrecomputedInferenceTypes;
	}

	/**
	 * @param defaultPrecomputedInferenceTypes :
	 * the types of inferences
	 * to be synchronized in {@link #syncReasoner(OWLReasoner, boolean)}.
	 * Use less elements for faster synchronization, but less accurate
	 * reasoning.
	 */
	public void setDefaultPrecomputedInferenceTypes(InferenceType[] defaultPrecomputedInferenceTypes) {
		this.defaultPrecomputedInferenceTypes = defaultPrecomputedInferenceTypes;
	}

	/**
	 * @return if true, then
	 *         {@link #getOWLIndividuals(String, OWLReasoner, OWLOntology)} will not
	 *         consider the type owl:Thing when queries to
	 *         {@link OWLRDFVocabulary#RDF_TYPE} is performed.
	 * 
	 * @see #supportsRDFType()
	 */
	public boolean isIgnoreOWLThingInRDFType() {
		return ignoreOWLThingInRDFType;
	}

	/**
	 * @param ignoreOWLThingInRDFType : if true, then
	 *                                {@link #getOWLIndividuals(String, OWLReasoner, OWLOntology)}
	 *                                will not consider the type owl:Thing when
	 *                                queries to {@link OWLRDFVocabulary#RDF_TYPE}
	 *                                is performed.
	 * 
	 * @see #supportsRDFType()
	 */
	public void setIgnoreOWLThingInRDFType(boolean ignoreOWLThingInRDFType) {
		this.ignoreOWLThingInRDFType = ignoreOWLThingInRDFType;
	}

	/**
	 * @return true if {@link #saveFindings(MultiEntityBayesianNetwork, File)} shall
	 *         explicitly add axioms to make all OWL individuals disjoint. False if
	 *         {@link #saveFindings(MultiEntityBayesianNetwork, File)} should not do
	 *         anything (i.e., it will be virtually skipped);.
	 */
	public boolean isMakeAllIndividualsDifferent() {
		return isMakeAllIndividualsDifferent;
	}

	/**
	 * 
	 * @param makeDifferent : true if
	 *                      {@link #saveFindings(MultiEntityBayesianNetwork, File)}
	 *                      shall explicitly add axioms to make all OWL individuals
	 *                      disjoint. False if
	 *                      {@link #saveFindings(MultiEntityBayesianNetwork, File)}
	 *                      should not do anything (i.e., it will be virtually
	 *                      skipped);.
	 */
	public void setMakeAllIndividualsDifferent(boolean makeDifferent) {
		this.isMakeAllIndividualsDifferent = makeDifferent;
	}
}
