package unbbayes.io.mebn.prowl2.owlapi;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.StreamTokenizer;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.Nonnull;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.formats.RDFXMLDocumentFormatFactory;
import org.semanticweb.owlapi.io.IRIDocumentSource;
import org.semanticweb.owlapi.io.OWLOntologyDocumentSource;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAnnotation;
import org.semanticweb.owlapi.model.OWLAnnotationAssertionAxiom;
import org.semanticweb.owlapi.model.OWLAnnotationProperty;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassAssertionAxiom;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLDataPropertyExpression;
import org.semanticweb.owlapi.model.OWLDatatype;
import org.semanticweb.owlapi.model.OWLDocumentFormatFactory;
import org.semanticweb.owlapi.model.OWLEntity;
import org.semanticweb.owlapi.model.OWLImportsDeclaration;
import org.semanticweb.owlapi.model.OWLIndividual;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObject;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyAlreadyExistsException;
import org.semanticweb.owlapi.model.OWLOntologyChange;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyDocumentAlreadyExistsException;
import org.semanticweb.owlapi.model.OWLOntologyID;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.OWLOntologyStorageException;
import org.semanticweb.owlapi.model.PrefixManager;
import org.semanticweb.owlapi.model.SetOntologyID;
import org.semanticweb.owlapi.model.UnloadableImportException;
import org.semanticweb.owlapi.model.parameters.ChangeApplied;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.reasoner.OWLReasonerFactory;
import org.semanticweb.owlapi.search.EntitySearcher;
import org.semanticweb.owlapi.util.OWLEntityRemover;
import org.semanticweb.owlapi.util.SimpleIRIMapper;
import org.semanticweb.owlapi.vocab.OWL2Datatype;
import org.semanticweb.owlapi.vocab.OWLRDFVocabulary;

import unbbayes.io.LoadWarning;
import unbbayes.io.NetIO;
import unbbayes.io.StringPrintStreamBuilder;
import unbbayes.io.exception.LoadException;
import unbbayes.io.mebn.LoaderPrOwlIO;
import unbbayes.io.mebn.MebnIO;
import unbbayes.io.mebn.PROWLModelUser;
import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.io.mebn.prowl2.owlapi.mapper.AutoVersionIRIMapperFactory;
import unbbayes.io.mebn.prowl2.owlapi.mapper.IRIMapperFactory;
import unbbayes.io.mebn.prowl2.owlapi.mapper.LocalPROWLIRIMapper;
import unbbayes.io.mebn.prowl2.owlapi.mapper.PROWLFileDocumentSourceFactory;
import unbbayes.io.mebn.prowl2.owlapi.mapper.PROWLOntologyDocumentSourceFactory;
import unbbayes.io.mebn.prowl2.ssbn.owlapi.IPROWL2SSBNIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.builder.impl.DefaultProbabilisticNetworkBuilder;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.Argument;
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
import unbbayes.prs.mebn.builtInRV.BuiltInRVAnd;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVExists;
import unbbayes.prs.mebn.builtInRV.BuiltInRVForAll;
import unbbayes.prs.mebn.builtInRV.BuiltInRVIff;
import unbbayes.prs.mebn.builtInRV.BuiltInRVImplies;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.builtInRV.BuiltInRVOr;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.BooleanStateEntity;
import unbbayes.prs.mebn.entity.BooleanStatesEntityContainer;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.CategoricalStatesEntityContainer;
import unbbayes.util.ResourceController;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.ConditionResources;
import java.text.MessageFormat;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import unbbayes.prs.mebn.RemovedObservations;
import org.semanticweb.owlapi.util.OWLEntityRenamer;
import java.util.IdentityHashMap;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.entity.exception.CategoricalStateDoesNotExistException;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.exception.ArgumentNodeAlreadySetException;
import unbbayes.prs.mebn.exception.ArgumentOVariableAlreadySetException;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.prowl2.IMEBNElementFactory;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.PROWL2MEBNFactory;
import unbbayes.prs.mebn.prowl2.entity.ontology.owlapi.OWLAPIObjectEntityContainer;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.util.Debug;
import unbbayes.util.SerializablePoint2D;

/**
 * This is a refactored version of implements PR-OWL2 support. <br/>
 * <br/>
 * This class can be used to save a {@link MultiEntityBayesianNetwork} and/or an
 * associated collection of {@link SSBN}. The following rules apply:
 * <ul>
 * <li>If the {@link Graph} provided in {@link #save(File, Graph)} is a
 * {@link ProbabilisticNetwork}, this class will save a Bayesian network in
 * PR-OWL2-SSBN format.</li>
 * <li>If the {@link Graph} provided in {@link #save(File, Graph)} is a
 * {@link MultiEntityBayesianNetwork}, this class will save 1 MTheory in
 * standard PR-OWL2 format and all its associated {@link SSBN} (see
 * {@link MultiEntityBayesianNetwork#getGeneratedSSBNs()} for the associated
 * SSBNs) in PR-OWL2-SSBN format.</li>
 * <li>{@link #load(File)} shall load a {@link MultiEntityBayesianNetwork} with
 * instances of {@link SSBN} in
 * {@link MultiEntityBayesianNetwork#getGeneratedSSBNs()} (if any).</li>
 * </ul>
 * 
 * @see SSBN#getMEBN()
 * @see SSBN#SSBN_NETWORK_PROPERTY_KEY
 * @see MultiEntityBayesianNetwork#getGeneratedSSBNs()
 * 
 * @author cardialfly
 */
public class OWLAPICompatiblePROWL2IO
		/* extends PrOwlIO */
		implements MebnIO, IPROWL2SSBNIO, IOWLClassExpressionParserFacade {

	public static final String FILEEXTENSION = "owl";

	/** Array with a single element {@link #FILEEXTENSION} */
	protected static final String[] SUPPORTED_EXTENSIONS = { FILEEXTENSION };

	private static final BooleanStatesEntityContainer DEFAULT_BOOLEAN_STATES_ENTITY_CONTAINER = new BooleanStatesEntityContainer();
	
//	/**
//	 * This is a system property key that will enable the Google Guice workaround at
//	 * {@link #loadMebn(File)} if set to "true". This is disabled by default. For
//	 * instance, you can set this system property in the command line by using the
//	 * argument -DUNBBAYES_ENABLE_GOOGLE_GUICE_WORKAROUND=true
//	 * 
//	 * @see System#getProperty(String)
//	 */
//	public static final String UNBBAYES_ENABLE_GOOGLE_GUICE_WORKAROUND = "UNBBAYES_ENABLE_GOOGLE_GUICE_WORKAROUND";

	// TODO refactor all direct references to IPROWL2ModelUser as references to
	// fields in this class (using respective getters and setters), so that we can
	// change the expected OWL entity's names at runtime instead of compile/linkage
	// time.

	private Map<OWLIndividual, Set<IResidentNode>> randomVariableIndividualToResidentNodeSetCache;

	private Map<String, Argument> recursivelyAddedArgumentsOfMExpression;

	private IPROWL2IndividualsExtractor prowl2IndividualsExtractor;

	private Map<MFrag, OWLIndividual> mfragCache;

	private Map<IResidentNode, OWLIndividual> domainResidentCache;

	private Map<InputNode, OWLIndividual> generativeInputCache;

	private Map<ContextNode, OWLIndividual> contextCache;

	private Map<String, String> metaEntityCache;

	private Map<Entity, OWLClassExpression> objectEntityClassesCache;

	private Map<OrdinaryVariable, OWLIndividual> ordinaryVariableCache;

	private Map<CategoricalStateEntity, OWLIndividual> categoricalStatesCache;

	private Map<IResidentNode, OWLIndividual> randomVariableCache;

	private Map<String, OWLIndividual> builtInRVCache;

	private OWLOntologyIRIMapper prowl2DefinitionIRIMapper;

	private Map<IResidentNode, OWLIndividual> mappingArgumentCache;

	private Map<OWLOntology, PrefixManager> ontologyPrefixCache;

	private IPROWL2ModelUser prowlModelUserDelegator;

	private ResourceBundle resource;

	private INonPROWLClassExtractor nonPROWLClassExtractor;

	/**
	 * The individuals whose name differs only in upper and lower case from that of an individual read before, by name. Entities
	 * with such names are one and the same, but states are not (#3869).
	 */
	private Map<String, OWLNamedIndividual> namesInAnotherCase = new LinkedHashMap<String, OWLNamedIndividual>();

	/** What the last call of {@link #loadMebn(File)} left out or read in another way (#3333). */
	private ReadingWarnings readingWarnings = new ReadingWarnings();

	private OWLOntology lastOWLOntology;

	private IOWLClassExpressionParserFacade owlClassExpressionParserDelegator;

	private IMEBNElementFactory mebnFactory;

	private OWLReasoner owlReasoner;

	private Map<String, MFrag> mapNameToMFrag = new HashMap<>();

	private Map<String, Entity> mapLabelToObjectEntity = new HashMap<>();

	private Map<String, CategoricalStateEntity> mapCategoricalStates = new HashMap<>();

	private Map<String, INode> mapLoadedNodes = new HashMap<>();

	private Map<String, ObjectEntityInstance> mapLoadedObjectEntityIndividuals;

	private Map<String, BuiltInRV> mapBuiltInRV = new HashMap<>();

	private Map<String, IResidentNode> mapFilledResidentNodes;

	private Map<String, InputNode> mapFilledInputNodes;

	private Map<String, ContextNode> mapTopLevelContextNodes = new HashMap<>();

	private Map<String, OrdinaryVariable> mapFilledOrdinaryVariables;

	private Map<String, Argument> mapFilledArguments;

	private Map<String, Argument> mapFilledSimpleArguments;

	/**
	 * TODO a common interface should be created between {@link IResidentNode} and
	 * {@link BuiltInRV}
	 */
	private Map<ContextNode, ContextInstanceWrapper> mapIsContextInstanceOf = new HashMap<>();

	/** "pr-owl/pr-owl2.owl" */
	private String prowl2ModelFilePath = PROWL2_MODEL_FILE_PATH;

	private String hasMExpressionPropertyName = IPROWL2ModelUser.HASMEXPRESSION;
	private String isMExpressionOfPropertyName = IPROWL2ModelUser.ISMEXPRESSIONOF;
	private String hasOVariableObjectPropertyName = IPROWL2ModelUser.HASOVARIABLE;
	private String isSubsByObjectPropertyName = IPROWL2ModelUser.ISSUBSTITUTEDBY;
	private String hasMFragObjectProperty = IPROWL2ModelUser.HASMFRAG;
	private String hasResidentNodeObjectPropertyName = IPROWL2ModelUser.HASRESIDENTNODE;
	private String hasInputNodeObjectPropertyName = IPROWL2ModelUser.HASINPUTNODE;
	private String hasContextNodeObjectPropertyName = IPROWL2ModelUser.HASCONTEXTNODE;
	private String hasArgumentPropertyName = IPROWL2ModelUser.HASARGUMENT;

	private Map<String, Argument> mapArgument = new HashMap<>();

	private String oVariableScopeSeparator = ".";

	private String name = "OWLAPI PR-OWL 2 IO";

	private OWLDocumentFormatFactory ontologyFormatFactory = new RDFXMLDocumentFormatFactory();

	private boolean isToInferDataPropertyValues = false;

	private OWLReasonerFactory reasonerFactory;

	private IRIMapperFactory ontologyIRIMapperFactory = new AutoVersionIRIMapperFactory();

	/** Resolves the imported PR-OWL 2 ontologies (e.g. pr-owl-ssbn.owl) to local copies (#164). */
	private OWLOntologyIRIMapper localPROWLIRIMapper = new LocalPROWLIRIMapper();

	private PROWLOntologyDocumentSourceFactory documentSourceFactory = new PROWLFileDocumentSourceFactory();

	private String[] knownDLReasonerNames = {
			// default hermit reasoner: the only one we currently use for Description Logic
			new org.semanticweb.HermiT.ReasonerFactory().getReasonerName(),
//			"OPENLLET"		// pellet for owlapi 5
	};

	private boolean isClearOntologiesOnImportFailure = true;

	/**
	 * True will save the CPTs of SSBNs as scripts. False will save as individuals
	 * of pr-owl:PR-OWLTable. Default is true (scripts are faster to parse than
	 * pr-owl:PR-OWLTable).
	 */
	private boolean saveSSBNDeclarativeDistribution = true;

	private boolean eagerLoadLocalPROWLSchema = false;

	private boolean isSaveNodePosition = true;

	private boolean isForceDeterministicArgumentOrder = true;

	/**
	 * Default constructor is not public. Use {@link #newInstance()} instead. It is
	 * kept protected to allow extensions, though.
	 */
	protected OWLAPICompatiblePROWL2IO() {
		super();
		try {
			this.initialize();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * This is the constructor method to be used in order to create new instances of
	 * {@link OWLAPICompatiblePROWL2IO}
	 * 
	 * @return
	 */
	public static MebnIO newInstance() {
		return new OWLAPICompatiblePROWL2IO();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#initialize()
	 */
	protected void initialize() {
		// this will call resetCache as well
		this.setResource(unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.io.mebn.resources.IoMebnResources.class.getName(), Locale.getDefault(),
				OWLAPICompatiblePROWL2IO.class.getClassLoader()));
		IPROWL2ModelUser modelUser = DefaultPROWL2ModelUser.getInstance();

		// configure it to use http://www.pr-owl.org/pr-owl.owl as prowl default prefix
		((DefaultPROWL2ModelUser) modelUser).setProwlOntologyNamespaceURI(IPROWL2ModelUser.PROWL2_NAMESPACEURI);
		this.setProwlModelUserDelegator(modelUser);

		this.setMEBNFactory(PROWL2MEBNFactory.getInstance()); // initialize default

		// initialize cache elements (mostly, maps which stores MEBN elements temporary)
		this.resetCache();

		// explicitly reset the default name of the property that identifies ordinary
		// variables in the model
		this.setHasOVariableObjectPropertyName(IPROWL2ModelUser.HASOVARIABLE);

		// explicitly reset the default name of the property "isSubstitutedBy".
		this.setIsSubsByObjectPropertyName(IPROWL2ModelUser.ISSUBSTITUTEDBY);

		this.setHasMFragObjectProperty(IPROWL2ModelUser.HASMFRAG);

		// use another extractor to extract OWL classes that are specific to PR-OWL 2
		// (the default is for PR-OWL1).
		this.setNonPROWLClassExtractor(NonPROWL2ClassExtractorImpl.getInstance());

		// initialize delegator responsible for getting individuals of a PR-OWL2
		// ontology
		// (but it is supposed to ignore individuals in PR-OWL2 definition file, such as
		// built in random variables)
		this.setPROWL2IndividualsExtractor(PROWL2IndividualsExtractorImpl.newInstance());

		// initialize IRI mapper, so that requests for PR-OWL2 IRIs is delegated to
		// local files
		// this is going to be the file containing PR-OWL2 definitions
		File prowl2DefinitionFile = null; 
		try {
			// load file assuming that it is a plug-in resource (in such case, we must tell
			// plug-in classloaders to look for files).
			prowl2DefinitionFile = new File(
					this.getClass().getClassLoader().getResource(this.getPROWL2ModelFilePath()).toURI());
		} catch (Exception e1) {
			Debug.println(this.getClass(),
					e1.getMessage() + " - Could not load pr-owl2 definitions from "
							+ this.getPROWL2ModelFilePath()
							+ " in plug-in's resource folder. Retry using project's root folder...");
			try {
				// retrying using file in project's root folder
				prowl2DefinitionFile = new File(this.getPROWL2ModelFilePath());
				String fileName = prowl2DefinitionFile.getName();
				if (!prowl2DefinitionFile.exists()) {
					// try the file in root of classpath
					URL resourceURL = this.getClass().getClassLoader().getResource(fileName);
					Debug.println(this.getClass(), "Could not load pr-owl2 definition from root "
							+ prowl2DefinitionFile + ". Retrying resource " + resourceURL);
					if (resourceURL != null) {
						prowl2DefinitionFile = new File(resourceURL.toURI());
					}
				}
				if (!prowl2DefinitionFile.exists()) {
					// try the file in root of project
					prowl2DefinitionFile = new File(fileName);
					Debug.println(this.getClass(),
							"Could not load pr-owl2 definition from root. Retrying file " + prowl2DefinitionFile);
				}
				if (!prowl2DefinitionFile.exists()) {
					prowl2DefinitionFile = null;
				}
			} catch (Exception e) {
				Debug.println(this.getClass(), e.getMessage() + " - Could not load pr-owl2 definitions from "
						+ this.getPROWL2ModelFilePath() + " in project's root folder...");
			}
		}
		// check if local definition was found
		if (prowl2DefinitionFile != null) {
			// initialize default IRI mapper, so that it uses local file
			this.setProwl2DefinitionIRIMapper(new SimpleIRIMapper(IRI.create(
					// the PR-OWL2 IRI will be translated to...
					IPROWL2ModelUser.PROWL2_NAMESPACEURI),
					// ...this IRI (local file)
					IRI.create(prowl2DefinitionFile)));
		} else {
			// no local file was found
			try {
				Debug.println(this.getClass(),
						"Could not initialize PR-OWL2 IRI mapper using local file. Calls to PR-OWL2 definitions will be requested to "
								+ IPROWL2ModelUser.PROWL2_NAMESPACEURI);
			} catch (Exception t) {
				t.printStackTrace();
			}
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.io.mebn.owlapi.IOWLAPIOntologyUser#loadMEBNFromOntology(unbbayes.prs
	 * .mebn.MultiEntityBayesianNetwork, org.semanticweb.owlapi.model.OWLOntology,
	 * org.semanticweb.owlapi.reasoner.OWLReasoner)
	 */
	public void loadMEBNFromOntology(MultiEntityBayesianNetwork mebn, OWLOntology ontology, OWLReasoner reasoner) {
		// assertion
		if (mebn == null) {
			Debug.println(this.getClass(), "There is no MEBN to fill...");
			return;
		}

		if (ontology == null) {
			Debug.println(this.getClass(), "There is no ontology to load...");
			return;
		}

		this.readingWarnings = new ReadingWarnings();
		this.namesInAnotherCase.clear();

		if (ontology.getOntologyID() == null
				|| !ontology.getOntologyID().getOntologyIRI().isPresent()) {
			throw new IllegalArgumentException("Unable to extract ontology IRI: " + ontology);
		}

		// fill the storage implementor of MEBN (a reference to an object that
		// loaded/saved the mebn last time)
		mebn.setStorageImplementor(OWLAPIStorageImplementorDecorator.newInstance(reasoner));

		// use an ObjectEntityContainer which also handles OWL classes and individuals
		OWLAPIObjectEntityContainer owlapiObjectEntityContainer = new OWLAPIObjectEntityContainer(mebn);
		owlapiObjectEntityContainer.setToCreateOWLEntity(false); // temporary disable automatic creation of entities
		mebn.setObjectEntityContainer(owlapiObjectEntityContainer);

		try {
			// Reset the non-PR-OWL classes extractor (this)
			this.resetNonPROWLClassExtractor();

			// force ontology to delegate requisitions by adding a mapper (usually, it will
			// redirect PR-OWL2 IRIs to a local file)
			ontology.getOWLOntologyManager().getIRIMappers().remove(
					// just to avoid duplicate mapper
					this.getProwl2DefinitionIRIMapper());
			if (this.getProwl2DefinitionIRIMapper() != null) {
				ontology.getOWLOntologyManager().getIRIMappers().add(this.getProwl2DefinitionIRIMapper());
			}
			// resolve the other PR-OWL 2 ontologies (e.g. pr-owl-ssbn.owl) to local copies too (#164)
			this.addLocalPROWLIRIMapper(ontology.getOWLOntologyManager());

			// update last owl reasoner
			if (reasoner != null) {
				this.setLastOWLReasoner(reasoner);
			}

			// this is a instance of MEBN to be filled. The name will be updated after
			// loadMTheoryAndMFrags
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, mebn,
					ontology.getOntologyID().getOntologyIRI().orElseThrow(() -> new IllegalStateException(
							"This method does not support documents/ontologies with no IRI")));

			// initialize IRIs of booleans
			registerBooleanRVIRIs(mebn, ontology);

		} catch (RuntimeException e) {
			owlapiObjectEntityContainer.setToCreateOWLEntity(true); // re-enable automatic creation of entities
			throw e;
		}

		// Start loading ontology. This is template method design pattern.

		// load MTheory. The nameToMFragMap maps a name to a MFrag.
		try {
			this.setMapNameToMFrag(this.loadMTheoryAndMFrags(ontology, mebn));
		} catch (IOMebnException e) {
			// the ontology does not contain PR-OWL specific elements. Stop loading PR-OWL
			// and return an empty mebn.
			e.printStackTrace();
			owlapiObjectEntityContainer.setToCreateOWLEntity(true); // re-enable automatic creation of entities
			return;
		}

		try {
			// load object entities and fill the mapping of object entities
			this.setMapLabelToObjectEntity(this.loadObjectEntity(ontology, mebn));

			// Load individuals of object entities (ObjectEntityInstances)
			this.setMapLoadedObjectEntityIndividuals(loadObjectEntityIndividuals(ontology, mebn));

			// Meta Entities and boolean states are not loaded as
			// PR-OWL specific classes anymore

			// Categorical states became non-PROWL2 classes
			this.setMapCategoricalStates(this.loadCategoricalStateEntity(ontology, mebn));

			// load content of MFrag (nodes, ordinary variables, etc...)
			this.setMapLoadedNodes(this.loadDomainMFragContents(ontology, mebn));

			// load built in random variables. Reuse mapLoadedNodes.
			this.setMapBuiltInRV(this.loadBuiltInRV(ontology, mebn));

			// load content of resident nodes
			this.setMapFilledResidentNodes(this.loadDomainResidentNode(ontology, mebn));

			// this will add references from resident nodes to its set of equivalent aliases
			// (polymorphism)
			this.fillAliases(mebn);

			// load content of input nodes
			this.setMapFilledInputNodes(this.loadGenerativeInputNode(ontology, mebn));

			// load content of context nodes. The mapIsContextInstanceOf maps Context nodes
			// to either BuiltInRV or ResidentNode. The mapArgument mapps a name to an
			// argument
			this.setMapTopLevelContextNodes(this.loadContextNode(ontology, mebn));

			// load content of ordinary variables
			this.setMapFilledOrdinaryVariables(this.loadOrdinaryVariable(ontology, mebn));

			// load generic arguments relationships
			this.setMapFilledArguments(this.loadArgRelationship(ontology, mebn));

			// load simple arguments
			this.setMapFilledSimpleArguments(this.loadSimpleArgRelationship(ontology, mebn));

			// load mappings from MEBN elements to OWL elements
			this.loadMappingsBetweenMEBNAndOWL(ontology, mebn);

			// adjust the order of arguments (the appearance order of arguments may not be
			// the correct order).
			// TODO this seems to be a magic method and should be avoided. This is only used
			// now because of how ancestor classes were implemented
			this.adjustArgumentOfNodes(mebn);

			// load the content of the formulas inside context nodes
			this.buildFormulaTrees(this.getMapTopLevelContextNodes(), mebn);

			// make sure OVs in arguments are pointing to OVs in correct MFrag
			this.fixOrdinaryVariablesInArguments(mebn);
			
			this.warnAboutDecisionNodes(ontology);
			this.warnAboutSeveralNames(ontology, mebn);
			this.warnAboutFactsNotUsed(ontology);

			// sort the arguments of resident nodes if flag is set
			if (isForceDeterministicArgumentOrder()) {
				sortResidentNodeArguments(mebn);
			}

		} catch (Exception e) {
			owlapiObjectEntityContainer.setToCreateOWLEntity(true); // re-enable automatic creation of entities
			throw new IllegalArgumentException("Failed to load ontology " + ontology, e);
		}

		owlapiObjectEntityContainer.setToCreateOWLEntity(true); // re-enable automatic creation of entities
	}

	/**
	 * Simply calls {@link unbbayes.prs.mebn.IMultiEntityNode#sortArguments()} for
	 * each resident node in each mfrag.
	 * 
	 * @param mebn
	 */
	protected void sortResidentNodeArguments(MultiEntityBayesianNetwork mebn) {
		if (mebn != null) {
			for (MFrag mFrag : mebn.getMFragList()) {
				for (ResidentNode resident : mFrag.getResidentNodeList()) {
					resident.sortArguments();
				}
			}
		}
	}

	/**
	 * Uses {@link #getRandomVariableIndividualToResidentNodeSetCache()} in order to
	 * populate {@link IResidentNode#getAllEquivalentNodes()}
	 * 
	 * @param ontology
	 * @param mebn
	 * @see IResidentNode#addEquivalentNode(IResidentNode)
	 */
	protected void fillAliases(MultiEntityBayesianNetwork mebn) {
		// we can use the cache
		// because resident nodes with same random variables are aliases
		try {
			for (Set<IResidentNode> aliases : getRandomVariableIndividualToResidentNodeSetCache().values()) {
				// The simplest way is to add alias to previous node
				// (by transitivity, all aliases are handled).
				IResidentNode prevAlias = null;
				for (IResidentNode alias : aliases) {
					if (prevAlias == null) {
						prevAlias = alias;
					} else {
						prevAlias.addEquivalentNode(alias);
					}
				}
			}
		} catch (Exception e) {
			throw new IllegalArgumentException("Failed to resolve aliases (polymorphism) in the MTheory " + mebn, e);
		}
	}

	/**
	 * Make sure ordinary variables in arguments are pointing to correct mfrags.
	 * 
	 * @param mebn
	 * @throws ArgumentNodeAlreadySetException
	 * @throws MEBNException
	 */
	protected void fixOrdinaryVariablesInArguments(MultiEntityBayesianNetwork mebn)
			throws ArgumentNodeAlreadySetException, MEBNException {

		// make sure arguments in nodes are only using OVs from correct MFrag
		for (MFrag mfrag : mebn.getMFragList()) {
			if (mfrag == null) {
				continue;
			}
			for (Node node : mfrag.getNodeList()) {
				if (!(node instanceof IMultiEntityNode)) {
					// ignore nodes with no arguments
					continue;
				}
				for (Argument arg : ((IMultiEntityNode) node).getArgumentList()) {
					if (arg == null || arg.getType() != Argument.ORDINARY_VARIABLE) {
						// only consider simple arguments in this loop.
						// complex nested arguments can happen in context nodes, which is handled later.
						// TODO support complex nested arguments in nodes other than context as well
						continue;
					}
					OrdinaryVariable ovInArg = arg.getOVariable();
					if (ovInArg != null && !mfrag.equals(ovInArg.getMFrag())) {
						// ordinary variable is not the one declared in this MFrag
						// (probably, this is a variable with same name which was linked by accident)
						OrdinaryVariable ovInMFrag = mfrag.getOrdinaryVariableByName(ovInArg.getName());
						if (ovInMFrag == null) {
							throw new IllegalArgumentException(
									"Found an unexpected argument " + ovInArg + " in the node " + node);
						}

						// reorganize pointers
						ovInArg.removeIsOVariableOfList(node);
						if (node instanceof IResidentNode) {
							List<OrdinaryVariable> reference = ((IResidentNode) node).getOrdinaryVariableList();
							int indexOfOV = reference.indexOf(ovInArg);
							if (indexOfOV >= 0) {
								((IResidentNode) node).getOrdinaryVariableList().set(indexOfOV, ovInMFrag);
							} else {
								// argument and getOrdinaryVariableList are not in sync...
								throw new IllegalArgumentException("Inconsistent OV argument list found in node " + node
										+ ". Expected OV " + ovInArg);
							}
						}
						arg.setOVariable(ovInMFrag);
					}
				} // end of iteration on arguments

				// context nodes have different schema
				if (node instanceof ContextNode) {
					for (NodeFormulaTree formula : ((ContextNode) node).getFormulaTree().getNodeVariableRecursive()) {
						Object nodeVar = formula.getNodeVariable();
						if (nodeVar instanceof OrdinaryVariable) {
							OrdinaryVariable ovInArg = (OrdinaryVariable) nodeVar;
							if (!mfrag.equals(ovInArg.getMFrag())) {
								OrdinaryVariable ovInMFrag = mfrag.getOrdinaryVariableByName(ovInArg.getName());
								if (ovInMFrag == null) {
									throw new IllegalArgumentException(
											"Unexpected argument " + ovInArg + " in the node " + node);
								}
								formula.setNodeVariable(ovInMFrag);
							}
						} else if (nodeVar instanceof ResidentNodePointer) {
							// extract the arguments of pointer

							ResidentNodePointer pointer = (ResidentNodePointer) nodeVar;
							OrdinaryVariable[] arguments = pointer.getOrdinaryVariableArray();

							// substitute argument by index
							for (int index = 0; index < arguments.length; index++) {

								OrdinaryVariable ovInArg = arguments[index];
								if (ovInArg == null) {
									continue; // ignore empty entries
								}

								if (!mfrag.equals(ovInArg.getMFrag())) {
									OrdinaryVariable ovInMFrag = mfrag.getOrdinaryVariableByName(ovInArg.getName());
									if (ovInMFrag == null) {
										throw new IllegalArgumentException(
												"Unexpected argument " + ovInArg + " in node " + node);
									}

									// clear existing OV (this will also remove the link from OV to pointer)
									pointer.removeOrdinaryVariable(index);

									// re-insert correct OV
									pointer.addOrdinaryVariable(ovInMFrag, index);
								}

							}
						} else {
							Debug.println(getClass(), "Unknown node variable " + nodeVar
									+ " found in formula tree of context node " + node + ". Ignoring...");
						}
					}
				}

			} // end of iteration on nodes in mfrag

		} // end of iteration on mfrags

	}

	/**
	 * This damn complex mechanism must be executed because the arguments may not be
	 * inserted into resident nodes in the correct order. Since these changes in
	 * order may cause input nodes to fail, we must adjust or reorder them.
	 * Additionally, it looks like resident nodes are using
	 * {@link ResidentNode#getOrdinaryVariableList()} to manage arguments instead of
	 * using only {@link ResidentNode#getArgumentList()}. This method synchronizes
	 * the content of {@link ResidentNode#getOrdinaryVariableList()} and
	 * {@link ResidentNode#getArgumentList()} too.
	 * 
	 * @deprecated it sounds like a tremendously dirty workaround. Argument's order
	 *             can be adjusted more consistently allocating all arguments first
	 *             (this is possible by calculating the total quantity of arguments)
	 *             and then filling their contents in order (depending to the value
	 *             of hasArgumentNumber). This method is used in this class only
	 *             because super classes were doing this in the same way (and we are
	 *             trying to use template methods), but it should be fixed in future
	 *             releases, because this is extremely thread-unsafe and hard to
	 *             extend.
	 */
	@Deprecated
	protected void adjustArgumentOfNodes(MultiEntityBayesianNetwork mebn) {

		for (IResidentNode iresident : this.getMapFilledResidentNodes().values()) {
			ResidentNode resident = iresident.asResidentNode();
			if (resident == null) {
				Debug.println(getClass(), "Could not extract resident node from " + iresident + " in the MTheory "
						+ mebn + ". Ignoring...");
				continue;
			}

			int argNumberActual = 1;
			int tamArgumentList = resident.getArgumentList().size();

			while (argNumberActual <= tamArgumentList) {
				boolean find = false;
				Argument argumentOfPosition = null;
				for (Argument argument : resident.getArgumentList()) {
					if (argument.getArgNumber() == argNumberActual) {
						find = true;
						argumentOfPosition = argument;
						break;
					}
				}
				if (!find) {
					throw new IllegalStateException(resident + " has no argument in position " + argNumberActual);
				} else {
					try {
						resident.addArgument(argumentOfPosition.getOVariable(), false);
					} catch (Exception e) {
						throw new IllegalStateException("" + resident, e);
					}
				}
				argNumberActual++;
			}
		}

		for (InputNode input : this.getMapFilledInputNodes().values()) {

			if (input.getInputInstanceOf() instanceof IResidentNode) {
				input.updateResidentNodePointer();
				for (Argument argument : input.getArgumentList()) {
					try {
						input.getResidentNodePointer().addOrdinaryVariable(argument.getOVariable(),
								argument.getArgNumber() - 1);
						input.updateLabel();
					} catch (Exception e) {
						Debug.println(this.getClass(), "Error: the argument " + argument.getName() + " in node "
								+ input.getName() + " is not set...", e);
						// TODO... problems when the arguments of the resident node aren't set...
					}

				}
			}

		}

	}

	/**
	 * Builds formula trees for all context nodes in mapTopLevelContextNodes.
	 * 
	 * @param mapTopLevelContextNodes : a map containing all top level context nodes
	 *                                (context nodes that are not inner nodes)
	 * @param mebn                    : the multi-entity bayesian network to be
	 *                                updated
	 */
	protected void buildFormulaTrees(Map<String, ContextNode> mapTopLevelContextNodes,
			MultiEntityBayesianNetwork mebn) {
		for (ContextNode context : mapTopLevelContextNodes.values()) {
			context.setFormulaTree(buildFormulaTree(context));
		}
		Conditions.warnAboutMissingParts(mebn, this.readingWarnings);
	}

	/**
	 * Builds up a context node's formula tree.
	 * 
	 * @param contextNode : a context node to be updated
	 * @return a formula tree
	 * 
	 * @deprecated TODO this method should be moved to {@link ContextNode} in the
	 *             future.
	 */
	@Deprecated
	protected NodeFormulaTree buildFormulaTree(ContextNode contextNode) {

		NodeFormulaTree nodeFormulaRoot;
		NodeFormulaTree nodeFormulaChild;

		nodeFormulaRoot = this.getMEBNFactory().createNodeFormulaTree("formula", EnumType.FORMULA, EnumSubType.NOTHING,
				null);

		Debug.println(getClass(), "Building formula tree of context node: " + contextNode.getName());

		// the root is a builtIn

		ContextInstanceWrapper wrapper = this.getMapIsContextInstanceOf().get(contextNode);

		if (wrapper == null) { // the file doesn't say what this condition, or part of one, is (#3564)
			return nodeFormulaRoot;
		}

		if (wrapper.isBuiltIn()) {
			BuiltInRV builtIn = wrapper.getBuiltInRV().orElseThrow(() -> new IllegalArgumentException(
					"Could not find a built-in RV associated with the context node " + contextNode));

			EnumType type = EnumType.EMPTY;
			EnumSubType subType = EnumSubType.NOTHING;

			if (builtIn instanceof BuiltInRVForAll) {
				type = EnumType.QUANTIFIER_OPERATOR;
				subType = EnumSubType.FORALL;
			} else if (builtIn instanceof BuiltInRVExists) {
				type = EnumType.QUANTIFIER_OPERATOR;
				subType = EnumSubType.EXISTS;
			} else if (builtIn instanceof BuiltInRVAnd) {
				type = EnumType.SIMPLE_OPERATOR;
				subType = EnumSubType.AND;
			} else if (builtIn instanceof BuiltInRVOr) {
				type = EnumType.SIMPLE_OPERATOR;
				subType = EnumSubType.OR;
			} else if (builtIn instanceof BuiltInRVNot) {
				type = EnumType.SIMPLE_OPERATOR;
				subType = EnumSubType.NOT;
			} else if (builtIn instanceof BuiltInRVEqualTo) {
				type = EnumType.SIMPLE_OPERATOR;
				subType = EnumSubType.EQUALTO;
			} else if (builtIn instanceof BuiltInRVIff) {
				type = EnumType.SIMPLE_OPERATOR;
				subType = EnumSubType.IFF;
			} else if (builtIn instanceof BuiltInRVImplies) {
				type = EnumType.SIMPLE_OPERATOR;
				subType = EnumSubType.IMPLIES;
			} else {
				Debug.println(getClass(), "Unknown built-in type '" + builtIn.getClass() + "' for the context node "
						+ contextNode + ". An empty type/subtype will be used instead.");
			}

			nodeFormulaRoot = this.getMEBNFactory().createNodeFormulaTree(builtIn.getName(), type, subType, builtIn);
			nodeFormulaRoot.setMnemonic(builtIn.getMnemonic());

			List<Argument> argumentList = putArgumentListInOrder(contextNode.getArgumentList());
			contextNode.getArgumentList().clear();

			for (Argument argument : Conditions.inPlaces(builtIn, argumentList)) {
				if (argument == null || argument.getOVariable() == null && argument.getArgumentTerm() == null
						&& argument.getEntityTerm() == null) { // the file has nothing at this place (#3564)
					nodeFormulaRoot.addChild(Conditions.missing(nodeFormulaRoot, nodeFormulaRoot.getChildren().size()));
					continue;
				}
		    	if (argument.getOVariable() != null) {
					OrdinaryVariable ov = argument.getOVariable();
					nodeFormulaChild = this.getMEBNFactory().createNodeFormulaTree(ov.getName(), EnumType.OPERAND,
							EnumSubType.OVARIABLE, ov);
					nodeFormulaRoot.addChild(nodeFormulaChild);
				} else {
					if (argument.getArgumentTerm() != null) {

						MultiEntityNode multiEntityNode = argument.getArgumentTerm();

						if (multiEntityNode instanceof IResidentNode) {
							ResidentNodePointer residentNodePointer = this.getMEBNFactory().createResidentNodePointer(
									((IResidentNode) multiEntityNode).asResidentNode(), contextNode);
							nodeFormulaChild = this.getMEBNFactory().createNodeFormulaTree(multiEntityNode.getName(),
									EnumType.OPERAND, EnumSubType.NODE, residentNodePointer);
							nodeFormulaRoot.addChild(nodeFormulaChild);

							// Adjust the arguments of the resident node

						} else {
							if (multiEntityNode instanceof ContextNode) {
								NodeFormulaTree child = buildFormulaTree((ContextNode) multiEntityNode);
								nodeFormulaRoot.addChild(child);
							}
						}
					} else {
						if (argument.getEntityTerm() != null) {
							nodeFormulaChild = this.getMEBNFactory().createNodeFormulaTree(
									argument.getEntityTerm().getName(), EnumType.OPERAND, EnumSubType.ENTITY,
									argument.getEntityTerm());
							nodeFormulaRoot.addChild(nodeFormulaChild);
						}
					}
				}

			}

		} else {
			if (wrapper.getResident().isPresent()) {
				ResidentNodePointer residentNodePointer = this.getMEBNFactory()
						.createResidentNodePointer(wrapper.getResident().get().asResidentNode(), contextNode);
				nodeFormulaRoot = this.getMEBNFactory().createNodeFormulaTree((wrapper.getResident().get()).getName(),
						EnumType.OPERAND, EnumSubType.NODE, residentNodePointer);

				List<Argument> argumentList = putArgumentListInOrder(contextNode.getArgumentList());
				contextNode.getArgumentList().clear();

				for (Argument argument : argumentList) {

					if (argument.getOVariable() != null) {
						OrdinaryVariable ov = argument.getOVariable();
						try {
							residentNodePointer.addOrdinaryVariable(ov, argument.getArgNumber() - 1);
						} catch (Exception e) {
							e.printStackTrace();
						}
					} else {
						Debug.println(getClass(), "No ordinary variable was associated to argument " + argument);
					}
				}

			}
		}

		return nodeFormulaRoot;
	}

	/**
	 * Sort argument by argNumber.
	 * 
	 * @param argumentListOriginal the original list
	 * @return a new list with the arguments in order
	 */
	protected List<Argument> putArgumentListInOrder(List<Argument> argumentListOriginal) {

		// use a copy, so that we won't change original
		ArrayList<Argument> sortedList = new ArrayList<>(argumentListOriginal);

		// Fast sort by Argument#getArgNumber
		Collections.sort(sortedList,
				// this lambda expression is equivalent to Comparator#compare(arg1, arg2)
				(arg1, arg2) -> (arg1.getArgNumber() - arg2.getArgNumber()));

		return sortedList;

	}

	/**
	 * This method iterates on
	 * {@link #loadLinkFromResidentNodeToOWLProperty(ResidentNode, OWLObject, OWLOntology)}
	 * for all owl individuals of DomainResidentNode and instances of
	 * {@link ResidentNode} in {@link #getMapFilledResidentNodes()}
	 * 
	 * @param ontology : the OWL ontology (from OWL API) to be used to build the
	 *                 MEBN.
	 * @param mebn     : the loaded (but incomplete) MEBN object. This is an input
	 *                 and output argument (i.e. its values will be updated)
	 * @see #getMapFilledResidentNodes()
	 * @see #loadLinkFromResidentNodeToOWLProperty(ResidentNode, OWLObject,
	 *      OWLOntology)
	 */
	protected void loadMappingsBetweenMEBNAndOWL(OWLOntology ontology, MultiEntityBayesianNetwork mebn) {

		PrefixManager prefixManager = this.getDefaultPrefixManager(); // this is the PR-OWL2 prefix

		// extract owl class DomainResidentNode
		OWLClass owlClassDomainResidentNode = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.DOMAINRESIDENT, prefixManager);
		if (!ontology.containsClassInSignature(owlClassDomainResidentNode.getIRI(), Imports.INCLUDED)) {
			// use old definition
			owlClassDomainResidentNode = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLClass(PROWLModelUser.DOMAIN_RESIDENT, prefixManager);
		}

		// iterate on individuals: load mapping argument and definesUncertaintyOf
		this.getOWLIndividuals(owlClassDomainResidentNode, ontology)
				.forEach(ind -> loadLinkFromResidentNodeToOWLProperty(getMapFilledResidentNodes().get(extractName(ind)),
						ind, ontology));
	}

	/**
	 * @return {@link #getOntologyPrefixManager(null)}
	 * @see #getOntologyPrefixManager(OWLOntology)
	 */
	protected PrefixManager getDefaultPrefixManager() {
		return this.getOntologyPrefixManager(null);
	}

	/**
	 * Uses {@link #getLastOWLReasoner()} in order to obtain individuals of a class
	 * expression from an ontology. If {@link #getLastOWLReasoner()} is null, then
	 * only the asserted individuals in ontology will be returned.
	 * 
	 * @param owlClassExpression
	 * @param ontology
	 * @return
	 */
	public Stream<? extends OWLIndividual> getOWLIndividuals(OWLClassExpression owlClassExpression,
			OWLOntology ontology) {
		Debug.println(getClass(), "Getting individuals of OWL class expression... " + owlClassExpression);
		if (owlClassExpression == null) {
			// return nothing if class was not specified
			return Stream.empty();
		}

		// try reasoner
		OWLReasoner reasoner = this.getLastOWLReasoner();
		if (reasoner != null) {
			NodeSet<OWLNamedIndividual> individuals = reasoner.getInstances(owlClassExpression,
					// obtain indirect individuals as well
					false);
			if (individuals != null) {
				// avoid retrieving null individuals
				return individuals.entities().filter(Objects::nonNull);
			}
		} else {
			Debug.println(getClass(), "Getting individuals without a reasoner...");
			return EntitySearcher.getInstances(owlClassExpression, ontology.importsClosure()).filter(Objects::nonNull);
		}

		return Stream.empty();
	}

	/**
	 * Loads the content of the individuals of MTheory and MFrag from the ontology.
	 * Nodes are not loaded in this method
	 * @param ontology : ontology to read
	 * @param mebn : {@link MultiEntityBayesianNetwork} object to update
	 * @return a map from the loaded MFrag's names to their {@link MFrag} objects.
	 * @throws IOMebnException
	 */
	protected Map<String, MFrag> loadMTheoryAndMFrags(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		if (mebn == null || ontology == null) {
			throw new IOMebnException("Failed to load the MTheory " + mebn + " from the ontology " + ontology);
		}

		PrefixManager prefixManager = this.getDefaultPrefixManager();

		// prepare the value to return
		Map<String, MFrag> mapDomainMFrag = new HashMap<>();
		OWLClass owlNamedClass = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.MTHEORY, prefixManager);

		OWLObject mTheoryObject = null;

		// extract MTheory as subclass
		Set<OWLClassExpression> classes = this.getOWLSubclasses(owlNamedClass, ontology);
		if (classes != null && !classes.isEmpty()) {
			mTheoryObject = classes.iterator().next();
		} else {
			// extract MTheory as individual
			mTheoryObject = this.getOWLIndividuals(owlNamedClass, ontology).findAny().orElse(null);
		}

		Debug.println(this.getClass(), "MTheory loaded: " + mTheoryObject);
		if (mTheoryObject == null) {
			return Collections.emptyMap();
		}

		// extract name
		String mtheoryName = null;

		if (mTheoryObject instanceof OWLEntity) {
			mtheoryName = this.extractName(mTheoryObject);
			mebn.setName(mtheoryName);
		}
		mebn.getNamesUsed().add(mebn.getName());

		// start filling some properties

		// comments (description of mebn and mfrags)
		if (mTheoryObject instanceof OWLEntity) {
			mebn.setDescription(this.getComment(ontology, (OWLEntity) mTheoryObject));
			mebn.setLabel(this.getLabel(ontology, (OWLEntity) mTheoryObject));
		}

		// extract instances related to the MTheory by hasMFrag and iterate over
		// obtained individuals
		for (Iterator<? extends OWLObject> iterator = getMFragsRelatedToMTheory(mTheoryObject, ontology)
				.iterator(); iterator.hasNext();) {
			OWLObject owlObject = iterator.next();
			if (!(owlObject instanceof OWLEntity)) {
				Debug.println(this.getClass(), "A non-OWLEntity was declared as MFrag: " + owlObject);
				continue; // ignore objects that does not have an ID
			}
			// remove prefixes from name
			String nameWithoutPrefix = this.extractName(owlObject);
			if (nameWithoutPrefix.startsWith(SaverPrOwlIO.MFRAG_NAME_PREFIX)) {
				try {
					nameWithoutPrefix = nameWithoutPrefix.substring(SaverPrOwlIO.MFRAG_NAME_PREFIX.length());
				} catch (Exception e) {
					// We can still try the name with the prefixes.
					e.printStackTrace();
				}
			}
			// instantiate the MFrag and add it to the MTheory
			Debug.println(this.getClass(), "hasDomainMFrag: " + nameWithoutPrefix);
			MFrag domainMFrag = this.getMEBNFactory().createMFrag(nameWithoutPrefix, mebn);
			mebn.addDomainMFrag(domainMFrag);
			mebn.getNamesUsed().add(nameWithoutPrefix);

			try {
				IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, domainMFrag, ((OWLEntity) owlObject).getIRI());
			} catch (Exception e) {
				Debug.println(getClass(), "Failed to add IRI " + owlObject + " to mebn " + mebn, e);
			}

			// the mapping still contains the original name (with no prefix removal)
			mapDomainMFrag.put(this.extractName(owlObject), domainMFrag);
		}
		return mapDomainMFrag;
	}

	/**
	 * @param ontology  : ontology containing the owl object to extract name
	 * @param owlObject : object to extract name
	 * @return name of owl object
	 * @see #extractName(OWLObject)
	 * @deprecated use {@link #extractName(OWLObject)} instead
	 */
	@Deprecated
	public String extractName(OWLOntology ontology, OWLObject owlObject) {
		return this.extractName(owlObject);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser#extractName(org.semanticweb.
	 * owlapi.model.OWLObject)
	 */
	public String extractName(OWLObject owlObject) {
		return this.getProwlModelUserDelegator().extractName(owlObject);
	}

	/**
	 * Extracts the comments from an owl entity
	 * 
	 * @param entity
	 * @param ontology : the ontology being manipulated
	 * @return a comment as a string or a null value if it is not found
	 */
	public String getComment(OWLOntology ontology, OWLEntity entity) {
		if (entity == null) {
			return "";
		}

		// extract rdfs:comments
		OWLAnnotationProperty commentProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLAnnotationProperty(OWLRDFVocabulary.RDFS_COMMENT.getIRI());
		Stream<OWLAnnotation> annotationObjects = EntitySearcher.getAnnotationObjects(entity, ontology,
				commentProperty);
		if (annotationObjects != null) {
			StringBuilder appendedComments = new StringBuilder();

			// use lambda expressions to filter out non-literals and append all in new lines
			annotationObjects.filter(annot -> annot.getValue() instanceof OWLLiteral)
					.forEach(annot -> appendedComments.append(((OWLLiteral) annot.getValue()).getLiteral() + "\n"));

			if (appendedComments.length() > 0) {
				return appendedComments.toString().trim();
			}
		}

		// valid comment was not found
		Debug.println("Consumable rdfs:comment property not found for entity " + entity + ". Comment property was "
				+ commentProperty);
//		return entity.toString().trim();
		return null;
	}

	/**
	 * Extracts a label from an owl entity
	 * 
	 * @param entity
	 * @param ontology : the ontology being manipulated
	 * @return a label as a string or a null value if it is not found
	 */
	public String getLabel(OWLOntology ontology, OWLEntity entity) {
		if (entity == null) {
			return "";
		}

		// extract rdfs:label
		OWLAnnotationProperty labelProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLAnnotationProperty(OWLRDFVocabulary.RDFS_LABEL.getIRI());
		Stream<OWLAnnotation> annotationObjects = EntitySearcher.getAnnotationObjects(entity, ontology, labelProperty);
		if (annotationObjects != null) {

			// use lambda expressions to filter out non-literals and append all in new lines
			Optional<OWLAnnotation> firstLabel = annotationObjects
					.filter(annot -> annot.getValue() instanceof OWLLiteral).findFirst();

			if (firstLabel.isPresent()) {
				try {
					return ((OWLLiteral) firstLabel.get().getValue()).getLiteral().trim();
				} catch (Exception e) {
					Debug.println(getClass(), "Could not extract literal from annotation " + firstLabel
							+ ". Label property was " + labelProperty, e);
				}
			}
		}

		// if valid label was not found, return null
		Debug.println("Consumable rdfs:label property not found for entity " + entity + ". Label property was "
				+ labelProperty);
		return null;
	}

	/**
	 * Extracts the comments from a owl individual
	 * 
	 * @param individual
	 * @param ontology   : the ontology being manipulated
	 * @return a comment as a string or a null value if it is not found
	 * @see #getComment(OWLOntology, OWLEntity)
	 */
	public String getComment(OWLOntology ontology, OWLIndividual individual) {
		try {
			return this.getComment(ontology, (OWLEntity) (individual.asOWLNamedIndividual()));
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	/**
	 * Extracts a label from a owl individual
	 * 
	 * @param individual
	 * @param ontology   : the ontology being manipulated
	 * @return a label as a string or a null value if it is not found
	 * @see #getLabel(OWLOntology, OWLEntity)
	 */
	public String getLabel(OWLOntology ontology, OWLIndividual individual) {
		try {
			return this.getLabel(ontology, (OWLEntity) (individual.asOWLNamedIndividual()));
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	/**
	 * Uses {@link #getLastOWLReasoner()} in order to obtain subclasses of a class
	 * expression from an ontology. If {@link #getLastOWLReasoner()} is null, then
	 * only the asserted individuals in ontology will be returned.
	 * 
	 * @param owlClassExpression
	 * @param ontology
	 * @return
	 * @see #getOWLSuperclasses(OWLClassExpression, OWLOntology)
	 */
	public Set<OWLClassExpression> getOWLSubclasses(OWLClassExpression owlClassExpression, OWLOntology ontology) {
		Set<OWLClassExpression> ret = new HashSet<OWLClassExpression>();

		// try using reasoner
		if (this.getLastOWLReasoner() != null) {
			NodeSet<OWLClass> subclasses = this.getLastOWLReasoner().getSubClasses(owlClassExpression, false); // obtain
																												// indirect
																												// subclasses
																												// as
																												// well
			if (subclasses != null) {
//				ret.addAll(subclasses.getFlattened());
//				// comment the following try-catch and return if you want this method to work even when reasoner detects inconsistencies (unresolvable subclasses)
//				try {
//					// remove the nothing from returned subclasses
//					ret.removeAll(this.getLastOWLReasoner().getUnsatisfiableClasses().getEntities());
////						ret.remove(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLNothing());
//				} catch (Exception e) {
//					e.printStackTrace();
//				}
//				return ret;
				Set<OWLClass> unsatisfiableEntities = this.getLastOWLReasoner().getUnsatisfiableClasses().entities()
						.collect(Collectors.toSet());
				return subclasses.entities().filter(sub -> !unsatisfiableEntities.contains(sub))
						.collect(Collectors.toSet());
			}
		} else {
			throw new UnsupportedOperationException(
					"Current version cannot extract subclasses without an OWL-DL reasoner.");
		}

		return ret;
	}

	/** @see unbbayes.io.BaseIO#getLoadWarnings() */
	@Override
	public List<LoadWarning> getLoadWarnings() {
		return this.readingWarnings.getAll();
	}

	/**
	 * Names the classes and properties with statements from which the text mode's reasoner draws no facts: equivalent classes,
	 * conditions below a class, disjoint unions, equivalent data properties,
	 * sub properties, transitive properties and property chains. Domains and ranges are missed too, but nearly every ontology has
	 * them, so only the documentation says so (#4994).
	 */
	private void warnAboutFactsNotUsed(OWLOntology ontology) {
		Set<OWLEntity> concerned = new HashSet<OWLEntity>();
		ontology.axioms(AxiomType.EQUIVALENT_CLASSES, Imports.INCLUDED)
				.filter(axiom -> axiom.classExpressions().distinct().count() > 1)
				.forEach(axiom -> axiom.classExpressions().filter(expression -> !expression.isAnonymous())
						.forEach(expression -> concerned.add(expression.asOWLClass())));
		// the first half of a defined class: a condition below a class
		ontology.axioms(AxiomType.SUBCLASS_OF, Imports.INCLUDED)
				.filter(axiom -> axiom.getSubClass().isAnonymous() && !axiom.getSuperClass().isAnonymous())
				.forEach(axiom -> concerned.add(axiom.getSuperClass().asOWLClass()));
		ontology.axioms(AxiomType.DISJOINT_UNION, Imports.INCLUDED) // a definition too
				.forEach(axiom -> concerned.add(axiom.getOWLClass()));
		ontology.axioms(AxiomType.EQUIVALENT_DATA_PROPERTIES, Imports.INCLUDED) // those of object properties are used
				.filter(axiom -> axiom.properties().distinct().count() > 1)
				.forEach(axiom -> axiom.properties().forEach(property -> concerned.add(property.asOWLDataProperty())));
		ontology.axioms(AxiomType.SUB_OBJECT_PROPERTY, Imports.INCLUDED)
				.filter(axiom -> !axiom.getSubProperty().equals(axiom.getSuperProperty()) && !axiom.getSubProperty().isOWLBottomObjectProperty())
				.forEach(axiom -> concerned.add(axiom.getSuperProperty().getNamedProperty()));
		ontology.axioms(AxiomType.SUB_DATA_PROPERTY, Imports.INCLUDED)
				.filter(axiom -> !axiom.getSubProperty().equals(axiom.getSuperProperty()) && !axiom.getSubProperty().isOWLBottomDataProperty())
				.forEach(axiom -> concerned.add(axiom.getSuperProperty().asOWLDataProperty()));
		ontology.axioms(AxiomType.TRANSITIVE_OBJECT_PROPERTY, Imports.INCLUDED)
				.forEach(axiom -> concerned.add(axiom.getProperty().getNamedProperty()));
		ontology.axioms(AxiomType.SUB_PROPERTY_CHAIN_OF, Imports.INCLUDED)
				.forEach(axiom -> concerned.add(axiom.getSuperProperty().getNamedProperty()));
		// in alphabetical order, and Owner and owner are two names
		Set<String> names = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.<String>naturalOrder()));
		for (OWLEntity entity : concerned) {
			String iri = entity.getIRI().getIRIString();
			// not OWL's own, such as the top properties, nor what PR-OWL's ontologies (pr-owl.owl, pr-owl2-decision.owl) say
			if (!entity.getIRI().isReservedVocabulary() && !iri.startsWith("http://www.pr-owl.org/pr-owl")) {
				names.add(this.extractName(ontology, entity));
			}
		}
		if (!names.isEmpty()) {
			this.readingWarnings.add(ReadingWarnings.FACTS_NOT_USED, ReadingWarnings.list(names));
		}
	}

	/**
	 * Says which entities are one individual by the ontology's own statements. The model reads each name as an entity, and the
	 * reasoner may give a finding under only one of them (#4267).
	 */
	private void warnAboutSeveralNames(OWLOntology ontology, MultiEntityBayesianNetwork mebn) {
		List<Set<String>> individuals = new ArrayList<Set<String>>();
		ontology.axioms(AxiomType.SAME_INDIVIDUAL, Imports.INCLUDED).forEach(same -> {
			Set<String> names = same.individuals().filter(OWLIndividual::isNamed)
					.map(individual -> this.extractName(individual.asOWLNamedIndividual()))
					.collect(Collectors.toCollection(java.util.TreeSet::new));
			for (Iterator<Set<String>> known = individuals.iterator(); known.hasNext();) {
				Set<String> one = known.next();
				if (!Collections.disjoint(one, names)) { // A is B, and B is C, even if B is no entity
					names.addAll(one);
					known.remove();
				}
			}
			individuals.add(names);
		});
		List<String> shown = new ArrayList<String>();
		for (Set<String> names : individuals) {
			// names that differ only in upper and lower case give one entity
			Set<String> entities = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
			names.stream().filter(name -> mebn.getObjectEntityContainer().getEntityInstanceByName(name) != null)
					.forEach(entities::add);
			if (entities.size() > 1) {
				shown.add(ReadingWarnings.list(" = ", entities));
			}
		}
		if (!shown.isEmpty()) {
			Collections.sort(shown);
			this.readingWarnings.add(ReadingWarnings.SEVERAL_NAMES, ReadingWarnings.list(shown));
		}
	}

	/** Says which decision and utility nodes this reader has read as ordinary nodes (#3333). */
	private void warnAboutDecisionNodes(OWLOntology ontology) {
		Set<String> names = new java.util.TreeSet<>();
		for (String uri : IPROWL2ModelUser.DECISION_NAMESPACEURIS) {
			for (String className : IPROWL2ModelUser.DECISION_NODE_CLASSES) {
				IRI iri = IRI.create(uri + "#" + className);
				if (!ontology.containsClassInSignature(iri, Imports.INCLUDED)) {
					continue;
				}
				this.getOWLIndividuals(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(iri), ontology)
						.filter(OWLIndividual::isNamed)
						.map(individual -> this.getMapLoadedNodes().get(this.extractName(individual.asOWLNamedIndividual())))
						.filter(node -> node != null && node.getClass() == ResidentNode.class)
						.forEach(node -> names.add(((ResidentNode) node).getName()));
			}
		}
		if (!names.isEmpty()) {
			this.readingWarnings.add(ReadingWarnings.DECISION_NODES, String.join(", ", names));
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadObjectEntity(org.
	 * semanticweb.owlapi.model.OWLOntology,
	 * unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, Entity> loadObjectEntity(OWLOntology ontology, MultiEntityBayesianNetwork mebn) {

//		PrefixManager prefixManager = this.getDefaultPrefixManager();

		// this map will be returned by this method
		Map<String, Entity> mapObjectEntityLabels = new HashMap<String, Entity>();

		// this is a list that will contain all the object entities (classes that are
		// not in PR-OWL 2 definition)
		Collection<OWLClassExpression> nonPROWLClasses = this.getNonPROWLClasses(ontology).collect(Collectors.toSet());
		if (nonPROWLClasses == null) {
			nonPROWLClasses = new ArrayList<OWLClassExpression>();
		}
		// this is a list that will contain all the classes that are in PR-OWL 2
		// definition
//		Collection<OWLClassExpression> prowlClasses = this.getPROWLClasses(ontology).collect(Collectors.toSet());
//		if (prowlClasses == null) {
//			prowlClasses = new ArrayList<OWLClassExpression>();
//		}
		// convert to list, so that we can iterate on it freely
		List<OWLClassExpression> subClassesOfObjectEntities = new ArrayList<OWLClassExpression>(nonPROWLClasses);

		// Explicitly handle "owl:Thing" as a generic entity
//		if (!subClassesOfObjectEntities.contains(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing())) {
//			subClassesOfObjectEntities.add(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing());
//		}
		// owl:Thing is supposedly automatically created by OWLAPIObjectEntityContainer,
		// so we don't need to handle it again. That's why the above code is commented
		// out
		// however, we may need owl:Thing to be in the mapping to be returned
		mapObjectEntityLabels.put(mebn.getObjectEntityContainer().getRootObjectEntity().getName(),
				mebn.getObjectEntityContainer().getRootObjectEntity());

		int putBack = 0; // how many classes in a row were put back at the end of the list

		// iterate on subclasses of object entities
		while (!subClassesOfObjectEntities.isEmpty()) {
			OWLClassExpression owlClassExpression = subClassesOfObjectEntities.remove(0); // retrieve 1st element and
																							// delete it from list
			if (owlClassExpression == null) {
				Debug.println(getClass(),
						"Null class expression found as object entity. This may be caused by inconsistent DL reasoner...");
				continue;
			}
			OWLClass subClass = owlClassExpression.asOWLClass();
			if (subClass == null) {
				// it was a unknown type of class (maybe anonymous)
				Debug.println(getClass(), owlClassExpression + " was anonymous.");
				continue;
			}

			try {
				String objectEntityName = this.extractName(subClass);

				// try to handle parent of current object entity
				Collection<ObjectEntity> parentObjectEntities = new ArrayList<>();
				List<String> missing = new ArrayList<>(); // parents that will never be loaded

				// get parent (direct ancestor) of this object property
				Set<OWLClassExpression> ancestors = this.getOWLSuperclasses(owlClassExpression, ontology, true); // true
																													// =
																													// direct
																													// parent
				// ignore prowl classes in these ancestors
				ancestors.retainAll(nonPROWLClasses);
				// disconsider owl:Thing
				ancestors.remove(getLastOWLOntology().getOWLOntologyManager().getOWLDataFactory().getOWLThing());
				// if the only direct ancestor was owl:Thing, then this is a root object entity
				// right below owl:Thing (keep parent as null). Otherwise, there is a superclass
				if (!(ancestors.isEmpty())) {
					boolean loadLater = false; // will become true when we detect that parent entities were not loaded
												// yet
					for (OWLClassExpression ancestor : ancestors) {
						String superEntityName = this.extractName(ancestor.asOWLClass()); // extract name
						ObjectEntity parentObjEntity = mebn.getObjectEntityContainer()
								.getObjectEntityByName(superEntityName);
						if (parentObjEntity == null && (!subClassesOfObjectEntities.contains(ancestor)
								|| putBack > subClassesOfObjectEntities.size())) {
							// It never will be loaded: it is no longer in the list, or a whole pass loaded nothing (#3333)
							missing.add(superEntityName);
						} else if (parentObjEntity == null) {
							// parent was not loaded yet. Postpone treatment of current entity (i.e., Load
							// it later, after parent)
							Debug.println(getClass(), objectEntityName + " has superclass " + superEntityName
									+ ". Attempting to load superclass before it.");
							loadLater = true;
							break;
						} else {
							parentObjectEntities.add(parentObjEntity);
						}
					}
					if (loadLater) {
						subClassesOfObjectEntities.add(owlClassExpression); // undo removal (add at end of list), so
																			// that it is considered after all root
																			// entities were handled.
						// go to next iteration. Current entity was moved to end of collection being
						// iterated,
						// so it will be revisited eventually when all parents are resolved
						putBack++;
						continue;
					}
				}
				putBack = 0;
				for (String superEntityName : missing) {
					this.readingWarnings.add(ReadingWarnings.NO_PARENT, objectEntityName, superEntityName);
				}

				// the name of an MFrag or of the model is no obstacle: the MEBN window allows it, and the file keeps them apart (#3333)
				if (mebn.getObjectEntityContainer().getObjectEntityByName(objectEntityName) == null) {
					// extract the container of object entities
					ObjectEntityContainer container = mebn.getObjectEntityContainer();

					// create object entity if it is not already used
					ObjectEntity objectEntityMebn = null;
					if (container instanceof OWLAPIObjectEntityContainer) {
						// this is a special case which needs attention, because we don't want to create
						// owl classes in original ontologies at this point
						// create object entity without adding new class to ontology
						// only below its parents: without a parent here, it would be below Thing too (#3598)
						OWLAPIObjectEntityContainer owlContainer = (OWLAPIObjectEntityContainer) container;
						boolean backup = owlContainer.isToCreateOWLEntity();
						owlContainer.setToCreateOWLEntity(false);
						try {
							if (parentObjectEntities.isEmpty()) {
								objectEntityMebn = container.createObjectEntity(objectEntityName, null);
							}
							for (ObjectEntity parentObjectEntity : parentObjectEntities) {
								objectEntityMebn = container.createObjectEntity(objectEntityName, parentObjectEntity);
							}
						} finally {
							owlContainer.setToCreateOWLEntity(backup);
						}
						IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, objectEntityMebn, subClass.getIRI());
					} else {
						for (ObjectEntity parentObjectEntity : parentObjectEntities) {
							objectEntityMebn = container.createObjectEntity(objectEntityName, parentObjectEntity);
						}
						try {
							// register uri after container has handled everything.
							IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, objectEntityMebn, subClass.getIRI());
						} catch (Exception e) {
							e.printStackTrace();
						}
					}

					mapObjectEntityLabels.put(objectEntityMebn.getName(), objectEntityMebn);

					// set the name as "used", in order for UnBBayes to avoid duplicate names.
					mebn.getNamesUsed().add(objectEntityName);

					// the explanation (description and alternative label)
					objectEntityMebn.setDescription(getComment(ontology, subClass));
					objectEntityMebn.setLabel(getLabel(ontology, subClass));

				} else {
					System.err.println(objectEntityName + " may be duplicated.");
				}
			} catch (Exception e) {
				// perform a exception translation because the method's signature does not allow
				// non-runtime exceptions
				throw new RuntimeException("ObjectEntity: " + subClass, e);
			}
		}

		this.warnAboutSameTypes(nonPROWLClasses);
		return mapObjectEntityLabels;
	}

	/**
	 * Names the types that the reasoner takes for one and the same, such as two that are each below the other (#3333).
	 * It gives none of them as the parent of another, so they are read without the links between them.
	 * Without a reasoner the parents come from the file, and {@link ReadingWarnings#NO_PARENT} names what is left out.
	 *
	 * @param entityClasses the classes that were read as types
	 */
	protected void warnAboutSameTypes(Collection<OWLClassExpression> entityClasses) {
		if (this.getLastOWLReasoner() == null) {
			return;
		}
		Set<OWLClassExpression> named = new HashSet<OWLClassExpression>();
		for (OWLClassExpression entityClass : entityClasses) {
			if (entityClass == null || entityClass.isAnonymous() || named.contains(entityClass)) {
				continue;
			}
			Set<OWLClass> same = this.getLastOWLReasoner().getEquivalentClasses(entityClass).entities()
					.collect(Collectors.toSet());
			same.retainAll(entityClasses);
			if (same.size() > 1) {
				named.addAll(same);
				Set<String> names = new TreeSet<String>();
				for (OWLClass type : same) {
					names.add(this.extractName(type));
				}
				this.readingWarnings.add(ReadingWarnings.SAME_TYPE, String.join(", ", names));
			}
		}
	}

	/**
	 * Uses {@link #getLastOWLReasoner()} in order to obtain superclasses of a class
	 * expression from an ontology. If {@link #getLastOWLReasoner()} is null, then
	 * only the asserted individuals in ontology will be returned.
	 * 
	 * @param owlClassExpression
	 * @param ontology
	 * @param isDirect           : if true, then only direct superclasses will be
	 *                           considered. If false, then all ancestors will be
	 *                           considered.
	 * @return
	 * @see #getOWLSubclasses(OWLClassExpression, OWLOntology)
	 */
	public Set<OWLClassExpression> getOWLSuperclasses(OWLClassExpression owlClassExpression, OWLOntology ontology,
			boolean isDirect) {

		// try using reasoner first
		if (this.getLastOWLReasoner() != null) {
			NodeSet<OWLClass> superclasses = this.getLastOWLReasoner().getSuperClasses(owlClassExpression, isDirect);
			if (superclasses != null) {
//				return new HashSet<OWLClassExpression>(superclasses.getFlattened());
				return superclasses.entities().collect(Collectors.toSet());
			}
		} else {
			throw new UnsupportedOperationException(
					"Current version cannot extract superclasses without an OWL-DL reasoner.");
		}

		// TODO try to extract asserted superclasses without using reasoner

		return Collections.emptySet();
	}

	/**
	 * Uses {@link #getLastOWLReasoner()} in order to obtain the OWL classes of of
	 * an individual. If {@link #getLastOWLReasoner()} is null, then only the
	 * asserted classes in ontology will be returned.
	 * 
	 * @param individual : the individual to extract the types.
	 * @param ontology   : the ontology to read when {@link #getLastOWLReasoner()}
	 *                   is not found.
	 * @param isDirect   : if true, then only direct types will be considered. If
	 *                   false, then all ancestors will be considered.
	 * @return a stream of types of the provided individual.
	 * @see #getOWLSuperclasses(OWLClassExpression, OWLOntology, boolean)
	 * @see OWLReasoner#getTypes(OWLNamedIndividual, boolean)
	 */
	public Stream<OWLClassExpression> getOWLTypes(OWLIndividual individual, OWLOntology ontology, boolean isDirect) {

		// try using reasoner
		if (this.getLastOWLReasoner() != null) {
			NodeSet<OWLClass> superclasses = this.getLastOWLReasoner().getTypes(individual.asOWLNamedIndividual(),
					isDirect);
			if (superclasses != null) {
				return superclasses.entities().map(cls -> ((OWLClassExpression) cls));
			}
		} else {
			// just return the asserted classes
			return ontology.classAssertionAxioms(individual)
					// extract the OWL classes that the axioms are asserting
					.map(OWLClassAssertionAxiom::getClassExpression);
		}

		return Stream.empty();
	}

	/**
	 * Remembers an individual that {@link ObjectEntity#addInstance(String)} took for another one, because their names differ only in
	 * upper and lower case. {@link #addStatesInAnotherCase} makes a state of it.
	 *
	 * @param instance what {@link ObjectEntity#addInstance(String)} returned for the name
	 */
	private void noteNameInAnotherCase(String name, ObjectEntityInstance instance, OWLNamedIndividual individual) {
		if (!name.equals(instance.getName())) {
			this.namesInAnotherCase.put(name, individual);
		}
	}

	/**
	 * Makes the states that have no instance of their own, because their name differs only in upper and lower case from another one.
	 *
	 * @param states gets them, by name
	 */
	private void addStatesInAnotherCase(OWLOntology ontology, MultiEntityBayesianNetwork mebn, Map<String, CategoricalStateEntity> states) {
		for (Map.Entry<String, OWLNamedIndividual> name : this.namesInAnotherCase.entrySet()) {
			CategoricalStateEntity state = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(name.getKey());
			state.setDescription(getComment(ontology, (OWLEntity) name.getValue()));
			state.setLabel(getLabel(ontology, (OWLEntity) name.getValue()));
			try {
				IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, state, name.getValue().getIRI());
			} catch (Exception e) {
				e.printStackTrace();
			}
			mebn.getNamesUsed().add(name.getKey());
			states.put(name.getKey(), state);
		}
	}

	/**
	 * This method overwrites the superclass just to add individuals of owl:Thing
	 * (nothing else) as an object entity's individual.
	 * 
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadObjectEntityIndividuals(org.semanticweb.owlapi.model.OWLOntology,
	 *      unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, ObjectEntityInstance> loadObjectEntityIndividuals(OWLOntology ontology,
			MultiEntityBayesianNetwork mebn) throws TypeException {

//		PrefixManager prefixManager = this.getDefaultPrefixManager();

		// prepare map to return
		Map<String, ObjectEntityInstance> ret = new HashMap<String, ObjectEntityInstance>();

		if (this.getLastOWLReasoner() == null) {
			throw new UnsupportedOperationException("Current version requires an owl DL reasoner");
		}

		// a collection containing all subclasses of object entities
		// Non-PR-OWL classes are now considered as Entities.
		// TODO remove object entities from PR-OWL definition
		List<OWLClassExpression> objectEntities = new ArrayList<OWLClassExpression>(
				this.getNonPROWLClasses(ontology).collect(Collectors.toSet()));

		ObjectEntity mebnEntity = null;
		Set<ObjectEntity> handledEntities = new HashSet<ObjectEntity>(); // entities that were handled
		while (!objectEntities.isEmpty()) {
			OWLClassExpression subclassExpression = objectEntities.remove(0); // retrieve 1st element and delete it from
																				// list
			if (!(subclassExpression instanceof OWLEntity)) {
				Debug.println(this.getClass(), "Could not convert class expression to entity: " + subclassExpression);
				continue; // let's ignore it and keep going on.
			}

			mebnEntity = mebn.getObjectEntityContainer()
					.getObjectEntityByName(this.extractName((OWLEntity) subclassExpression));

			if (mebnEntity == null) {
				continue; // loadObjectEntity left this class out, and said so (#3333)
			}

			// handle entities closer to root later
			boolean isAllChildrenHandled = true; // if all children were already handled, then handle this entity.
													// Otherwise, leave it for later
			for (ObjectEntity childEntity : mebn.getObjectEntityContainer().getChildrenOfObjectEntity(mebnEntity)) {
				if (!handledEntities.contains(childEntity)) {
					isAllChildrenHandled = false;
					break;
				}
			}
			if (!isAllChildrenHandled) {
				objectEntities.add(subclassExpression); // readd at end of list, so that it is handled later
				continue;
			}

			handledEntities.add(mebnEntity);

			// The individuals to load are initialized as individuals of non-PR-OWL2
			// elements.
			Stream<? extends OWLIndividual> individuals = this.getOWLIndividuals(subclassExpression, ontology);

			// TODO add non-PR-OWL2 individuals of owl:Thing that were not added yet. Use
			// asserted individuals
			// TODO load individuals of owl:Thing that was not classified as as any other
			// class

			// iterate over individuals
			for (Iterator<? extends OWLIndividual> iterator = individuals.iterator(); iterator.hasNext();) {

				OWLIndividual individual = iterator.next();

				if (individual.isNamed()) {
					String individualName = this.extractName(individual.asOWLNamedIndividual());

					// creates a object entity instance and adds it into the mebn entity container
					try {
						// do not add individual if it was already added.
						// TODO use UID instead of individual IRI
						if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
							if (((IRIAwareMultiEntityBayesianNetwork) mebn).getIriMap()
									.containsValue(individual.asOWLNamedIndividual().getIRI())) {

								// the individual was previously added to MEBN
								try {
									Debug.println(getClass(), individual + " is already in " + mebn);
								} catch (Throwable t) {
									t.printStackTrace();
								}

								// check if individual with same name exists
								ObjectEntityInstance objectEntityInstance = mebn.getObjectEntityContainer()
										.getEntityInstanceByName(individualName);
								if (objectEntityInstance != null) {
									try {
										Debug.println(getClass(), "Instance was already inserted for another entity: "
												+ objectEntityInstance + ". Avoiding duplicates.");
									} catch (Throwable t) {
										t.printStackTrace();
									}
									mebnEntity.getInstanceList().add(objectEntityInstance);
									continue;
								}

								// make sure this is not punning (an individual with same IRI as its class)

								// check if object entity with same name exists
								ObjectEntity entitySameName = mebn.getObjectEntityContainer()
										.getObjectEntityByName(individualName);
								if (entitySameName == null) {
									try {
										Debug.println(getClass(),
												"No entity with same name found. It's not punning. Do not add new individual.");
									} catch (Throwable t) {
										t.printStackTrace();
									}
									continue;
								}

								IRI entityIRI = ((IRIAwareMultiEntityBayesianNetwork) mebn).getIriMap()
										.get(entitySameName);
								if (entityIRI != null
										&& !entityIRI.equals(individual.asOWLNamedIndividual().getIRI())) {
									try {
										Debug.println(getClass(),
												"No entity with same IRI found. It's not punning. Do not add new individual.");
									} catch (Throwable t) {
										t.printStackTrace();
									}
									continue;
								}

								// it's punning, and it's the 1st time the individual is included in MEBN. Add
								// to mebn now
							}
						}

						ObjectEntityInstance addedInstance = mebnEntity.addInstance(individualName);
						noteNameInAnotherCase(individualName, addedInstance, individual.asOWLNamedIndividual());
						mebn.getObjectEntityContainer().addEntityInstance(addedInstance);
						ret.put(individualName, addedInstance);

						// the explanation (description and alternative label)
						addedInstance.setDescription(getComment(ontology, individual));
						addedInstance.setLabel(getLabel(ontology, individual));

						try {
							IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, addedInstance,
									individual.asOWLNamedIndividual().getIRI());
						} catch (Exception e) {
							e.printStackTrace();
						}
					} catch (EntityInstanceAlreadyExistsException eiaee) {
						// Duplicated instance/individuals are not a major problem for now
						Debug.println("Duplicated instance/individual declaration found at OWL Loader");
					}
				} else {
					Debug.println(this.getClass(), "Ignoring anonymous individual " + individual);
				}
			}
		}

		// handle individuals that are owl:Thing only

		// make sure mebn contains owl:Thing as an object entity
		ObjectEntity owlThingAsMEBNEntity = mebn.getObjectEntityContainer().getObjectEntityByName(
				this.extractName(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing()));
		if (owlThingAsMEBNEntity == null) {
			throw new IllegalStateException("owl:Thing is expected to be an object entity, but it is not.");
		}

		// iterate on individuals that are direct instances of owl:Thing
//		Set<OWLNamedIndividual> individuals = new HashSet<OWLNamedIndividual>();
//		// use reasoner to load instances, if possible
//		if (this.getLastOWLReasoner() != null) {
//			for (OWLNamedIndividual owlNamedIndividual : this.getLastOWLReasoner().getInstances(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing(), true).getFlattened()) {
//				//We want to extract individuals that are only owl:Thing (because the other cases will be treated by other methods)
//				if (this.getLastOWLReasoner().getTypes(owlNamedIndividual, true).getFlattened().size() <= 1) {
//					// this is an owl:Thing and not "something else". 
//					individuals.add(owlNamedIndividual);
//				}
//			}
//		} else {
//			throw new RuntimeException("Reasoner was removed during reasoning. This can be due to concurrent threads ");
////			// no reasoner is specified, so load explicit instances of owl:Thing
////			OWLClass owlThing = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing();	// just for comparison
////			OWLOntologyManager manager = ontology.getOWLOntologyManager();	// just to check what other classes an instance belongs to
////			for (OWLIndividual individual : owlThing.getIndividuals(ontology)) {
////				// how many classes this individual explicitly belongs to
////				int howManyClassesItBelongs = individual.getTypes(manager.getOntologies()).size();	
////				if (howManyClassesItBelongs== 0		// nothing explicitly stated, so this is owl:Thing
////						|| ( howManyClassesItBelongs == 1 && individual.getTypes(manager.getOntologies()).contains(owlThing) )) {	//  this is only owl:Thing and nothing else
////					try {
////						individuals.add(individual.asOWLNamedIndividual());
////					} catch (OWLRuntimeException e) {
////						Debug.println(getClass(), "Anonymous non-prowl2 individual found", e);
////					}
////				}
////			}
//		}

		// extract individuals of owl:Thing
		Stream<? extends OWLIndividual> individualsOfThing =
//				this.getLastOWLReasoner().getInstances(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing(), true).entities();
				getOWLIndividuals(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing(), ontology);
		// only keep those that are owl:Thing exclusively (not anything else)
		individualsOfThing = individualsOfThing.filter(ind -> (ind instanceof OWLNamedIndividual))
				.filter(ind -> getOWLTypes(ind, ontology, false).count() <= 1);

		// handle the owl individuals and convert them to entity individuals
		for (Iterator<? extends OWLIndividual> iterator = individualsOfThing.iterator(); iterator.hasNext();) {
			OWLIndividual individual = iterator.next();
			if (!individual.isNamed()) {
				Debug.println(getClass(),
						"Ignoring an anonymous individual of owl:Thing. The individual was " + individual);
				continue;
			}
			OWLNamedIndividual individualOfThing = individual.asOWLNamedIndividual();

			// creates a object entity instance and adds it into the mebn entity container
			try {
				String individualName = this.extractName(individualOfThing.asOWLNamedIndividual());
				ObjectEntityInstance addedInstance = owlThingAsMEBNEntity.addInstance(individualName);
				noteNameInAnotherCase(individualName, addedInstance, individualOfThing.asOWLNamedIndividual());
				mebn.getObjectEntityContainer().addEntityInstance(addedInstance);
				ret.put(individualName, addedInstance);

				// the explanation (description and alternative label)
				addedInstance.setDescription(getComment(ontology, (OWLEntity) individualOfThing));
				addedInstance.setLabel(getLabel(ontology, (OWLEntity) individualOfThing));

				try {
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, addedInstance,
							individualOfThing.asOWLNamedIndividual().getIRI());
				} catch (Exception e) {
					e.printStackTrace();
				}
			} catch (EntityInstanceAlreadyExistsException eiaee) {
				// Duplicated instance/individuals are not a major problem for now
				Debug.println("Duplicated instance/individual declaration found at OWL Loader: " + eiaee.getMessage());
			}
		}

		return ret;
	}

	/**
	 * This method overwrites
	 * {@link #getMFragsRelatedToMTheory(OWLObject, OWLOntology)} so that it does
	 * not load MFrags as OWL classes and it ignores finding MFrags
	 * 
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#getMFragsRelatedToMTheory(org.semanticweb.owlapi.model.OWLObject,
	 *      org.semanticweb.owlapi.model.OWLOntology)
	 */
	protected Stream<? extends OWLObject> getMFragsRelatedToMTheory(OWLObject mTheoryObject, OWLOntology ontology) {
		// overwrite this method so that it does not load classes or finding mfrags

		if (ontology == null) {
			Debug.println(this.getClass(), "No ontology was specified in getMFragsRelatedToMTheory");
			return Stream.empty();
		}

		// use reasoner to extract individuals
		if (this.getLastOWLReasoner() != null) {
			if (mTheoryObject instanceof OWLIndividual) {
				try {
					// query: DomainMFrag and inverse hasMFrag value <NAME OF THE MTHEORY>
//					ret.addAll(this.getLastOWLReasoner()
//							.getInstances(this.parseExpression(IPROWL2ModelUser.DOMAINMFRAG + " and inverse "
//									+ this.getHasMFragObjectProperty() + " value " + this.extractName(mTheoryObject)),
//									false)
//							.getFlattened());

					return this.getOWLIndividuals(
							parseExpression(
									"inverse " + getHasMFragObjectProperty() + " value " + extractName(mTheoryObject)),
							ontology);

				} catch (Exception e) {
					Debug.println(getClass(),
							"Failed to load individuals of MFrag. Probably there were no such instances.", e);
				}
			}
		} else {
//			throw new IllegalStateException("Reasoner is not initialized");
			return this.getObjectPropertyValues((OWLIndividual) mTheoryObject,
					ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLObjectProperty(getHasMFragObjectProperty(), getDefaultPrefixManager()),
					ontology).stream();
		}

		return Stream.empty();
	}

	/**
	 * This method checks if {@link #getLastOWLModel()} != null. If not null, then
	 * it will use reasoner to resolve object property values. If null, then it will
	 * return the asserted individuals.
	 * 
	 * @param individual
	 * @param property
	 * @param ontology
	 * @return a non null collection
	 */
	public Collection<OWLIndividual> getObjectPropertyValues(OWLIndividual individual,
			OWLObjectPropertyExpression property, OWLOntology ontology) {
		if (this.getLastOWLReasoner() != null) {
			Debug.println(getClass(), "Getting object property values/assertions.");
//			return (Collection)this.getLastOWLReasoner().getObjectPropertyValues(individual.asOWLNamedIndividual(), property).getFlattened();
			return this.getLastOWLReasoner().getObjectPropertyValues(individual.asOWLNamedIndividual(), property)
					.entities().collect(Collectors.toSet());
		}
		throw new UnsupportedOperationException("Current version requires OWL DL reasoner.");
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadDomainMFragContents(org.
	 * semanticweb.owlapi.model.OWLOntology,
	 * unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, INode> loadDomainMFragContents(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		PrefixManager prefixManager = this.getDefaultPrefixManager();

		// extract mfrags associated with MTheory currently being loaded
		Stream<? extends OWLIndividual> mfragIndividuals = null;
		try {
			mfragIndividuals = this.getOWLIndividuals(
					parseExpression("inverse " + getHasMFragObjectProperty() + " value " + mebn.getName()), ontology);
		} catch (Exception e) {
			Debug.println(getClass(), "Could not extract MFrags of " + mebn, e);
		}

		if (mfragIndividuals == null) {
			return Collections.emptyMap();
		}

		// the return value
		Map<String, INode> mapMultiEntityNode = new HashMap<>();
		for (Iterator<? extends OWLIndividual> iterator = mfragIndividuals.iterator(); iterator.hasNext();) {
			// iterate on individuals
			OWLIndividual domainMFragIndividual = iterator.next();

			// getMapNameToMFrag is initialized when loadMTheoryAndMFrags is called in
			// loadMEBNFromOntology
			MFrag domainMFrag = this.getMapNameToMFrag()
					.get(this.extractName(domainMFragIndividual.asOWLNamedIndividual()));
			if (domainMFrag == null) {
				Debug.println(getClass(), this.getResource().getString("DomainMFragNotExistsInMTheory") + ". MFrag = "
						+ domainMFragIndividual);
				// ignore the case when multiple MTheory reside in the same ontology.
				continue;
			}

			Debug.println(this.getClass(), "DomainMFrag loaded: " + domainMFragIndividual);

			// fill comments
			domainMFrag.setDescription(this.getComment(ontology, domainMFragIndividual));

			// fill label
			domainMFrag.setLabel(this.getLabel(ontology, domainMFragIndividual));

			/* -> hasResidentNode */
			OWLObjectProperty objectProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLObjectProperty(this.getHasResidentNodeObjectPropertyName(), prefixManager);

			for (OWLIndividual owlIndividualResidentNode : this.getObjectPropertyValues(domainMFragIndividual,
					objectProperty, ontology)) {
				// remove prefixes from the name
				String name = this.extractName(owlIndividualResidentNode.asOWLNamedIndividual());
				if (name.startsWith(RESIDENT_NAME_PREFIX)) {
					try {
						name = name.substring(RESIDENT_NAME_PREFIX.length());
					} catch (Exception e) {
						// ignore, because we can still try the original name
						e.printStackTrace();
					}
				}
				// create resident node
				IResidentNode domainResidentNode = this.getMEBNFactory().createResidentNode(name, domainMFrag);
				mebn.getNamesUsed().add(name); // mark name as "used"
				// add node to mfrag
				domainMFrag.addResidentNode(domainResidentNode.asResidentNode());
				// the mappings uses the original names (no prefix removal)
				mapMultiEntityNode.put(this.extractName(owlIndividualResidentNode.asOWLNamedIndividual()),
						domainResidentNode);
				Debug.println(this.getClass(),
						"-> " + domainMFragIndividual + ": " + objectProperty + " = " + owlIndividualResidentNode);

				try {
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, domainResidentNode,
							owlIndividualResidentNode.asOWLNamedIndividual().getIRI());
				} catch (Exception e) {
					e.printStackTrace();
				}
			}

			/* -> hasInputNode */
			objectProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLObjectProperty(this.getHasInputNodeObjectPropertyName(), prefixManager);
			for (OWLIndividual owlIndividualInputNode : this.getObjectPropertyValues(domainMFragIndividual,
					objectProperty, ontology)) {
				// instantiate input node
				String inputNodeName = this.extractName(owlIndividualInputNode.asOWLNamedIndividual());
				InputNode generativeInputNode = this.getMEBNFactory().createInputNode(inputNodeName, domainMFrag);
				mebn.getNamesUsed().add(inputNodeName); // mark name as used
				domainMFrag.addInputNode(generativeInputNode); // add to mfrag
				mapMultiEntityNode.put(inputNodeName, generativeInputNode);
				Debug.println(this.getClass(),
						"-> " + domainMFragIndividual + ": " + objectProperty + " = " + owlIndividualInputNode);

				try {
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, generativeInputNode,
							owlIndividualInputNode.asOWLNamedIndividual().getIRI());
				} catch (Exception e) {
					e.printStackTrace();
				}
			}

			/* -> hasContextNode */
			objectProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLObjectProperty(this.getHasContextNodeObjectPropertyName(), prefixManager);
			for (OWLIndividual owlIndividualContextNode : this.getObjectPropertyValues(domainMFragIndividual,
					objectProperty, ontology)) {
				String contextNodeName = this.extractName(owlIndividualContextNode.asOWLNamedIndividual());
				ContextNode contextNode = this.getMEBNFactory().createContextNode(contextNodeName, domainMFrag);
				mebn.getNamesUsed().add(contextNodeName); // mark name as used
				domainMFrag.addContextNode(contextNode); // add to mfrag
				mapMultiEntityNode.put(contextNodeName, contextNode);
			}

			/* -> hasOVariable */
			objectProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLObjectProperty(this.getHasOVariableObjectPropertyName(), prefixManager);
			if (objectProperty == null) {
				// use the old PR-OWL definition if it was not found
				objectProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty("hasOVariable", prefixManager);
			}
			String ovName = null;
			for (OWLIndividual owlIndividualOrdinaryVariable : this.getObjectPropertyValues(domainMFragIndividual,
					objectProperty, ontology)) {
				ovName = this.extractName(owlIndividualOrdinaryVariable.asOWLNamedIndividual()); // Name of the OV
																									// individual
				String originalOVName = ovName; // we are going to split a name, but we must reuse the original one in
												// case of errors.
				// Remove MFrag name from ovName. MFrag name is a scope identifier
				try {
					ovName = ovName.split(domainMFrag.getName() + LoaderPrOwlIO.ORDINARY_VAR_SCOPE_SEPARATOR)[1];
				} catch (Exception e) {
					e.printStackTrace();
					// Use the original name...
					ovName = originalOVName; // If its impossible to split, then no Scope id was found
				}
				// Create instance of OV w/o scope identifier
				OrdinaryVariable oVariable = this.getMEBNFactory().createOrdinaryVariable(ovName,
						TypeContainer.getDefaultType(), domainMFrag);
				domainMFrag.addOrdinaryVariable(oVariable);
				// let's map objects w/ scope identifier included (use the original name)
				mapMultiEntityNode.put(originalOVName, oVariable);
				Debug.println(this.getClass(),
						"-> " + domainMFragIndividual + ": " + objectProperty + " = " + owlIndividualOrdinaryVariable);

				try {
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, oVariable,
							owlIndividualOrdinaryVariable.asOWLNamedIndividual().getIRI());
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}

		return mapMultiEntityNode;
	}

	/**
	 * This method was overwritten in order to load built in random variables (i.e.
	 * individuals of RandomVariable that are built in to PR-OWL2 definition, such
	 * as iff, equalsTo, not, and, ...) and initialize them.
	 * 
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadBuiltInRV(org.semanticweb.owlapi.model.OWLOntology,
	 *      unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, BuiltInRV> loadBuiltInRV(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		PrefixManager prefixManager = this.getDefaultPrefixManager(); // PR-OWL2 prefix

		// return value
		Map<String, BuiltInRV> ret = new HashMap<String, BuiltInRV>();

		// iterate on individuals of built in RVs
		for (Iterator<? extends OWLIndividual> iterator = getBuiltInRVIndividuals(ontology).iterator(); iterator
				.hasNext();) {

			OWLIndividual builtInRVIndividual = iterator.next();

			if (!builtInRVIndividual.isNamed()) {
				// ignore anonymous
				try {
					Debug.println(this.getClass(),
							builtInRVIndividual + " is anonymous. It is going to be ignored by built in RV loader.");
				} catch (Throwable t) {
					t.printStackTrace();
				}
				continue;
			}
			// ignore it if it is not declared in PR-OWL2 definition. Use string comparison
			// to prefixes.
			if (!builtInRVIndividual.asOWLNamedIndividual().getIRI().toString()
					.startsWith(IPROWL2ModelUser.PROWL2_NAMESPACEURI)) {
				try {
					Debug.println(this.getClass(),
							builtInRVIndividual + " is not in " + IPROWL2ModelUser.PROWL2_NAMESPACEURI
									+ " namespace. It is going to be ignored by built in RV loader.");
				} catch (Throwable t) {
					t.printStackTrace();
				}
				continue;
			}
			String nameBuiltIn = this.extractName(builtInRVIndividual.asOWLNamedIndividual()); // this is the name of
																								// the built-in RV
			BuiltInRV builtInRV = this.getMEBNFactory().createBuiltInRV(nameBuiltIn); // this variable will hold the
																						// instantiated BuiltInRV
			if (builtInRV == null) {
				try {
					Debug.println(getClass(),
							"Unknown builtin RV found: " + builtInRVIndividual + ". It is going to be ignored...");
				} catch (Throwable t) {
					t.printStackTrace();
				}
				continue; // let's just ignore unknown elements...
			}
			// by now, builtInRV != null, but let's just assert it...
			if (builtInRV != null) {
				mebn.addBuiltInRVList(builtInRV); // add to mebn
				ret.put(nameBuiltIn, builtInRV); // add to return

				Debug.println(this.getClass(), "BuiltInRV loaded: " + builtInRVIndividual);

				try {
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, builtInRV,
							builtInRVIndividual.asOWLNamedIndividual().getIRI());
				} catch (Exception e) {
					e.printStackTrace();
				}

				// extract links to nodes (-> isTypeOfMExpression)
				OWLObjectProperty isTypeOfMExpression = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(ISTYPEOFMEXPRESSION, prefixManager);
				for (OWLIndividual mExpressionIndividual : this.getObjectPropertyValues(builtInRVIndividual,
						isTypeOfMExpression, ontology)) {
					// extract the node related to MExpression (-> isMExpressionOf)
					OWLObjectProperty isMExpressionOf = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLObjectProperty(this.getIsMExpressionOfPropertyName(), prefixManager);
					for (OWLIndividual nodeIndividual : this.getObjectPropertyValues(mExpressionIndividual,
							isMExpressionOf, ontology)) {
						if (!nodeIndividual.isNamed()) {
							// ignore anonymous
							try {
								Debug.println(this.getClass(), nodeIndividual + " is anonymous");
							} catch (Throwable t) {
								t.printStackTrace();
							}
							continue;
						}
						// extract the related node. It assumes the node was already loaded previously
						// (i.e. loadMFragContents has loaded at least the name and types of the
						// available nodes)
						INode mappedNode = this.getMapLoadedNodes()
								.get(this.extractName(nodeIndividual.asOWLNamedIndividual()));
						if (mappedNode != null) {
							if (mappedNode instanceof InputNode) {
								InputNode generativeInputNode = (InputNode) mappedNode;
								builtInRV.addInputInstance(generativeInputNode); // add relation to builtInRV
								try {
									Debug.println(this.getClass(),
											"-> " + builtInRVIndividual + " -> " + isTypeOfMExpression + " : "
													+ mExpressionIndividual + " ->" + isMExpressionOf + " : "
													+ nodeIndividual);
								} catch (Throwable t) {
									t.printStackTrace();
								}
							} else if (mappedNode instanceof ContextNode) {
								ContextNode contextNode = (ContextNode) mappedNode;
								builtInRV.addContextInstance(contextNode); // add relation to builtInRV
								try {
									Debug.println(this.getClass(),
											"-> " + builtInRVIndividual + " -> " + isTypeOfMExpression + " : "
													+ mExpressionIndividual + " ->" + isMExpressionOf + " : "
													+ nodeIndividual);
								} catch (Throwable t) {
									t.printStackTrace();
								}
							} else if (mappedNode instanceof IResidentNode) {
								// built in RV for a resident node is an unknown relationship
								throw new IOMebnException(this.getResource().getString("BuiltInDontImplemented"),
										"BuiltInRV = " + builtInRVIndividual + ", MExpression = "
												+ mExpressionIndividual + ", Resident = " + nodeIndividual);
							} else {
								// all nodes should be present in mapLoadedNodes.
								throw new IOMebnException(this.getResource().getString("NodeNotFound"),
										"BuiltInRV = " + builtInRVIndividual + ", MExpression = "
												+ mExpressionIndividual + ", Node = " + mappedNode + "("
												+ mappedNode.getClass() + ")");
							}
						} else {
							// all nodes should be present in mapLoadedNodes, except the findings.
							try {
								if (getOWLTypes(nodeIndividual, ontology, false)
										.anyMatch(ontology.getOWLOntologyManager().getOWLDataFactory()
												.getOWLClass("FindingResidentNode", prefixManager)::equals)
										|| getOWLTypes(nodeIndividual, ontology, false)
												.anyMatch(ontology.getOWLOntologyManager().getOWLDataFactory()
														.getOWLClass("FindingInputNode", prefixManager)::equals)) {
									// findings can be ignored
									continue;
								}
							} catch (Exception e) {
								e.printStackTrace();
							}
							throw new IOMebnException(this.getResource().getString("NodeNotFound"),
									"BuiltInRV = " + builtInRVIndividual + ", MExpression = " + mExpressionIndividual
											+ ", Node = " + nodeIndividual);
						}
					}

				}
			}

		}
		return ret;
	}

	/**
	 * @param ontology : ontology to be used to find individuals. If
	 *                 {@link #getLastOWLReasoner()} is non-null, then the reasoner
	 *                 will be used instead.
	 * @return : OWL individuals representing Random variables that are built-in in
	 *         the PR-OWL 2 definition. For example, boolean operators, like "and",
	 *         "or", "not", "ForAll", "equals", etc.
	 * @see #getLastOWLReasoner()
	 */
	protected Stream<? extends OWLIndividual> getBuiltInRVIndividuals(OWLOntology ontology) {

		PrefixManager prefixManager = this.getDefaultPrefixManager(); // PR-OWL2 prefix

		// extract built in random variables (we assume they are only boolean random
		// variables)
		OWLClass builtInOWLClass = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.BOOLEANRANDOMVARIABLE, prefixManager);
		if (builtInOWLClass == null) {
			// use the old PR-OWL definition if it was not found...
			builtInOWLClass = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLClass(PROWLModelUser.BUILTIN_RV, prefixManager);
		}

		if (getLastOWLReasoner() != null) {
			// if the reasoner is on, then getOWLIndividuals can return all possible
			// individuals of the built-in RV.
			return this.getOWLIndividuals(builtInOWLClass, ontology);
		}

		throw new UnsupportedOperationException("Current version requires an OWL DL reasoner");

//		// at this point, there is no DL reasoner, so we need to include instances of subclasses too, and for all ontologies being loaded
//		for (OWLOntology currentOntology : ontology.getOWLOntologyManager().getOntologies()) {
//			ret.addAll(this.getOWLIndividuals(builtInOWLClass, currentOntology));
//			for (OWLClassExpression subClass : builtInOWLClass.getSubClasses(currentOntology)) {
//				// the subclasses are supposedly LogicalOperator and Quantifier
//				ret.addAll(this.getOWLIndividuals(subClass, currentOntology));
//			}
//		}
//		
//		return ret;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadDomainResidentNode(org.
	 * semanticweb.owlapi.model.OWLOntology,
	 * unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	@SuppressWarnings("deprecation")
	protected Map<String, IResidentNode> loadDomainResidentNode(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		Map<String, IResidentNode> ret = new HashMap<String, IResidentNode>();

		PrefixManager prefixManager = this.getDefaultPrefixManager();

		OWLClass owlClassDomainResidentNode = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.DOMAINRESIDENT, prefixManager);
		if (!ontology.containsClassInSignature(owlClassDomainResidentNode.getIRI(), Imports.INCLUDED)) {
			// use old definition
			owlClassDomainResidentNode = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLClass(PROWLModelUser.DOMAIN_RESIDENT, prefixManager);
		}

		if (owlClassDomainResidentNode != null) {
			for (Iterator<? extends OWLIndividual> iterator = this
					.getOWLIndividuals(owlClassDomainResidentNode, ontology).filter(ind -> ind.isNamed())
					.iterator(); iterator.hasNext();) {
				OWLIndividual residentNodeIndividual = iterator.next();
				// ignore anonymous
				// already filtered in stream
//				if (!residentNodeIndividual.isNamed()) {
//					try {
//						System.err.println(residentNodeIndividual + " is anonymous and it is going to be ignored.");
//					} catch (Throwable t) {
//						t.printStackTrace();
//					}
//					continue;
//				}
				// extract node (we assume the nodes were loaded at loadDomainMFragContent)
				INode mappedNode = this.getMapLoadedNodes()
						.get(this.extractName(residentNodeIndividual.asOWLNamedIndividual()));
				if (mappedNode == null || !(mappedNode instanceof IResidentNode)) {
					try {
						Debug.println(this.getClass(), this.getResource().getString("DomainResidentNotExistsInMTheory")
								+ ". Resident = " + residentNodeIndividual);
					} catch (Throwable t) {
						t.printStackTrace();
					}
					continue;
				}
				IResidentNode domainResidentNode = (IResidentNode) mappedNode;

				Debug.println(this.getClass(), "Domain Resident loaded: " + residentNodeIndividual);

				domainResidentNode.setDescription(getComment(ontology, residentNodeIndividual));
				if (domainResidentNode instanceof Node) {
					// an alternative label (besides of the one used by GUI)
					((Node) domainResidentNode).setAlternativeLabel(getLabel(ontology, residentNodeIndividual));
				}

				/* -> isResidentNodeIn */

				OWLObjectProperty isResidentNodeIn = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty("isResidentNodeIn", prefixManager);
				Collection<OWLIndividual> instances = this.getObjectPropertyValues(residentNodeIndividual,
						isResidentNodeIn, ontology);
				MFrag mFragOfNode = null; // extract the first MFrag
				if (instances.size() > 0) {
					// use only the 1st value
					Iterator<OWLIndividual> itAux = instances.iterator();
					OWLIndividual individualTwo = itAux.next();
					MFrag domainMFrag = this.getMapNameToMFrag()
							.get(this.extractName(individualTwo.asOWLNamedIndividual()));
					if (domainMFrag.containsDomainResidentNode(domainResidentNode.asResidentNode()) == false) {
						throw new IOMebnException(this.getResource().getString("DomainResidentNotExistsInDomainMFrag"));
					}
					mFragOfNode = domainMFrag;
					Debug.println(this.getClass(),
							"-> " + residentNodeIndividual + ": " + isResidentNodeIn + " = " + individualTwo);
				}

				/* -> hasMExpression -> hasArgument */
				OWLObjectProperty hasMExpression = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(this.getHasMExpressionPropertyName(), prefixManager);

				// there should be only 1 MExpression per node. Extract it
				Collection<OWLIndividual> mExpressions = this.getObjectPropertyValues(residentNodeIndividual,
						hasMExpression, ontology);
				if (mExpressions.size() > 0) {
					OWLIndividual mExpressionIndividual = mExpressions.iterator().next();
					// Node -> hasMExpression exactly 1 MExpression
					// extract arguments from mExpression using hasArgument property
					OWLObjectProperty hasArgument = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLObjectProperty(this.getHasArgumentPropertyName(), prefixManager);
					for (OWLIndividual argumentIndividual : this.getObjectPropertyValues(mExpressionIndividual,
							hasArgument, ontology)) {
						Argument argument = this.getMEBNFactory().createArgument(
								this.extractName(argumentIndividual.asOWLNamedIndividual()),
								domainResidentNode.asResidentNode());
						domainResidentNode.asResidentNode().addArgument(argument);
						this.getMapArgument().put(this.extractName(argumentIndividual.asOWLNamedIndividual()),
								argument);
						Debug.println(this.getClass(), "-> " + residentNodeIndividual + "-> ... -> " + hasArgument
								+ " = " + argumentIndividual);

						try {
							IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, argument, hasArgument.getIRI());
						} catch (Exception e) {
							e.printStackTrace();
						}
					}

					/* hasMExpression -> typeOfMExpression-> hasPossibleValues */
					// extract the typeOfMExpression property
					OWLObjectProperty typeOfMExpression = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLObjectProperty("typeOfMExpression", prefixManager);

					// iterate over random variables related to MExpression by typeOfMExpression
					for (OWLIndividual randomVariableIndividual : this.getObjectPropertyValues(mExpressionIndividual,
							typeOfMExpression, ontology)) {
						// ignore anonymous
						if (!randomVariableIndividual.isNamed()) {
							try {
								Debug.println(this.getClass(),
										randomVariableIndividual + " is anonymous and is going to be ignored.");
							} catch (Throwable t) {
								t.printStackTrace();
							}
							continue;
						}

						// add randomVariableIndividual to cache
						if (!this.getRandomVariableIndividualToResidentNodeSetCache()
								.containsKey(randomVariableIndividual)) {
							// initialize entry
							this.getRandomVariableIndividualToResidentNodeSetCache().put(randomVariableIndividual,
									new HashSet<IResidentNode>());
						}
						this.getRandomVariableIndividualToResidentNodeSetCache().get(randomVariableIndividual)
								.add(domainResidentNode);

						// extract BOOLEANRANDOMVARIABLE so that we can test if this is boolean
						// This code was added because reasoners like Hermit could not retrieve OWL
						// literals from individuals by solving class axioms
						// (it requires that an individual to be explicitly linked to such OWL literal,
						// instead of solving data property axioms in its types)
						OWLClass booleanRandomVariable = ontology.getOWLOntologyManager().getOWLDataFactory()
								.getOWLClass(IPROWL2ModelUser.BOOLEANRANDOMVARIABLE, prefixManager);

						// check if this is boolean variable
						Boolean isBooleanRandomVariable = null;
						if (this.getLastOWLReasoner() != null) {
							// use reasoner to decide whether this is a boolean variable
							isBooleanRandomVariable = getOWLTypes(randomVariableIndividual, ontology, false)
									.anyMatch(booleanRandomVariable::equals);
						} else {
							throw new UnsupportedOperationException("OWL DL reasoner is required");
							// only use explicit info to see if this is boolean variable
//							isBooleanRandomVariable = randomVariableIndividual.getTypes(ontology.getOWLOntologyManager().getOntologies()).contains(booleanRandomVariable);
						}
						// special case: if BOOLEANRANDOMVARIABLE, then force boolean values for node
						if (isBooleanRandomVariable) {
							try {
								Debug.println(this.getClass(),
										randomVariableIndividual + " is " + IPROWL2ModelUser.BOOLEANRANDOMVARIABLE
												+ " and will be forced as boolean RV.");
							} catch (Throwable t) {
								t.printStackTrace();
							}
							// try boolean datatype
							domainResidentNode
									.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
							domainResidentNode
									.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
							// force node to have Absurd
							if (!domainResidentNode
									.hasPossibleValue(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity())) {
								domainResidentNode.addPossibleValueLink(
										mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
							}
							// TODO stop using type of states because this is mutable
							domainResidentNode.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
							// do not solve the possible values of this random variable anymore, because we
							// forced it to be boolean
							continue;
						}

						// extract hasPossibleValues data property
						OWLDataProperty hasPossibleValues = ontology.getOWLOntologyManager().getOWLDataFactory()
								.getOWLDataProperty(HASPOSSIBLEVALUES, prefixManager);

						for (OWLLiteral symbolicLink : this.getDataPropertyValues(randomVariableIndividual,
								hasPossibleValues, ontology)) {
							try {
								// the symbolicLink is a text representing URI (usually, a boolean, number or an
								// owl class)
								IRI linkIRI = IRI.create(this.extractName(symbolicLink));

								// extract the element actually pointed (it is either a owl class or an owl
								// literal)
								if (ontology.containsClassInSignature(linkIRI, Imports.INCLUDED)) {
									// the possible values are individuals (classes)
									OWLClass pointedObject = ontology.getOWLOntologyManager().getOWLDataFactory()
											.getOWLClass(linkIRI);
									/* case 2:object entities */
									Entity state = this.getMapLabelToObjectEntity()
											.get(this.extractName(pointedObject));
									if (state != null) {
										domainResidentNode.addPossibleValueLink(state);
										// TODO stop using type of states because this is mutable
										domainResidentNode.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
										try {
											Debug.println(this.getClass(), "Added possible class " + pointedObject);
										} catch (Exception e) {
											e.printStackTrace();
										}
									} else {
										throw new IllegalArgumentException(
												"Entity " + pointedObject + " was not found");
									}
								} else if (ontology.containsDatatypeInSignature(linkIRI, Imports.INCLUDED)) {
									// the possible values are literals (datatypes)
									OWLDatatype pointedObject = ontology.getOWLOntologyManager().getOWLDataFactory()
											.getOWLDatatype(linkIRI);
									// force node to have Absurd
									if (!domainResidentNode.hasPossibleValue(
											mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity())) {
										domainResidentNode.addPossibleValueLink(
												mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
									}
									if (pointedObject.isBoolean()) {
										// try boolean datatype
										domainResidentNode.addPossibleValueLink(
												mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
										domainResidentNode.addPossibleValueLink(
												mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
										// absurd was added previously
										// TODO stop using type of states because this is mutable
										domainResidentNode.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
									} else {
										// non-boolean datatypes are not supported yet
										System.err.println(
												"Non-boolean datatypes are not supported yet: " + pointedObject);
									}
									// TODO add support for continuous/numeric nodes
									try {
										Debug.println(this.getClass(), "Added possible datatype " + pointedObject);
									} catch (Exception e) {
										e.printStackTrace();
									}
								} else if (ontology.containsIndividualInSignature(linkIRI, Imports.INCLUDED)) {
									/*
									 * the possible values are mere individuals (this may be representing
									 * categorical states)
									 */
									OWLNamedIndividual pointedObject = ontology.getOWLOntologyManager()
											.getOWLDataFactory().getOWLNamedIndividual(linkIRI);
									CategoricalStateEntity state = mebn.getCategoricalStatesEntityContainer()
											.getCategoricalState(this.extractName(pointedObject));
									// force node to have Absurd
									if (!domainResidentNode.hasPossibleValue(
											mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity())) {
										domainResidentNode.addPossibleValueLink(
												mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
									}
									if (state != null) {
										domainResidentNode.addPossibleValueLink(state);
										domainResidentNode.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
										try {
											Debug.println(this.getClass(),
													"Added possible individual " + pointedObject);
										} catch (Exception e) {
											e.printStackTrace();
										}

									} else {
										System.err.println("Categorical entity " + pointedObject + " was not found");
									}
								} else {
									throw new RuntimeException("The possible value " + linkIRI + " in "
											+ domainResidentNode + " is unknown.");
								}

							} catch (Exception e) {
								System.err.println("There was a problem extracting possible values of "
										+ domainResidentNode + ", but we'll keep loading other values.");
								this.readingWarnings.addLostState(domainResidentNode, symbolicLink.getLiteral());
								e.printStackTrace();
								continue;// ignore and continue
							}

						} // for symbolic link
					} // for randomVariableIndividual
				} // if mExpressions.size() > 0

				/* -> hasParent */
				OWLObjectProperty hasParent = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty("hasParent", prefixManager);
				for (OWLIndividual parentIndividual : this.getObjectPropertyValues(residentNodeIndividual, hasParent,
						ontology)) {
					INode mappedParent = this.getMapLoadedNodes()
							.get(this.extractName(parentIndividual.asOWLNamedIndividual()));
					if (mappedParent != null) {
						if (mappedParent instanceof IResidentNode) {
							IResidentNode aux = (IResidentNode) mappedParent;
							Edge auxEdge = this.getMEBNFactory().createEdge(aux, domainResidentNode);
							try {
								mFragOfNode.addEdge(auxEdge);
								try {
									IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, auxEdge,
											isResidentNodeIn.getIRI());
								} catch (Exception e) {
									e.printStackTrace();
								}
							} catch (Exception e) {
								e.printStackTrace();
							}
						} else if (mappedParent instanceof InputNode) {
							InputNode aux = (InputNode) mappedParent;
							Edge auxEdge = this.getMEBNFactory().createEdge(aux, domainResidentNode);
							try {
								mFragOfNode.addEdge(auxEdge);
								try {
									IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, auxEdge,
											isResidentNodeIn.getIRI());
								} catch (Exception e) {
									e.printStackTrace();
								}
							} catch (Exception e) {
								e.printStackTrace();
							}
						} else {
							throw new IOMebnException(this.getResource().getString("DomainResidentNotExistsInMTheory")
									+ " : " + parentIndividual + ". "
									+ this.getResource().getString("GenerativeInputNodeNotExistsInMTheory") + " : "
									+ parentIndividual + ". ");
						}
					} else {
						throw new IOMebnException(this.getResource().getString("NodeNotFound"), "" + parentIndividual);
					}
					Debug.println(this.getClass(),
							"-> " + residentNodeIndividual + ": " + isResidentNodeIn + " = " + parentIndividual);
				}

				/*
				 * TODO hasProbabilityDistribution (default - for resident nodes - and
				 * non-default - for random variables)
				 */

				OWLObjectProperty hasProbDist = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(HASPROBABILITYDISTRIBUTION, prefixManager);
				OWLDataProperty hasDeclaration = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLDataProperty(HASDECLARATION, prefixManager);
				OWLDataProperty isRepresentedAs = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLDataProperty(ISREPRESENTEDAS, prefixManager);
				for (OWLIndividual element : this.getObjectPropertyValues(residentNodeIndividual, hasProbDist,
						ontology)) {
					// load the cpt content
					try {
						Collection<OWLLiteral> owlLiterals = this.getDataPropertyValues(element, hasDeclaration,
								ontology);
						String cpt = "";
						if (!owlLiterals.isEmpty()) {
							cpt = owlLiterals.iterator().next().getLiteral();
						}
						domainResidentNode.setTableFunction(cpt);
					} catch (Exception e) {
						e.printStackTrace();
					}
					// load the name of the syntax
					try {
						Collection<OWLLiteral> owlLiterals = this.getDataPropertyValues(element, isRepresentedAs,
								ontology);
						String syntax = "";
						if (!owlLiterals.isEmpty()) {
							syntax = owlLiterals.iterator().next().getLiteral();
						}
						domainResidentNode.setTableFunctionSyntax(syntax);
					} catch (Exception e) {
						e.printStackTrace();
					}

				}

				// fill return (extract name again, because the extracted name may be different
				// from the node's name)
				ret.put(this.extractName(residentNodeIndividual.asOWLNamedIndividual()), domainResidentNode);

			}
		}
		return ret;
	}

	/**
	 * This method checks if {@link #getLastOWLModel()} != null. If not null, then
	 * it will use reasoner to resolve data property values. If null, then it will
	 * return the asserted values.
	 * 
	 * @param individual
	 * @param property
	 * @param ontology
	 * @return a non null collection
	 */
	public Collection<OWLLiteral> getDataPropertyValues(OWLIndividual individual, OWLDataPropertyExpression property,
			OWLOntology ontology) {

		// this ontology has this object property and it is not anonymous

		Debug.println(getClass(),
				"Retrieving data property values of " + property + " associated with individual " + individual);

		if (isToInferDataPropertyValues()) {
			// use reasoner
			if (this.getLastOWLReasoner() != null) {
				return this.getLastOWLReasoner().getDataPropertyValues(individual.asOWLNamedIndividual(),
						property.asOWLDataProperty());
			}
		}
		// retrieve only the asserted/explicit values in the imports closure
		Stream<OWLLiteral> assertedValues = EntitySearcher.getDataPropertyValues(individual, property,
				ontology.importsClosure());
		// filter null or empty values
		return assertedValues.filter(literal -> ((literal == null || literal.getLiteral() == null) ? false
				: !literal.getLiteral().trim().isEmpty())).collect(Collectors.toSet());

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadGenerativeInputNode(org.
	 * semanticweb.owlapi.model.OWLOntology,
	 * unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, InputNode> loadGenerativeInputNode(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		Map<String, InputNode> ret = new HashMap<String, InputNode>();

		PrefixManager prefixManager = this.getDefaultPrefixManager(); // prowl2 prefix

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		OWLClass inputNodePr = factory.getOWLClass(IPROWL2ModelUser.GENERATIVEINPUT, prefixManager);
		if (!ontology.containsClassInSignature(inputNodePr.getIRI(), Imports.INCLUDED)) {
			inputNodePr = factory.getOWLClass(PROWLModelUser.GENERATIVE_INPUT, prefixManager);
		}

		if (inputNodePr != null) {

			for (Iterator<? extends OWLIndividual> iterator = getOWLIndividuals(inputNodePr, ontology)
					.filter(ind -> ind.isNamed()).iterator(); iterator.hasNext();) {
				OWLIndividual inputIndividual = iterator.next();
				// filter out anonymous
				// already filtered in stream
//				if (!inputIndividual.isNamed()) {
//					Debug.println(this.getClass(), inputIndividual + " ignored because it is anonymous.");
//					continue;	// ignore anonymous
//				}
				try {
					Debug.println(this.getClass(), "  - Input Node to be loaded: " + inputIndividual);
				} catch (Throwable t) {
					t.printStackTrace();
				}

				String inputIndividualName = this.extractName(inputIndividual.asOWLNamedIndividual());

				// get node from cache
				INode loadedNode = this.getMapLoadedNodes().get(inputIndividualName);
				if (loadedNode == null) {
					throw new IOMebnException(this.getResource().getString("GenerativeInputNodeNotExistsInMTheory"),
							"Input = " + inputIndividual);
				}
				InputNode generativeInputNode = (InputNode) loadedNode;

				// add comment
				generativeInputNode.setDescription(this.getComment(ontology, inputIndividual));

				// add secondary label
				generativeInputNode.setAlternativeLabel(this.getLabel(ontology, inputIndividual));

				// extract MExpression
				OWLIndividual mExpressionIndividual = null;
				try {
					mExpressionIndividual = this
							.getObjectPropertyValues(inputIndividual,
									factory.getOWLObjectProperty(HASMEXPRESSION, prefixManager), ontology)
							.iterator().next();
				} catch (NullPointerException e) {
					throw new IllegalArgumentException("Could not find an MExpression for " + inputIndividual, e);
				}
				if (mExpressionIndividual == null) {
					throw new IllegalArgumentException("Could not find an MExpression for " + inputIndividual);
				}

				/* -> typeOfMExpression */

				Collection<OWLIndividual> auxCollection = this.getObjectPropertyValues(mExpressionIndividual,
						factory.getOWLObjectProperty(TYPEOFMEXPRESSION, prefixManager), ontology);

				if (!auxCollection.isEmpty()) {
					// get resident node
					OWLIndividual rvIndividual = auxCollection.iterator().next();// use only the 1st one

					// check if RV is pointing to a random variable (it may be pointing to severals,
					// but let's just use the 1st)
					if (this.getRandomVariableIndividualToResidentNodeSetCache().containsKey(rvIndividual)) {
						try {
							// the 1st node without namespace, or just the 1st one we found in the mapping
							IResidentNode domainResidentNode = this.getRandomVariableIndividualToResidentNodeSetCache()
									.get(rvIndividual).iterator().next().getMainEquivalentNode();
							generativeInputNode.setInputInstanceOf(domainResidentNode.asResidentNode());
						} catch (Exception e) {
							e.printStackTrace();
						}
						try {
							Debug.println(this.getClass(),
									"   - type of " + generativeInputNode + " is " + rvIndividual);
						} catch (Throwable t) {
							t.printStackTrace();
						}
					} else {
						String rvName = this.extractName(rvIndividual.asOWLNamedIndividual());
						if (this.getMapBuiltInRV().containsKey(rvName)) {
							BuiltInRV builtInRV = this.getMapBuiltInRV().get(rvName);
							generativeInputNode.setInputInstanceOf(builtInRV);
							try {
								Debug.println(this.getClass(), "   - isInputInstanceOf " + builtInRV.getName());
							} catch (Throwable t) {
								t.printStackTrace();
							}
						}
					}
				}

				/* mExpressionIndividual -> hasArgument */
				for (OWLIndividual argumentIndividual : this.getObjectPropertyValues(mExpressionIndividual,
						factory.getOWLObjectProperty(HASARGUMENT, prefixManager), ontology)) {
					if (!argumentIndividual.isNamed()) {
						continue; // ignore anonymous individuals
					}
					String argumentName = this.extractName(argumentIndividual.asOWLNamedIndividual());
					Argument argument = this.getMEBNFactory().createArgument(argumentName, generativeInputNode);
					generativeInputNode.addArgument(argument);
					this.getMapArgument().put(argumentName, argument);
					Debug.println(this.getClass(), "-> " + inputIndividual + " -> " + mExpressionIndividual + ": "
							+ HASARGUMENT + " = " + argumentIndividual);

					try {
						IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, argument,
								argumentIndividual.asOWLNamedIndividual().getIRI());
					} catch (Exception e) {
						e.printStackTrace();
					}
				}

//				/* -> isInnerTermOf */
//				objectProperty = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectProperty("isInnerTermOf", prefixManager); 			
//				for (OWLIndividual individualTwo : this.getObjectPropertyValues(inputIndividual,objectProperty, ontology) ){
//					String individualTwoName = this.extractName(ontology, individualTwo.asOWLNamedIndividual());
//					
//					INode multiEntityNode = this.getMapLoadedNodes().get(individualTwoName);
//					if (multiEntityNode instanceof MultiEntityNode) {
//						generativeInputNode.addInnerTermFromList((MultiEntityNode)multiEntityNode); 
//						((MultiEntityNode)multiEntityNode).addInnerTermOfList(generativeInputNode); 
//						Debug.println(this.getClass(), "-> " + inputIndividual + ": " + objectProperty + " = " + individualTwo);			
//					} else {
//						Debug.println(this.getClass(), individualTwo + " is not an multi entity node expected by " + objectProperty);
//					}
//				}	

				ret.put(inputIndividualName, generativeInputNode); // fill return
			}
		}
		return ret;
	}

	/**
	 * This method loads the definesUncertaintyOf and MappingArguments (isSubjectIn
	 * and isObjectIn). It requires that the arguments of resident nodes were filled
	 * previously.
	 * 
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadLinkFromResidentNodeToOWLProperty(unbbayes.prs.mebn.ResidentNode,
	 *      org.semanticweb.owlapi.model.OWLObject,
	 *      org.semanticweb.owlapi.model.OWLOntology)
	 * @see #loadSimpleArgRelationship(OWLOntology, MultiEntityBayesianNetwork)
	 */
	protected void loadLinkFromResidentNodeToOWLProperty(IResidentNode domainResidentNode, OWLObject owlObject,
			OWLOntology ontology) {
		if (ontology == null || owlObject == null) {
			System.err.println("Warning: attempted to load \"definesUncertaintyOf\" from object " + owlObject
					+ " in ontology " + ontology);
			return;
		}
		// ignore if owlObject is not a named individual
		if (!(owlObject instanceof OWLIndividual) || !((OWLIndividual) owlObject).isNamed()) {
			System.err.println(owlObject + " != OWLNamedIndividual");
			return;
		}

		if (domainResidentNode == null) {
			Debug.println(getClass(),
					"Attempted to load link from resident node to OWL property for a null resident node. Ignoring...");
			return;
		}

		// extract MEBN
		MultiEntityBayesianNetwork mebn = null;
		try {
			mebn = domainResidentNode.getMFrag().getMultiEntityBayesianNetwork();
		} catch (Exception e) {
			throw new IllegalArgumentException("Could not obtain MEBN node from resident node", e);
		}
		if (mebn == null) {
			throw new IllegalArgumentException("Invalid resident node: MultiEntityBayesianNetwork == null");
		}

		// extract default prefix (PR-OWL2)
		PrefixManager prefixManager = this.getDefaultPrefixManager();

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// extract MExpression property
		OWLObjectProperty hasMExpression = factory.getOWLObjectProperty(HASMEXPRESSION, prefixManager);

		// extract MExpression
		for (OWLIndividual mExpression : this.getObjectPropertyValues(
				((OWLIndividual) owlObject).asOWLNamedIndividual(), hasMExpression, ontology)) {
			// extract the object property for type of MExpression
			OWLObjectProperty typeOfMExpression = factory.getOWLObjectProperty(TYPEOFMEXPRESSION, prefixManager);

			// extract the type of the MExpression (this should be a random variable)
			for (OWLIndividual randomVariable : this.getObjectPropertyValues(mExpression, typeOfMExpression,
					ontology)) {
				// TODO maybe we should check if this is really a randomVariable...

				// extract definesUncertaintyOfIRI property
				OWLDataProperty definesUncertaintyOf = factory.getOWLDataProperty(DEFINESUNCERTAINTYOF, prefixManager);

				// extract value from inferred values
				Collection<OWLLiteral> values = this.getDataPropertyValues(randomVariable, definesUncertaintyOf,
						ontology);
				OWLLiteral value = null;
				if (values != null && !values.isEmpty()) {
					// use only the first value
					value = values.iterator().next();
				}

				// add value to mebn
				if (value != null) {
					// extract IRI
					String iriString = value.getLiteral();
					if (iriString != null && (iriString.trim().length() > 0)) {
						IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(mebn,
								domainResidentNode.asResidentNode(), IRI.create(iriString));
					}
				}

				// extract MappingArguments of RV, so that we can map them to ResidentNode's
				// arguments by using IRIAwareMultiEntityBayesianNetwork
				for (OWLIndividual arg : this.getObjectPropertyValues(randomVariable,
						factory.getOWLObjectProperty(HASARGUMENT, prefixManager), ontology)) {

					// the arguments of resident nodes and random variables are synchronized by
					// argument number (i.e. the order of arguments).
					int argNumber = -1; // this variable will store the argumentNumber of arg

					// extract argNumber from arg
					Collection<OWLLiteral> argNumberLiterals = this.getDataPropertyValues(arg,
							factory.getOWLDataProperty(HASARGUMENTNUMBER, prefixManager), ontology);
					if (argNumberLiterals != null && !argNumberLiterals.isEmpty()) {
						try {
							// use only the 1st argument number (PR-OWL2 definition should not allow more
							// than 1 argument number)
							argNumber = Integer.parseInt(argNumberLiterals.iterator().next().getLiteral());
						} catch (NumberFormatException e) {
							try {
								Debug.println(this.getClass(), e.getMessage() + ". The argument number of " + arg
										+ " could not be converted to an integer.", e);
								// keep trying other arguments...
							} catch (Throwable t) {
								t.printStackTrace();
							}
						}
					}

					// check argNumber consistency
					if (argNumber < 1) { // argNumber should start from 1
						try {
							Debug.println(this.getClass(), "The argument " + arg + " of " + randomVariable
									+ " has an invalid argument number " + argNumber);
						} catch (Throwable t) {
							t.printStackTrace();
						}
						continue; // keep trying other arguments
					}

					// extract argument (from resident node) by argNumber
					Argument residentNodeArgument = domainResidentNode.asResidentNode().getArgumentNumber(argNumber);
					if (residentNodeArgument == null) {
						try {
							Debug.println(this.getClass(),
									"INCONSISTENT!!! " + domainResidentNode + " has no argument in position "
											+ argNumber + ", but its associated RV " + randomVariable + " has " + arg
											+ " in such position. But we'll keep searching other arguments...");
						} catch (Throwable t) {
							t.printStackTrace();
						}
						continue; // ignore and try other arguments
					}

					// We are not interested in whether arg is a MappingArgument or not.
					// Instead, if it has either isSubjectIn or isObjectIn, there is a mapping from
					// an argument to an owl:property

					// extract symbolic links of isSubjectIn
					Collection<OWLLiteral> symbolicLinks = this.getDataPropertyValues(arg,
							factory.getOWLDataProperty(ISSUBJECTIN, prefixManager), ontology);
					if (symbolicLinks != null) {
						for (OWLLiteral link : symbolicLinks) {
							// extract IRI
							String iriString = link.getLiteral();
							if (iriString != null && (iriString.trim().length() > 0)) {
								IRIAwareMultiEntityBayesianNetwork.addSubjectToMEBN(mebn, residentNodeArgument,
										IRI.create(iriString));
							}
						}
					}

					// extract symbolic links of isObjectIn
					symbolicLinks = this.getDataPropertyValues(arg,
							factory.getOWLDataProperty(ISOBJECTIN, prefixManager), ontology);
					if (symbolicLinks != null) {
						for (OWLLiteral link : symbolicLinks) {
							// extract IRI
							String iriString = link.getLiteral();
							if (iriString != null && (iriString.trim().length() > 0)) {
								IRIAwareMultiEntityBayesianNetwork.addObjectToMEBN(mebn, residentNodeArgument,
										IRI.create(iriString));
							}
						}
					}

				}

			} // for randomVariable

		} // for MExpression

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadOrdinaryVariable(org.
	 * semanticweb.owlapi.model.OWLOntology,
	 * unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, OrdinaryVariable> loadOrdinaryVariable(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		PrefixManager prefixManager = this.getDefaultPrefixManager();

		Map<String, OrdinaryVariable> ret = new HashMap<String, OrdinaryVariable>();

		OWLClass owlClassOrdinaryVariable = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.ORDINARYVARIABLE, prefixManager);
		if (!ontology.containsClassInSignature(owlClassOrdinaryVariable.getIRI(), Imports.INCLUDED)) {
			// use the old definition
			owlClassOrdinaryVariable = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLClass(PROWLModelUser.ORDINARY_VARIABLE, prefixManager);
		}

		if (owlClassOrdinaryVariable != null) {

			for (Iterator<? extends OWLIndividual> iterator = getOWLIndividuals(owlClassOrdinaryVariable, ontology)
					.filter(ind -> ind.isNamed()).iterator(); iterator.hasNext();) {

				OWLIndividual ordinaryVariableIndividual = iterator.next();
				String ordinaryVariableName = this.extractName(ordinaryVariableIndividual.asOWLNamedIndividual());

				INode loadedNode = this.getMapLoadedNodes().get(ordinaryVariableName);
				if (loadedNode == null || !(loadedNode instanceof OrdinaryVariable)) {
					throw new IOMebnException(this.getResource().getString("OVariableNotExistsInMTheory"),
							"Ovariable = " + ordinaryVariableIndividual);
				}
				OrdinaryVariable oVariable = (OrdinaryVariable) loadedNode;

				Debug.println(this.getClass(), "Ordinary Variable loaded: " + ordinaryVariableIndividual);

				oVariable.setDescription(this.getComment(ontology, ordinaryVariableIndividual));
				oVariable.setAlternativeLabel(this.getLabel(ontology, ordinaryVariableIndividual));

				/*
				 * -> isOrdinaryVariableIn (it was commented because it was only performing
				 * consistency check (which is already done by reasoner))
				 */
//				OWLObjectProperty isOrdinaryVariableIn = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectProperty("isOrdinaryVariableIn", prefixManager); 			
//				Collection<OWLIndividual> mFragIndividuals = this.getObjectPropertyValues(ordinaryVariableIndividual,isOrdinaryVariableIn, ontology);
//				if (mFragIndividuals != null && !mFragIndividuals.isEmpty()) {
//					// there should be only 1 home MFrag for an ordinary variable. Let's just use the first one
//					OWLIndividual mFragIndividual = mFragIndividuals.iterator().next();
//					MFrag domainMFrag = this.getMapNameToMFrag().get(this.extractName(ontology, mFragIndividual.asOWLNamedIndividual())); 
//					if(domainMFrag != oVariable.getMFrag()){
//						throw new IOMebnException(this.getResource().getString("isOVariableInError"),  "Ordinary variable = " + ordinaryVariableIndividual); 
//					}
//					Debug.println(this.getClass(), "-> " + ordinaryVariableIndividual + ": " + isOrdinaryVariableIn + " = " + mFragIndividual);			
//				}

				/* -> isSubstitutedBy */

				OWLDataProperty isSubstitutedBy = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLDataProperty(this.getIsSubsByObjectPropertyName(), prefixManager);
				Collection<OWLLiteral> ordinaryVariableTypeLiteral = this
						.getDataPropertyValues(ordinaryVariableIndividual, isSubstitutedBy, ontology);
				if (ordinaryVariableTypeLiteral != null && !ordinaryVariableTypeLiteral.isEmpty()) {
					// an OV should have only 1 type

					// the value of isSubstitutedBy is a text representing URI (usually, a boolean
					// or an owl class)
					IRI linkIRI = IRI.create(this.extractName(ordinaryVariableTypeLiteral.iterator().next()));

					// extract the element actually pointed (it is either a owl class or an owl
					// literal)
					if (ontology.containsClassInSignature(linkIRI, Imports.INCLUDED)) {
						// the ov can be substituted by individuals of OWL classes
						OWLClass pointedObject = ontology.getOWLOntologyManager().getOWLDataFactory()
								.getOWLClass(linkIRI);
						Type type = mebn.getTypeContainer().getType(this.extractName(pointedObject) + "_label");
						if (type == null) {
							// maybe it does not use suffix "_label"
							type = mebn.getTypeContainer().getType(this.extractName(pointedObject));
						}
						if (type != null) {
							oVariable.setValueType(type);
							oVariable.updateLabel();
						} else {
							// the pr-owl file is erroneous
							throw new IOMebnException(this.getResource().getString("isOVariableInError"),
									ordinaryVariableIndividual + " -> " + isSubstitutedBy + " = " + linkIRI);
						}
					} else if (ontology.containsDatatypeInSignature(linkIRI, Imports.INCLUDED)) {
						// the ov can be substituted by literals (usually, boolean)
						OWLDatatype pointedObject = ontology.getOWLOntologyManager().getOWLDataFactory()
								.getOWLDatatype(linkIRI);
						if (pointedObject.isBoolean()) {
							Type type = mebn.getTypeContainer().getType(this.extractName(pointedObject));
							if (type != null) {
								oVariable.setValueType(type);
								oVariable.updateLabel();
							} else {
								// the pr-owl file is erroneous
								throw new IOMebnException(this.getResource().getString("isOVariableInError"),
										ordinaryVariableIndividual + " -> " + isSubstitutedBy + " = " + linkIRI);
							}
						} else {
							throw new IOMebnException(this.getResource().getString("isOVariableInError"),
									ordinaryVariableIndividual + " -> " + isSubstitutedBy + " = " + linkIRI);
						}
					}

				}

				/* isRepBySkolen don't checked */
				ret.put(ordinaryVariableName, oVariable);
			}
		}
		return ret;
	}

	/**
	 * This method loads OrdinaryVariableArgument
	 * 
	 * @see IPROWL2ModelUser#ORDINARYVARIABLEARGUMENT
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadSimpleArgRelationship(org.semanticweb.owlapi.model.OWLOntology,
	 *      unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, Argument> loadSimpleArgRelationship(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		PrefixManager prefixManager = this.getDefaultPrefixManager();

		Map<String, Argument> ret = new HashMap<String, Argument>();

		// these are the "simple" arguments (those not representing complex FOL
		// expressions) supported by this I/O
		OWLClass owlClassOrdinaryVariableArgument = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.ORDINARYVARIABLEARGUMENT, prefixManager);
		OWLClass owlClassConstantArgument = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.CONSTANTARGUMENT, prefixManager);

		// extract individuals of the simple arguments
		Stream<? extends OWLIndividual> simpleArgumentIndividuals = Stream
				.concat(getOWLIndividuals(owlClassOrdinaryVariableArgument, ontology),
						getOWLIndividuals(owlClassConstantArgument, ontology))
				.filter(ind -> ind.isNamed()); // ignore anonymous

		// iterate on these individuals
		for (Iterator<? extends OWLIndividual> iterator = simpleArgumentIndividuals.iterator(); iterator.hasNext();) {
			OWLIndividual simpleArgumentIndividual = iterator.next();

			String simpleArgumentName = this.extractName(simpleArgumentIndividual.asOWLNamedIndividual());

			// mapArgument was previously initialized by some methods that load nodes (like
			// loadDomainResidentNode)
			Argument argument = this.getMapArgument().get(simpleArgumentName);
			if (argument == null) {
				// there may be unknown arguments (e.g. arguments of finding nodes or arguments
				// of random variables that has no correspondent Resident Node)
				System.err.println(
						this.getResource().getString("ArgumentNotFound") + ". Argument = " + simpleArgumentIndividual);
				continue;
			}
			Debug.println(this.getClass(), "SimpleArgRelationship loaded: " + simpleArgumentIndividual);

			/* -> typeOfArgument */
			OWLObjectProperty contentOfArgument = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLObjectProperty(TYPEOFARGUMENT, prefixManager);
			Collection<OWLIndividual> instances = this.getObjectPropertyValues(simpleArgumentIndividual,
					contentOfArgument, ontology);
			if (!instances.isEmpty()) {
				// assume there is only 1 type
				OWLIndividual contentOfArgumentIndividual = instances.iterator().next();
				if (!contentOfArgumentIndividual.isNamed()) {
					Debug.println(this.getClass(), "Ignoring anonymous individual " + contentOfArgumentIndividual);
				} else {
					String contentName = this.extractName(contentOfArgumentIndividual.asOWLNamedIndividual());
					// extract the ordinary variable (getmapFilledOrdinaryVariables was filled
					// previously in loadOrdinaryVariable)
					OrdinaryVariable oVariable = this.getMapFilledOrdinaryVariables().get(contentName);
					if (oVariable != null) {
						// this simple argument is indeed an ordinary variable
						try {
							argument.setOVariable(oVariable);
							argument.setType(Argument.ORDINARY_VARIABLE);
						} catch (Exception e) {
							throw new IOMebnException(this.getResource().getString("ArgumentTermInError"),
									"Ordinary Variable = " + contentOfArgumentIndividual);
						}
						Debug.println(this.getClass(), "-> " + simpleArgumentIndividual + ": " + contentOfArgument
								+ " = " + contentOfArgumentIndividual);
					} else {
						// this simple argument is a constant
						// it can be either an instance of object entity, categorical entity, or boolean
						// entity
						// try instance of object entity
						Entity constantValue = this.getMapLoadedObjectEntityIndividuals().get(contentName);
						if (constantValue == null) {
							// try instance of categorical entity
							constantValue = this.getMapCategoricalStates().get(contentName);
							argument.setType(Argument.CATEGORICAL_STATE);
						} else {
							argument.setType(Argument.OBJECT_ENTITY_INSTANCE_STATE);
						}
//						if (constantValue == null) {
//							// try boolean entity
//							constantValue = mebn.getBooleanStatesEntityContainer().getBooleanStateEntityByName(contentName);
//							argument.setType(Argument.BOOLEAN_STATE);
//						}
						if (constantValue != null) {
							argument.setEntityTerm(constantValue);
						}
					}

				}
			}

			/* -> hasArgumentNumber */

			OWLDataProperty hasArgNumber = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLDataProperty("hasArgumentNumber", prefixManager);
			Collection<OWLLiteral> owlLiterals = this.getDataPropertyValues(simpleArgumentIndividual, hasArgNumber,
					ontology);
			try {
				// assume there is only 1 value
				argument.setArgNumber(Integer.parseInt(owlLiterals.iterator().next().getLiteral()));
			} catch (Exception e) {
				// hasArgNumber was null or a non-integer. This is an error, but lets try going
				// on....
				Debug.println(this.getClass(), simpleArgumentIndividual + " - " + hasArgNumber + " = ERROR");
				e.printStackTrace();
			}

			/* -> isArgumentOf (ignored) */

			ret.put(simpleArgumentName, argument);
		}
		return ret;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadContextNode(org.
	 * semanticweb.owlapi.model.OWLOntology,
	 * unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, ContextNode> loadContextNode(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		PrefixManager prefixManager = this.getDefaultPrefixManager();

		Map<String, ContextNode> ret = new HashMap<String, ContextNode>();

		OWLClass owlClassContextNode = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.CONTEXTNODE, prefixManager);
		if (!ontology.containsClassInSignature(owlClassContextNode.getIRI(), Imports.INCLUDED)) {
			// use old definition
			owlClassContextNode = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLClass(PROWLModelUser.CONTEXT_NODE, prefixManager);
		}

		if (owlClassContextNode != null) {
			for (Iterator<? extends OWLIndividual> iterator = getOWLIndividuals(owlClassContextNode, ontology)
					.iterator(); iterator.hasNext();) {
				OWLIndividual contextNodeIndividual = iterator.next();

				// find context node (which is already loaded) in loadDomainMFragContents
				ContextNode contextNode = null;
				if (this.getMapLoadedNodes() != null) {
					INode mappedNode = this.getMapLoadedNodes()
							.get(this.extractName(contextNodeIndividual.asOWLNamedIndividual()));
					if (mappedNode == null || !(mappedNode instanceof ContextNode)) {
						throw new IOMebnException(this.getResource().getString("ContextNodeNotExistsInMTheory"),
								"Context = " + contextNodeIndividual);
					}
					contextNode = (ContextNode) mappedNode;
				}

				Debug.println(this.getClass(), "Context Node loaded: " + contextNodeIndividual);

				if (contextNode == null) {
					throw new IOMebnException(this.getResource().getString("ContextNodeNotExistsInMTheory"));
				}

				// add comment
				contextNode.setDescription(this.getComment(ontology, contextNodeIndividual));

				// add secondary label
				contextNode.setAlternativeLabel(this.getLabel(ontology, contextNodeIndividual));

				// load MExpression -> hasMExpression
				OWLObjectProperty hasMExpression = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(HASMEXPRESSION, prefixManager);

				// extract MExpressions
				Collection<OWLIndividual> mExpressions = this.getObjectPropertyValues(contextNodeIndividual,
						hasMExpression, ontology);

				// nodes are supposed to have at least 1 MExpression (there are axioms forcing
				// exactly 1 MExpression per node)
				if (mExpressions == null || mExpressions.isEmpty()) {
					try {
						System.err.println(
								this.getResource().getString("ArgumentNotFound") + " : " + contextNodeIndividual);
					} catch (Throwable t) {
						t.printStackTrace();
					}
					// let this context node to be empty and keep loading other nodes.
					continue;
				}

				OWLIndividual mExpressionIndividual = mExpressions.iterator().next();

				/* mExpression -> hasArgument */
				OWLObjectProperty hasArgument = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(HASARGUMENT, prefixManager);
				for (OWLIndividual argumentIndividual : this.getObjectPropertyValues(mExpressionIndividual, hasArgument,
						ontology)) {
					Argument argument = this.getMEBNFactory()
							.createArgument(this.extractName(argumentIndividual.asOWLNamedIndividual()), contextNode);
					contextNode.addArgument(argument);
					this.getMapArgument().put(this.extractName(argumentIndividual.asOWLNamedIndividual()), argument);
					try {
						Debug.println(this.getClass(),
								"-> " + contextNodeIndividual + ": " + hasArgument + " = " + argumentIndividual);
					} catch (Throwable t) {
						t.printStackTrace();
					}

					try {
						IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, argument,
								argumentIndividual.asOWLNamedIndividual().getIRI());
					} catch (Exception e) {
						e.printStackTrace();
					}

				}

				/* mExpression -> typeOfMExpression */

				OWLObjectProperty typeOfMExpression = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty("typeOfMExpression", prefixManager);
				Collection<OWLIndividual> randomVariables = this.getObjectPropertyValues(mExpressionIndividual,
						typeOfMExpression, ontology);
				if (!randomVariables.isEmpty()) {
					// mExpression is supposed to have only 1 type (RandomVariable)
					OWLIndividual randomVariableIndividual = randomVariables.iterator().next();
					String rvName = this.extractName(randomVariableIndividual.asOWLNamedIndividual());
					if (this.getMapBuiltInRV().containsKey(rvName)) {
						this.getMapIsContextInstanceOf().put(contextNode,
								new ContextInstanceWrapper(this.getMapBuiltInRV().get(rvName)));
					} else {
						// RV is not built in. Find node related to it.
						Collection<IResidentNode> nodesPointingToRV = this
								.getRandomVariableIndividualToResidentNodeSetCache().get(randomVariableIndividual);
						if (nodesPointingToRV == null || nodesPointingToRV.isEmpty()) {
							// MExpression may be pointing directly to a node instead of RV. This is not a
							// valid PR-OWL2 ontology, but let's add backward compatibility to PR-OWL1
							// ontologies.
							INode auxNode = this.getMapLoadedNodes().get(rvName);
							try {
								Debug.println(this.getClass(),
										rvName + " may be a node instead of a RV. Found " + auxNode);
							} catch (Throwable t) {
								t.printStackTrace();
							}
							if (auxNode != null && (auxNode instanceof IResidentNode)) {
								this.getMapIsContextInstanceOf().put(contextNode,
										new ContextInstanceWrapper((IResidentNode) auxNode));
							} else {
								try {
									Debug.println(this.getClass(), rvName + " was not found at all...");
								} catch (Throwable t) {
									t.printStackTrace();
								}
							}
						} else {
							// use the first one, or the one without namespace
							IResidentNode auxNode = nodesPointingToRV.iterator().next().getMainEquivalentNode();
							if (auxNode != null) {
								this.getMapIsContextInstanceOf().put(contextNode,
										new ContextInstanceWrapper(auxNode.getMainEquivalentNode()));
							} else {
								try {
									Debug.println(this.getClass(), rvName + " was not found at all...");
								} catch (Throwable t) {
									t.printStackTrace();
								}
							}
						}
					}

				}

				ret.put(this.extractName(contextNodeIndividual.asOWLNamedIndividual()), contextNode);

			}
		}

		return ret;
	}

	/**
	 * This method was extended so that it loads MExpressionArguments as well.
	 * 
	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#loadArgRelationship(org.semanticweb.owlapi.model.OWLOntology,
	 *      unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	protected Map<String, Argument> loadArgRelationship(OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws IOMebnException {

		PrefixManager prefixManager = this.getDefaultPrefixManager();

		Map<String, Argument> ret = new HashMap<String, Argument>();

		// TODO extract other types of arguments (e.g. MappingArgument and
		// ExemplarArgument)

		OWLClass owlClassMExpressionArgument = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.MEXPRESSIONARGUMENT, prefixManager);

		for (Iterator<? extends OWLIndividual> iterator = getOWLIndividuals(owlClassMExpressionArgument, ontology)
				.filter(ind -> ind.isNamed()).iterator(); iterator.hasNext();) {
			OWLIndividual mExpressionArgumentIndividual = iterator.next();

			// extract 1st level arguments (arguments directly connected to a node) by name
			String argumentName = this.extractName(mExpressionArgumentIndividual.asOWLNamedIndividual());

			Argument argument = this.getMapArgument().get(argumentName);
			if (argument == null) {
				// if an argument is not in getMapArgument, it means that it was not loaded
				// previously.
				// Since we assume all arguments related to nodes were loaded,
				// this is not an argument directly related to an existing node.
				try {
					Debug.println(this.getClass(), this.getResource().getString("ArgumentNotFound") + " Argument = "
							+ mExpressionArgumentIndividual);
				} catch (Throwable t) {
					t.printStackTrace();
				}
				continue;
			}

			// by now, this is a 1st level argument (it is directly referencing a node)

			try {
				Debug.println(this.getClass(), "-> MExpressionArgument loaded: " + mExpressionArgumentIndividual);
			} catch (Throwable t) {
				t.printStackTrace();
			}

			/* -> typeOfArgument */
			OWLObjectProperty typeOfArgument = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLObjectProperty(TYPEOFARGUMENT, prefixManager);

			Collection<OWLIndividual> typesOfArgument = this.getObjectPropertyValues(mExpressionArgumentIndividual,
					typeOfArgument, ontology);
			if (typesOfArgument.isEmpty()) {
				// this is an erroneous state, but let's keep going on.
				try {
					Debug.println(this.getClass(), mExpressionArgumentIndividual + " - " + typeOfArgument + " = null");
				} catch (Throwable t) {
					t.printStackTrace();
				}
			} else {
				// arguments are supposed to have only 1 type and it is unfortunately a
				// owl:Thing
				OWLIndividual typeOf1stLevelArgument = typesOfArgument.iterator().next();
				if (!typeOf1stLevelArgument.isNamed()) {
					try {
						Debug.println(this.getClass(), "Ignoring anonymous individual " + typeOf1stLevelArgument);
					} catch (Throwable t) {
						t.printStackTrace();
					}
				} else {
					try {
						this.getRecursivelyAddedArgumentsOfMExpression().putAll(
								this.fillTypeOfArgumentRecursivelly(typeOf1stLevelArgument, argument, ontology, mebn));
					} catch (ArgumentOVariableAlreadySetException e) {
						// Perform Exception translation in order to match signature
						throw new IllegalArgumentException(TYPEOFARGUMENT + " = " + typeOf1stLevelArgument, e);
					} catch (ArgumentNodeAlreadySetException e) {
						// Perform Exception translation in order to match signature
						throw new IllegalArgumentException(TYPEOFARGUMENT + " = " + typeOf1stLevelArgument, e);
					}
				}
			}

			/* has Arg Number */
			OWLDataProperty hasArgNumber = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLDataProperty(HASARGUMENTNUMBER, prefixManager);
			Collection<OWLLiteral> literals = this.getDataPropertyValues(mExpressionArgumentIndividual, hasArgNumber,
					ontology);
			try {
				argument.setArgNumber(Integer.parseInt(literals.iterator().next().getLiteral()));
			} catch (Exception e) {
				// the argnumber was empty or invalid... This is an error, but lets try going
				// on...
				e.printStackTrace();
			}

			ret.put(argumentName, argument);
		}
		return ret;
	}

	/**
	 * This method handles arguments that loads MExpressions of arguments
	 * recursively. This method differs from
	 * {@link #loadArgRelationship(OWLOntology, MultiEntityBayesianNetwork)} because
	 * it creates instances of nodes and arguments instead of reusing them, and
	 * because it uses MExpressions which are not related to random variables or
	 * nodes directly.
	 * 
	 * @param typeOfArgument : this is the type of argument, which may be an
	 *                       MExpression, Constant, OrdinaryVariable, RandomVariable
	 *                       or an Exemplar.
	 * @param argument       : argument where typeOfArgument belongs
	 * @param ontology
	 * @param mebn
	 * @return
	 * @throws ArgumentOVariableAlreadySetException = when there are duplicate
	 *                                              arguments
	 * @throws ArgumentNodeAlreadySetException      = when argument is a duplicate
	 *                                              ordinary variable
	 */
	protected Map<String, Argument> fillTypeOfArgumentRecursivelly(OWLIndividual typeOfArgument, Argument argument,
			OWLOntology ontology, MultiEntityBayesianNetwork mebn)
			throws ArgumentOVariableAlreadySetException, ArgumentNodeAlreadySetException {

		Map<String, Argument> ret = new HashMap<String, Argument>();

		// use PR-OWL 2 prefix to extract object properties and classes
		PrefixManager prefixManager = this.getDefaultPrefixManager();

		String nameOfTypeOfArgument = this.extractName(typeOfArgument.asOWLNamedIndividual());

		/*
		 * Arguments may be - MExpression - Constants : it is not checked in this
		 * version - OrdinaryVariable - RandomVariable : it is not checked in this
		 * version - Exemplar : it is not checked in this version
		 */

		// check if this is an ordinary variable
		OrdinaryVariable oVariable = this.getMapFilledOrdinaryVariables().get(nameOfTypeOfArgument);
		if (oVariable != null) {
			argument.setOVariable(oVariable);
			argument.setType(Argument.ORDINARY_VARIABLE);
			ret.put(nameOfTypeOfArgument, argument);
		} else {
			// check if this is an MExpression
			Boolean isMExpression = null;
			if (this.getLastOWLReasoner() != null) {
				isMExpression = getOWLTypes(typeOfArgument, ontology, false).anyMatch(ontology.getOWLOntologyManager()
						.getOWLDataFactory().getOWLClass(IPROWL2ModelUser.MEXPRESSION, prefixManager)::equals);
			} else {
				throw new UnsupportedOperationException("OWL DL reasoner is required");
//				isMExpression = typeOfArgument.getTypes(ontology.getOWLOntologyManager().getOntologies()).contains(
//						ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(IPROWL2ModelUser.MEXPRESSION, prefixManager));
			}
			if (isMExpression) {
				// this is an MExpression. Create arguments recursively
				// assure this is an argument for a context node
				if (argument.getMultiEntityNode() != null && (argument.getMultiEntityNode() instanceof ContextNode)) {

					// extract typeOfMExpression so that we can use it to fill inner node/argument
					// (i.e. the argumentTerm of argument)
					OWLObjectProperty typeOfMExpression = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLObjectProperty(TYPEOFMEXPRESSION, prefixManager);

					// extract the type of mexpression
					Collection<OWLIndividual> typeOfMExpressionIndividuals = this
							.getObjectPropertyValues(typeOfArgument, typeOfMExpression, ontology);

					// we assume mexpression to have only 1 type
					if (!typeOfMExpressionIndividuals.isEmpty()) {

						// extract individual and its name
						OWLIndividual typeOfMExpressionIndividual = typeOfMExpressionIndividuals.iterator().next();
						String nameOfType = this.extractName(typeOfMExpressionIndividual);

						// instantiate inner context node
						ContextNode innerNode = this.getMEBNFactory().createContextNode(
								"CX_" + ((int) (Math.random() * 10000))
										+ this.extractName(typeOfArgument.asOWLNamedIndividual()),
								argument.getMultiEntityNode().getMFrag());

						// the type of mexpression may be a RandomVariable (resident node) or a
						// LogicalOperator (BuiltInRV)
						// TODO check by type instead of name
						BuiltInRV builtInRV = this.getMapBuiltInRV().get(nameOfType);
						if (builtInRV != null) {
							// the argument is a built in RV

							// set the content of inner node in a map, so that it can be updated in
							// buildFormulaTrees
							this.getMapIsContextInstanceOf().put(innerNode, new ContextInstanceWrapper(builtInRV));

							argument.setArgumentTerm(innerNode);
							argument.setType(Argument.CONTEXT_NODE);

						} else {
							// the typeOfMExpressionIndividual is a RandomVariable (usually connected to a
							// resident node)

							// extract the resident node from a random variable (assumed to be only 1)
							// TODO implement polymorphism (stop assuming that there is only 1 resident node
							// for a random variable)
							// use the first resident node
							Optional<? extends OWLIndividual> residentNodeIndividual = this
									.getResidentNodeIndividualsFromRandomVariable(nameOfType, ontology, 1)
									.filter(ind -> ind != null && ind.isNamed()).findAny();
							if (residentNodeIndividual.isPresent()) {
								INode auxNode = this.getMapLoadedNodes()
										.get(this.extractName(residentNodeIndividual.get()));
								if (auxNode != null && (auxNode instanceof IResidentNode)) {
									this.getMapIsContextInstanceOf().put(innerNode,
											new ContextInstanceWrapper((IResidentNode) auxNode));
									argument.setArgumentTerm(innerNode);
									argument.setType(Argument.RESIDENT_NODE);
								}
							}

						}

						// solve arguments recursively
						/* mExpression -> hasArgument */
						OWLObjectProperty hasArgument = ontology.getOWLOntologyManager().getOWLDataFactory()
								.getOWLObjectProperty(HASARGUMENT, prefixManager);
						for (OWLIndividual argumentIndividual : this.getObjectPropertyValues(typeOfArgument,
								hasArgument, ontology)) {
							Argument innerArgument = this.getMEBNFactory().createArgument(
									this.extractName(argumentIndividual.asOWLNamedIndividual()), innerNode);
							innerNode.addArgument(innerArgument);
							this.readArgumentNumber(innerArgument, argumentIndividual, ontology);
							this.getMapArgument().put(this.extractName(argumentIndividual.asOWLNamedIndividual()),
									innerArgument);
							try {
								Debug.println(this.getClass(),
										"-> " + typeOfArgument + ": " + hasArgument + " = " + argumentIndividual);
							} catch (Throwable t) {
								t.printStackTrace();
							}

							try {
								IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, innerArgument,
										argumentIndividual.asOWLNamedIndividual().getIRI());
							} catch (Exception e) {
								e.printStackTrace();
							}

							// extract type of inner argument
							OWLObjectProperty typeOfArgumentProperty = ontology.getOWLOntologyManager()
									.getOWLDataFactory().getOWLObjectProperty(TYPEOFARGUMENT, prefixManager);
							Collection<OWLIndividual> typesOfInnerArgument = this
									.getObjectPropertyValues(argumentIndividual, typeOfArgumentProperty, ontology);
							// assume there is only 1 type
							if (!typesOfInnerArgument.isEmpty()) {
								// solve arguments recursively
								ret.putAll(this.fillTypeOfArgumentRecursivelly(typesOfInnerArgument.iterator().next(),
										innerArgument, ontology, mebn));
							} else {
								System.err.println("There is an argument with no type: " + argumentIndividual);
							}
						}
					}
				}
			} else {
				System.err.println("This type of argument is not supported yet: " + typeOfArgument);
			}
		} // end of else of if(oVariable != null)

		return ret;
	}

	/**
	 * Uses the relationship "RandomVariable -[isTypeOfMExpression]-> MExpression
	 * -[isMExpressionOf]-> ResidentNode" in order to find a list of resident nodes
	 * from the name of a random variable. In Manchester OWL Syntax, this query is
	 * "DomainResidentNode that hasMExpression some (typeOfMExpression value
	 * [nameOfRandomVariable])". It will attempt to use a reasoner if
	 * {@link #getLastOWLReasoner()} is not null.
	 * 
	 * @param nameOfRandomVariable : name of the random variable
	 * @param ontology             : ontology to search
	 * @param countToStop          : for optimization, this method will stop looking
	 *                             for more individuals if this number is reached.
	 *                             This is not a hard limit on the size of the list
	 *                             to be returned, because implementations may
	 *                             ignore this number.
	 * @return list of OWL individuals representing the resident nodes related to
	 *         the specified random variable
	 * @see #getLastOWLReasoner()
	 */
	protected Stream<? extends OWLIndividual> getResidentNodeIndividualsFromRandomVariable(String nameOfRandomVariable,
			OWLOntology ontology, int countToStop) {
		if (getLastOWLReasoner() != null) {
			// search for resident node by using a reasoner
			return this.getOWLIndividuals(
					this.parseExpression("DomainResidentNode that hasMExpression some (typeOfMExpression value "
							+ nameOfRandomVariable + ")"),
					ontology);
		} else {
			if (countToStop <= 0) {
				return Stream.empty();
			}
			throw new UnsupportedOperationException("OWL DL reasoner is required");

			// if we did never use a reasoner, then the expression parser would not be able
			// to correctly parse the above expression anyway, so we need to search
			// manually.

			// Prepare objects of OWL API so that we can manually search for the resident
			// node
//			OWLOntologyManager manager = ontology.getOWLOntologyManager();
//			OWLDataFactory factory = manager.getOWLDataFactory();
//			
//			// extract the owl properties that will connects RandomVariables to ResidentNodes
//			OWLObjectPropertyExpression typeOfMExpression = factory.getOWLObjectProperty(TYPEOFMEXPRESSION, getDefaultPrefixManager());	// MExpression to RandomVariable
//			OWLObjectPropertyExpression isMExpresionOf = factory.getOWLObjectProperty(ISMEXPRESSIONOF, getDefaultPrefixManager());	// MExpression to ResidentNode
//			
//			// obtain the owl individual that represents the random variable that we are looking for
//			OWLIndividual randomVariable = factory.getOWLNamedIndividual(nameOfRandomVariable, getOntologyPrefixManager(ontology));
//			
//			// we need instances of MExpression. Additionally, all its direct subclasses are also needed, for backward compatibility.
//			Set<OWLClassExpression> mExpressionClasses = new HashSet<OWLClassExpression>();	// OWLClassExpression is a super-interface of OWLClass
//			OWLClass mExpressionClass = factory.getOWLClass(MEXPRESSION, getDefaultPrefixManager()); // the MExpresion class
//			mExpressionClasses.add(mExpressionClass);	
//			mExpressionClasses.addAll(mExpressionClass.getSubClasses(manager.getOntologies()));	// all direct subclasses of MExpression. This is probably SimpleMExpression and BooleanMExpression
//			
//			// get all individuals of resident node that has MExpressions that has hasTypeOfMExpression == <name of the type>.
//			Set<OWLIndividual> residentNodeIndividuals = new HashSet<OWLIndividual>();	// this will hold the individuals of resident node
//			for (OWLClassExpression owlClass : mExpressionClasses) {
//				if (!owlClass.isAnonymous()) {	// only consider named classes
//					// find individuals that matches with the criteria 
//					for (OWLIndividual mExpressionIndividual : this.getOWLIndividuals(owlClass, ontology)) {
//						// if this individual satisfies [mExpressionIndividual] -> typeOfMExpression -> [randomVariable], then it satisfies constraint
//						if (this.getObjectPropertyValues(mExpressionIndividual, typeOfMExpression, ontology).contains(randomVariable) ) {
//							residentNodeIndividuals.addAll(this.getObjectPropertyValues(mExpressionIndividual, isMExpresionOf, ontology));
//							if (residentNodeIndividuals.size() >= countToStop) {
//								return residentNodeIndividuals;
//							}
//						}
//					}
//				}
//			}
//			return residentNodeIndividuals;
		} // end of the case when we don't have any reasoner to use

		// unreachable code
//		return null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.mebn.MebnIO#saveMebn(java.io.File,
	 * unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	public void saveMebn(File file, MultiEntityBayesianNetwork mebn) throws IOException, IOMebnException {
		// TODO update IRIAwareMEBN because user may want to keep editting the mebn
		if (mebn == null) {
			throw new IOException(this.getResource().getString("MTheoryNotExist"));
		}
		if (file == null) {
			throw new IOException(this.getResource().getString("ErrorReadingFile") + " : file == null");
		}
		unbbayes.io.mebn.UbfIO.refuseNumbers(mebn); // PR-OWL 2 files can't hold them yet (#2595)

		// check mebn name consistency
		if (mebn.getName() == null) {
			throw new IllegalArgumentException("Invalid name: null");
		}

		// use matcher to check format
		Matcher matcher = Pattern.compile("[a-zA-Z_0-9]*").matcher(mebn.getName());
		if (!matcher.matches()) {
			throw new IllegalArgumentException("Invalid name: " + mebn.getName());
		}
		FormulaCheck.check(mebn); // before anything is changed (#3256)

		resetCache();

		// ontology where MEBN will be stored
		OWLOntology ontology = null;

		// extract storage implementor of MEBN
		// (a reference to an object that loaded/saved the mebn last time - such object
		// is likely to contain a reference to owl ontology)
		if (mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
//			try {
//				// extract reasoner from storage implementor 
//				this.setLastOWLReasoner(((IOWLAPIStorageImplementorDecorator)mebn.getStorageImplementor()).getOWLReasoner());
//			} catch (Throwable t) {
//				Debug.println(this.getClass(), "A reasoner is not so important to save an ontology, so we can ignore errors on extracting reasoners.", t);
//			}
			// reuse ontology
			ontology = ((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor()).getAdaptee();
		}

		// create new ontology if we could not extract it from MEBN object
		if (ontology == null) {

			try {
				Debug.println(this.getClass(), "Could not extract OWL ontology from " + mebn.getStorageImplementor()
						+ ". Some non-PR-OWL ontology data may be lost.");
			} catch (Throwable t) {
				t.printStackTrace();
			}

			// Get hold of an ontology manager
			OWLOntologyManager manager = OWLManager.createOWLOntologyManager();

			// create new empty ontology
			IRI documentIRI = IRI.create(file);
			try {
				ontology = manager.createOntology(documentIRI);
			} catch (OWLOntologyCreationException e) {
				// perform an exception translation to match the method signature
				throw new IOMebnException(e);
			}

			// create a reference from MEBN to the new ontology
			mebn.setStorageImplementor(OWLAPIStorageImplementorDecorator.newInstance(ontology));

			// replace the manager of object entity to an instance which also manages OWL
			// entities.
			mebn.setObjectEntityContainer(new OWLAPIObjectEntityContainer(mebn));
			IRIAwareMultiEntityBayesianNetwork.tellFormatContent(mebn); // it may not be of that class

			// make sure we initialize the same mapper we would have if we were loading new
			// file
			manager.getIRIMappers().add(getOntologyIRIMapperFactory().createMapper(new IRIDocumentSource(documentIRI)));
		}
		
		// dispose the reasoner if we are saving a completely new ontology
		// (because the reasoner is associated with the previous ontology)
		// not equals: it compares the addresses only, and a new ontology for the same file has the old one's (#3564)
		if (ontology != getLastOWLOntology()) {
			// this will force the reasoner to be re-instantiated in the getter
			this.setLastOWLReasoner(null);
		}

		// do not allow current ontology to use pr-owl (1) URI
		if (ontology.getOntologyID().getOntologyIRI().get().equals(IRI.create(new URL(OLD_PROWL_NAMESPACEURI)))) {
			try {
				Debug.println(this.getClass(), ontology
						+ " is using PR-OWL URI as its ontology URI. This is going to be changed, because it may cause some errors.");
			} catch (Throwable t) {
				t.printStackTrace();
			}
			OWLOntologyChange updateURI = new SetOntologyID(ontology, new OWLOntologyID(IRI.create(file)));
			ontology.getOWLOntologyManager().applyChange(updateURI);
			try {
				Debug.println(this.getClass(), "Ontology IRI changed to " + ontology);
			} catch (Throwable t) {
				t.printStackTrace();
			}
		}

		// force ontology to delegate requisitions by adding a mapper (usually, it will
		// redirect PR-OWL2 IRIs to a local file)
		ontology.getOWLOntologyManager().getIRIMappers().remove(
				// just to avoid duplicate mapper
				this.getProwl2DefinitionIRIMapper());
		if (this.getProwl2DefinitionIRIMapper() != null) {
			ontology.getOWLOntologyManager().getIRIMappers().add(this.getProwl2DefinitionIRIMapper());
		}
		// resolve the other PR-OWL 2 ontologies (e.g. pr-owl-ssbn.owl) to local copies too (#164)
		this.addLocalPROWLIRIMapper(ontology.getOWLOntologyManager());

		// Check if PR-OWL 2 definition is imported.
		IRI prowl2SchemaIRI = IRI.create(IPROWL2ModelUser.PROWL2_NAMESPACEURI);
		// check if imports contain the prowl2 schema.
		if (ontology.getOWLOntologyManager().importsClosure(ontology)
				.filter(imported -> imported.getOntologyID().getOntologyIRI().isPresent()) // only consider imports with
																							// valid ontology IRIs
				.noneMatch(imported -> imported.getOntologyID().getOntologyIRI().get().equals(prowl2SchemaIRI))) {
			// there is no import, or none of them were for pr-owl2
			// add the import declaration to the ontology.
			OWLImportsDeclaration importsPROWL2 = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLImportsDeclaration(prowl2SchemaIRI);
			ontology.getOWLOntologyManager().applyChange(new AddImport(ontology, importsPROWL2));

			// make sure we have the import in memory, so that we can reuse the manager when
			// loading this ontology again.
			ontology.getOWLOntologyManager().makeLoadImportRequest(importsPROWL2);
		}

		// clear PR-OWL2 individuals (so that we can add only the ones which were not
		// deleted from ontology during MEBN edition)
		this.clearAllPROWLOntologyObjects(ontology, mebn);

		// do actual save (i.e. fill the ontology object with mebn contents)

		/* Definitions */
		// definitions will not be touched, because they must be directly edited in
		// Ontology editor
		this.saveBooleanRVStates(mebn, ontology);
		this.saveBuiltInRV(mebn, ontology);
		try {
			Debug.println(this.getClass(), "The definitions were successfully saved. ");
		} catch (Throwable t) {
			t.printStackTrace();
		}

		/* Entities as OWL classes and individuals */
		// entities will not be touched, because they must be directly edited in
		// Ontology editor
		this.saveObjectEntitiesClasses(mebn, ontology);
		this.saveMetaEntities(mebn, ontology);
		this.followIndividuals(mebn, ontology); // before the ones that are new are written
		this.saveEntityIndividuals(mebn, ontology);
		this.saveCategoricalStates(mebn, ontology);
		try {
			Debug.println(this.getClass(), "The entities were successfully saved. ");
		} catch (Throwable t) {
			t.printStackTrace();
		}

		/* MTheory (and MFrag) */
		this.saveMTheoryAndMFrags(mebn, ontology);

		/* MFrag content */
		this.saveDomainResidentNodes(mebn, ontology);
		this.saveContextNodes(mebn, ontology);
		this.saveGenerativeInputNodes(mebn, ontology);
		this.checkConditionsKept(mebn, ontology, file);

		PROWL2KnowledgeBase.takeOutBeforeSave(mebn, ontology); // or what the user removed is back on opening (#4947)

		// save the ontology itself as owl xml file
		writeOntology(file, ontology);

		ontology.getOWLOntologyManager().setOntologyDocumentIRI(ontology, IRI.create(file)); // its imports are looked for there

		// mark it as the last used ontology
		this.setLastOWLOntology(ontology);

		// Extract reasoner, because if it exists, then we must flush (because ontology
		// has changed).
		if (mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
			OWLReasoner reasoner = ((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor()).getOWLReasoner();
			if (reasoner != null) {
				Debug.println(getClass(), "Flushing reasoner, because ontology has changed.");
				reasoner.flush();
				setLastOWLReasoner(reasoner);
			}
		}

		// save the associated SSBNs if present.
		Collection<SSBN> generatedSSBNs = mebn.getGeneratedSSBNs();
		if (generatedSSBNs != null) {
			for (SSBN ssbn : generatedSSBNs) {
				if (ssbn == null) {
					continue;
				}
				// just making sure the link from ProbabilisticNetwork to SSBN is set
				Network net = ssbn.getNetwork();
				if (net instanceof ProbabilisticNetwork && !namesOnlyWhatIsThere(ssbn, (ProbabilisticNetwork) net, mebn)) {
					Debug.println(getClass(), "The answer '" + ssbn + "' names what is no longer in the model, so it isn't saved.");
				} else if (net instanceof ProbabilisticNetwork) {
					net.addProperty(SSBN.SSBN_NETWORK_PROPERTY_KEY, ssbn);
					saveBN(file, (ProbabilisticNetwork) net);
				} else {
					Debug.println(getClass(),
							"The SSBN '" + ssbn + "' was not associated with a " + ProbabilisticNetwork.class);
				}
			}
		}
	}

	/**
	 * An answer of this session stays in the model after an individual that it names is renamed or deleted, and writing it would
	 * declare the old name again (#5018). So this is asked of the model at each save, not of what one save renamed.
	 *
	 * @return whether the arguments and the states of the answer are all in the model
	 */
	private static boolean namesOnlyWhatIsThere(SSBN ssbn, ProbabilisticNetwork net, MultiEntityBayesianNetwork mebn) {
		Set<String> there = new HashSet<String>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			entity.getInstanceList().forEach(instance -> there.add(instance.getName()));
		}
		if (ssbn.getSsbnNodeList() != null && !ssbn.getSsbnNodeList().stream()
				.flatMap(node -> node.getArgumentsAsList().stream())
				.allMatch(argument -> there.contains(argument.getEntity().getInstanceName()))) {
			return false;
		}
		mebn.getCategoricalStatesEntityContainer().getListEntity().forEach(state -> there.add(state.getName()));
		Collections.addAll(there, "true", "false", ABSURD_INDIVIDUAL);
		for (Node node : net.getNodes()) {
			for (int i = 0; node instanceof ProbabilisticNode && i < ((ProbabilisticNode) node).getStatesSize(); i++) {
				String state = ((ProbabilisticNode) node).getStateAt(i);
				if (there.stream().noneMatch(state::equalsIgnoreCase)) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * Stops a save that would lose a part of a condition (#3564): reads the ontology that is about to be written, and compares.
	 * No file was touched yet.
	 *
	 * @param file the file to write
	 * @throws IOMebnException if a condition isn't the same; it names the context nodes and their MFrags
	 */
	protected void checkConditionsKept(MultiEntityBayesianNetwork mebn, OWLOntology ontology, File file) throws IOMebnException {
		if (!Conditions.isAny(mebn)) {
			return;
		}
		OWLAPICompatiblePROWL2IO reader = this.newReader(); // another one, because reading fills what the save uses
		reader.setProwl2DefinitionIRIMapper(this.getProwl2DefinitionIRIMapper());
		reader.setLastOWLOntology(ontology);
		MultiEntityBayesianNetwork written = this.getMEBNFactory().createMEBN(mebn.getName());
		OWLReasoner reasoner = OWLAPIStorageImplementorDecorator.STRUCTURAL_REASONER_FACTORY.createReasoner(ontology);
		try {
			reader.loadMEBNFromOntology(written, ontology, reasoner);
		} catch (RuntimeException e) {
			throw Conditions.notChecked(e, file);
		} finally {
			reasoner.dispose();
		}
		Conditions.checkKept(mebn, written, file);
	}

	/** @return a new reader of the files that this class writes */
	protected OWLAPICompatiblePROWL2IO newReader() {
		return new OWLAPICompatiblePROWL2IO();
	}

	/**
	 * Sets the number of an argument inside another one. The loops that set it for the others only see those that were read
	 * before, so the two sides of an operator could change places (#3564).
	 */
	protected void readArgumentNumber(Argument argument, OWLIndividual individual, OWLOntology ontology) {
		OWLDataProperty number = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLDataProperty(HASARGUMENTNUMBER,
				this.getDefaultPrefixManager());
		for (OWLLiteral literal : this.getDataPropertyValues(individual, number, ontology)) {
			try {
				argument.setArgNumber(Integer.parseInt(literal.getLiteral()));
				return;
			} catch (NumberFormatException e) {
				Debug.println(this.getClass(), individual + " has a number that is not a number: " + literal);
			}
		}
	}

	/**
	 * @return false for an instance that has no IRI, as in a model that wasn't read from an ontology: PR-OWL 2 can't name it, and
	 *         the check of the conditions stops the save (#3564)
	 */
	protected boolean isWritable(Entity constant, MultiEntityBayesianNetwork mebn) {
		return constant instanceof CategoricalStateEntity || constant instanceof BooleanStateEntity
				|| constant != null && IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, constant) != null;
	}

	/**
	 * This method fills the ontology with individuals of entities (e.g. individuals
	 * of non-PR-OWL2 classes).
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 */
	protected void saveEntityIndividuals(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		// this is the prefix of PR-OWL2 definitions
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager();

		// this is the prefix of this ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// auxiliary variables
		// extracts all entities found inside this MTheory
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			OWLClass currentOWLEntity = this.getObjectEntityClassesCache().get(entity).asOWLClass();
			// ignore owl:Thing, because it is too generic (and it represents actually
			// everything)
			if (currentOWLEntity != null) {
				if (currentOWLEntity.isOWLThing()) {
					continue;
				}
				// create OWL individuals (or reuse them) for each object entity instance found
				// for that entity
				for (ObjectEntityInstance entityInstance : entity.getInstanceList()) {
					// ignore entityInstances that were loaded from this ontology (we are not going
					// to save them twice)
					IRI individualIRIOnLoadTime = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn,
							entityInstance);
					OWLNamedIndividual individual = null;
					if (individualIRIOnLoadTime != null
							&& ontology.containsIndividualInSignature(individualIRIOnLoadTime, Imports.INCLUDED)) {
						// individual is already in ontology. Reuse IRI
						individual = ontology.getOWLOntologyManager().getOWLDataFactory()
								.getOWLNamedIndividual(individualIRIOnLoadTime);
					} else {
						// extract/create individuals
						individual = ontology.getOWLOntologyManager().getOWLDataFactory()
								.getOWLNamedIndividual(entityInstance.getName(), currentPrefix);
						// make sure this is in cache, so that next calls to it will reuse same IRI
						IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, entityInstance, individual.getIRI());

						// fill required properties (e.g. hasUID)
						try {
							ontology.getOWLOntologyManager().addAxiom( // add axiom and commit
									ontology, // where to add axiom
									ontology.getOWLOntologyManager().getOWLDataFactory()
											.getOWLDataPropertyAssertionAxiom( // axiom to add datatype property to an
																				// individual
													ontology.getOWLOntologyManager().getOWLDataFactory()
															// get hasUID datatype property
															.getOWLDataProperty(IPROWL2ModelUser.HASUID, prowl2Prefix),
													individual, // individual having the hasUID property
													"!" + entityInstance.getName() // value
											));
						} catch (Exception e) {
							// Current version of this IO should work with or without the unique ID
							try {
								Debug.println(this.getClass(),
										"Could not set UID for " + individual + " : " + e.getMessage(), e);
							} catch (Throwable t) {
								t.printStackTrace();
							}
						}
					}

					// add assertion to all classes it belongs to (except owl:Thing, because it is
					// obvious).
					if (!ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing().equals(currentOWLEntity)) {
						try {
							Debug.println(this.getClass(), individual + ", an individual of " + currentOWLEntity
									+ ", will be added into " + ontology);
						} catch (Throwable t) {
							t.printStackTrace();
						}
						// create axiom asserting that individual's type is currentOWLEntity and commit
						// change
						ontology.getOWLOntologyManager().addAxiom( // add axiom and commit change
								ontology, // ontology where axiom will be inserted
								ontology.getOWLOntologyManager().getOWLDataFactory()
										// individual's type is currentOWLEntity
										.getOWLClassAssertionAxiom(currentOWLEntity, individual));
						// duplicate class assertions are OK, because they will be ignored anyway
					}

					// hasType is not required anymore
//					 individual.addPropertyValue( owlModel.getOWLObjectProperty("hasType"),
//												 this.mapMetaEntity.get(entityInstance.getType().getName()));

					// save explanation (description and alternative labels)
					saveComment(ontology, (OWLEntity) individual, entityInstance.getDescription());
					saveLabel(ontology, (OWLEntity) individual, entityInstance.getLabel());

				} // and of for each instance of currentEntity
			} // end of if currentEntity != null
		} // end of for each object entity
	}

	/**
	 * Does in the ontology what the user did with the individuals that it already has: a renamed one gets its new name, with
	 * everything that the ontology says about it, and a deleted one goes. Without this, the next opening brings back the old
	 * name or the deleted individual (#5018).
	 *
	 * @throws IOMebnException if a new name is taken in the ontology, or an imported ontology states the individual, which
	 *                         can't be changed from here. Nothing has been written then.
	 */
	protected void followIndividuals(MultiEntityBayesianNetwork mebn, OWLOntology ontology) throws IOMebnException {
		if (!(mebn instanceof IRIAwareMultiEntityBayesianNetwork)) {
			return;
		}
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		Map<Object, IRI> iriMap = ((IRIAwareMultiEntityBayesianNetwork) mebn).getIriMap();

		Set<ObjectEntityInstance> present = Collections.newSetFromMap(new IdentityHashMap<ObjectEntityInstance, Boolean>());
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			present.addAll(entity.getInstanceList());
		}
		bringBack(mebn, ontology, present);

		Map<ObjectEntityInstance, IRI> renamed = new IdentityHashMap<ObjectEntityInstance, IRI>();
		Set<IRI> deleted = new HashSet<IRI>();
		Set<ObjectEntityInstance> removed = RemovedObservations.of(mebn).getIndividuals();
		for (Map.Entry<Object, IRI> entry : iriMap.entrySet()) {
			if (!(entry.getKey() instanceof ObjectEntityInstance)
					|| !ontology.containsIndividualInSignature(entry.getValue(), Imports.INCLUDED)) {
				continue;
			}
			ObjectEntityInstance instance = (ObjectEntityInstance) entry.getKey();
			String oldName = this.extractName(manager.getOWLDataFactory().getOWLNamedIndividual(entry.getValue()));
			if (present.contains(instance)) {
				// names that differ only in case share one instance, which has the other one's IRI
				if (!instance.getName().equals(oldName) && !(instance.getName().equalsIgnoreCase(oldName)
						&& ontology.containsIndividualInSignature(sibling(entry.getValue(), instance.getName()), Imports.INCLUDED))) {
					renamed.put(instance, entry.getValue());
				}
			} else if (removed.contains(instance) && !isStillThere(oldName, entry.getValue(), present, iriMap)) {
				deleted.add(entry.getValue());
			}
		}

		Set<IRI> leaving = new HashSet<IRI>(renamed.values());
		leaving.addAll(deleted);
		for (IRI iri : leaving) {
			OWLNamedIndividual individual = manager.getOWLDataFactory().getOWLNamedIndividual(iri);
			if (manager.importsClosure(ontology).anyMatch(other -> !other.getOntologyID().equals(ontology.getOntologyID()) && other.containsIndividualInSignature(iri))) {
				throw new IOMebnException(message("INDIVIDUAL_IMPORTED", this.extractName(individual)));
			}
		}
		for (Map.Entry<ObjectEntityInstance, IRI> entry : renamed.entrySet()) {
			IRI wanted = sibling(entry.getValue(), entry.getKey().getName());
			if (!leaving.contains(wanted) && ontology.containsEntityInSignature(wanted)) {
				throw new IOMebnException(message("INDIVIDUAL_NAME_TAKEN", entry.getKey().getName()));
			}
		}

		if (!deleted.isEmpty()) {
			OWLEntityRemover remover = new OWLEntityRemover(Collections.singleton(ontology));
			deleted.forEach(iri -> {
				manager.getOWLDataFactory().getOWLNamedIndividual(iri).accept(remover);
				// exactly what goes, annotations too, kept in case the user brings the individual back
				// added to: one that goes again, such as after one Undo of two, still has what it had the first time
				DELETED.computeIfAbsent(manager, o -> new HashMap<IRI, Set<OWLAxiom>>())
						.computeIfAbsent(iri, o -> new HashSet<OWLAxiom>())
						.addAll(remover.getChanges().stream().map(change -> change.getAxiom()).collect(Collectors.toSet()));
				manager.applyChanges(remover.getChanges());
				remover.reset();
			});
		}
		Map<IRI, IRI> moves = new LinkedHashMap<IRI, IRI>();
		Map<String, String> newNames = new HashMap<String, String>(); // by the old name in upper case
		for (Map.Entry<ObjectEntityInstance, IRI> entry : renamed.entrySet()) {
			moves.put(entry.getValue(), sibling(entry.getValue(), entry.getKey().getName()));
			newNames.put(this.extractName(manager.getOWLDataFactory().getOWLNamedIndividual(entry.getValue())).toUpperCase(),
					entry.getKey().getName());
		}
		moveGroups(ontology, renamed.values(), newNames, moves);
		followStates(mebn, deleted, moves);

		// by way of names of their own, so that two individuals can trade names
		OWLEntityRenamer renamer = new OWLEntityRenamer(manager, Collections.singleton(ontology));
		Map<IRI, IRI> waiting = new LinkedHashMap<IRI, IRI>();
		for (Map.Entry<IRI, IRI> move : moves.entrySet()) {
			IRI temporary = IRI.create(move.getKey().toString() + "_renaming_" + waiting.size());
			manager.applyChanges(renamer.changeIRI(move.getKey(), temporary));
			waiting.put(temporary, move.getValue());
		}
		waiting.forEach((temporary, wanted) -> manager.applyChanges(renamer.changeIRI(temporary, wanted)));

		// the model's individuals that stand for a renamed one, the groups among them, which are in the model as things
		Set<String> used = mebn.getNamesUsed();
		for (ObjectEntityInstance instance : present) {
			IRI wanted = moves.get(iriMap.get(instance));
			if (wanted == null) {
				continue;
			}
			if (!renamed.containsKey(instance)) {
				used.remove(instance.getName());
				instance.setName(this.extractName(manager.getOWLDataFactory().getOWLNamedIndividual(wanted)));
				used.add(instance.getName());
			}
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, instance, wanted);
		}
	}

	/** What the ontology said about each individual that was taken out of it because the user deleted it. */
	private static final Map<OWLOntologyManager, Map<IRI, Set<OWLAxiom>>> DELETED = Collections
			.synchronizedMap(new WeakHashMap<OWLOntologyManager, Map<IRI, Set<OWLAxiom>>>());

	/** Puts back what the ontology said about a deleted individual that the model has again, such as after <i>Undo</i>. */
	private void bringBack(MultiEntityBayesianNetwork mebn, OWLOntology ontology, Set<ObjectEntityInstance> present) {
		Map<IRI, Set<OWLAxiom>> kept = DELETED.get(ontology.getOWLOntologyManager());
		if (kept == null) {
			return;
		}
		Map<Object, IRI> iriMap = ((IRIAwareMultiEntityBayesianNetwork) mebn).getIriMap();
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		RemovedObservations changes = RemovedObservations.of(mebn);
		for (Iterator<Map.Entry<IRI, Set<OWLAxiom>>> it = kept.entrySet().iterator(); it.hasNext();) {
			Map.Entry<IRI, Set<OWLAxiom>> entry = it.next();
			String name = this.extractName(manager.getOWLDataFactory().getOWLNamedIndividual(entry.getKey()));
			for (ObjectEntityInstance instance : present) {
				IRI address = iriMap.get(instance);
				// the very one that was deleted, under any name, or else the copy of it that Undo makes
				boolean back = changes.getIndividuals().contains(instance) ? entry.getKey().equals(address)
						: !changes.isNew(instance) && instance.getName().equals(name)
								&& (address == null || address.equals(entry.getKey()));
				if (back) {
					manager.addAxioms(ontology, entry.getValue());
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, instance, entry.getKey());
					it.remove();
					break;
				}
			}
		}
	}

	/**
	 * Does before a question what a save does with renamed and deleted individuals, so that the answer is the one that the saved
	 * model gives (#5107).
	 *
	 * @throws IllegalStateException with the reason, if the ontology can't follow the change
	 */
	public static void followIndividualsBeforeQuestion(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		try {
			((OWLAPICompatiblePROWL2IO) newInstance()).followIndividuals(mebn, ontology);
		} catch (IOMebnException e) {
			throw new IllegalStateException(e.getMessage(), e);
		}
	}

	/** @return whether an individual of the model has the name and no other address: <i>Undo</i> brings back a copy */
	private static boolean isStillThere(String name, IRI iri, Set<ObjectEntityInstance> present, Map<Object, IRI> iriMap) {
		return present.stream().anyMatch(other -> other.getName().equalsIgnoreCase(name)
				&& (iriMap.get(other) == null || iriMap.get(other).equals(iri)));
	}

	/**
	 * The model has a categorical state of each individual that it loaded, which would write a deleted one, or the old name of a
	 * renamed one, again. A state that a node has as a value stays, because the node still needs it.
	 */
	private static void followStates(MultiEntityBayesianNetwork mebn, Set<IRI> deleted, Map<IRI, IRI> moves) {
		Set<Object> values = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
		mebn.getDomainMFragList().forEach(mfrag -> mfrag.getResidentNodeList()
				.forEach(node -> node.getPossibleValueLinkList().forEach(value -> values.add(value.getState()))));
		CategoricalStatesEntityContainer states = mebn.getCategoricalStatesEntityContainer();
		Map<CategoricalStateEntity, IRI> gone = new IdentityHashMap<CategoricalStateEntity, IRI>();
		for (CategoricalStateEntity state : states.getListEntity()) {
			IRI iri = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, state);
			if (iri != null && !values.contains(state) && (deleted.contains(iri) || moves.containsKey(iri))) {
				gone.put(state, iri);
			}
		}
		gone.keySet().forEach(states::removeEntity); // all first, so that two can trade names
		gone.forEach((state, iri) -> {
			IRI wanted = moves.get(iri);
			if (wanted != null) {
				CategoricalStateEntity renamed = states
						.createCategoricalEntity(wanted.toString().substring(sibling(wanted, "").toString().length()));
				renamed.setDescription(state.getDescription());
				renamed.setLabel(state.getLabel());
				IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, renamed, wanted);
			}
		});
	}

	/**
	 * A group of an observation with more than two parts is an individual whose name is made of theirs, such as
	 * FINDING_MTI_Rpt1_T0_Slow. Adds to the moves the groups that name a renamed individual and are tied to it.
	 */
	private void moveGroups(OWLOntology ontology, Collection<IRI> renamed, Map<String, String> newNames, Map<IRI, IRI> moves) {
		if (renamed.isEmpty()) {
			return;
		}
		// the longest first, and all at once, so that names that are traded are not replaced twice
		String any = newNames.keySet().stream().sorted(Comparator.comparing(String::length).reversed()).map(Pattern::quote)
				.collect(Collectors.joining("|"));
		Pattern part = Pattern.compile("(?<=_)(" + any + ")(?=_|$)", Pattern.CASE_INSENSITIVE);
		for (IRI iri : renamed) {
			OWLNamedIndividual individual = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLNamedIndividual(iri);
			ontology.referencingAxioms(individual).filter(axiom -> axiom instanceof OWLObjectPropertyAssertionAxiom)
					.flatMap(axiom -> axiom.individualsInSignature()).forEach(group -> {
						String name = this.extractName(group);
						if (!name.startsWith(IPROWL2ModelUser.FINDING_PREFIX)) {
							return;
						}
						Matcher matcher = part.matcher(name);
						StringBuffer changed = new StringBuffer();
						while (matcher.find()) {
							String to = newNames.get(matcher.group().toUpperCase());
							// as the knowledge base writes it: in upper case, if the old name was
							to = matcher.group().equals(matcher.group().toUpperCase()) ? to.toUpperCase() : to;
							matcher.appendReplacement(changed, Matcher.quoteReplacement(to));
						}
						matcher.appendTail(changed);
						if (!changed.toString().equals(name)) {
							moves.put(group.getIRI(), sibling(group.getIRI(), changed.toString()));
						}
					});
		}
	}

	/** @return the text of the key, about the thing that it names */
	private static String message(String key, String name) {
		return MessageFormat.format(ResourceController.newInstance().getBundle(ConditionResources.class.getName(),
				Locale.getDefault(), OWLAPICompatiblePROWL2IO.class.getClassLoader()).getString(key), name);
	}

	/** @return the IRI with another name, in the same namespace */
	private static IRI sibling(IRI iri, String name) {
		String text = iri.toString();
		int cut = Math.max(text.lastIndexOf('#'), text.lastIndexOf('/'));
		return IRI.create(text.substring(0, cut + 1) + name);
	}

	/**
	 * This method fills the ontology with categorical state entities (e.g.
	 * individuals of OWL classes) and saves them if they are not present in
	 * ontology. It uses individuals of owl:Thing to represent categorical elements
	 * having no equivalent object entity.
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 */
	protected void saveCategoricalStates(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		// this is the current ontology's prefix
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// iterate over categorical entities
		for (CategoricalStateEntity entity : mebn.getCategoricalStatesEntityContainer().getListEntity()) {
			if (entity.getName().equalsIgnoreCase(ABSURD_INDIVIDUAL)) {
				// ignore absurd, because it is implicitly added by default
				continue;
			}
			IRI iriWhenLoaded = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, entity);
			OWLIndividual categoricalStateIndividual = null;
			if (iriWhenLoaded != null && ontology.containsIndividualInSignature(iriWhenLoaded, Imports.INCLUDED)) {
				try {
					Debug.println(this.getClass(), "Categorical state " + entity + " is already present in " + ontology
							+ ", thus it will not be saved again. IRI = " + iriWhenLoaded);
				} catch (Throwable t) {
					t.printStackTrace();
				}
				categoricalStateIndividual = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLNamedIndividual(iriWhenLoaded);
				// update cache anyway
				this.getCategoricalStatesCache().put(entity, categoricalStateIndividual);
			} else if (getCategoricalStatesCache().get(entity) == null) { // only handle this if it is not cached
																			// already
				// This is a new individual. Get it.
				categoricalStateIndividual = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLNamedIndividual(entity.getName(), currentPrefix);
				// if individual does not exist, create axiom and add it to ontology
				if (!ontology.containsIndividualInSignature(categoricalStateIndividual.asOWLNamedIndividual().getIRI(),
						Imports.INCLUDED)) {
					ontology.getOWLOntologyManager().addAxiom( // add axiom and commit
							ontology, // where to add axiom
							ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClassAssertionAxiom( // associate
																											// individual
																											// and its
																											// type
									ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing(), // class =
																										// owl:Thing
									categoricalStateIndividual // individual having owl:Thing as its type
							));
				}
				// update cache
				this.getCategoricalStatesCache().put(entity, categoricalStateIndividual);
			}

			if (categoricalStateIndividual == null) {
				Debug.println(getClass(), "Could not find individual of categorical entity " + entity);
			} else {
				// register IRI
				IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, entity,
						categoricalStateIndividual.asOWLNamedIndividual().getIRI());

				// save explanation (description and alternative labels)
				saveComment(ontology, categoricalStateIndividual, entity.getDescription());
				saveLabel(ontology, categoricalStateIndividual, entity.getLabel());
			}
		}

	}

	/**
	 * This method fills the ontology with Entities (e.g. OWL classes and
	 * individuals).
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 */
	protected void saveObjectEntitiesClasses(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		// assertion
		if (mebn == null || ontology == null) {
			try {
				Debug.println(this.getClass(),
						"Invalid arguments for saveObjectEntitiesClasses: mebn = " + mebn + ", ontology = " + ontology);
			} catch (Throwable t) {
				t.printStackTrace();
			}
			return;
		}

		// this is the prefix of this ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// iterate over entities
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			if (entity == null) {
				continue; // ignore null
			}
			// check if entity is new or it it was loaded from the current ontology (we do
			// not need to save to this ontology the classes loaded from this ontology)
			IRI entityIRIWhenLoaded = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, entity);
			if (entityIRIWhenLoaded != null
					&& ontology.containsClassInSignature(entityIRIWhenLoaded, Imports.INCLUDED)) {
				// do not add entity if it is already present in ontology.
				try {
					Debug.println(this.getClass(),
							entity + " is already in this ontology, so it is not going to be saved again. IRI = "
									+ entityIRIWhenLoaded);
				} catch (Throwable t) {
					t.printStackTrace();
				}
				// just update cache
				OWLClass owlClass = factory.getOWLClass(entityIRIWhenLoaded);
				this.getObjectEntityClassesCache().put(entity, owlClass);

				// save explanation (description and alternative labels)
				saveComment(ontology, owlClass, entity.getDescription());
				saveLabel(ontology, owlClass, entity.getLabel());

				continue;
			}

			// the entity is new and must be saved.

			// MEBN entities are represented as OWL classes. Get them
			OWLClass newEntityClass = null;
			if ("Thing".equalsIgnoreCase(entity.getName())) {
				// Entity with "Thing" as its name must be considered as an owl:Thing
				newEntityClass = factory.getOWLThing();
				// update cache
				this.getObjectEntityClassesCache().put(entity, newEntityClass);
				continue;
			} else {
				newEntityClass = factory.getOWLClass(entity.getName(), currentPrefix);
			}
			// check if class exists. If not, create it.
			if (!ontology.containsClassInSignature(newEntityClass.getIRI(), Imports.INCLUDED)
					&& !newEntityClass.isOWLThing()) { // just in case of string comparison failing to detect
														// owl:Thing...
				// create an axiom explicitly specifying that newEntityClass is an owl:Thing,
				// and commit axiom.
				ontology.getOWLOntologyManager().addAxiom( // add axiom and commit
						ontology, // ontology where axiom will be added
						factory.getOWLSubClassOfAxiom( // create "subClassOf" axiom
								newEntityClass, // subclass
								factory.getOWLThing() // superclass = owl:Thing
						));
			}

			// save explanation (description and alternative labels)
			saveComment(ontology, newEntityClass, entity.getDescription());
			saveLabel(ontology, newEntityClass, entity.getLabel());

			// register IRI
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, entity, newEntityClass.getIRI());

			// update cache
			this.getObjectEntityClassesCache().put(entity, newEntityClass);
		}
	}

	/**
	 * This method fills {@link #getMetaEntityCache()} with correct values. It must
	 * be called after
	 * {@link #saveObjectEntitiesClasses(MultiEntityBayesianNetwork, OWLOntology)}
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : this parameter will be ignored.
	 * @deprecated meta entities are not used in PR-OWL2 definitions anymore
	 */
	protected void saveMetaEntities(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		// ontology is ignored, because it will not be updated

		// fill cache with default types (at least XSD:boolean is necessary)
		this.getMetaEntityCache().put(TypeContainer.typeBoolean.getName(),
				OWL2Datatype.XSD_BOOLEAN.getIRI().toString());

		// fill cache with user-provided types
		for (Type type : mebn.getTypeContainer().getListOfTypes()) {
			if (TypeContainer.typeBoolean.equals(type)) {
				// ignore boolean, because it was already added
				continue;
			}
			try {
				// obtain the Entity related to type
				ObjectEntity objectEntity = mebn.getObjectEntityContainer().getObjectEntityByType(type);
				if (objectEntity == null) {
					try {
						Debug.println(this.getClass(), type
								+ " was not considered an ObjectEntity, so it's going to be ignored in meta-entity's cache.");
					} catch (Throwable t) {
						t.printStackTrace();
					}
					continue;
				}
				// getMetaEntityCache maps the name of type to a string representation of the
				// URI of an Entity related to such type
				this.getMetaEntityCache().put(type.getName(), // key of getMetaEntityCache
						this.getObjectEntityClassesCache().get(objectEntity).asOWLClass().getIRI().toURI().toString() // use
																														// cache
																														// to
																														// extract
																														// URI
																														// of
																														// entity
				);
			} catch (NullPointerException e) {
				throw new IllegalArgumentException("No URI for the Entity related to " + type + " was found.", e);
			}
		}

	}

	/**
	 * This method fills the cache with built in RV data. We need to fill this cache
	 * because the cache works as a map from MEBN built in RVs to PR-OWL2 built in
	 * RVs (which may) have different names.
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : ontology containing built in rv individuals
	 */
	protected void saveBuiltInRV(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		// prefix of PR-OWL2 definition
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager();

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// TODO avoid hard coding like this

		this.getBuiltInRVCache().put("and", factory.getOWLNamedIndividual("and", prowl2Prefix));
		this.getBuiltInRVCache().put("equalto", factory.getOWLNamedIndividual("equalTo", prowl2Prefix)); // the case is
																											// different
		this.getBuiltInRVCache().put("iff", factory.getOWLNamedIndividual("iff", prowl2Prefix));
		this.getBuiltInRVCache().put("implies", factory.getOWLNamedIndividual("implies", prowl2Prefix));
		this.getBuiltInRVCache().put("not", factory.getOWLNamedIndividual("not", prowl2Prefix));
		this.getBuiltInRVCache().put("or", factory.getOWLNamedIndividual("or", prowl2Prefix));
		this.getBuiltInRVCache().put("exists", factory.getOWLNamedIndividual("exists", prowl2Prefix));
		this.getBuiltInRVCache().put("forAll", factory.getOWLNamedIndividual("forAll", prowl2Prefix)); // the case is
																										// different
	}

	/**
	 * This method fills the ontology with boolean RV data.
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 */
	protected void saveBooleanRVStates(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		// just register the boolean IRIs
		this.registerBooleanRVIRIs(mebn, ontology);
	}

	/**
	 * Just registers the IRIs of boolean entities to
	 * {@link IRIAwareMultiEntityBayesianNetwork#addIRIToMEBN(MultiEntityBayesianNetwork, Object, IRI)}
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 */
	public void registerBooleanRVIRIs(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		// false -> http://www.w3.org/2001/XMLSchema#boolean
		IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn,
				mebn.getBooleanStatesEntityContainer().getFalseStateEntity(),
				ontology.getOWLOntologyManager().getOWLDataFactory().getBooleanOWLDatatype().getIRI());

		// true -> http://www.w3.org/2001/XMLSchema#boolean
		IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn,
				mebn.getBooleanStatesEntityContainer().getTrueStateEntity(),
				ontology.getOWLOntologyManager().getOWLDataFactory().getBooleanOWLDatatype().getIRI());

		// absurd -> http://www.pr-owl.org/pr-owl2.owl#absurd
		IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn,
				mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity(),
				IRI.create(PROWL2_NAMESPACEURI + "#" + ABSURD_INDIVIDUAL));

	}

	/**
	 * This method fills the ontology with input node's data. This version does not
	 * allow complex input nodes yet, so it uses only SimpleMExpression
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 */
	protected void saveGenerativeInputNodes(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		PrefixManager prowl2Prefix = this.getDefaultPrefixManager();
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (InputNode generativeInputNode : mfrag.getInputNodeList()) {
				OWLIndividual generativeInputNodeIndividual = this.getGenerativeInputCache().get(generativeInputNode);

				// get MExpression related to generativeInputNode. Create axiom if it does not
				// exist
				OWLIndividual mExpressionIndividual = factory.getOWLNamedIndividual(
						IPROWL2ModelUser.MEXPRESSION_PREFIX + generativeInputNode.getName(), currentPrefix);

				// assert that MExpression exists.
				if (!ontology.containsIndividualInSignature(mExpressionIndividual.asOWLNamedIndividual().getIRI(),
						Imports.INCLUDED)) {
					// add axiom to create mExpressionIndividual as individual of SimpleMExpression
					ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLClassAssertionAxiom(
							factory.getOWLClass(IPROWL2ModelUser.MEXPRESSION, prowl2Prefix), mExpressionIndividual));
					// we cannot use SimpleMExpression because some input nodes may have compound
					// arguments
				}

				// hasMExpression

				// Add and commit axiom which asserts generativeInputNode ->
				// hasMExpressionProperty -> mExpressionIndividual
				ontology.getOWLOntologyManager().addAxiom( // add axiom and commit
						ontology, // where to add axiom
						factory.getOWLObjectPropertyAssertionAxiom( // create axiom linking 2 individuals with a
																	// property
								factory.getOWLObjectProperty(this.getHasMExpressionPropertyName(), prowl2Prefix), // hasMExpression
								generativeInputNodeIndividual, // subject
								mExpressionIndividual // object
						));

				// add axiom: mExpressionIndividual -> isMExpressionOf ->
				// generativeInputNodeIndividual
				ontology.getOWLOntologyManager().addAxiom(ontology, // where to add axiom
						factory.getOWLObjectPropertyAssertionAxiom(
								factory.getOWLObjectProperty(this.getIsMExpressionOfPropertyName(), prowl2Prefix), // isMExpressionOf
								mExpressionIndividual, // subject
								generativeInputNodeIndividual // object
						));

				/* has Argument */
				if (generativeInputNode.getInputInstanceOf() != null) {
					if (generativeInputNode.getInputInstanceOf() instanceof IResidentNode) {
						ResidentNodePointer pointer = generativeInputNode.getResidentNodePointer();
						OrdinaryVariable[] ovArray = pointer.getOrdinaryVariableArray();
						for (int i = 0; i < ovArray.length; i++) {
							this.saveOrdinaryVariableArgument(ovArray[i], mExpressionIndividual, generativeInputNode,
									i + 1, mebn, ontology);
						}
					} else {
						// TODO instanceof BuiltInRV
					}
				}

				/* has Possible Values */

				if (generativeInputNode.getInputInstanceOf() != null) {
					this.saveInputPossibleValues(mExpressionIndividual, generativeInputNode, mebn, ontology);
				}

				// comments are already included in saveMTheoryAndMFrags
			}
		}

	}

	/**
	 * This method handles the possible values of an input node. This is done
	 * basically by linking an input node to an existing random variable (e.g. a
	 * random variable referenced by an resident node or an built-in node). If the
	 * input node points to a single resident node (this is the default), it uses
	 * the possible values of the pointed resident node. It assumes
	 * {@link #getCategoricalStatesCache()} and {@link #getRandomVariableCache()}
	 * are already filled. This version does not handle
	 * 
	 * @param mExpressionIndividual : individual (of MExpression) to be updated.
	 *                              This MExpression is linked to a individual of
	 *                              GenerativeInputNode by isMExpressionOf object
	 *                              property.
	 * @param generativeInputNode   : this is the input node being read
	 * @param mebn                  : object containing residentNode and
	 *                              generativeInputNode
	 * @param ontology              : object containing
	 *                              generativeInputNodeIndividual
	 */
	protected void saveInputPossibleValues(OWLIndividual mExpressionIndividual, InputNode generativeInputNode,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		// extract prefixes
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager();

		// extract factory to get axioms and other references to owl elements
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// check if input node is pointing to a single resident node, and if so, extract
		// the resident node
		if ((generativeInputNode.getInputInstanceOf() != null)
				&& (generativeInputNode.getInputInstanceOf() instanceof IResidentNode)) {
			// this is pointing to a single resident node, so extract it
			IResidentNode residentNode = (IResidentNode) generativeInputNode.getInputInstanceOf();
			// use cache to extract the random variable related to the resident node
			OWLIndividual randomVariableIndividual = this.getRandomVariableCache().get(residentNode);
			if (randomVariableIndividual == null) {
				throw new IllegalStateException(
						"This method expects the random variable of " + residentNode + " to be cached, but it is not.");
			}
			// link mExpressionIndividual (input node) to the extracted random variable
			// (resident). This should automatically input node's type
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(
							factory.getOWLObjectProperty(TYPEOFMEXPRESSION, prowl2Prefix), mExpressionIndividual,
							randomVariableIndividual));
			// link inverse object property as well
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(
							factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, prowl2Prefix), randomVariableIndividual,
							mExpressionIndividual));
		} else {
			// TODO handle Built-in or complex FOL expressions...
			try {
				Debug.println(this.getClass(), generativeInputNode
						+ " is not pointing to a single resident node. This version is going to ignore such input nodes nodes.");
			} catch (Throwable t) {
				t.printStackTrace();
			}
		}
	}

	/**
	 * This method fills the ontology with context node's data. This method expects
	 * that {@link #getContextCache()} is filled.
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 * @see #saveMTheoryAndMFrags(MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected void saveContextNodes(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix for PR-OWL2 definitions
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology); // prefix for this ontology

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// iterate on context nodes of each mfrag
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (ContextNode contextNode : mfrag.getContextNodeList()) {
				// extract from cache
				OWLIndividual contextNodeIndividual = this.getContextCache().get(contextNode);

				// extract formula and save it
				NodeFormulaTree formulaNode = contextNode.getFormulaTree();
				if (formulaNode != null) {
					// create individual of mexpression in current ontology
					OWLIndividual mExpressionIndividual = factory
							.getOWLNamedIndividual(MEXPRESSION_PREFIX + contextNode.getName(), currentPrefix);
					// assure that individual exists
					ontology.getOWLOntologyManager().addAxiom(ontology, // where to add axiom
							factory.getOWLClassAssertionAxiom( // type of mExpressionIndividual is MExpression
									factory.getOWLClass(MEXPRESSION, prowl2Prefix), mExpressionIndividual));
					// link individual to context node using hasMExpression
					ontology.getOWLOntologyManager().addAxiom(ontology,
							factory.getOWLObjectPropertyAssertionAxiom(
									factory.getOWLObjectProperty(HASMEXPRESSION, prowl2Prefix), contextNodeIndividual,
									mExpressionIndividual));
					// inverse property of hasMExpression is isMExpressionOf
					ontology.getOWLOntologyManager().addAxiom(ontology,
							factory.getOWLObjectPropertyAssertionAxiom(
									factory.getOWLObjectProperty(ISMEXPRESSIONOF, prowl2Prefix), mExpressionIndividual,
									contextNodeIndividual));
					// fill mExpression with FOL expressions
					this.saveNodeFormula(formulaNode, mExpressionIndividual, contextNode, mebn, ontology);
				}

				// save possible values
				this.saveContextPossibleValues(contextNodeIndividual, contextNode, mebn, ontology);

				// comments were already saved in saveMTheoryAndMFrags
			}
		}
	}

	/**
	 * This method is just a placeholder. In PR-OWl2, we do not need to explicitly
	 * define the possible values of a context node or input node, because it
	 * inherits it from the random variable.
	 * 
	 * @param contextNodeIndividual The individual owl for the node
	 * @param contextNode           The node that have the possible values
	 * @param mebn
	 * @param ontology
	 */
	protected void saveContextPossibleValues(OWLIndividual contextNodeIndividual, ContextNode contextNode,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
//    	// check if context node is pointing to a single resident node, and if so, extract the resident node
//		if( (generativeInputNode.getInputInstanceOf() != null ) && (generativeInputNode.getInputInstanceOf() instanceof ResidentNode) ){
//			// this is pointing to a single resident node, so extract it
//			ResidentNode residentNode = (ResidentNode)generativeInputNode.getInputInstanceOf(); 
//			// use cache to extract the random variable related to the resident node
//			OWLIndividual randomVariableIndividual = this.getRandomVariableCache().get(residentNode);	
//			if (randomVariableIndividual == null) {
//				throw new IllegalStateException("This method expects the random variable of " + residentNode + " to be cached, but it is not.");
//			}
//			// link mExpressionIndividual (input node) to the extracted random variable (resident). This should automatically input node's type
//			ontology.getOWLOntologyManager().addAxiom(
//					ontology, 
//					factory.getOWLObjectPropertyAssertionAxiom(
//							factory.getOWLObjectProperty(TYPEOFMEXPRESSION, prowl2Prefix), 
//							mExpressionIndividual, 
//							randomVariableIndividual
//					)
//			);
//			// link inverse object property as well
//			ontology.getOWLOntologyManager().addAxiom(
//					ontology, 
//					factory.getOWLObjectPropertyAssertionAxiom(
//							factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, prowl2Prefix), 
//							randomVariableIndividual,
//							mExpressionIndividual 
//					)
//			);
//		} else {
//			//TODO handle Built-in or complex FOL expressions... 
//			try {
//				Debug.println(this.getClass(), generativeInputNode + " is not pointing to a single resident node. This version is going to ignore such input nodes nodes.");
//			} catch (Throwable t) {
//				t.printStackTrace();
//			}
//		} 

//    	/*has possible values */
//		OWLObjectProperty hasPossibleValuesProperty = (OWLObjectProperty)owlModel.getOWLObjectProperty("hasPossibleValues"); 	
//		for(Entity possibleValue: node.getPossibleValueList()){
//			if(possibleValue instanceof CategoricalStateEntity)
//			individual.addPropertyValue(hasPossibleValuesProperty, this.mapCategoricalStates.get(possibleValue)); 
//			else{ //boolean states entity
//				individual.addPropertyValue(hasPossibleValuesProperty, this.mapBooleanStatesEntity.get(possibleValue)); 
//			}
//		}
	}

	/**
	 * Create the PR-OWL structure for the formula of a context node. It expects
	 * {@link #getDomainResidentCache()} and {@link #getBuiltInRVCache()} are
	 * filled.
	 * 
	 * @param formulaNode           Root of the tree of the formula
	 * @param mExpressionIndividual OWL individual for the context node
	 * @param node                  : node containing formulaNode. This parameter
	 *                              and formulaNode are mostly used as a pivot for
	 *                              recursive calls. This parameter is particularly
	 *                              used by this method only for extracting names.
	 * @param mebn                  : object where MEBN data will be extracted from.
	 * @param ontology              : object representing OWL ontology, where MEBN
	 *                              data will be filled in.
	 * @see #saveBuiltInRV(MultiEntityBayesianNetwork, OWLOntology)
	 * @see #saveMTheoryAndMFrags(MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected void saveNodeFormula(NodeFormulaTree formulaNode, OWLIndividual mExpressionIndividual, INode node,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix for PR-OWL2 definitions
//		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);	// prefix for this ontology

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		if ((formulaNode.getTypeNode() == EnumType.SIMPLE_OPERATOR)
				|| (formulaNode.getTypeNode() == EnumType.QUANTIFIER_OPERATOR)) {

			if (formulaNode.getNodeVariable() instanceof BuiltInRV) {

				// because built in rvs are boolean nodes, assure that mexpression is boolean
				// mexpression
				ontology.getOWLOntologyManager().addAxiom(ontology, // where to add axiom
						factory.getOWLClassAssertionAxiom( // type of mExpressionIndividual is MExpression
								factory.getOWLClass(BOOLEANMEXPRESSION, prowl2Prefix), mExpressionIndividual));

				// extract Built-In from cache
				OWLIndividual builtInIndividual = this.getBuiltInRVCache()
						.get(((BuiltInRV) (formulaNode.getNodeVariable())).getName());

				if (builtInIndividual == null) {
					return; // PR-OWL 2 has no name for it here; the check of the conditions stops the save (#3564)
				}

				// add axiom: mExpressionIndividual -> typeOfMexpression -> builtInIndividual
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLObjectPropertyAssertionAxiom(
								factory.getOWLObjectProperty(TYPEOFMEXPRESSION, prowl2Prefix), mExpressionIndividual,
								builtInIndividual));
				// add inverse property too
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLObjectPropertyAssertionAxiom(
								factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, prowl2Prefix), builtInIndividual,
								mExpressionIndividual));

				int argNumber = 0; // this is a counter for arguments of context nodes

				// fill Arguments (i.e. children of context node's formula tree)
				for (NodeFormulaTree child : formulaNode.getChildren()) {

					/*
					 * An argument of a context node can be one of the following types: - Ordinary
					 * Variable - Node (Domain Resident Node) - Entity - Exemplar
					 */
					argNumber++; // arguments in PR-OWL ontologies starts from 1
					if (child.getTypeNode() == EnumType.OPERAND) {

						switch (child.getSubTypeNode()) {

						case NOTHING:
							// do not save empty argument, because an argument with no content results in an
							// invalide OWL ontology
//    						this.saveEmptySimpleArgRelationship(contextIndividual, contextNode.getName(), argNumber , mebn, ontology);
							break;

						case OVARIABLE:
							this.saveOrdinaryVariableArgument((OrdinaryVariable) (child.getNodeVariable()),
									mExpressionIndividual, node, argNumber, mebn, ontology);
							break;

						case NODE:
							if (child.getNodeVariable() instanceof ResidentNodePointer) {
								this.saveArgumentUsingResidentNodePointer((ResidentNodePointer) child.getNodeVariable(),
										mExpressionIndividual, node, argNumber, mebn, ontology);
							} else {
								// TODO other cases?
							}
							break;

						case ENTITY: // we assume that if an argument is an Entity, then it must be a constant value
							Entity constant = Conditions.entity(child);
							if (this.isWritable(constant, mebn)) {
								this.saveConstantArgument(constant, mExpressionIndividual, node,
									argNumber, mebn, ontology);
							}
							break;

						default:
//    						this.saveEmptySimpleArgRelationship(mExpressionIndividual, contextNode, argNumber, mebn, ontology );
							break;

						}

					} else if ((child.getTypeNode() == EnumType.SIMPLE_OPERATOR)
							|| (child.getTypeNode() == EnumType.QUANTIFIER_OPERATOR)) {
						this.saveArgumentAsBuiltInRV(mExpressionIndividual, node, argNumber, child, mebn, ontology);
					} else {
						// TODO evaluate other cases...
//						saveEmptySimpleArgRelationship(contextNodeIndividual, contextNode.getName(), argNumber );
					}
				}
			} else { // it is not using a built-in node...
				try {
					Debug.println(this.getClass(), node + " is not using a built in node.");
				} catch (Throwable t) {
					t.printStackTrace();
				}
			}
		} else if ((formulaNode.getTypeNode() == EnumType.OPERAND)
				&& (formulaNode.getSubTypeNode() == EnumSubType.NODE)) {

			// the type is a random variable linked to a resident node. Extract the resident
			// node
			ResidentNodePointer pointer = (ResidentNodePointer) formulaNode.getNodeVariable();
			IResidentNode residentNode = pointer.getResidentNode();

			// Extract such random variable using cache
			OWLIndividual randomVariableIndividual = this.getRandomVariableCache().get(residentNode);
			if (randomVariableIndividual == null) {
				throw new IllegalStateException(residentNode
						+ " is not cached. Please, call saveDomainResidentNodes before calling saveNodeFormula.");
			}

			// axiom: mExpressionIndividual -> typeOfMExpression -> RANDOMVARIABLE
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(
							factory.getOWLObjectProperty(TYPEOFMEXPRESSION, prowl2Prefix), mExpressionIndividual,
							randomVariableIndividual));
			// fill inverse as well
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(
							factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, prowl2Prefix), randomVariableIndividual,
							mExpressionIndividual));

			// the possible values are inherent from the resident node's random variable.
			Collection<Entity> possibleValues = residentNode.getPossibleValueList();

			// check if resident is boolean. We assume no node can be boolean and
			// categorical at same time (so we just check the first possible state)
			if (possibleValues != null && !possibleValues.isEmpty()
					&& possibleValues.iterator().next().getType().equals(TypeContainer.typeBoolean)) {
				// If resident node is a boolean node, so the mExpressionIndividual is a
				// BooleanMExpression
				ontology.getOWLOntologyManager().addAxiom(ontology, // where to add axiom
						factory.getOWLClassAssertionAxiom( // type of mExpressionIndividual is MExpression
								factory.getOWLClass(BOOLEANMEXPRESSION, prowl2Prefix), mExpressionIndividual));
			}

			// Save the arguments
			OrdinaryVariable[] oVariableArray = pointer.getOrdinaryVariableArray();
			for (int i = 0; i < oVariableArray.length; i++) {
				if (oVariableArray[i] != null) {
					// by using null as "node", we force this method to use mExpressionIndividual to
					// generate unique name
					this.saveOrdinaryVariableArgument(oVariableArray[i], mExpressionIndividual, null, i + 1, mebn,
							ontology);
				} else {
					// do not create empty argument, because it will generate inconsistent OWL
					// ontology
//					this.saveEmptySimpleArgRelationship(contextNodeIndividual, contextNodeIndividual.getName(), i + 1); 
				}
			}
		} else {
			try {
				Debug.println(this.getClass(), node + " is using an unknown formula.");
			} catch (Throwable t) {
				t.printStackTrace();
			}
		}
	}

	/**
	 * This method creates and fills arguments of mExpressionIndividual using
	 * builtInRVs
	 * 
	 * @param mExpressionIndividual : owl individual to be updated
	 * @param node                  : node linked to mExpressionIndividual
	 * @param argNumber             : it represents the order of appearance of the
	 *                              current argument
	 * @param formulaNode           : it represents a FOL formula (in a tree-like
	 *                              abstraction)
	 * @param mebn                  : mebn containing node and formulaTree
	 * @param ontology              : ontology containing mExpressionIndividual
	 */
	protected void saveArgumentAsBuiltInRV(OWLIndividual mExpressionIndividual, INode node, int argNumber,
			NodeFormulaTree formulaNode, MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		// prepare prefixes
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix for PR-OWL2 definitions
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology); // prefix for this ontology

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// create argument as an MExpressionArgument
		OWLIndividual argumentIndividual = factory
				.getOWLNamedIndividual(node.getName() + ARGUMENT_NUMBER_SEPARATOR + argNumber, currentPrefix);

		// assure argumentIndividual's type is MExpressionArgument (arguments
		// representing a node of a FOL expression)
		ontology.getOWLOntologyManager().addAxiom(ontology, factory
				.getOWLClassAssertionAxiom(factory.getOWLClass(MEXPRESSIONARGUMENT, prowl2Prefix), argumentIndividual));

		// axiom: mExpressionIndividual -> hasArgument -> argumentIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(HASARGUMENT, prowl2Prefix), mExpressionIndividual, argumentIndividual));
		// fill inverse as well
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(ISARGUMENTOF, prowl2Prefix), argumentIndividual, mExpressionIndividual));

		// set hasArgumentNumber (which specifies the order of the argument)
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(
				factory.getOWLDataProperty(HASARGUMENTNUMBER, prowl2Prefix), argumentIndividual, argNumber));

		// this is the name of the inner mExpression, which will be used as a parameter
		// for an inner class posteriory (that's why its set as final)
		final String innerMExpressionName = node.getName() + ARGUMENT_NUMBER_SEPARATOR + argNumber
				+ INNERMEXPRESSION_SUFFIX;

		// create inner MExpression
		OWLIndividual innerMExpression = factory.getOWLNamedIndividual(innerMExpressionName, currentPrefix);
		// we do not need to set it as BooleanMExpression, because the recursive call to
		// saveNodeFormula will do so, but assure it is an MExpression
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLClassAssertionAxiom(factory.getOWLClass(MEXPRESSION, prowl2Prefix), innerMExpression));

		// axiom: innerMExpression -> isTypeOfArgumentIn -> argumentIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(ISTYPEOFARGUMENTIN, prowl2Prefix), innerMExpression, argumentIndividual));
		// fill inverse as well
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(TYPEOFARGUMENT, prowl2Prefix), argumentIndividual, innerMExpression));

		// do recursive call to fill inner MExpression using a simple stub node as pivot
		this.saveNodeFormula(formulaNode, innerMExpression, new INode() { // a stub node using default values and name
																			// == innerMExpressionName
			public String getName() {
				return innerMExpressionName;
			} // this is the only important data to be passed recursivelly
				// other fields/methods are not going to be used

			public void setStates(List<String> states) {
			}

			public void setStateAt(String state, int index) {
			}

			public void setParentNodes(List<INode> parents) {
			}

			public void setName(String name) {
			}

			public void setDescription(String text) {
			}

			public void setChildNodes(List<INode> children) {
			}

			public void removeStateAt(int index) {
			}

			public void removeParentNode(INode parent) {
			}

			public void removeLastState() {
			}

			public void removeChildNode(INode child) {
			}

			public int getType() {
				return 0;
			}

			public int getStatesSize() {
				return 0;
			}

			public String getStateAt(int index) {
				return null;
			}

			public List<INode> getParentNodes() {
				return null;
			}

			public String getDescription() {
				return null;
			}

			public List<INode> getChildNodes() {
				return null;
			}

			public List<INode> getAdjacentNodes() {
				return null;
			}

			public void appendState(String state) {
			}

			public void addParentNode(INode parent) throws InvalidParentException {
			}

			public void addChildNode(INode child) throws InvalidParentException {
			}
		}, mebn, ontology);
	}

	/**
	 * Fill constant argument using categorical entities or boolean states. It
	 * assumes {@link #getCategoricalStatesCache()} is already filled.
	 * 
	 * @param constantState         : state to be used as a content of the argument.
	 *                              E.g. {@link CategoricalStateEntity},
	 *                              {@link BooleanStateEntity}, etc.
	 * @param mExpressionIndividual : MExpression representing node
	 * @param node                  : node containing the original argument
	 *                              (categoricalState).
	 * @param argNumber             : a number for ordering.
	 * @param mebn                  : mebn containing node and categoricalState
	 * @param ontology              : ontology containing mExpressionIndividual
	 * @see #saveCategoricalStates(MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected void saveConstantArgument(Entity constantState, OWLIndividual mExpressionIndividual, INode node,
			int argNumber, MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		// TODO create a method so that we can save literals as constant arguments as
		// well

		// prepare prefixes
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix of PR-OWL2 definition ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology); // prefix of current ontology

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// get argument (it will create a new one if nothing is found)
		OWLIndividual argumentIndividual = factory
				.getOWLNamedIndividual(node.getName() + ARGUMENT_NUMBER_SEPARATOR + argNumber, currentPrefix);

		// assure that argumentIndividual is a constant argument
		ontology.getOWLOntologyManager().addAxiom(ontology, factory
				.getOWLClassAssertionAxiom(factory.getOWLClass(CONSTANTARGUMENT, prowl2Prefix), argumentIndividual));

		// axiom: mExpressionIndividual -> hasArgument -> argumentIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(HASARGUMENT, prowl2Prefix), mExpressionIndividual, argumentIndividual));
		// fill inverse as well
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(ISARGUMENTOF, prowl2Prefix), argumentIndividual, mExpressionIndividual));

		// constant states a
		if (constantState instanceof CategoricalStateEntity) {
			// axiom: argumentIndividual -> typeOfArgument -> constantState
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(
							factory.getOWLObjectProperty(TYPEOFARGUMENT, prowl2Prefix), argumentIndividual,
							this.getCategoricalStatesCache().get(constantState)));
			// fill inverse as well
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(
							factory.getOWLObjectProperty(ISTYPEOFARGUMENTIN, prowl2Prefix),
							this.getCategoricalStatesCache().get(constantState), argumentIndividual));
		} else if (constantState instanceof BooleanStateEntity) {
			// test if we are explicitly setting a value as absurd (this is semantically
			// invalid, but sintatically valid)
			if (mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity().equals(constantState)) {
				// absurd cannot be converted to XSD:boolean data type. In such case, we should
				// link to "absurd" (an individual of Absurd)
				OWLNamedIndividual absurdIndividual = factory.getOWLNamedIndividual(ABSURD_INDIVIDUAL, prowl2Prefix);
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLObjectPropertyAssertionAxiom(
								factory.getOWLObjectProperty(TYPEOFARGUMENT, prowl2Prefix), argumentIndividual,
								absurdIndividual));
				// fill inverse as well
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLObjectPropertyAssertionAxiom(
								factory.getOWLObjectProperty(ISTYPEOFARGUMENTIN, prowl2Prefix), absurdIndividual,
								argumentIndividual));
			} else { // this is not "absurd" -> use XSD:boolean datatype
				// axiom: argumentIndividual -> typeOfDataArgument -> (boolean)constantState
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLDataPropertyAssertionAxiom(
								factory.getOWLDataProperty(TYPEOFDATAARGUMENT, prowl2Prefix), argumentIndividual,
								Boolean.parseBoolean(((BooleanStateEntity) constantState).getName()) // convert
																										// booleanStateEntity
																										// to boolean
						));
			}
		} else {
			IRI iri = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, constantState);
			OWLNamedIndividual individual = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLNamedIndividual(iri);
			// axiom: argumentIndividual -> typeOfArgument -> constantState
			ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
					factory.getOWLObjectProperty(TYPEOFARGUMENT, prowl2Prefix), argumentIndividual, individual));
			// fill inverse as well
			ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
					factory.getOWLObjectProperty(ISTYPEOFARGUMENTIN, prowl2Prefix), individual, argumentIndividual));
		}

		// axiom: argumentIndividual -> hasArgumentNumber -> argNumber
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(
				factory.getOWLDataProperty(HASARGUMENTNUMBER, prowl2Prefix), argumentIndividual, argNumber));
	}

	/**
	 * This method fills an argument using data from a resident node pointer. It
	 * assumes {@link #getRandomVariableCache()} and
	 * {@link #getDomainResidentCache()} are already filled.
	 * 
	 * @param residentNodePointer   : a indirect reference to a resident node
	 * @param mExpressionIndividual : owl individual to be filled with an argument
	 *                              (this MExpression is linked to node)
	 * @param node                  : node containing the arguments to be read
	 * @param argNumber             : a number identifying the order of the current
	 *                              argument
	 * @param mebn                  : mebn containing node and residentNodePointer
	 * @param ontology              : ontology containing mExpressionIndividual
	 * @see #saveDomainResidentNodes(MultiEntityBayesianNetwork, OWLOntology)
	 * @see #saveMTheoryAndMFrags(MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected void saveArgumentUsingResidentNodePointer(ResidentNodePointer residentNodePointer,
			OWLIndividual mExpressionIndividual, INode node, int argNumber, MultiEntityBayesianNetwork mebn,
			OWLOntology ontology) {

		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix for PR-OWL2 definitions
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology); // prefix of this ontology

		// get factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// get OWL individual for argument (it will create a new one if nothing is
		// found)
		OWLIndividual argumentIndividual = factory
				.getOWLNamedIndividual(node.getName() + ARGUMENT_NUMBER_SEPARATOR + argNumber, currentPrefix);

		// Only MExpressionArgument can hold references to random variables related to a
		// resident node
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLClassAssertionAxiom(factory.getOWLClass(MEXPRESSIONARGUMENT, prowl2Prefix), // assure
																											// argumentIndividual
																											// is a
																											// subclass
																											// of
																											// MExpressionArgument
						argumentIndividual));

		// add axiom: argumentIndividual -> isArgumentOf -> mExpressionIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(ISARGUMENTOF, prowl2Prefix), argumentIndividual, mExpressionIndividual));
		// add inverse property as well
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(HASARGUMENT, prowl2Prefix), mExpressionIndividual, argumentIndividual));

		// fill hasArgumentNumber data property
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(
				factory.getOWLDataProperty(HASARGUMENTNUMBER, prowl2Prefix), argumentIndividual, argNumber));

		// the type of this argument (MExpressionArgument) is another MExpression
		OWLIndividual innerMExpression = factory.getOWLNamedIndividual(
				node.getName() + ARGUMENT_NUMBER_SEPARATOR + argNumber + INNERMEXPRESSION_SUFFIX, currentPrefix);

		// assure innerMExpression is a MExpression
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLClassAssertionAxiom(factory.getOWLClass(MEXPRESSION, prowl2Prefix), innerMExpression));

		// axiom: argumentIndividual -> typeOfArgument -> innerMExpression
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(TYPEOFARGUMENT, prowl2Prefix), argumentIndividual, innerMExpression));
		// fill inverse property too
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
				factory.getOWLObjectProperty(ISTYPEOFARGUMENTIN, prowl2Prefix), innerMExpression, argumentIndividual));

		// extract resident node's random variable's individual from cache
		OWLIndividual innerRandomVariableIndividual = this.getRandomVariableCache()
				.get(residentNodePointer.getResidentNode());
		if (innerRandomVariableIndividual == null) {
			throw new IllegalStateException(residentNodePointer.getResidentNode()
					+ "'s random variable is not cached. Call saveDomainResidentNodes before saving context nodes.");
		}

		// axiom: innerMExpression -> typeOfMExpression -> RESIDENT
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(
						factory.getOWLObjectProperty(TYPEOFMEXPRESSION, prowl2Prefix), innerMExpression,
						innerRandomVariableIndividual));
		// fill inverse property too
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(
						factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, prowl2Prefix), innerRandomVariableIndividual,
						innerMExpression));

		// there is no need to save possible values, because it is inherent from the
		// type of mexpression

		// Save the arguments of the new (inner) MExpression
		OrdinaryVariable[] oVariableArray = residentNodePointer.getOrdinaryVariableArray();
		for (int i = 0; i < oVariableArray.length; i++) {
			if (oVariableArray[i] == null) {
				// do not attempt to save empty argument, because it results in an invalid owl
				// ontology
//				this.saveEmptySimpleArgRelationship(innerContextNode, innerContextNode.getName(), i + 1); 
			} else {
				this.saveOrdinaryVariableArgument(oVariableArray[i], innerMExpression, null, i + 1, mebn, ontology);
			}
		}
	}

//	/**
//	 * Save an empty argument.
//	 * @param contextIndividual
//	 * @param name: The name of the node that has the argument. 
//	 * @param argNumber
//	 * @param mebn
//	 * @param ontology
//	 */
//	protected void saveEmptyArgument(
//			OWLIndividual individual, String name, int argNumber,
//			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
//		// TODO Auto-generated method stub
//		
//	}

	/**
	 * This method fills the ontology with resident node's data. It assumes
	 * {@link #getDomainResidentCache()} and {@link #getGenerativeInputCache()} are
	 * filled.
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 * @see #saveMTheoryAndMFrags(MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected void saveDomainResidentNodes(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix of PR-OWL2 definition ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology); // prefix of current ontology

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// iterate over resident nodes in mfrags
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (IResidentNode residentNode : mfrag.getResidentNodeList()) {
				// use cache to access OWL individuals
				OWLIndividual domainResIndividual = this.getDomainResidentCache().get(residentNode);

				// solve MExpression.
				// TODO this version assumes that Resident nodes can only have
				// SimpleMExpression, which may not true in a generic MEBN
//    			OWLClass simpleMExpressionClass = factory.getOWLClass(IPROWL2ModelUser.SIMPLEMEXPRESSION, prowl2Prefix);

				// get MExpression related to domainResIndividual. Create axiom if it does not
				// exist
				OWLIndividual mExpressionIndividual = factory.getOWLNamedIndividual(
						IPROWL2ModelUser.MEXPRESSION_PREFIX + residentNode.getName(), currentPrefix);

				// assert that MExpression exists.
				if (!ontology.containsIndividualInSignature(mExpressionIndividual.asOWLNamedIndividual().getIRI(),
						Imports.INCLUDED)) {
					// add axiom to create mExpressionIndividual as individual of SimpleMExpression
					ontology.getOWLOntologyManager().addAxiom(ontology,
							factory.getOWLClassAssertionAxiom(
									factory.getOWLClass(IPROWL2ModelUser.SIMPLEMEXPRESSION, prowl2Prefix),
									mExpressionIndividual));
					// we assume resident nodes have only ordinary variables as arguments (so we can
					// safely use SimpleMExpression without asserting arguments)
				}

				// hasMExpression

				// Add and commit axiom which asserts domainResIndividual ->
				// hasMExpressionProperty -> mExpressionIndividual
				ontology.getOWLOntologyManager().addAxiom( // add axiom and commit
						ontology, // where to add axiom
						factory.getOWLObjectPropertyAssertionAxiom( // create axiom linking 2 individuals with a
																	// property
								factory.getOWLObjectProperty(this.getHasMExpressionPropertyName(), prowl2Prefix), // hasMExpression
								domainResIndividual, // subject
								mExpressionIndividual // object
						));

				// add axiom: mExpressionIndividual -> isMExpressionOf -> domainResIndividual
				ontology.getOWLOntologyManager().addAxiom(ontology, // where to add axiom
						factory.getOWLObjectPropertyAssertionAxiom(
								factory.getOWLObjectProperty(this.getIsMExpressionOfPropertyName(), prowl2Prefix), // isMExpressionOf
								mExpressionIndividual, // subject
								domainResIndividual // object
						));

				/* hasArgument */
				try {
					Debug.println("Filling arguments of " + domainResIndividual);
				} catch (Throwable t) {
					t.printStackTrace();
				}
				int argumentNumber = 1; // this number is used in PR-OWL2 ontologies to store the order of arguments
				for (OrdinaryVariable ovArgument : residentNode.getOrdinaryVariableList()) {
					this.saveOrdinaryVariableArgument(ovArgument, mExpressionIndividual, residentNode, argumentNumber,
							mebn, ontology);
					argumentNumber++;
				}

				/* hasParent */
				try {
					Debug.println(this.getClass(), "Filling parents of " + domainResIndividual);
				} catch (Throwable t) {
					t.printStackTrace();
				}
				OWLObjectProperty hasParentProperty = factory.getOWLObjectProperty(HASPARENT, prowl2Prefix);

				// add parents that are resident nodes
				for (IResidentNode residentNodeParent : residentNode.getResidentNodeFatherList()) {
					OWLIndividual residentNodeParentIndividual = this.getDomainResidentCache().get(residentNodeParent);
					// add axiom
					ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
							hasParentProperty, domainResIndividual, residentNodeParentIndividual));
				}

				// add parents that are input nodes
				for (InputNode inputNodeParent : residentNode.getParentInputNodesList()) {
					OWLIndividual inputNodeParentIndividual = this.getGenerativeInputCache().get(inputNodeParent);
					// add axiom
					ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
							hasParentProperty, domainResIndividual, inputNodeParentIndividual));
				}

				// typeOfMExpression (RandomVariable or BooleanRandomVariable)
				this.saveResidentPossibleValues(mExpressionIndividual, residentNode, mebn, ontology);

				/* hasInputInstance */
				OWLObjectProperty hasInputInstanceProperty = factory.getOWLObjectProperty(HASINPUTINSTANCE,
						prowl2Prefix);
				try {
					Debug.println(this.getClass(), "Verifying input instances of " + residentNode);
				} catch (Throwable t) {
					t.printStackTrace();
				}
				// get all input nodes related to this resident node
				for (InputNode inputInstance : residentNode.getInputInstanceFromList()) {
					// use cache to extract input nodes
					OWLIndividual inputInstanceIndividual = this.getGenerativeInputCache().get(inputInstance);
					if (inputInstanceIndividual != null) {
						// axiom: domainResIndividual -> hasInputInstanceProperty ->
						// inputInstanceIndividual
						ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
								hasInputInstanceProperty, domainResIndividual, inputInstanceIndividual));
					}
				}

				/* hasProbabilityDistribution */
				OWLObjectProperty hasProbDist = factory.getOWLObjectProperty(HASPROBABILITYDISTRIBUTION, prowl2Prefix);
				try {
					Debug.println(this.getClass(), "Verifying probability distros of " + residentNode);
				} catch (Throwable t) {
					t.printStackTrace();
				}

				// extract class for LPDs using pseudocode (DeclarativeDistribution)
				OWLClass declarativeDist = factory.getOWLClass(IPROWL2ModelUser.DECLARATIVEDISTRIBUTION, prowl2Prefix);

				// get individual of DeclarativeDist
				OWLIndividual declarativeDistThisNode = factory
						.getOWLNamedIndividual(residentNode.getName() + DECLARATIVE_DISTRO_SUFIX, currentPrefix);

				// remove individual if it exists, because we want to overwrite an existing one,
				// instead of reusing all distributions
				if (ontology.containsIndividualInSignature(declarativeDistThisNode.asOWLNamedIndividual().getIRI(),
						Imports.INCLUDED)) {
					OWLEntityRemover remover = new OWLEntityRemover(Collections.singleton(ontology));
					declarativeDistThisNode.asOWLNamedIndividual().accept(remover);
					ontology.getOWLOntologyManager().applyChanges(remover.getChanges());
					declarativeDistThisNode = factory
							.getOWLNamedIndividual(residentNode.getName() + DECLARATIVE_DISTRO_SUFIX, currentPrefix);
				}

				// add axiom forcing that declarativeDistThisNode has declarativeDist as its
				// type
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLClassAssertionAxiom(declarativeDist, declarativeDistThisNode));

				/* hasDeclaration */
				OWLDataProperty hasDeclaration = factory.getOWLDataProperty(HASDECLARATION, prowl2Prefix);
				OWLDataProperty isRepresentedAs = factory.getOWLDataProperty(ISREPRESENTEDAS, prowl2Prefix);
				if (residentNode.getTableFunction() != null) {
					// add axiom: declarativeDistThisNode -> hasDeclaration ->
					// residentNode.getTableFunction()
					ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(
							hasDeclaration, declarativeDistThisNode, residentNode.getTableFunction()));

					// add axiom: domainResIndividual -> hasProbabilityDistribution ->
					// declarativeDistThisNode
					ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
							hasProbDist, domainResIndividual, declarativeDistThisNode));

					// add axiom: declarativeDistThisNode -> isRepresentedAs ->
					// residentNode.getTableFunctionSyntax()
					if (residentNode.getTableFunctionSyntax() != null
							&& !residentNode.getTableFunctionSyntax().trim().isEmpty()) {
						ontology.getOWLOntologyManager().addAxiom(ontology,
								factory.getOWLDataPropertyAssertionAxiom(isRepresentedAs, declarativeDistThisNode,
										residentNode.getTableFunctionSyntax().trim()));
					}
				}

				// OBS. comments are already inserted in saveMTheoryAndMFrags

			}
		}
	}

	/**
	 * This method creates the possible values of a resident node, which is
	 * encapsulated in a MExpression. It assumes
	 * {@link #getCategoricalStatesCache()}, {@link #getMetaEntityCache()} and
	 * {@link #getObjectEntityClassesCache()} are filled. This version does not
	 * allow boolean states, categorical states and other states living togather in
	 * a single node (i.e. if a node is declared as a boolean node, it must contain
	 * only boolean values; if it points to an entity, it must not point to anything
	 * else).
	 * 
	 * @param mExpressionIndividual : MExpression to be updated
	 * @param resident              : node containing possible values
	 * @param mebn                  : MEBN containing the node
	 * @param ontology              : ontology containing mExpressionIndividual
	 * @see #saveCategoricalStates(MultiEntityBayesianNetwork, OWLOntology)
	 * @see #saveMetaEntities(MultiEntityBayesianNetwork, OWLOntology)
	 * @see #saveObjectEntitiesClasses(MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected void saveResidentPossibleValues(OWLIndividual mExpressionIndividual, IResidentNode resident,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		try {
			Debug.println(this.getClass(), "Verifying possible values of " + resident);
		} catch (Throwable t) {
			t.printStackTrace();
		}

		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix of PR-OWl2 ontology definition
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology); // prefix of current ontology

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// extract owl properties to be used

		// typeOfMExpression (it points to either RandomVariable or
		// BooleanRandomVariable) and its inverse
		OWLObjectProperty typeOfMExpression = factory.getOWLObjectProperty(TYPEOFMEXPRESSION, prowl2Prefix);
		OWLObjectProperty isTypeOfMExpression = factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, prowl2Prefix);

		// hasPossibleValues
		OWLDataProperty hasPossibleValues = factory.getOWLDataProperty(HASPOSSIBLEVALUES, prowl2Prefix);

		// Extract container to check for boolean nodes
		BooleanStatesEntityContainer booleanStatesContainer = mebn.getBooleanStatesEntityContainer();

		// OBS. globally exclusivenesses are not present in PR-OWL 2 ontologies

		// check cache (which is also filled with aliases)
		OWLIndividual rv = getRandomVariableCache().get(resident);
		if (rv == null) {
			// Shall instantiate new rv

			/* Get RandomVariable class */
			OWLClass randomVariableClass = factory.getOWLClass(RANDOMVARIABLE, prowl2Prefix);
			/* Get BooleanRandomVariable class */
			OWLClass booleanRandomVariableClass = factory.getOWLClass(BOOLEANRANDOMVARIABLE, prowl2Prefix);

			// check if node is boolean
			for (StateLink state : resident.getPossibleValueLinkList()) {
				// this for is just to make sure we obtain the 1st non-null state
				if (state == null || state.getState() == null) {
					continue;
				}

				// ignore "absurd" because it can be non-boolean as well
				if (booleanStatesContainer.getAbsurdStateEntity().equals(state.getState())) {
					continue;
				}

				// at this point, found 1st non-null state.
				// check if this is boolean
				if (booleanStatesContainer.getTrueStateEntity().getType().equals(state.getState().getType())) {
					// connect node to boolean random variable class instead of general random
					// variable
					randomVariableClass = booleanRandomVariableClass;
				}

				// no need to check for other states, because nodes are either boolean or not
				break;
			}

			// get an instance of RandomVariable. This object will hold the currently
			// evaluated rv
			rv = factory.getOWLNamedIndividual(RANDOMVARIABLE_PREFIX + resident.getName(), currentPrefix);
			// specify that randomVariableClass is the class of rv, if it is not done
			// already
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLClassAssertionAxiom(randomVariableClass, rv));

			// add rv to cache
			this.getRandomVariableCache().put(resident, rv);
			// use same rv for all aliases
			for (IResidentNode alias : resident.getAllEquivalentNodesTransitive()) {
				this.getRandomVariableCache().put(alias, rv);
			}

			// save the default probability distribution in RandomVariable instead of saving
			// in ResidentNode
			this.saveRVDefaultProbabilityDistribution(rv, resident, mebn, ontology);

			// save mappings related to definesUncertaintyOf, isSubjectOf and isObjectOf
			this.saveMappingBetweenMEBNAndOWL(rv, resident, mebn, ontology);

			// remove all axioms which refers to "hasPossibleValues" data property
			// assertions
			ontology.getOWLOntologyManager().removeAxioms(ontology, ontology.dataPropertyAssertionAxioms(rv).filter(
					axiom -> hasPossibleValues.getIRI().equals(axiom.getProperty().asOWLDataProperty().getIRI())));

			// iterate over links to possible values
			for (StateLink stateLink : resident.getPossibleValueLinkList()) {
				boolean isCategorical = false; // if it is using categorical entity, set it to true

				// solve link
				Entity state = stateLink.getState();

				// ignore the absurd "boolean" state because in PR-OWL2 the "absurd" is not a
				// boolean state anymore and it is an implicit state (so we do not need to
				// explicitly add it to ontology)
				if (mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity().equals(state)) {
					// the "absurd" state is implicitly added to all RVs
					continue;
				}

				if ((state instanceof CategoricalStateEntity) || (state instanceof ObjectEntity)) {
					if (mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity().equals(state)) {
						continue;
					}
					// do different behavior depending on the type of state
					if (state instanceof CategoricalStateEntity) {
						isCategorical = true;
						if (!mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity().getName()
								.equalsIgnoreCase(state.getName())) {
							// this is a "normal" categorical state. Extract it
							OWLIndividual owlState = this.getCategoricalStatesCache().get(state);
							if (owlState == null) {
								throw new IllegalStateException(
										"getCategoricalStatesCache must be filled before calling this method: saveResidentPossibleValues");
							}
							// fill hasPossibleValues as an URI
							ontology.getOWLOntologyManager().addAxiom( // add axiom and commit
									ontology, // where to add axiom
									factory.getOWLDataPropertyAssertionAxiom(hasPossibleValues, // data property to use
											rv, // where to add data property
											factory.getOWLLiteral(
													owlState.asOWLNamedIndividual().getIRI().toURI().toString(),
													OWL2Datatype.XSD_ANY_URI) // URI literal
									));
						} else {
							// this is a categorical state representing the "absurd" state
							// the "absurd" state is implicitly added to all RVs
						}
					} else { // ObjectEntity, thus it points to an unknown quantity of possible values
						// Extract uri of the owl object being pointed
						String uriString = this.getMetaEntityCache().get(((ObjectEntity) state).getType().getName());
						if (uriString != null) {
							// fill hasPossibleValues as an URI
							ontology.getOWLOntologyManager().addAxiom( // add axiom and commit
									ontology, // where to add axiom
									factory.getOWLDataPropertyAssertionAxiom(hasPossibleValues, // data property to use
											rv, // where to add data property
											factory.getOWLLiteral(uriString, OWL2Datatype.XSD_ANY_URI) // URI literal
									));
						}
					}
				} else if (state instanceof BooleanStateEntity) { // boolean
					// force booleanRandomVariableClass to be the class of rv
//				ontology.getOWLOntologyManager().addAxiom(ontology,
//						factory.getOWLClassAssertionAxiom(booleanRandomVariableClass, rv));
					// it is not necessary to specify possible value, because BOOLEANRANDOMVARIABLE
					// adds XSD:boolean automatically
				} else {
					try {
						Debug.println(this.getClass(),
								"Error: Invalid State - " + state.getName() + " in resident node " + resident);
					} catch (Throwable t) {
						t.printStackTrace();
					}
					continue; // ignore and go on
				}

				if (!isCategorical) {
					// OBS. we break the loop because this version does not allow mixed types of
					// states in a single node (except categorical or absurd)
					break;
				}
			}
		}

		// link rv to mExpressionIndividual using typeOfMExpression.
		// this will reuse existing rv if this is an alias of another resident node
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(typeOfMExpression, mExpressionIndividual, rv));
		// link mExpressionIndividual to rv using isTypeOfMExpression (inverse of
		// typeOfMExpression)
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(isTypeOfMExpression, rv, mExpressionIndividual));
	}

	/**
	 * This method saves the "definesUncertaintyOf", "isSubjectIn" and "isObjectIn"
	 * properties. This method will fill the contents of
	 * {@link #getMappingArgumentCache()}
	 * 
	 * @param rvIndividual : random variable to be updated
	 * @param resident     : node related to random variable
	 * @param mebn         : MEBN containing the resident node
	 * @param ontology     : ontology containing rvIndividual
	 * @see #saveResidentPossibleValues(OWLIndividual, ResidentNode,
	 *      MultiEntityBayesianNetwork, OWLOntology)
	 * @see IPROWL2ModelUser#DEFINESUNCERTAINTYOF
	 * @see IPROWL2ModelUser#ISSUBJECTIN
	 * @see IPROWL2ModelUser#ISOBJECTIN
	 * @see #getMappingArgumentCache()
	 */
	protected void saveMappingBetweenMEBNAndOWL(OWLIndividual rvIndividual, IResidentNode resident,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		// assertion
		if (ontology == null || resident == null || rvIndividual == null) {
			try {
				Debug.println(this.getClass(),
						"Attempted to call \"saveMappingBetweenMEBNAndOWL\" with a null argument: rv = " + rvIndividual
								+ ", resident = " + resident + ", mebn = " + mebn);
			} catch (Throwable t) {
				t.printStackTrace();
			}
			return;
		}

		// if mebn == null, extract mebn from resident
		if (resident.getMFrag() != null) {
			mebn = resident.getMFrag().getMultiEntityBayesianNetwork();
		}
		if (mebn == null) {
			try {
				Debug.println(this.getClass(),
						"Could not extract MEBN in \"saveMappingBetweenMEBNAndOWL\" because argument was null and "
								+ resident + " was not connected to a MEBN.");
			} catch (Throwable t) {
				t.printStackTrace();
			}
			return;
		}

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// extract prefix
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix of prowl2 definitions
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology); // prefix of current ontology

		// save definesUncertaintyOf if it exists
		if (mebn != null) {
			IRI owlPropertyIRI = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(mebn, resident);
			if (owlPropertyIRI != null) {
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLDataPropertyAssertionAxiom(
								factory.getOWLDataProperty(DEFINESUNCERTAINTYOF, prowl2Prefix), // definesUncertaintyOf
								rvIndividual, // subject
								factory.getOWLLiteral(owlPropertyIRI.toURI().toString(), OWL2Datatype.XSD_ANY_URI) // literal^anyURI
						));
			}
		}

		// iterate on arguments in order to extract mappings from
		// IRIAwareMultiEntityBayesianNetwork
		for (Argument argument : resident.asResidentNode().getArgumentList()) {
			// Note: we are not inserting arguments in order of argNumber, but
			// argument.getArgNumber() and argumentIndividual->hasArgumentNumber must be the
			// same
			// check argument and argNumber consistency
			if (argument == null || argument.getArgNumber() < 1) {
				try {
					Debug.println(this.getClass(), "Could not extract argNumber from argument = " + argument
							+ " in node = " + resident + ", but we'll keep trying to save other MappingArguments.");
				} catch (Throwable t) {
					t.printStackTrace();
				}
				continue; // ignore
			}

			// create individual of MappingArgument
			OWLNamedIndividual argumentIndividual = factory.getOWLNamedIndividual(
					rvIndividual.asOWLNamedIndividual().getIRI().getFragment() + ARGUMENT_NUMBER_SEPARATOR
							+ argument.getArgNumber(), // <nameOfRV>_<Number>
					currentPrefix);

			// extract MappingArgument class
			OWLClass mappingArgumentClass = factory.getOWLClass(MAPPINGARGUMENT, prowl2Prefix);

			// make sure argumentIndividual is a MappingArgument
			if (!ontology.containsIndividualInSignature(argumentIndividual.getIRI(), Imports.INCLUDED)
//					|| !argumentIndividual.getTypes(ontology).contains(mappingArgumentClass)
			) {
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLClassAssertionAxiom(mappingArgumentClass, argumentIndividual) // typeOf
																									// argumentIndividual
																									// = MappingArgument
				);
			}

			// set random rvIndividual -> hasArgument -> argumentIndividual
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(factory.getOWLObjectProperty(HASARGUMENT, prowl2Prefix), // hasArgument
							rvIndividual, // subject
							argumentIndividual // object
					));
			// set inverse: argumentIndividual -> isArgumentOf -> rvIndividual
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(factory.getOWLObjectProperty(ISARGUMENTOF, prowl2Prefix), // isArgumentOf
							argumentIndividual, // subject
							rvIndividual // object
					));

			// set argumentIndividual -> hasArgumentNumber -> argument.getArgNumber()
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLDataPropertyAssertionAxiom(
							factory.getOWLDataProperty(HASARGUMENTNUMBER, prowl2Prefix), // hasArgumentNumber
							argumentIndividual, // subject
							factory.getOWLLiteral(argument.getArgNumber()) // data
					));

			// extract IRI of the mapped owl property (try isObjectIn first)
			Collection<IRI> mappedIRIs = IRIAwareMultiEntityBayesianNetwork.getIsObjectFromMEBN(mebn, argument);
			if (mappedIRIs != null) {
				// we expect that size of mappedIRIs is 1, but we can stil save all of them
				// anyway
				for (IRI iri : mappedIRIs) {
					if (iri != null) {
						ontology.getOWLOntologyManager().addAxiom(ontology,
								factory.getOWLDataPropertyAssertionAxiom(
										factory.getOWLDataProperty(ISOBJECTIN, prowl2Prefix), // isObjectIn
										argumentIndividual, // subject
										factory.getOWLLiteral(iri.toURI().toString(), OWL2Datatype.XSD_ANY_URI) // literal^anyURI
								));
					}
				}
			}

			// extract other IRIs of the mapped owl property (now, let's try isSubjectIn)
			mappedIRIs = IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(mebn, argument);
			if (mappedIRIs != null) {
				// we expect that size of mappedIRIs is 1, but we can stil save all of them
				// anyway
				for (IRI iri : mappedIRIs) {
					if (iri != null) {
						ontology.getOWLOntologyManager().addAxiom(ontology,
								factory.getOWLDataPropertyAssertionAxiom(
										factory.getOWLDataProperty(ISSUBJECTIN, prowl2Prefix), // isSubjectIn
										argumentIndividual, // subject
										factory.getOWLLiteral(iri.toURI().toString(), OWL2Datatype.XSD_ANY_URI) // literal^anyURI
								));
					}
				}
			}

			// add to cache
			if (this.getMappingArgumentCache() != null) {
				this.getMappingArgumentCache().put(resident, argumentIndividual);
			}
		}
	}

	/**
	 * This method saves the default probability distribution of a random variable.
	 * 
	 * @param rvIndividual : random variable to be updated
	 * @param resident     : node related to random variable
	 * @param mebn         : MEBN containing the resident node
	 * @param ontology     : ontology containing rvIndividual
	 * @see #saveResidentPossibleValues(OWLIndividual, ResidentNode,
	 *      MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected void saveRVDefaultProbabilityDistribution(OWLIndividual rvIndividual, IResidentNode resident,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		// TODO Auto-generated method stub
		Debug.println(getClass(), "saveRVDefaultProbabilityDistribution is not implemented yet");
	}

	/**
	 * This is a utility method for saving simple arguments (i.e. arguments
	 * consisting of an ordinary variable only). It assumes
	 * {@link #getOrdinaryVariableCache()} is filled.
	 * 
	 * @param ovArgument            : ordinary variable of the argument
	 * @param mExpressionIndividual : owl individual to update. It is supposed to be
	 *                              an individual of MExpression.
	 * @param node                  : original node containing argument (e.g.
	 *                              {@link IResidentNode}, {@link InputNode}...).
	 *                              This is used maily to extract the name. If null,
	 *                              mExpressionIndividual will be used to create the
	 *                              name.
	 * @param argumentNumber        : a number for ordering purpose.
	 * @param mebn                  : MEBN containing the node.
	 * @param ontology              : ontology containing owlIndividual This version
	 *                              only allows OrdinaryVariableArgument. TODO allow
	 *                              ConstantArgument, MExpressionArgument or
	 *                              ExemplarArgument
	 * @see #saveMTheoryAndMFrags(MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected void saveOrdinaryVariableArgument(OrdinaryVariable ovArgument, OWLIndividual mExpressionIndividual,
			INode node, int argumentNumber, MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		// TODO initial assertions

		PrefixManager prowl2Prefix = this.getDefaultPrefixManager(); // prefix of PR-OWL2 definition ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology); // prefix of current ontology

		// the name of new argument
		String nameOfArgumentIndividual = "";
		if (node == null) {
			nameOfArgumentIndividual = this.extractName(mExpressionIndividual); // use MExpression's name as a base
		} else {
			nameOfArgumentIndividual = node.getName(); // use node's name as a base
		}
		nameOfArgumentIndividual += IPROWL2ModelUser.ARGUMENT_NUMBER_SEPARATOR + argumentNumber; // add suffix to name
																									// of argument

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// hasArgument
		OWLObjectProperty hasArgumentProperty = factory.getOWLObjectProperty(this.getHasArgumentPropertyName(),
				prowl2Prefix);

		// this version only allows OrdinaryVariableArgument
		OWLClass argumentClass = factory.getOWLClass(ORDINARYVARIABLEARGUMENT, prowl2Prefix);

		// get new argument
		OWLIndividual argumentIndividual = factory.getOWLNamedIndividual(nameOfArgumentIndividual, currentPrefix);

		// specify that argumentClass is the type of argumentIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLClassAssertionAxiom(argumentClass, argumentIndividual));

		// add axiom: mExpressionIndividual -> hasArgument -> argumentIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology, factory
				.getOWLObjectPropertyAssertionAxiom(hasArgumentProperty, mExpressionIndividual, argumentIndividual));

		// add axiom: argumentIndividual -> typeOfArgument -> ovArgument
		if (ovArgument != null) {
			// extract owl individual representing the ordinary variable ovArgument
			OWLIndividual oVariableIndividual = this.getOrdinaryVariableCache().get(ovArgument);
			if (oVariableIndividual == null) {
				throw new IllegalStateException("Ordinary variable " + ovArgument
						+ " is expected to be in cache. Please call saveMTheoryAndMFrags before saveSimpleArgRelationship");
			}
			// create and commit axiom
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(
							factory.getOWLObjectProperty(TYPEOFARGUMENT, prowl2Prefix), // typeOfArgument
							argumentIndividual, // subject
							oVariableIndividual // object
					));
			// create and commit inverse
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(
							factory.getOWLObjectProperty(ISTYPEOFARGUMENTIN, prowl2Prefix), // typeOfArgument
							oVariableIndividual, argumentIndividual));
		}

		// add axiom: argumentIndividual -> isArgumentOf -> mExpressionIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(factory.getOWLObjectProperty(ISARGUMENTOF, prowl2Prefix), // isArgumentOf
						argumentIndividual, // subject
						mExpressionIndividual // object
				));

		// add axiom: argumentIndividual -> hasArgumentNumber = argNumber
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLDataPropertyAssertionAxiom(factory.getOWLDataProperty(HASARGUMENTNUMBER, prowl2Prefix), // hasArgumentNumber
						argumentIndividual, // subject
						argumentNumber // object
				));

	}

	/**
	 * This method fills the ontology with mebn data (the MTheory, MFrags, and
	 * nodes), but the contents themselves will be saved at
	 * {@link #saveContextNodes(MultiEntityBayesianNetwork, OWLOntology)},
	 * {@link #saveDomainResidentNodes(MultiEntityBayesianNetwork, OWLOntology)},
	 * {@link #saveGenerativeInputNodes(MultiEntityBayesianNetwork, OWLOntology)},
	 * etc.
	 * 
	 * @param mebn     : object where MEBN data will be extracted from.
	 * @param ontology : object representing OWL ontology, where MEBN data will be
	 *                 filled in.
	 */
	protected void saveMTheoryAndMFrags(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		// extract PR-OWL 2 prefix
		PrefixManager prowl2PrefixManager = this.getDefaultPrefixManager();

		// create prefix for this ontology
		PrefixManager currentPrefixManager = this.getOntologyPrefixManager(ontology);

		// extract mtheory class
		OWLClass mTheoryClass = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IPROWL2ModelUser.MTHEORY, prowl2PrefixManager);

		// check if individual exists
		// OBS. it is easier to return all instances of MTheory and perform a search,
		// because OWLAPI's owl data factory only looks for an individual given its
		// prefix
		// (thus it does not look for individuals of all possible prefixes/context).
		Optional<? extends OWLIndividual> mTheoryIndividual = getOWLIndividuals(mTheoryClass, ontology)
				.filter(ind -> mebn.getName().equals(extractName(ind))).findAny();
		if (!mTheoryIndividual.isPresent()) {
			// if this individual is new, create it using current prefix manager (prefix of
			// THIS ontology - not PR-OWL2 prefix)
			mTheoryIndividual = Optional.of(ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLNamedIndividual(mebn.getName(), currentPrefixManager));
			// Create an axiom that assures that mTheoryIndividual is an individual of
			// mTheoryClass
			OWLClassAssertionAxiom classAssertion = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLClassAssertionAxiom(mTheoryClass, mTheoryIndividual.get());
			// add axiom to ontology
			ontology.getOWLOntologyManager().addAxiom(ontology, classAssertion);
		}

		Debug.println(this.getClass(), "MTheory = " + mebn.getName());

		// add comment and label
		if (mTheoryIndividual.isPresent()) {
			OWLIndividual individual = mTheoryIndividual.get();
			this.saveComment(ontology, individual, mebn.getDescription());
			this.saveLabel(ontology, individual, mebn.getLabel());
			// register IRI
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, mebn, individual.asOWLNamedIndividual().getIRI());
		}

		/* hasMFrag */

		// extract hasMFrag object property
		OWLObjectProperty hasMFragProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLObjectProperty(this.getHasMFragObjectProperty(), prowl2PrefixManager);

		// iterate over mfrags in mebn
		if (mebn.getDomainMFragList() != null) {
			for (MFrag domainMFrag : mebn.getDomainMFragList()) {
				if (domainMFrag == null || domainMFrag.getName() == null
						|| (domainMFrag.getName().trim().length() <= 0)) {
					continue; // avoid saving anonymous MFrag
				}
				// extract DomainMFrag Class
				OWLClass domainMFragClass = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLClass(IPROWL2ModelUser.DOMAINMFRAG, prowl2PrefixManager);

				try {
					Debug.println(this.getClass(), "Domain_MFrag = " + domainMFrag.getName());
				} catch (Throwable t) {
					t.printStackTrace();
				}

				// check if individual exists in cache.
				OWLIndividual domainMFragIndividual = this.getMFragCache().get(domainMFrag);
				if (domainMFragIndividual == null) {
					// if new, create it
					domainMFragIndividual = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLNamedIndividual(
							SaverPrOwlIO.MFRAG_NAME_PREFIX + domainMFrag.getName(), currentPrefixManager);
					// Create an axiom that assures that domainMFragIndividual is an individual of
					// domainMFragClass
					OWLClassAssertionAxiom classAssertion = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLClassAssertionAxiom(domainMFragClass, domainMFragIndividual);
					// add axiom to ontology
					ontology.getOWLOntologyManager().addAxiom(ontology, classAssertion);
				}

				// put to cache
				this.getMFragCache().put(domainMFrag, domainMFragIndividual);

				// register IRI
				IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, domainMFrag,
						domainMFragIndividual.asOWLNamedIndividual().getIRI());

				// link mTheoryIndividual to domainMFragIndividual using hasMFragProperty
				// property and commit axiom
				ontology.getOWLOntologyManager().addAxiom(ontology,
						ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
								hasMFragProperty, mTheoryIndividual.get(), domainMFragIndividual));
				// link inverse
				ontology.getOWLOntologyManager()
						.addAxiom(ontology,
								ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
										ontology.getOWLOntologyManager().getOWLDataFactory()
												.getOWLObjectProperty(ISMFRAGOF, prowl2PrefixManager),
										domainMFragIndividual, mTheoryIndividual.get()));

				// add comment and label
				this.saveComment(ontology, domainMFragIndividual, domainMFrag.getDescription());
				this.saveLabel(ontology, domainMFragIndividual, domainMFrag.getLabel());

				/* hasResidentNode */
				OWLObjectProperty hasResidentNodeProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(this.getHasResidentNodeObjectPropertyName(), prowl2PrefixManager);
				OWLClass domainResClass = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLClass(IPROWL2ModelUser.DOMAINRESIDENT, prowl2PrefixManager);
				for (IResidentNode residentNode : domainMFrag.getResidentNodeList()) {
					try {
						Debug.println(this.getClass(), "Domain_Res = " + residentNode.getName());
					} catch (Throwable t) {
						t.printStackTrace();
					}
					if (residentNode == null || residentNode.getName() == null
							|| residentNode.getName().trim().length() <= 0) {
						// avoid anonimous
						continue;
					}
					// get individual
					OWLIndividual domainResIndividual = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLNamedIndividual(RESIDENT_NAME_PREFIX + residentNode.getName(), currentPrefixManager);
					// if new, add it to ontology and commit change
					ontology.getOWLOntologyManager().addAxiom(ontology, ontology.getOWLOntologyManager()
							.getOWLDataFactory().getOWLClassAssertionAxiom(domainResClass, domainResIndividual));
					// link domainMFragIndividual to domainResIndividual using
					// hasResidentNodeProperty and commit axiom
					ontology.getOWLOntologyManager().addAxiom(ontology,
							ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
									hasResidentNodeProperty, domainMFragIndividual, domainResIndividual));
					// link inverse
					ontology.getOWLOntologyManager().addAxiom(ontology,
							ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
									ontology.getOWLOntologyManager().getOWLDataFactory()
											.getOWLObjectProperty(ISRESIDENTNODEIN, prowl2PrefixManager),
									domainResIndividual, domainMFragIndividual));

					// add comment and label
					this.saveComment(ontology, domainResIndividual, residentNode.getDescription());
					if (residentNode instanceof ResidentNode) {
						this.saveLabel(ontology, domainResIndividual,
								((ResidentNode) residentNode).getAlternativeLabel());
					}

					// register IRI
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, residentNode,
							domainResIndividual.asOWLNamedIndividual().getIRI());

					// add node to cache
					this.getDomainResidentCache().put(residentNode, domainResIndividual);

				}

				/* hasInputNode */
				OWLObjectProperty hasInputNodeProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(this.getHasInputNodeObjectPropertyName(), prowl2PrefixManager);
				OWLClass generativeInputClass = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLClass(IPROWL2ModelUser.GENERATIVEINPUT, prowl2PrefixManager);
				for (InputNode inputNode : domainMFrag.getInputNodeList()) {
					try {
						Debug.println(this.getClass(), "Generative_input = " + inputNode.getName());
					} catch (Throwable t) {
						t.printStackTrace();
					}
					// get individual
					OWLIndividual generativeInputIndividual = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLNamedIndividual(inputNode.getName(), currentPrefixManager);
					// if new, add it to ontology and commit change
					ontology.getOWLOntologyManager().addAxiom(ontology,
							ontology.getOWLOntologyManager().getOWLDataFactory()
									.getOWLClassAssertionAxiom(generativeInputClass, generativeInputIndividual));
					// link domainMFragIndividual to generativeInputIndividual using
					// hasInputNodeProperty and commit axiom
					ontology.getOWLOntologyManager().addAxiom(ontology,
							ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
									hasInputNodeProperty, domainMFragIndividual, generativeInputIndividual));
					// link inverse
					ontology.getOWLOntologyManager().addAxiom(ontology,
							ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
									ontology.getOWLOntologyManager().getOWLDataFactory()
											.getOWLObjectProperty(ISINPUTNODEIN, prowl2PrefixManager),
									generativeInputIndividual, domainMFragIndividual));

					// add comment and label
					this.saveComment(ontology, generativeInputIndividual, inputNode.getDescription());
					this.saveLabel(ontology, generativeInputIndividual, inputNode.getAlternativeLabel());

					// register IRI
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, inputNode,
							generativeInputIndividual.asOWLNamedIndividual().getIRI());

					// update cache
					this.getGenerativeInputCache().put(inputNode, generativeInputIndividual);
				}

				/* hasContextNode */
				OWLObjectProperty hasContextNodeProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(this.getHasContextNodeObjectPropertyName(), prowl2PrefixManager);
				OWLClass contextClass = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLClass(IPROWL2ModelUser.CONTEXTNODE, prowl2PrefixManager);
				for (ContextNode contextNode : domainMFrag.getContextNodeList()) {
					// get individual
					OWLIndividual contextIndividual = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLNamedIndividual(contextNode.getName(), currentPrefixManager);
					// if new, add it to ontology and commit change
					ontology.getOWLOntologyManager().addAxiom(ontology, ontology.getOWLOntologyManager()
							.getOWLDataFactory().getOWLClassAssertionAxiom(contextClass, contextIndividual));
					// link domainMFragIndividual to contextIndividual using hasContextNodeProperty
					// and commit axiom
					ontology.getOWLOntologyManager().addAxiom(ontology,
							ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
									hasContextNodeProperty, domainMFragIndividual, contextIndividual));
					// link inverse
					ontology.getOWLOntologyManager().addAxiom(ontology,
							ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
									ontology.getOWLOntologyManager().getOWLDataFactory()
											.getOWLObjectProperty(ISCONTEXTNODEIN, prowl2PrefixManager),
									contextIndividual, domainMFragIndividual));

					// add comment and label
					this.saveComment(ontology, contextIndividual, contextNode.getDescription());
					this.saveLabel(ontology, contextIndividual, contextNode.getAlternativeLabel());

					// register IRI
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, contextNode,
							contextIndividual.asOWLNamedIndividual().getIRI());

					// update cache
					this.getContextCache().put(contextNode, contextIndividual);
				}

				/* hasOVariable */
				OWLObjectProperty hasOVariableProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectProperty(this.getHasOVariableObjectPropertyName(), prowl2PrefixManager);
				OWLClass oVariableClass = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLClass(IPROWL2ModelUser.ORDINARYVARIABLE, prowl2PrefixManager);

				/* isSubstitutedBy */
				OWLDataProperty isSubsByProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLDataProperty(this.getIsSubsByObjectPropertyName(), prowl2PrefixManager);

				for (OrdinaryVariable oVariable : domainMFrag.getOrdinaryVariableList()) {
					// Set variable name as "MFragName.OVName"
					OWLIndividual oVariableIndividual = ontology.getOWLOntologyManager().getOWLDataFactory()
							.getOWLNamedIndividual(oVariable.getMFrag().getName() + this.getOVariableScopeSeparator()
									+ oVariable.getName(), currentPrefixManager);
					// if new, add it to ontology and commit change
					ontology.getOWLOntologyManager().addAxiom(ontology, ontology.getOWLOntologyManager()
							.getOWLDataFactory().getOWLClassAssertionAxiom(oVariableClass, oVariableIndividual));
					// link domainMFragIndividual to oVariableIndividual using hasOVariableProperty
					// and commit axiom
					ontology.getOWLOntologyManager().addAxiom(ontology,
							ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
									hasOVariableProperty, domainMFragIndividual, oVariableIndividual));

					// update type
					if (oVariable.getValueType() != null) {
						// add axiom which links oVariableIndividual to <EntityName>^^AnyURI
						ontology.getOWLOntologyManager().addAxiom(ontology,
								ontology.getOWLOntologyManager().getOWLDataFactory().getOWLDataPropertyAssertionAxiom(
										isSubsByProperty, oVariableIndividual,
										ontology.getOWLOntologyManager().getOWLDataFactory().getOWLLiteral(
												((this.getMetaEntityCache()
														.get(oVariable.getValueType().getName()) == null)
																? this.extractName(ontology.getOWLOntologyManager()
																		.getOWLDataFactory().getOWLThing())
																: (this.getMetaEntityCache()
																		.get(oVariable.getValueType().getName()))),
												OWL2Datatype.XSD_ANY_URI)));
					}

					// add comment and label
					this.saveComment(ontology, oVariableIndividual, oVariable.getDescription());
					this.saveLabel(ontology, oVariableIndividual, oVariable.getAlternativeLabel());

					// register IRI
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, oVariable,
							oVariableIndividual.asOWLNamedIndividual().getIRI());

					// update cache
					this.getOrdinaryVariableCache().put(oVariable, oVariableIndividual);
				}
			}
		}

	}

	/**
	 * Delegates to {@link #saveComment(OWLOntology, OWLEntity, String)}
	 */
	public void saveComment(OWLOntology ontology, OWLIndividual ind, String description) {
		if (ind == null || description == null) {
			return;
		}
		try {
			this.saveComment(ontology, (OWLEntity) ind.asOWLNamedIndividual(), description);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Saves a description (comment) to ontology
	 * 
	 * @param ontology    : ontology to save
	 * @param entity      : where to insert the comment
	 * @param description : the comment to be written
	 */
	public void saveComment(OWLOntology ontology, OWLEntity entity, String description) {
		if (description == null || entity == null || ontology == null) {
			// don't save null description
			return;
		}

		if (entity.isAnonymous()) {
			throw new IllegalArgumentException("Current version does not support comments in anonymous individuals.");
		}

		// this is the RDFS_COMMENT property
		OWLAnnotationProperty commentProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLAnnotationProperty(OWLRDFVocabulary.RDFS_COMMENT.getIRI());

		// extract axioms of RDFS_COMMENT in order to delete them
		Stream<OWLAnnotationAssertionAxiom> axioms = EntitySearcher.getAnnotationAssertionAxioms(entity, ontology);

		// clean comments that were previously inserted
		if (axioms != null) {
			// use lambda expressions to delete existing comments
			axioms
					// only consider RDFS_COMMENT
					.filter(axiom -> axiom.getProperty().equals(commentProperty))
					// remove the axiom here
					.forEach(axiom -> ontology.removeAxiom(axiom));
		}

		// create comment annotation
		OWLAnnotation commentAnno = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLAnnotation(
				commentProperty,
				ontology.getOWLOntologyManager().getOWLDataFactory().getOWLLiteral(description.trim()));

		// create axiom to add annotation
		OWLAxiom commentAxiom = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLAnnotationAssertionAxiom(entity.getIRI(), commentAnno);

		// Add the axiom to the ontology
		ontology.getOWLOntologyManager().addAxiom(ontology, commentAxiom);

	}

	/**
	 * Delegates to {@link #saveLabel(OWLOntology, OWLEntity, String)}
	 */
	public void saveLabel(OWLOntology ontology, OWLIndividual ind, String label) {
		if (ind == null || label == null) {
			return;
		}
		try {
			this.saveLabel(ontology, (OWLEntity) ind.asOWLNamedIndividual(), label);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Saves an alternative label (rdfs:label) to ontology.
	 * 
	 * @param ontology : ontology to save
	 * @param entity   : where to insert the label
	 * @param label    : the label to be written
	 */
	public void saveLabel(OWLOntology ontology, OWLEntity entity, String label) {
		if (label == null || entity == null || ontology == null) {
			// don't save null
			return;
		}

		if (entity.isAnonymous()) {
			throw new IllegalArgumentException("Current version does not support labels in anonymous individuals.");
		}

		// this is the RDFS_LABEL property
		OWLAnnotationProperty labelProperty = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLAnnotationProperty(OWLRDFVocabulary.RDFS_LABEL.getIRI());

		// extract axioms of RDFS_LABEL in order to delete them
		Stream<OWLAnnotationAssertionAxiom> axioms = EntitySearcher.getAnnotationAssertionAxioms(entity, ontology);

		// clean labels that were previously inserted
		if (axioms != null) {
			// use lambda expressions to delete existing comments
			axioms
					// only consider RDFS_COMMENT
					.filter(axiom -> axiom.getProperty().equals(labelProperty))
					// remove the axiom here
					.forEach(axiom -> ontology.removeAxiom(axiom));
		}

		// create label annotation
		OWLAnnotation labelAnnotation = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLAnnotation(
				labelProperty, ontology.getOWLOntologyManager().getOWLDataFactory().getOWLLiteral(label.trim()));

		// create axiom to add annotation to individual
		OWLAxiom labelAxiom = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLAnnotationAssertionAxiom(entity.getIRI(), labelAnnotation);

		// Add the axiom to the ontology
		ontology.getOWLOntologyManager().addAxiom(ontology, labelAxiom);

	}

	/**
	 * This method clears all PR-OWL2 individuals, and all PR-OWL classes and
	 * properties, so that new ones can be inserted without forgetting to remove the
	 * old ones.
	 * 
	 * @param ontology
	 * @param mebn
	 */
	protected void clearAllPROWLOntologyObjects(OWLOntology ontology, MultiEntityBayesianNetwork mebn) {
		// prepare entity remover
		OWLEntityRemover entityRemover = new OWLEntityRemover(Collections.singleton(ontology));

		// clear PR-OWL individuals
		if (this.getPROWL2IndividualsExtractor() != null) {
			// initialize individuals extractor
			this.getPROWL2IndividualsExtractor().resetPROWL2IndividualsExtractor();
			// we call getPROWL2Individuals setting reasoner as null so that only asserted
			// individuals are returned

			this.getPROWL2IndividualsExtractor().getPROWL2Individuals(ontology, null).filter(ind -> ind.isNamed())
					.forEach(ind -> ind.asOWLNamedIndividual().accept(entityRemover));
		}

		// clear PR-OWL classes too
		this.getPROWLClasses(ontology).filter(cls -> cls.isOWLClass())
//			.peek(cls -> System.out.println(cls))
				.forEach(cls -> cls.asOWLClass().accept(entityRemover));

		// clear pr-owl object properties including the imports
		ontology.objectPropertiesInSignature(Imports.INCLUDED)
				.filter(property -> property.getIRI().getNamespace().startsWith(OLD_PROWL_NAMESPACEURI))
				.forEach(property -> property.accept(entityRemover));

		// clear pr-owl data properties as well
		ontology.dataPropertiesInSignature(Imports.INCLUDED)
				.filter(property -> property.getIRI().getNamespace().startsWith(OLD_PROWL_NAMESPACEURI))
				.forEach(property -> property.accept(entityRemover));

		// commit changes
		ontology.getOWLOntologyManager().applyChanges(entityRemover.getChanges());
	}

	/**
	 * @return the recursivelyAddedArgumentsOfMExpression
	 */
	protected Map<String, Argument> getRecursivelyAddedArgumentsOfMExpression() {
		return recursivelyAddedArgumentsOfMExpression;
	}

	/**
	 * @param recursivelyAddedArgumentsOfMExpression the
	 *                                               recursivelyAddedArgumentsOfMExpression
	 *                                               to set
	 */
	protected void setRecursivelyAddedArgumentsOfMExpression(
			Map<String, Argument> recursivelyAddedArgumentsOfMExpression) {
		this.recursivelyAddedArgumentsOfMExpression = recursivelyAddedArgumentsOfMExpression;
	}

	/**
	 * Requests for PR-OWL2-specific individuals will be delegated to this object.
	 * {@link #saveMebn(File, MultiEntityBayesianNetwork)} will use this object in
	 * order to clear old PR-OWL2 individuals before setting the new ones.
	 * 
	 * @return the prowl2IndividualsExtractor
	 */
	public IPROWL2IndividualsExtractor getPROWL2IndividualsExtractor() {
		return prowl2IndividualsExtractor;
	}

	/**
	 * Requests for PR-OWL2-specific individuals will be delegated to this object.
	 * {@link #saveMebn(File, MultiEntityBayesianNetwork)} will use this object in
	 * order to clear old PR-OWL2 individuals before setting the new ones.
	 * 
	 * @param prowl2IndividualsExtractor the prowl2IndividualsExtractor to set
	 */
	public void setPROWL2IndividualsExtractor(IPROWL2IndividualsExtractor prowl2IndividualsExtractor) {
		this.prowl2IndividualsExtractor = prowl2IndividualsExtractor;
	}

	/**
	 * This method is a facilitator to clear and initialize internal cache.
	 * 
	 * @see #getMapFilledInputNodes()
	 * @see #getRecursivelyAddedArgumentsOfMExpression()
	 * @see #getMFragCache()
	 * @see #getDomainResidentCache()
	 */
	public void resetCache() {

		try {
			this.setOntologyPrefixCache(new HashMap<>());
		} catch (Exception e) {
			e.printStackTrace();
		}

		try {
			// initialize some maps
			this.setMapFilledInputNodes(new HashMap<String, InputNode>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize some maps
			this.setRecursivelyAddedArgumentsOfMExpression(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}

		try {
			// initialize MFrag cache
			this.setMFragCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize ResidentNode cache
			this.setDomainResidentCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize InputNode cache
			this.setGenerativeInputCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize ContextNode cache
			this.setContextCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize MetaEntity cache
			this.setMetaEntityCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize Entity cache
			this.setObjectEntityClassesCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize ordinary variable cache
			// by the full name, "MFrag.variable": two variables of the same name are equal, and their hash codes can be equal too (#252)
			this.setOrdinaryVariableCache(new TreeMap<OrdinaryVariable, OWLIndividual>(Comparator.comparing(OrdinaryVariable::toString)));
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize categorical state entity's cache
			this.setCategoricalStatesCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize random variable's cache
			this.setRandomVariableCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize built in random variable's cache
			this.setBuiltInRVCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// initialize built in random variable's cache
			this.setRandomVariableIndividualToResidentNodeSetCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// MappingArgument's cache
			this.setMappingArgumentCache(new HashMap<>());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			// this will force the parser to be re-instantiated in the getter
			this.setOwlClassExpressionParserDelegator(null);
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
	}

	/**
	 * @return the randomVariableIndividualToResidentNodeSetCache
	 */
	protected Map<OWLIndividual, Set<IResidentNode>> getRandomVariableIndividualToResidentNodeSetCache() {
		return randomVariableIndividualToResidentNodeSetCache;
	}

	/**
	 * @param randomVariableIndividualToResidentNodeSetCache the
	 *                                                       randomVariableIndividualToResidentNodeSetCache
	 *                                                       to set
	 */
	protected void setRandomVariableIndividualToResidentNodeSetCache(
			Map<OWLIndividual, Set<IResidentNode>> randomVariableIndividualToResidentNodeSetCache) {
		this.randomVariableIndividualToResidentNodeSetCache = randomVariableIndividualToResidentNodeSetCache;
	}

	/**
	 * This map contains a temporary cache for MFrags and OWL individuals
	 * representing them.
	 * 
	 * @return the mfragCache
	 */
	protected Map<MFrag, OWLIndividual> getMFragCache() {
		return mfragCache;
	}

	/**
	 * This map contains a temporary cache for MFrags and OWL individuals
	 * representing them.
	 * 
	 * @param mfragCache the mfragCache to set
	 */
	protected void setMFragCache(Map<MFrag, OWLIndividual> mfragCache) {
		this.mfragCache = mfragCache;
	}

	/**
	 * This map contains a temporary cache for DomainResidentNodes and OWL
	 * individuals representing them.
	 * 
	 * @return the domainResidentCache
	 */
	protected Map<IResidentNode, OWLIndividual> getDomainResidentCache() {
		return domainResidentCache;
	}

	/**
	 * This map contains a temporary cache for DomainResidentNodes and OWL
	 * individuals representing them.
	 * 
	 * @param domainResidentCache the domainResidentCache to set
	 */
	protected void setDomainResidentCache(Map<IResidentNode, OWLIndividual> domainResidentCache) {
		this.domainResidentCache = domainResidentCache;
	}

	/**
	 * This map contains a temporary cache for {@link InputNode} and OWL individuals
	 * representing them.
	 * 
	 * @return the generativeInputCache
	 */
	protected Map<InputNode, OWLIndividual> getGenerativeInputCache() {
		return generativeInputCache;
	}

	/**
	 * This map contains a temporary cache for {@link InputNode} and OWL individuals
	 * representing them.
	 * 
	 * @param generativeInputCache the generativeInputCache to set
	 */
	protected void setGenerativeInputCache(Map<InputNode, OWLIndividual> generativeInputCache) {
		this.generativeInputCache = generativeInputCache;
	}

	/**
	 * This map contains a temporary cache for {@link ContextNode} and OWL
	 * individuals representing them.
	 * 
	 * @return the contextCache
	 */
	protected Map<ContextNode, OWLIndividual> getContextCache() {
		return contextCache;
	}

	/**
	 * This map contains a temporary cache for {@link ContextNode} and OWL
	 * individuals representing them.
	 * 
	 * @param contextCache the contextCache to set
	 */
	protected void setContextCache(Map<ContextNode, OWLIndividual> contextCache) {
		this.contextCache = contextCache;
	}

	/**
	 * This is just a map from meta entity label to its corresponding URI value.
	 * 
	 * @return the metaEntityCache
	 */
	protected Map<String, String> getMetaEntityCache() {
		return metaEntityCache;
	}

	/**
	 * This is just a map from meta entity label to its corresponding URI value.
	 * 
	 * @param metaEntityCache the metaEntityCache to set
	 */
	protected void setMetaEntityCache(Map<String, String> metaEntityCache) {
		this.metaEntityCache = metaEntityCache;
	}

	/**
	 * This map contains a temporary cache for {@link Entity} and OWL classes
	 * representing them.
	 * 
	 * @return the objectEntityClassesCache
	 */
	protected Map<Entity, OWLClassExpression> getObjectEntityClassesCache() {
		return objectEntityClassesCache;
	}

	/**
	 * This map contains a temporary cache for {@link Entity} and OWL classes
	 * representing them.
	 * 
	 * @param objectEntityClassesCache the objectEntityClassesCache to set
	 */
	protected void setObjectEntityClassesCache(Map<Entity, OWLClassExpression> objectEntityClassesCache) {
		this.objectEntityClassesCache = objectEntityClassesCache;
	}

	/**
	 * This map contains a temporary cache for {@link OrdinaryVariable} and OWL
	 * individuals representing them.
	 * 
	 * @return the ordinaryVariableCache
	 */
	protected Map<OrdinaryVariable, OWLIndividual> getOrdinaryVariableCache() {
		return ordinaryVariableCache;
	}

	/**
	 * This map contains a temporary cache for {@link OrdinaryVariable} and OWL
	 * individuals representing them.
	 * 
	 * @param ordinaryVariableCache the ordinaryVariableCache to set
	 */
	protected void setOrdinaryVariableCache(Map<OrdinaryVariable, OWLIndividual> ordinaryVariableCache) {
		this.ordinaryVariableCache = ordinaryVariableCache;
	}

	/**
	 * This map contains a temporary cache for {@link CategoricalStateEntity} and
	 * OWL individuals representing them.
	 * 
	 * @return the categoricalStatesCache
	 */
	protected Map<CategoricalStateEntity, OWLIndividual> getCategoricalStatesCache() {
		return categoricalStatesCache;
	}

	/**
	 * This map contains a temporary cache for {@link CategoricalStateEntity} and
	 * OWL individuals representing them.
	 * 
	 * @param categoricalStatesCache the categoricalStatesCache to set
	 */
	protected void setCategoricalStatesCache(Map<CategoricalStateEntity, OWLIndividual> categoricalStatesCache) {
		this.categoricalStatesCache = categoricalStatesCache;
	}

	/**
	 * This is the name of hasMExpression object property. The default value is
	 * {@link IPROWL2ModelUser#HASMEXPRESSION}
	 * 
	 * @return the hasMExpressionPropertyName
	 */
	public String getHasMExpressionPropertyName() {
		return hasMExpressionPropertyName;
	}

	/**
	 * This is the name of hasMExpression object property. The default value is
	 * {@link IPROWL2ModelUser#HASMEXPRESSION}
	 * 
	 * @param hasMExpressionPropertyName the hasMExpressionPropertyName to set
	 */
	public void setHasMExpressionPropertyName(String hasMExpressionPropertyName) {
		this.hasMExpressionPropertyName = hasMExpressionPropertyName;
	}

	/**
	 * @return the isMExpressionOfPropertyName
	 */
	public String getIsMExpressionOfPropertyName() {
		return isMExpressionOfPropertyName;
	}

	/**
	 * @param isMExpressionOfPropertyName the isMExpressionOfPropertyName to set
	 */
	public void setIsMExpressionOfPropertyName(String isMExpressionOfPropertyName) {
		this.isMExpressionOfPropertyName = isMExpressionOfPropertyName;
	}

	/**
	 * This is a cache for individuals of RandomVariable linked to a resident node.
	 * 
	 * @return the randomVariableCache
	 */
	protected Map<IResidentNode, OWLIndividual> getRandomVariableCache() {
		return randomVariableCache;
	}

	/**
	 * This is a cache for individuals of RandomVariable linked to a resident node.
	 * 
	 * @param randomVariableCache the randomVariableCache to set
	 */
	protected void setRandomVariableCache(Map<IResidentNode, OWLIndividual> randomVariableCache) {
		this.randomVariableCache = randomVariableCache;
	}

	/**
	 * This is a cache of individuals of built in RVs. It mapps a built in RV's name
	 * to an owl individual. This is filled in
	 * {@link #saveBuiltInRV(MultiEntityBayesianNetwork, OWLOntology)}
	 * 
	 * @return the builtInRVCache
	 */
	protected Map<String, OWLIndividual> getBuiltInRVCache() {
		return builtInRVCache;
	}

	/**
	 * This is a cache of individuals of built in RVs. It mapps a built in RV's name
	 * to an owl individual. This is filled in
	 * {@link #saveBuiltInRV(MultiEntityBayesianNetwork, OWLOntology)}
	 * 
	 * @param builtInRVCache the builtInRVCache to set
	 */
	protected void setBuiltInRVCache(Map<String, OWLIndividual> builtInRVCache) {
		this.builtInRVCache = builtInRVCache;
	}

	/**
	 * This mapper is used by this class in order to delegate requisitions
	 * associated to PR-OWL2 definition ontology (the PR-OWL2 base ontology) to
	 * another IRI (URI). If set to null, requisitions to the base ontology will be
	 * redirected to the default URI (i.e.
	 * {@link IPROWL2ModelUser#PROWL2_NAMESPACEURI}, which is availabe on Web). Use
	 * this IRI mapper if you want to indicate a local file (or another URI) as the
	 * default PR-OWL2 definition ontology.
	 * 
	 * @return the prowl2DefinitionIRIMapper
	 */
	public OWLOntologyIRIMapper getProwl2DefinitionIRIMapper() {
		return prowl2DefinitionIRIMapper;
	}

	/**
	 * This mapper is used by this class in order to delegate requisitions
	 * associated to PR-OWL2 definition ontology (the PR-OWL2 base ontology) to
	 * another IRI (URI). If set to null, requisitions to the base ontology will be
	 * redirected to the default URI (i.e.
	 * {@link IPROWL2ModelUser#PROWL2_NAMESPACEURI}, which is availabe on Web). Use
	 * this IRI mapper if you want to indicate a local file (or another URI) the
	 * default PR-OWL2 definition ontology.
	 * 
	 * @param prowl2DefinitionIRIMapper the prowl2DefinitionIRIMapper to set
	 */
	public void setProwl2DefinitionIRIMapper(OWLOntologyIRIMapper prowl2DefinitionIRIMapper) {
		this.prowl2DefinitionIRIMapper = prowl2DefinitionIRIMapper;
	}

	/**
	 * Adds {@link #getLocalPROWLIRIMapper()} (if not null) to the IRI mappers of the manager, once.
	 * 
	 * @param manager : manager that will resolve the owl:imports of PR-OWL 2 ontologies.
	 * @see LocalPROWLIRIMapper
	 */
	protected void addLocalPROWLIRIMapper(OWLOntologyManager manager) {
		OWLOntologyIRIMapper mapper = this.getLocalPROWLIRIMapper();
		if (manager == null || mapper == null) {
			return;
		}
		// just to avoid duplicate mapper
		manager.getIRIMappers().remove(mapper);
		manager.getIRIMappers().add(mapper);
	}

	/**
	 * This mapper resolves the PR-OWL 2 ontologies that PR-OWL 2 files import, other than the PR-OWL2 definition
	 * (see {@link #getProwl2DefinitionIRIMapper()}), to local copies. For example, files saved in PR-OWL2-SSBN
	 * format import {@link IPROWL2SSBNIO#PROWL2_SSBN_NAMESPACEURI}, which imports pr-owl2-base.owl. The saved
	 * imports declarations are not changed. If set to null, or if no local copy is found, these ontologies are read
	 * from their IRIs (i.e. from the Web).
	 * 
	 * @return the mapper. By default, a {@link LocalPROWLIRIMapper}.
	 */
	public OWLOntologyIRIMapper getLocalPROWLIRIMapper() {
		return localPROWLIRIMapper;
	}

	/**
	 * @param localPROWLIRIMapper : see {@link #getLocalPROWLIRIMapper()}. Null disables it.
	 */
	public void setLocalPROWLIRIMapper(OWLOntologyIRIMapper localPROWLIRIMapper) {
		this.localPROWLIRIMapper = localPROWLIRIMapper;
	}

	/**
	 * This is a path to an OWL file containing PR-OWL2 definitions. This path will
	 * be used in {@link #initialize()} so that
	 * {@link #getProwl2DefinitionIRIMapper()} will be pointing to a file in this
	 * path.
	 * 
	 * @return the prowl2ModelFilePath
	 */
	public String getPROWL2ModelFilePath() {
		return prowl2ModelFilePath;
	}

	/**
	 * This is a path to an OWL file containing PR-OWL2 definitions. This path will
	 * be used in {@link #initialize()} so that
	 * {@link #getProwl2DefinitionIRIMapper()} will be pointing to a file in this
	 * path.
	 * 
	 * @param prowl2ModelFilePath the prowl2ModelFilePath to set
	 */
	public void setPROWL2ModelFilePath(String prowl2ModelFilePath) {
		this.prowl2ModelFilePath = prowl2ModelFilePath;
	}

	/**
	 * This method will be used to fill
	 * {@link MultiEntityBayesianNetwork#getCategoricalStatesEntityContainer()}
	 * using values from {@link #getMapLoadedObjectEntityIndividuals()}. This is
	 * done in order to instruct MEBN to consider all object entity individuals as
	 * categorical entities as well. Note that owl:Thing is considered an entity as
	 * well, so direct instances of owl:Thing will also be inserted as categorical
	 * state entity
	 * 
	 * @see OWLAPICompatiblePROWLIO#loadCategoricalStateEntity(OWLOntology,
	 *      MultiEntityBayesianNetwork)
	 */
	protected Map<String, CategoricalStateEntity> loadCategoricalStateEntity(OWLOntology ontology,
			MultiEntityBayesianNetwork mebn) {

		Map<String, CategoricalStateEntity> ret = new HashMap<String, CategoricalStateEntity>();

		// extract individuals of object entities and iterate
		for (ObjectEntityInstance instance : this.getMapLoadedObjectEntityIndividuals().values()) {

			// create a categorical state
			CategoricalStateEntity state = mebn.getCategoricalStatesEntityContainer()
					.createCategoricalEntity(instance.getName());

			// the explanation (description and alternative label)
			state.setDescription(instance.getDescription());
			state.setLabel(instance.getLabel());

			try {
				IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, state,
						IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, instance));
			} catch (Exception e) {
				e.printStackTrace();
			}

			// we know name is supposed to be be marked as "used" already, but let's just
			// make it sure
			mebn.getNamesUsed().add(instance.getName());

			// fill the returning value
			ret.put(instance.getName(), state);

			try {
				Debug.println(this.getClass(), "Categorical State Entity Loaded: " + state);
			} catch (Throwable t) {
				t.printStackTrace();
			}
		}
		addStatesInAnotherCase(ontology, mebn, ret);
		return ret;
	}

	/**
	 * This is a cache for arguments (individuals of prowl2:MappingArgument) linked
	 * indirectly to a resident node (i.e. IResidentNode -> RandomVariable ->
	 * MappingArgument).
	 * 
	 * @return the mappingArgumentCache
	 */
	protected Map<IResidentNode, OWLIndividual> getMappingArgumentCache() {
		return mappingArgumentCache;
	}

	/**
	 * This is a cache for arguments (individuals of prowl2:MappingArgument) linked
	 * indirectly to a resident node (i.e. IResidentNode -> RandomVariable ->
	 * MappingArgument).
	 * 
	 * @param mappingArgumentCache the mappingArgumentCache to set
	 */
	protected void setMappingArgumentCache(Map<IResidentNode, OWLIndividual> mappingArgumentCache) {
		this.mappingArgumentCache = mappingArgumentCache;
	}

	/**
	 * This method uses cache (i.e. {@link #getOntologyPrefixCache()} ) to get the
	 * prefix manager. If {@link #getOntologyPrefixCache()} is set to null, it will
	 * not use a cache. If prefix manager is not cached, then it will delegate to
	 * {@link #getOntologyPrefixManager(OWLOntology)}
	 * 
	 * @return the cached prefix manager or the one obtained from
	 *         {@link #getProwlModelUserDelegator()}
	 * @see unbbayes.io.mebn.IPROWL2ModelUser#getOntologyPrefixManager(org.semanticweb.owlapi.model.OWLOntology)
	 */
	public PrefixManager getOntologyPrefixManager(OWLOntology ontology) {
		// value to return
		PrefixManager ret = null;
		// use cache if available
		if (this.getOntologyPrefixCache() != null) {
			ret = this.getOntologyPrefixCache().get(ontology);
			if (ret != null) {
				// found in cache. Return immediately
				return ret;
			}
		}
		// It was not found in cache. Just delegate...
		if (this.getProwlModelUserDelegator() != null) {
			ret = this.getProwlModelUserDelegator().getOntologyPrefixManager(ontology);
			// update cache if cache is available
			if (this.getOntologyPrefixCache() != null) {
				this.getOntologyPrefixCache().put(ontology, ret);
			}
			// return ret;
		}

		return ret;
	}

	/**
	 * @return the ontologyPrefixCache
	 */
	protected Map<OWLOntology, PrefixManager> getOntologyPrefixCache() {
		return ontologyPrefixCache;
	}

	/**
	 * @param ontologyPrefixCache the ontologyPrefixCache to set
	 */
	protected void setOntologyPrefixCache(Map<OWLOntology, PrefixManager> ontologyPrefixCache) {
		this.ontologyPrefixCache = ontologyPrefixCache;
	}

	/**
	 * Calls to {@link IPROWL2ModelUser} will be delegated to this object.
	 * 
	 * @return the prowlModelUserDelegator
	 */
	public IPROWL2ModelUser getProwlModelUserDelegator() {
		return prowlModelUserDelegator;
	}

	/**
	 * Calls to {@link IPROWL2ModelUser} will be delegated to this object.
	 * 
	 * @param prowlModelUserDelegator the prowlModelUserDelegator to set
	 */
	public void setProwlModelUserDelegator(IPROWL2ModelUser prowlModelUserDelegator) {
		this.prowlModelUserDelegator = prowlModelUserDelegator;
	}

	/**
	 * @return the resource. A new instance will be instantiated if no one was
	 *         specified.
	 * @see unbbayes.util.ResourceController
	 */
	public ResourceBundle getResource() {
		if (resource == null) {
			unbbayes.util.ResourceController.newInstance().getBundle(
					unbbayes.io.mebn.resources.IoMebnResources.class.getName(), Locale.getDefault(),
					this.getClass().getClassLoader());
		}
		return resource;
	}

	/**
	 * @param resource the resource to set
	 */
	public void setResource(ResourceBundle resource) {
		this.resource = resource;
	}

	/**
	 * Calls to {@link #getNonPROWLClasses(OWLOntology)} and
	 * {@link #resetNonPROWLClassExtractor()} will be delegated to this object
	 * 
	 * @return the nonPROWLClassExtractor
	 */
	public INonPROWLClassExtractor getNonPROWLClassExtractor() {
		return nonPROWLClassExtractor;
	}

	/**
	 * Calls to {@link #getNonPROWLClasses(OWLOntology)} and
	 * {@link #resetNonPROWLClassExtractor()} will be delegated to this object
	 * 
	 * @param nonPROWLClassExtractor the nonPROWLClassExtractor to set
	 */
	public void setNonPROWLClassExtractor(INonPROWLClassExtractor nonPROWLClassExtractor) {
		this.nonPROWLClassExtractor = nonPROWLClassExtractor;
	}

	/**
	 * Simply delegates to {@link #getNonPROWLClassExtractor()}
	 * 
	 * @see unbbayes.io.mebn.prowl2.owlapi.INonPROWLClassExtractor#getPROWLOntologyNamespaceIRIs()
	 */
	public Collection<IRI> getPROWLOntologyNamespaceIRIs() {
		return this.getNonPROWLClassExtractor().getPROWLOntologyNamespaceIRIs();
	}

	/**
	 * Simply delegates to {@link #getNonPROWLClassExtractor()}
	 * 
	 * @see unbbayes.io.mebn.prowl2.owlapi.INonPROWLClassExtractor#setPROWLOntologyNamespaceIRIs(java.util.Collection)
	 */
	public void setPROWLOntologyNamespaceIRIs(Collection<IRI> prowlOntologyNamespaceURIs) {
		this.getNonPROWLClassExtractor().setPROWLOntologyNamespaceIRIs(prowlOntologyNamespaceURIs);
	}

	/**
	 * This is the ontology used by this class in the last time
	 * {@link #loadMebn(File)} was called. The root ontology of
	 * {@link #getLastOWLOntology()} overwrites this value.
	 * 
	 * @return the lastOWLOntology
	 */
	public OWLOntology getLastOWLOntology() {
		synchronized (this) {
			OWLReasoner reasoner = getLastOWLReasoner();
			if (reasoner != null) {
				lastOWLOntology = reasoner.getRootOntology();
			}
		}
		return lastOWLOntology;
	}

	/**
	 * 
	 * This is the ontology used by this class in the last time
	 * {@link #loadMebn(File)} was called. The root ontology of
	 * {@link #getLastOWLOntology()} overwrites this value.
	 * 
	 * @param lastOWLOntology the lastOWLOntology to set
	 */
	public void setLastOWLOntology(OWLOntology lastOWLOntology) {
		synchronized (this) {
			OWLReasoner reasoner = getLastOWLReasoner();
			if (reasoner != null && !reasoner.getRootOntology().equals(lastOWLOntology)) {
				throw new IllegalArgumentException(
						"Could not update ontology, because this will conflict with the ontology loaded by the reasoner. Reasoner should be set to null or re-instantiated before calling this method.");
			}
		}
		this.lastOWLOntology = lastOWLOntology;
	}

	/**
	 * This is the last OWLReasoner used by
	 * {@link #loadMEBNFromOntology(OWLOntology, OWLReasoner)}. This reasoner will
	 * be used if none is specified in
	 * {@link #loadMEBNFromOntology(OWLOntology, OWLReasoner)}.
	 * 
	 * @return
	 */
	public OWLReasoner getLastOWLReasoner() {
		synchronized (this) {
			return owlReasoner;
		}
	}

	/**
	 * This is the last OWLReasoner used by
	 * {@link #loadMEBNFromOntology(OWLOntology, OWLReasoner)}. This reasoner will
	 * be used if none is specified in
	 * {@link #loadMEBNFromOntology(OWLOntology, OWLReasoner)}.
	 * 
	 * @param owlReasoner
	 */
	public void setLastOWLReasoner(OWLReasoner reasoner) {
		synchronized (this) {
			this.owlReasoner = reasoner;
		}
	}

	/**
	 * Simply delegates to {@link #getNonPROWLClassExtractor()}
	 * 
	 * @see INonPROWLClassExtractor#getNonPROWLClasses(org.semanticweb.owlapi.model.OWLOntology)
	 */
	public Stream<? extends OWLClassExpression> getNonPROWLClasses(OWLOntology ontology) {
		return this.getNonPROWLClassExtractor().getNonPROWLClasses(ontology);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.mebn.prowl2.owlapi.IOWLClassExpressionParserFacade#
	 * parseExpression(java.lang.String)
	 */
	public OWLClassExpression parseExpression(String expression) {
		return this.getOwlClassExpressionParserDelegator().parseExpression(expression);
	}

	/**
	 * It will lazily instantiate OWLClassExpressionParserFacade if none was
	 * specified.
	 * 
	 * @return the owlClassExpressionParserDelegator
	 */
	public IOWLClassExpressionParserFacade getOwlClassExpressionParserDelegator() {
		synchronized (this) {
			if (owlClassExpressionParserDelegator == null) {
				// instantiate the default OWL expression parser
				owlClassExpressionParserDelegator = ManchesterOWLExpressionParserFacade
						.getInstance(this.getLastOWLOntology());
			}
		}
		return owlClassExpressionParserDelegator;
	}

	/**
	 * @param owlClassExpressionParserDelegator the
	 *                                          owlClassExpressionParserDelegator to
	 *                                          set
	 */
	public void setOwlClassExpressionParserDelegator(
			IOWLClassExpressionParserFacade owlClassExpressionParserDelegator) {
		this.owlClassExpressionParserDelegator = owlClassExpressionParserDelegator;
	}

	/**
	 * This factory instantiates the MEBN elements loaded from an OWL ontology. This
	 * is useful when the IO class should instantiate subclasses of
	 * {@link MultiEntityBayesianNetwork}, {@link MFrag}, {@link IResidentNode},
	 * etc.
	 * 
	 * @return the mebnFactory
	 */
	public IMEBNElementFactory getMEBNFactory() {
		return mebnFactory;
	}

	/**
	 * This factory instantiates the MEBN elements loaded from an OWL ontology. This
	 * is useful when the IO class should instantiate subclasses of
	 * {@link MultiEntityBayesianNetwork}, {@link MFrag}, {@link IResidentNode},
	 * etc.
	 * 
	 * @param mebnFactory the mebnFactory to set
	 */
	public void setMEBNFactory(IMEBNElementFactory mebnFactory) {
		this.mebnFactory = mebnFactory;
	}

	/**
	 * This is the name of a property linking a MFrag to an ordinary variable.
	 * Default value is {@link IPROWL2ModelUser#HASOVARIABLE}.
	 * 
	 * @return the hasOVariableObjectPropertyName
	 */
	public String getHasOVariableObjectPropertyName() {
		return hasOVariableObjectPropertyName;
	}

	/**
	 * This is the name of a property linking a MFrag to an ordinary variable.
	 * Default value is {@link IPROWL2ModelUser#HASOVARIABLE}.
	 * 
	 * @param hasOVariableObjectPropertyName the hasOVariableObjectPropertyName to
	 *                                       set
	 */
	public void setHasOVariableObjectPropertyName(String hasOVariableObjectPropertyName) {
		this.hasOVariableObjectPropertyName = hasOVariableObjectPropertyName;
	}

	/**
	 * This is the name of a property linking an ordinary variable to its actual
	 * value/type. Default value is IPROWL2ModelUser#ISSUBSTITUTEDBY.
	 * 
	 * @return the isSubsByObjectPropertyName
	 */
	public String getIsSubsByObjectPropertyName() {
		return isSubsByObjectPropertyName;
	}

	/**
	 * This is the name of a property linking an ordinary variable to its actual
	 * value/type. Default value is {@link IPROWL2ModelUser#ISSUBSTITUTEDBY}.
	 * 
	 * @param isSubsByObjectPropertyName the isSubsByObjectPropertyName to set
	 */
	public void setIsSubsByObjectPropertyName(String isSubsByObjectPropertyName) {
		this.isSubsByObjectPropertyName = isSubsByObjectPropertyName;
	}

	/**
	 * The name of the hasMFrag object property. Default value is
	 * {@link IPROWL2ModelUser#HASMFRAG} You may change this value if you want this
	 * class to look for another object property when searching a MFrag in a
	 * MTheory.
	 * 
	 * @return the hasMFragObjectProperty
	 */
	public String getHasMFragObjectProperty() {
		return hasMFragObjectProperty;
	}

	/**
	 * The name of the hasMFrag object property. Default value is
	 * {@link IPROWL2ModelUser#HASMFRAG} You may change this value if you want this
	 * class to look for another object property when searching a MFrag in a
	 * MTheory.
	 * 
	 * @param hasMFragObjectProperty the hasMFragObjectProperty to set
	 */
	public void setHasMFragObjectProperty(String hasMFragObjectProperty) {
		this.hasMFragObjectProperty = hasMFragObjectProperty;
	}

	/**
	 * It stores the value returned from
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork)}. This
	 * map is useful if data must be reused throughout such protected load methods.
	 * 
	 * @return the nameToMFragMap
	 */
	public Map<String, MFrag> getMapNameToMFrag() {
		return mapNameToMFrag;
	}

	/**
	 * It stores the value returned from
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork)}. This
	 * map is useful if data must be reused throughout such protected load methods.
	 * 
	 * @param nameToMFragMap the nameToMFragMap to set
	 */
	protected void setMapNameToMFrag(Map<String, MFrag> nameToMFragMap) {
		this.mapNameToMFrag = nameToMFragMap;
	}

	/**
	 * It maps a name to an instance of ObjectEntities. This map is useful if data
	 * must be reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @return the mapLabelToObjectEntity
	 */
	public Map<String, Entity> getMapLabelToObjectEntity() {
		return mapLabelToObjectEntity;
	}

	/**
	 * A mapping from name to instances of object entities. This map is useful if
	 * data must be reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @param mapLabelToObjectEntity the mapLabelToObjectEntity to set
	 */
	protected void setMapLabelToObjectEntity(Map<String, Entity> mapLabelToObjectEntity) {
		this.mapLabelToObjectEntity = mapLabelToObjectEntity;
	}

	/**
	 * A mapping from names to instances of object entities' individuals (a
	 * particular value of an entity - values of ordinary variables). This map is
	 * useful if data must be reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @see #loadObjectEntityIndividuals(OWLOntology, MultiEntityBayesianNetwork)
	 * @return the mapLoadedObjectEntityIndividuals
	 */
	public Map<String, ObjectEntityInstance> getMapLoadedObjectEntityIndividuals() {
		return mapLoadedObjectEntityIndividuals;
	}

	/**
	 * A mapping from names to instances of object entities' individuals (a
	 * particular value of an entity - values of ordinary variables). This map is
	 * useful if data must be reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @see #loadObjectEntityIndividuals(OWLOntology, MultiEntityBayesianNetwork)
	 * @param mapLoadedObjectEntityIndividuals the mapLoadedObjectEntityIndividuals
	 *                                         to set
	 */
	protected void setMapLoadedObjectEntityIndividuals(
			Map<String, ObjectEntityInstance> mapLoadedObjectEntityIndividuals) {
		this.mapLoadedObjectEntityIndividuals = mapLoadedObjectEntityIndividuals;
	}

	/**
	 * A mapping from names to categorical state entities. This map is useful if
	 * data must be reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @return the mapCategoricalStates
	 */
	public Map<String, CategoricalStateEntity> getMapCategoricalStates() {
		return mapCategoricalStates;
	}

	/**
	 * A mapping from names to categorical state entities. This map is useful if
	 * data must be reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @param mapCategoricalStates the mapCategoricalStates to set
	 */
	protected void setMapCategoricalStates(Map<String, CategoricalStateEntity> mapCategoricalStates) {
		this.mapCategoricalStates = mapCategoricalStates;
	}

	/**
	 * A mapping from names to nodes (resident, input, context or ordinary
	 * variables). This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @return the mapLoadedNodes
	 */
	public Map<String, INode> getMapLoadedNodes() {
		return mapLoadedNodes;
	}

	/**
	 * A mapping from names to nodes (resident, input, context or ordinary
	 * variables). This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @param mapLoadedNodes the mapLoadedNodes to set
	 */
	protected void setMapLoadedNodes(Map<String, INode> mapLoadedNodes) {
		this.mapLoadedNodes = mapLoadedNodes;
	}

	/**
	 * A mapping from names to built in random variables (which could not be stored
	 * in {@link #getMapLoadedNodes()}) because built in RVs do not share a common
	 * interface. This map is useful if data must be reused throughout the protected
	 * load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @return the mapBuiltInRV
	 */
	public Map<String, BuiltInRV> getMapBuiltInRV() {
		return mapBuiltInRV;
	}

	/**
	 * A mapping from names to built in random variables (which could not be stored
	 * in {@link #getMapLoadedNodes()}) because built in RVs do not share a common
	 * interface. This map is useful if data must be reused throughout the protected
	 * load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @param mapBuiltInRV the mapBuiltInRV to set
	 */
	protected void setMapBuiltInRV(Map<String, BuiltInRV> mapBuiltInRV) {
		this.mapBuiltInRV = mapBuiltInRV;
	}

	/**
	 * A mapping from names to instances of resident nodes that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @return the mapFilledResidentNodes
	 * @see #loadDomainResidentNode(OWLOntology, MultiEntityBayesianNetwork)
	 */
	public Map<String, IResidentNode> getMapFilledResidentNodes() {
		return mapFilledResidentNodes;
	}

	/**
	 * A mapping from names to instances of resident nodes that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @param mapFilledResidentNodes the mapFilledResidentNodes to set
	 * @see #loadDomainResidentNode(OWLOntology, MultiEntityBayesianNetwork)
	 */
	protected void setMapFilledResidentNodes(Map<String, IResidentNode> mapFilledResidentNodes) {
		this.mapFilledResidentNodes = mapFilledResidentNodes;
	}

	/**
	 * A mapping from names to instances of input nodes that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @return the mapFilledInputNodes
	 * @see #loadGenerativeInputNode(OWLOntology, MultiEntityBayesianNetwork)
	 */
	public Map<String, InputNode> getMapFilledInputNodes() {
		return mapFilledInputNodes;
	}

	/**
	 * A mapping from names to instances of input nodes that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @param mapFilledInputNodes the mapFilledInputNodes to set
	 * @see #loadGenerativeInputNode(OWLOntology, MultiEntityBayesianNetwork)
	 */
	protected void setMapFilledInputNodes(Map<String, InputNode> mapFilledInputNodes) {
		this.mapFilledInputNodes = mapFilledInputNodes;
	}

	/**
	 * A mapping storing onty top level context nodes (context nodes that are not
	 * inner nodes). This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @return the mapTopLevelContextNodes
	 */
	public Map<String, ContextNode> getMapTopLevelContextNodes() {
		return mapTopLevelContextNodes;
	}

	/**
	 * A mapping storing onty top level context nodes (context nodes that are not
	 * inner nodes). This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @param mapTopLevelContextNodes the mapTopLevelContextNodes to set
	 */
	protected void setMapTopLevelContextNodes(Map<String, ContextNode> mapTopLevelContextNodes) {
		this.mapTopLevelContextNodes = mapTopLevelContextNodes;
	}

	/**
	 * A mapping from names to instances of ordinary variables that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @see #loadOrdinaryVariable(OWLOntology, MultiEntityBayesianNetwork)
	 * @return the mapFilledOrdinaryVariables
	 */
	public Map<String, OrdinaryVariable> getMapFilledOrdinaryVariables() {
		return mapFilledOrdinaryVariables;
	}

	/**
	 * A mapping from names to instances of ordinary variables that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @see #loadOrdinaryVariable(OWLOntology, MultiEntityBayesianNetwork)
	 * @param mapFilledOrdinaryVariables the mapFilledOrdinaryVariables to set
	 */
	protected void setMapFilledOrdinaryVariables(Map<String, OrdinaryVariable> mapFilledOrdinaryVariables) {
		this.mapFilledOrdinaryVariables = mapFilledOrdinaryVariables;
	}

	/**
	 * A mapping from names to instances of generic arguments that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @see #loadArgRelationship(OWLOntology, MultiEntityBayesianNetwork)
	 * @return the mapFilledArguments
	 */
	public Map<String, Argument> getMapFilledArguments() {
		return mapFilledArguments;
	}

	/**
	 * A mapping from names to instances of generic arguments that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @see #loadArgRelationship(OWLOntology, MultiEntityBayesianNetwork)
	 * @param mapFilledArguments the mapFilledArguments to set
	 */
	protected void setMapFilledArguments(Map<String, Argument> mapFilledArguments) {
		this.mapFilledArguments = mapFilledArguments;
	}

	/**
	 * A mapping from names to instances of simple arguments that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @see #loadSimpleArgRelationship(OWLOntology, MultiEntityBayesianNetwork)
	 * @return the mapFilledSimpleArguments
	 */
	public Map<String, Argument> getMapFilledSimpleArguments() {
		return mapFilledSimpleArguments;
	}

	/**
	 * A mapping from names to instances of simple arguments that its content were
	 * already filled in. This map is useful if data must be reused throughout the
	 * protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}).
	 * 
	 * @see #loadSimpleArgRelationship(OWLOntology, MultiEntityBayesianNetwork)
	 * @param mapFilledSimpleArguments the mapFilledSimpleArguments to set
	 */
	protected void setMapFilledSimpleArguments(Map<String, Argument> mapFilledSimpleArguments) {
		this.mapFilledSimpleArguments = mapFilledSimpleArguments;
	}

	/**
	 * Wrapper representing common class/interface for {@link IResidentNode} and
	 * {@link BuiltInRV}
	 * 
	 * @author src-shou.matsumoto
	 * @see OWLAPICompatiblePROWL2IO#getMapIsContextInstanceOf()
	 */
	public static class ContextInstanceWrapper {
		private final Optional<? extends IResidentNode> resident;
		private final Optional<? extends BuiltInRV> builtInRV;

		/**
		 * @param resident : wrapped resident node
		 * @see ContextInstanceWrapper#ContextInstanceWrapper(BuiltInRV)
		 */
		public ContextInstanceWrapper(IResidentNode resident) {
			this.resident = Optional.of(resident);
			this.builtInRV = Optional.empty();
		}

		/**
		 * @param builtInRV : wrapped built-in node
		 * @see ContextInstanceWrapper#ContextInstanceWrapper(IResidentNode)
		 */
		public ContextInstanceWrapper(BuiltInRV builtInRV) {
			this.resident = Optional.empty();
			this.builtInRV = Optional.of(builtInRV);
		}

		/**
		 * @return resident : wrapped resident node
		 * @see ContextInstanceWrapper#ContextInstanceWrapper(IResidentNode)
		 */
		public Optional<? extends IResidentNode> getResident() {
			return resident;
		}

		/**
		 * @return builtInRV : wrapped built-in node
		 * @see ContextInstanceWrapper#ContextInstanceWrapper(BuiltInRV)
		 */
		public Optional<? extends BuiltInRV> getBuiltInRV() {
			return builtInRV;
		}

		/**
		 * @return true if this wrapper represents a {@link BuiltInRV}, false if wrapper
		 *         represents a {@link IResidentNode}.
		 * @see #getBuiltInRV()
		 * @see #getResident()
		 */
		public boolean isBuiltIn() {
			return getBuiltInRV().isPresent();
		}

	}

	/**
	 * A mapping from a context node's name to either an instance of
	 * {@link IResidentNode} or {@link BuiltInRV}. This map is useful if data must
	 * be reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}). TODO common
	 * interface for {@link IResidentNode} and {@link BuiltInRV} should be created
	 * 
	 * @return the mapIsContextInstanceOf
	 */
	protected Map<ContextNode, ContextInstanceWrapper> getMapIsContextInstanceOf() {
		return mapIsContextInstanceOf;
	}

	/**
	 * A mapping from a context node's name to either an instance of
	 * {@link IResidentNode} or {@link BuiltInRV}. This map is useful if data must
	 * be reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntology, MultiEntityBayesianNetwork) and
	 * {@link #loadBuiltInRV(OWLOntology, MultiEntityBayesianNetwork)}). TODO common
	 * interface for {@link IResidentNode} and {@link BuiltInRV} should be created
	 * 
	 * @param mapIsContextInstanceOf the mapIsContextInstanceOf to set
	 */
	protected void setMapIsContextInstanceOf(Map<ContextNode, ContextInstanceWrapper> mapIsContextInstanceOf) {
		this.mapIsContextInstanceOf = mapIsContextInstanceOf;
	}

	/**
	 * @return the name of a property linking a MFrag to a resident node. Default
	 *         value is {@link IPROWL2ModelUser#HASRESIDENTNODE}.
	 */
	public String getHasResidentNodeObjectPropertyName() {
		return hasResidentNodeObjectPropertyName;
	}

	/**
	 * @param hasResidentNodeObjectPropertyName the name of a property linking a
	 *                                          MFrag to a resident node. Default
	 *                                          value is
	 *                                          {@link IPROWL2ModelUser#HASRESIDENTNODE}.
	 */
	public void setHasResidentNodeObjectPropertyName(String hasResidentNodeObjectPropertyName) {
		this.hasResidentNodeObjectPropertyName = hasResidentNodeObjectPropertyName;
	}

	/**
	 * @return the name of a property linking a MFrag to an input node. Default
	 *         value is {@link IPROWL2ModelUser#HASINPUTNODE}
	 */
	public String getHasInputNodeObjectPropertyName() {
		return hasInputNodeObjectPropertyName;
	}

	/**
	 * @param hasInputNodeObjectPropertyName the name of a property linking a MFrag
	 *                                       to an input node. Default value is
	 *                                       {@link IPROWL2ModelUser#HASINPUTNODE}
	 */
	public void setHasInputNodeObjectPropertyName(String hasInputNodeObjectPropertyName) {
		this.hasInputNodeObjectPropertyName = hasInputNodeObjectPropertyName;
	}

	/**
	 * @return the name of a property linking a MFrag to a context node. Default
	 *         value is {@link IPROWL2ModelUser#HASCONTEXTNODE}.
	 */
	public String getHasContextNodeObjectPropertyName() {
		return hasContextNodeObjectPropertyName;
	}

	/**
	 * @param hasContextNodeObjectPropertyName the name of a property linking a
	 *                                         MFrag to a context node. Default
	 *                                         value is
	 *                                         {@link IPROWL2ModelUser#HASCONTEXTNODE}.
	 */
	public void setHasContextNodeObjectPropertyName(String hasContextNodeObjectPropertyName) {
		this.hasContextNodeObjectPropertyName = hasContextNodeObjectPropertyName;
	}

	/**
	 * @return the name of hasArgument property name. The default value is
	 *         {@link IPROWL2ModelUser#HASARGUMENT}
	 */
	public String getHasArgumentPropertyName() {
		return hasArgumentPropertyName;
	}

	/**
	 * @param hasArgumentPropertyName the name of hasArgument property name. The
	 *                                default value is
	 *                                {@link IPROWL2ModelUser#HASARGUMENT}
	 */
	public void setHasArgumentPropertyName(String hasArgumentPropertyName) {
		this.hasArgumentPropertyName = hasArgumentPropertyName;
	}

	/**
	 * A mapping from argument name to argument. This map is useful if data must be
	 * reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntologyManager, OWLOntology, MultiEntityBayesianNetwork)}
	 * and
	 * {@link #loadBuiltInRV(OWLOntologyManager, OWLOntology, MultiEntityBayesianNetwork)}).
	 * This map is usually updated in
	 * {@link #loadGenerativeInputNode(OWLOntology, MultiEntityBayesianNetwork)},
	 * {@link #loadDomainResidentNode(OWLOntology, MultiEntityBayesianNetwork)} and
	 * {@link #loadContextNode(OWLOntology, MultiEntityBayesianNetwork)}
	 * 
	 * @return the mapArgument
	 */
	protected Map<String, Argument> getMapArgument() {
		return mapArgument;
	}

	/**
	 * A mapping from argument name to argument. This map is useful if data must be
	 * reused throughout the protected load methods (e.g.
	 * {@link #loadMTheoryAndMFrags(OWLOntologyManager, OWLOntology, MultiEntityBayesianNetwork)}
	 * and
	 * {@link #loadBuiltInRV(OWLOntologyManager, OWLOntology, MultiEntityBayesianNetwork)}).
	 * This map is usually updated in
	 * {@link #loadGenerativeInputNode(OWLOntology, MultiEntityBayesianNetwork)},
	 * {@link #loadDomainResidentNode(OWLOntology, MultiEntityBayesianNetwork)} and
	 * {@link #loadContextNode(OWLOntology, MultiEntityBayesianNetwork)}
	 * 
	 * @param mapArgument the mapArgument to set
	 */
	protected void setMapArgument(Map<String, Argument> mapArgument) {
		this.mapArgument = mapArgument;
	}

	/**
	 * In a PR-OWL ontology, an ordinary variable is saved using the following
	 * naming pattern: {MFragName}{SEPARATOR}{OVName}. This field contains the value
	 * of {SEPARATOR}.
	 * 
	 * @return the oVariableScopeSeparator
	 */
	public String getOVariableScopeSeparator() {
		return oVariableScopeSeparator;
	}

	/**
	 * In a PR-OWL ontology, an ordinary variable is saved using the following
	 * naming pattern: {MFragName}{SEPARATOR}{OVName}. This field contains the value
	 * of {SEPARATOR}.
	 * 
	 * @param oVariableScopeSeparator the oVariableScopeSeparator to set
	 */
	public void setOVariableScopeSeparator(String oVariableScopeSeparator) {
		this.oVariableScopeSeparator = oVariableScopeSeparator;
	}

	/**
	 * @return the name
	 */
	public String getName() {
		return name;
	}

	/**
	 * @param name the name to set
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * Simply delegates to {@link #getNonPROWLClassExtractor()}
	 * 
	 * @see unbbayes.io.mebn.owlapi.INonPROWLClassExtractor#getPROWLClasses(org.semanticweb.owlapi.model.OWLOntology)
	 */
	public Stream<? extends OWLClassExpression> getPROWLClasses(OWLOntology ontology) {
		return this.getNonPROWLClassExtractor().getPROWLClasses(ontology);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.io.mebn.owlapi.INonPROWLClassExtractor#resetNonPROWLClassExtractor()
	 */
	public void resetNonPROWLClassExtractor() {
		if (this.getNonPROWLClassExtractor() != null) {
			this.getNonPROWLClassExtractor().resetNonPROWLClassExtractor();
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.BaseIO#save(java.io.File, unbbayes.prs.Graph)
	 */
	public void save(File output, Graph net) throws IOException {

		if (net instanceof MultiEntityBayesianNetwork) {
			this.saveMebn(output, (MultiEntityBayesianNetwork) net);
		} else if (net instanceof ProbabilisticNetwork) {
			this.saveBN(output, (ProbabilisticNetwork) net);
		} else {
			throw new IOException(net + " is not an instance of MultiEntityBayesianNetwork");
		}
	}

	/** Writes the ontology to the file. If this fails, the old file is as it was (#3256). */
	private void writeOntology(File file, OWLOntology ontology) throws IOException {
		KeepOldFile.write(file, out -> {
			try {
				ontology.getOWLOntologyManager().saveOntology(ontology, getOntologyFormatFactory().createFormat(), out);
			} catch (OWLOntologyStorageException e) {
				// perform exception translation to match method signature
				throw new IOMebnException(e);
			}
		});
	}

	/**
	 * Saves a classic Bayes net in PR-OWL2-SSBN format.
	 * 
	 * @param file : where to save
	 * @param net  : the network to save
	 * @throws IOException
	 * @see SSBN#SSBN_NETWORK_PROPERTY_KEY
	 */
	public void saveBN(File file, ProbabilisticNetwork net) throws IOException {

		// basic assertions
		if (net == null) {
			throw new IOException("There is no network to save.");
		}
		if (file == null) {
			throw new IOException("No file was provided");
		}

		// extract the SSBN object (if any)
		Optional<SSBN> ssbn = Optional.ofNullable((SSBN) net.getProperty(SSBN.SSBN_NETWORK_PROPERTY_KEY));

		resetCache();

		// ontology where the BN will be stored
		OWLOntology ontology = null;

		if (ssbn.isPresent()) {
			MultiEntityBayesianNetwork mebn = ssbn.get().getMEBN();
			// extract storage implementor of MEBN
			// (a reference to an object that loaded/saved the mebn last time
			// -- such object is likely to contain a reference to owl ontology)
			if (mebn != null && mebn.getStorageImplementor() != null
					&& mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
				// reuse ontology
				ontology = ((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor()).getAdaptee();
			}
		} // else there is no ontology to reuse

		// create new ontology if we could not extract it from MEBN object
		if (ontology == null) {
			try {
				Debug.println(this.getClass(),
						"Could not extract OWL ontology from " + ssbn + ". Some non-PR-OWL ontology data may be lost.");
			} catch (Throwable t) {
				t.printStackTrace();
			}

			// Get the ontology manager
			OWLOntologyManager manager = OWLManager.createOWLOntologyManager();

			// create an empty ontology
			IRI documentIRI = IRI.create(file);
			try {
				ontology = manager.createOntology(documentIRI);
			} catch (OWLOntologyCreationException e) {
				// perform an exception translation to match the method signature
				throw new IOMebnException(e);
			}

			// make sure we initialize the same mapper we would have
			// if we were loading new file
			manager.getIRIMappers().add(getOntologyIRIMapperFactory().createMapper(new IRIDocumentSource(documentIRI)));

			if (ssbn.isPresent()) {
				// update the storage implementor of MEBN object
				MultiEntityBayesianNetwork mebn = ssbn.get().getMEBN();
				if (mebn != null) {
					// create a reference from MEBN to the new ontology
					OWLAPIStorageImplementorDecorator decorator = OWLAPIStorageImplementorDecorator.newInstance(ontology);
					mebn.setStorageImplementor(decorator);

					// make sure this object knows what reasoner to use
					setLastOWLReasoner(decorator.getOWLReasoner());

					// replace the manager of object entity to an instance
					// which also manages OWL entities.
					mebn.setObjectEntityContainer(new OWLAPIObjectEntityContainer(mebn));
				}
			}
		} // else reuse existing ontology

		// do not allow current ontology to use pr-owl 1 URI
		if (IRI.create(new URL(OLD_PROWL_NAMESPACEURI))
				.equals(ontology.getOntologyID().getOntologyIRI().orElse(null))) {
			try {
				Debug.println(this.getClass(), ontology
						+ " is using PR-OWL URI as its ontology URI. This is going to be changed, because it may cause some errors.");
			} catch (Exception t) {
				t.printStackTrace();
			}
			OWLOntologyChange updateURI = new SetOntologyID(ontology, new OWLOntologyID(IRI.create(file)));
			ontology.getOWLOntologyManager().applyChange(updateURI);
			try {
				Debug.println(this.getClass(), "Ontology IRI changed to " + ontology);
			} catch (Exception t) {
				t.printStackTrace();
			}
		} // else ontology ID is not the old pr-owl 1

		// Force ontology to delegate requisitions by adding a mapper
		// (usually, it will redirect PR-OWL2 IRIs to a local file).
		// Avoid adding a duplicate mapper
		ontology.getOWLOntologyManager().getIRIMappers().remove(this.getProwl2DefinitionIRIMapper());
		if (this.getProwl2DefinitionIRIMapper() != null) {
			ontology.getOWLOntologyManager().getIRIMappers().add(this.getProwl2DefinitionIRIMapper());
		}
		// resolve the other PR-OWL 2 ontologies (e.g. pr-owl-ssbn.owl) to local copies too (#164)
		this.addLocalPROWLIRIMapper(ontology.getOWLOntologyManager());

		// Check if PR-OWL2-SSBN definition is imported.
		IRI prowl2SSBNSchemaIRI = IRI.create(IPROWL2SSBNIO.PROWL2_SSBN_NAMESPACEURI);
		// check if imports contain the prowl2 schema.
		if (ontology.getOWLOntologyManager().importsClosure(ontology)
				// only consider imports with valid ontology IRIs
				.filter(imported -> imported.getOntologyID().getOntologyIRI().isPresent())
				.noneMatch(imported -> imported.getOntologyID().getOntologyIRI().get().equals(prowl2SSBNSchemaIRI))) {
			// there is no import, or none of them were for pr-owl2-ssbn
			// add the import declaration to the ontology.
			OWLImportsDeclaration importsPROWL2 = ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLImportsDeclaration(prowl2SSBNSchemaIRI);
			ontology.getOWLOntologyManager().applyChange(new AddImport(ontology, importsPROWL2));

			// make sure we have the import in memory,
			// so that we can reuse the manager when loading this ontology again.
			ontology.getOWLOntologyManager().makeLoadImportRequest(importsPROWL2);
		} // else ontology already imports pr-owl2-ssbn

		// do actual save (i.e. fill the ontology object with BN contents)
		saveBN(ontology, net, ssbn);

		// save the ontology itself as owl xml file
		writeOntology(file, ontology);

		// mark it as the last used ontology
		this.setLastOWLOntology(ontology);

		// Extract reasoner because if it exists, then we must flush
		// (because ontology has changed).
		if (ssbn.isPresent()) {
			MultiEntityBayesianNetwork mebn = ssbn.get().getMEBN();
			if (mebn != null) {
				if (mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
					OWLReasoner reasoner = ((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor())
							.getOWLReasoner();
					if (reasoner != null) {
						Debug.println(getClass(), "Flushing reasoner, because ontology has changed.");
						reasoner.flush();
					}
				} // else storage implementor is null
			} // else mebn is null
		} // else there's no ssbn
	}

	/**
	 * Actually saves the content of a Bayes net to an ontology.
	 * 
	 * @param ontology : the ontology to update
	 * @param net      : the {@link ProbabilisticNetwork} to save
	 * @param ssbn     : the reference to the {@link SSBN} object (which is also a
	 *                 reference to the {@link MultiEntityBayesianNetwork}), if any.
	 * @throws IOException
	 * @see SSBN#getMEBN()
	 */
	protected void saveBN(OWLOntology ontology, ProbabilisticNetwork net, Optional<SSBN> ssbn) throws IOException {

		// basic assertions
		if (ontology == null || net == null) {
			throw new IOException("Attempted to save a null object. Net = " + net + ". Ontology = " + ontology);
		}

		// create the SSBN object
		OWLNamedIndividual ssbnIndividual = this.saveSSBNIndividual(ontology, net);

		// save the nodes
		Map<String, OWLNamedIndividual> nodesInOntology = this.saveBNNodes(ontology, net, ssbnIndividual);

		// save the edges
		this.saveBNEdges(ontology, net, nodesInOntology, ssbnIndividual);

		// save the local probability distributions
		this.saveBNCPTs(ontology, net, nodesInOntology, ssbnIndividual);

		// save the references to MEBN/SSBN
		if (ssbn.isPresent()) {
			this.saveReferenceSSBNtoMEBN(ontology, net, ssbn.get(), ssbnIndividual, nodesInOntology);
		}
	}

	/**
	 * Creates an OWL individual that represents the SSBN/BN itself.
	 * 
	 * @param ontology : the ontology to update
	 * @param net      : the network that the new individual shall represent
	 * @return individual that represents the SSBN/BN itself.
	 */
	protected OWLNamedIndividual saveSSBNIndividual(OWLOntology ontology, ProbabilisticNetwork net) {

		// prefix of PR-OWl2-SSBN ontology definition
		PrefixManager prowlSSBNPrefix = PROWL2_SSBN_DEFAULTPREFIXMANAGER;

		// prefix of current ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// Prepare a reference to the SSBN class
		OWLClass ssbnOWLClass = factory.getOWLClass(SSBN_OWL_CLASS, prowlSSBNPrefix);

		// create a new instance
		OWLNamedIndividual individual = factory.getOWLNamedIndividual(SSBN_NAME_PREFIX + net.getName(), currentPrefix);

		// set it as an individual of the SSBN class
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLClassAssertionAxiom(ssbnOWLClass, individual));

		return individual;
	}

	/**
	 * Saves only the nodes in the Bayes net.
	 * 
	 * @param ontology       : ontology to update
	 * @param net            : network containing the nodes
	 * @param ssbnIndividual : individual that represents the network itself.
	 * @return a map from all nodes in the Bayes net to the respective OWL
	 *         individuals generated by this method.
	 * @throws IOException
	 * @see {@link #saveBN(File, ProbabilisticNetwork)}
	 * @see #saveLabel(OWLOntology, OWLEntity, String)
	 * @see #saveComment(OWLOntology, OWLEntity, String)
	 * @see #isSaveNodePosition()
	 * @see #saveNodePosition(OWLOntology, OWLEntity, Node)
	 */
	protected Map<String, OWLNamedIndividual> saveBNNodes(OWLOntology ontology, ProbabilisticNetwork net,
			OWLNamedIndividual ssbnIndividual) throws IOException {

		// basic assertions
		if (ontology == null || net == null) {
			throw new IOException("Attempted to save a null object. Net = " + net + ". Ontology = " + ontology);
		}
		if (ssbnIndividual == null) {
			Debug.println(getClass(),
					"No individual of SSBN was provided. This method will generate a new individual of " + net);
			ssbnIndividual = saveSSBNIndividual(ontology, net);
		}

		// prefix of PR-OWl2 ontology definition
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager();

		// prefix of current ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// Prepare a reference to the RandomVariable class
		OWLClass randomVariableOWLClass = factory.getOWLClass(RANDOMVARIABLE, prowl2Prefix);

		// Prepare a reference to the BooleanRandomVariable class
		OWLClass booleanRandomVariableOWLClass = factory.getOWLClass(BOOLEANRANDOMVARIABLE, prowl2Prefix);

		// Prepare a reference to the hasSSBNNodeOWLProperty OWL property
		// (it connects an SSBN to its nodes)
		OWLObjectProperty hasSSBNNodeOWLProperty = factory.getOWLObjectProperty(HASSSBNNODE,
				// this is a property declared in pr-owl-ssbn, not in pr-owl.
				PROWL2_SSBN_DEFAULTPREFIXMANAGER);

		// Prepare a reference to the hasPossibleValues OWL property
		// (it connects a node to its states)
		OWLDataProperty hasPossibleValuesOWLProperty = factory.getOWLDataProperty(HASPOSSIBLEVALUES, prowl2Prefix);

		// prepare the map to return
		Map<String, OWLNamedIndividual> ret = new HashMap<>();

		// iterate on each node
		for (Node node : net.getNodes()) {

			// We shall create an OWL individual of this class
			OWLClass classToUse = randomVariableOWLClass;

			// Check if node is boolean.
			boolean isBoolean = isBooleanNode(node);
			if (isBoolean
					// a boolean in PR-OWL has false, true and absurd states
					&& node.getStatesSize() == 3) {
				// If so, use a boolean OWL class instead
				classToUse = booleanRandomVariableOWLClass;
			}

			// Create the OWL individual.
			OWLNamedIndividual nodeIndividual = factory
					.getOWLNamedIndividual(RANDOMVARIABLE_PREFIX + SSBN_NAME_PREFIX + node.getName(), currentPrefix);
			// make sure to set the OWL class
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLClassAssertionAxiom(classToUse, nodeIndividual));

			// connect the new individual to the individual of SSBN
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(hasSSBNNodeOWLProperty, ssbnIndividual, nodeIndividual));

			// remove all "hasPossibleValues" property axioms
			// before adding such possible values, to avoid duplicates or garbage
			ontology.getOWLOntologyManager().removeAxioms(ontology,
					ontology.dataPropertyAssertionAxioms(nodeIndividual).filter(axiom -> hasPossibleValuesOWLProperty
							.getIRI().equals(axiom.getProperty().asOWLDataProperty().getIRI())));

			// there is no need to explicitly save boolean states in PR-OWL
			if (!(isBoolean &&
			// boolean in PR-OWL has false, true, and absurd states
					node.getStatesSize() == 3)) {

				// save the states
				for (int stateIndex = 0; stateIndex < node.getStatesSize(); stateIndex++) {

					// convert the state to an URI
					String stateURI = getStateURI(stateIndex, node, net, ontology);

					// add axiom to fill the "hasPossibleValues" property assertion and commit
					ontology.getOWLOntologyManager().addAxiom(
							// where to add axiom
							ontology,
							// create the hasPossibleValues axiom
							factory.getOWLDataPropertyAssertionAxiom(
									// data property to use
									hasPossibleValuesOWLProperty,
									// individual to add the assertion
									nodeIndividual,
									// hasPossibleValues uses a symbolic (URI) link
									factory.getOWLLiteral(stateURI,
											// URI literal
											OWL2Datatype.XSD_ANY_URI)));
				} // end of iteration on each state
			} // no need to explicitly enumerate PR-OWL boolean states

			// add description as alternative label
			this.saveLabel(ontology, (OWLEntity) nodeIndividual, node.getDescription());

			// add explanation text as comment
			this.saveComment(ontology, (OWLEntity) nodeIndividual, node.getExplanationDescription());
			
			// save position of node with non-standard annotation properties
			if (isSaveNodePosition()) {
				this.saveNodePosition(ontology, nodeIndividual, node);
			}

			// keep track of what individuals were generated from which node
			ret.put(node.getName(), nodeIndividual);

		} // end of iteration on each node

		return ret;
	}

	/**
	 * This method will save a node's position {@link Node#getPosition()} with
	 * non-standard annotation properties.
	 * 
	 * @param ontology       : the ontology to update
	 * @param nodeIndividual : the individual associated with the node we're saving
	 *                       the position
	 * @param node           : node containing the position X and Y with
	 *                       {@link Node#getPosition()}.
	 * 
	 * @see #saveBNNodes(OWLOntology, ProbabilisticNetwork, OWLNamedIndividual)
	 * @see #loadNodePosition(OWLOntology, OWLIndividual)
	 * @see IPROWL2ModelUser#HASSSBNNODEPOSITION_X
	 * @see IPROWL2ModelUser#HASSSBNNODEPOSITION_Y
	 * @see IPROWL2SSBNIO#PROWL2_SSBN_DEFAULTPREFIXMANAGER
	 */
	protected void saveNodePosition(OWLOntology ontology, OWLNamedIndividual nodeIndividual, Node node) {

		// basic assertions...
		if (node == null || nodeIndividual == null || ontology == null) {
			throw new NullPointerException("Cannot save position of node " + node + ", OWL individual " + nodeIndividual
					+ ", ontology " + ontology);
		}

		// extract the IRI of the individual
		// because annotations work directly with IRIs
		IRI nodeIRI = nodeIndividual.getIRI();
		if (nodeIRI == null) {
			throw new NullPointerException(
					"The IRI of OWL individual " + nodeIndividual + " of node " + node + " was null.");
		}

		// extract the objects that will be used to extract or save the entities
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLDataFactory factory = manager.getOWLDataFactory();

		// use the PR-OWL-SSBN prefix for the annotations
		PrefixManager prowlSSBNPrefixManager = PROWL2_SSBN_DEFAULTPREFIXMANAGER;

		// use this annotation to save the X position
		OWLAnnotationProperty hasSSBNNodePositionXProperty = factory.getOWLAnnotationProperty(HASSSBNNODEPOSITION_X,
				prowlSSBNPrefixManager);
		// use this annotation to save the Y position
		OWLAnnotationProperty hasSSBNNodePositionYProperty = factory.getOWLAnnotationProperty(HASSSBNNODEPOSITION_Y,
				prowlSSBNPrefixManager);

		// Delete old annotations, if present
		ontology.annotationAssertionAxioms(nodeIRI, Imports.INCLUDED)
				// only consider those using the annotation properties related to positions
				.filter(axiom -> (axiom.getProperty().equals(hasSSBNNodePositionXProperty)
						|| axiom.getProperty().equals(hasSSBNNodePositionYProperty)))
				// delete the axioms from the ontology
				.forEach(ontology::removeAxiom);

		// create axioms that will assert the annotations of the X and Y positions
		OWLAnnotationAssertionAxiom axiomX = factory.getOWLAnnotationAssertionAxiom(hasSSBNNodePositionXProperty,
				nodeIRI, factory.getOWLLiteral(node.getPosition().getX()));
		OWLAnnotationAssertionAxiom axiomY = factory.getOWLAnnotationAssertionAxiom(hasSSBNNodePositionYProperty,
				nodeIRI, factory.getOWLLiteral(node.getPosition().getY()));

		// commit the new annotation axioms
		ChangeApplied applied = manager.addAxioms(ontology, Stream.of(axiomX, axiomY));
		if (!ChangeApplied.SUCCESSFULLY.equals(applied)) {
			Debug.println(getClass(),
					"Failed to save the position of node " + node + " as annotations... Positions will be ignored.");
		}
	}

	/**
	 * Obtains a URI representation of the specified state in the node
	 * 
	 * @param stateIndex : index of the state
	 * @param node       : node with the state
	 * @param net        : network containing the node
	 * @param ontology   : the ontology to read
	 * @return a String representation of the URI.
	 */
	protected String getStateURI(int stateIndex, Node node, ProbabilisticNetwork net, OWLOntology ontology) {

		// extract factory to access OWL classes, properties
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// prefix of current ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// this object will be used to check if a state is boolean
		BooleanStatesEntityContainer booleanContainer = DEFAULT_BOOLEAN_STATES_ENTITY_CONTAINER;

		// extract the IRI that represents the current state
		IRI iri = null;

		// booleans must be handled in a special way...
		// the absurd state shall reuse the pr-owl:absurd
		if (booleanContainer.getAbsurdStateEntity()
				.equals(booleanContainer.getBooleanStateEntityByName(node.getStateAt(stateIndex)))) {
			iri = factory.getOWLNamedIndividual(ABSURD_INDIVIDUAL, getDefaultPrefixManager()).getIRI();
		} else if (booleanContainer.getFalseStateEntity()
				.equals(booleanContainer.getBooleanStateEntityByName(node.getStateAt(stateIndex)))
				|| booleanContainer.getTrueStateEntity()
						.equals(booleanContainer.getBooleanStateEntityByName(node.getStateAt(stateIndex)))) {
			// other booleans should be simply a punning to :true or :false
			iri = IRI.create(node.getStateAt(stateIndex));
		} else {
			// a non-boolean state is associated with some object/categorical entity.
			// extract the ssbn object, so that we can retrieve such entity
			SSBN ssbn = (SSBN) net.getProperty(SSBN.SSBN_NETWORK_PROPERTY_KEY);
			if (ssbn != null) {
				iri = getEntityIRIFromSSBN(stateIndex, node, ssbn, ontology);
			}
		}

		// create a new state if nothing was found
		if (iri == null) {
			// obtain the individual
			OWLNamedIndividual individual = factory.getOWLNamedIndividual(node.getStateAt(stateIndex), currentPrefix);

			// extract its IRI
			iri = individual.getIRI();

			// create the state's OWL individual if not present yet
			if (!ontology.containsIndividualInSignature(iri, Imports.INCLUDED)) {
				ontology.getOWLOntologyManager().addAxiom(ontology,
						// this is similar to a MEBN categorical state,
						// which is represented as an individual of OWL:Thing
						factory.getOWLClassAssertionAxiom(factory.getOWLThing(), individual));
			}
		}

		// return the string representation of this IRI
		return String.valueOf(iri);
	}

	/**
	 * Obtains the IRI associated with the Entity that represents the state of a
	 * node in the SSBN.
	 * 
	 * @param stateIndex : index of the state in the node
	 * @param node       : node with the state
	 * @param ssbn       : the SSBN where the node resides
	 * @param ontology   : the ontology being edited/loaded
	 * 
	 * @return the IRI or null if nothing was found.
	 */
	protected IRI getEntityIRIFromSSBN(int stateIndex, Node node, SSBN ssbn, OWLOntology ontology) {

		// extract the name of the state
		String stateName = node.getStateAt(stateIndex);

		// this method will search for the entity associated with the above name
		Entity stateEntity = null;

		// try finding the states of the associated SSBN node.
		Optional<SSBNNode> ssbnNode = ssbn.getSsbnNodeList().stream()
				// ignore null nodes
				.filter(n -> (n.getProbNode() != null))
				// find the SSBN node that represents the argument
				.filter(n -> n.getProbNode().equals(node)).findAny();
		if (ssbnNode.isPresent()) {
			stateEntity = ssbnNode.get().getActualValues().stream()
					.filter(ent -> ent.getName().equalsIgnoreCase(stateName)).findAny().orElse(null);

			// if the entity was not found from the SSBN node, then
			// retry with the states in the associated resident node.
			if (stateEntity == null) {
				stateEntity = ssbnNode.get().getResident().getPossibleValueListIncludingEntityInstances().stream()
						.filter(ent -> ent.getName().equalsIgnoreCase(stateName)).findAny().orElse(null);
			}
		}

		// extract the associated MEBN object
		// so that we can retrieve the associated IRI
		MultiEntityBayesianNetwork mebn = ssbn.getMEBN();
		if (mebn != null) {
			if (stateEntity == null) {
				// if everything failed so far,
				// just get some entity instance with same name
				stateEntity = mebn.getObjectEntityContainer().getEntityInstanceByName(node.getStateAt(stateIndex));
			}
			if (stateEntity != null) {
				// find the respective IRI
				IRI iri = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, stateEntity);
				if (iri != null) {
					// return the IRI if found
					return iri;
				}
			}
		}

		// nothing was found
		return null;
	}

	/**
	 * Save the child-parent relationship.
	 * 
	 * @param ontology        : the ontology to update
	 * @param net             : the network to read for the edges.
	 * @param nodesInOntology : a map from a node name to the OWL individuals that
	 *                        represent the node.
	 * @param ssbnIndividual  : individual that represents the network itself.
	 * @see #saveBNNodes(OWLOntology, ProbabilisticNetwork)
	 * @see #saveBN(File, ProbabilisticNetwork)
	 */
	protected void saveBNEdges(OWLOntology ontology, ProbabilisticNetwork net,
			Map<String, OWLNamedIndividual> nodesInOntology, OWLNamedIndividual ssbnIndividual) throws IOException {

		// basic assertions
		if (nodesInOntology == null || nodesInOntology.isEmpty()) {
			Debug.println(getClass(), "No mapping from nodes to OWL individuals was provided.");
			return;
		}
		if (net == null) {
			throw new IllegalArgumentException("Null network was provided.");
		}
		if (ontology == null) {
			throw new IOException("Null ontolgy found.");
		}

		// prefix of PR-OWl2-SSBN ontology definition
		PrefixManager prowl2SSBNPrefix = PROWL2_SSBN_DEFAULTPREFIXMANAGER;

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// extract the pr-owl-ssbn:hasSSBNParent property
		// to connect a node to its parent
		OWLObjectProperty hasSSBNParentOWLProperty = factory.getOWLObjectProperty(HASSSBNPARENT, prowl2SSBNPrefix);

		// iterate on all nodes
		for (Node child : net.getNodes()) {
			// the child individual
			OWLNamedIndividual childIndividual = nodesInOntology.get(child.getName());
			// extract the parents
			for (INode parent : child.getParentNodes()) {
				// the parent individual
				OWLNamedIndividual parentIndividual = nodesInOntology.get(parent.getName());

				// add axiom to fill the "hasSSBNParent" property assertion and commit
				ontology.getOWLOntologyManager().addAxiom(
						// where to add axiom
						ontology,
						// create the hasSSBNParent axiom
						factory.getOWLObjectPropertyAssertionAxiom(
								// the property to use
								hasSSBNParentOWLProperty,
								// individual to add the assertion
								childIndividual,
								// object of the assertion
								parentIndividual));
			} // end of iteration on parents
		} // end of iteration on each node

	}

	/**
	 * Saves the conditional probability distributions of each node.
	 * 
	 * @param ontology        : the ontology to update
	 * @param net             : the Bayes net to extract the probabilities
	 * @param nodesInOntology : map from node name to OWL individual
	 * @param ssbnIndividual  : individual that represents the network itself.
	 * @throws IOException
	 * @see #isSaveSSBNDeclarativeDistribution()
	 * @see #saveBNNodes(OWLOntology, ProbabilisticNetwork)
	 */
	protected void saveBNCPTs(OWLOntology ontology, ProbabilisticNetwork net,
			Map<String, OWLNamedIndividual> nodesInOntology, OWLNamedIndividual ssbnIndividual) throws IOException {
		// basic assertions
		if (net == null) {
			throw new IllegalArgumentException("Null network was provided.");
		}
		for (Node node : net.getNodes()) {
			if (isSaveSSBNDeclarativeDistribution()) {
				// save as script
				saveBNDeclarativeDistribution(node, ontology, net, nodesInOntology);
			} else {
				// save as PR-OWL table
				saveBNPROWLTable(node, ontology, net, nodesInOntology);
			}
		}
	}

	/**
	 * Save a conditional probability table as an individual of the
	 * pr-owl2:PR-OWLTable.
	 * 
	 * @param node            : owner of the conditional probability table.
	 * @param ontology        : ontology to update
	 * @param net             : network containing the node
	 * @param nodesInOntology : map from node name to respective OWL individual
	 * @throws IOException
	 * @see #saveBNCPTs(OWLOntology, ProbabilisticNetwork, Map)
	 */
	protected void saveBNPROWLTable(Node node, OWLOntology ontology, ProbabilisticNetwork net,
			Map<String, OWLNamedIndividual> nodesInOntology) throws IOException {

		// basic assertions
		if (node == null) {
			Debug.println(getClass(), "Cannot save PR-OWLTable of null node.");
			return;
		}
		if (ontology == null) {
			throw new IOException("Null ontology was provided");
		}
		if (nodesInOntology == null) {
			throw new IllegalArgumentException("No mapping between a node to its OWL individual was provided.");
		}

		OWLNamedIndividual nodeIndividual = nodesInOntology.get(node.getName());
		if (nodeIndividual == null) {
			throw new IllegalArgumentException("OWL individual of a node was not generated yet. Node = " + node);
		}

		// prefix of PR-OWL2 definition ontology
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager();
		// prefix of current ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// extract the factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// hasProbabilityDistribution
		OWLObjectProperty hasProbDist = factory.getOWLObjectProperty(HASPROBABILITYDISTRIBUTION, prowl2Prefix);

		// extract class for the conditional probability table (PR-OWLTable)
		OWLClass prowlTableClass = factory.getOWLClass(PROWLTABLE, prowl2Prefix);

		// get individual of PROWLTABLE
		OWLIndividual prowlTableIndividual = factory
				.getOWLNamedIndividual(SSBN_NAME_PREFIX + node.getName() + PROWLTABLE_SUFIX, currentPrefix);

		// remove individual if it exists, because we want to overwrite existing ones
		if (ontology.containsIndividualInSignature(prowlTableIndividual.asOWLNamedIndividual().getIRI(),
				Imports.INCLUDED)) {
			OWLEntityRemover remover = new OWLEntityRemover(Collections.singleton(ontology));
			prowlTableIndividual.asOWLNamedIndividual().accept(remover);
			ontology.getOWLOntologyManager().applyChanges(remover.getChanges());
			prowlTableIndividual = factory.getOWLNamedIndividual(SSBN_NAME_PREFIX + node.getName() + PROWLTABLE_SUFIX,
					currentPrefix);
		}

		// add axiom forcing that this individual is a PR-OWLTable
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLClassAssertionAxiom(prowlTableClass, prowlTableIndividual));

		// connect RandomVariable -> hasProbabilityDistribution -> PR-OWLTable
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(hasProbDist, nodeIndividual, prowlTableIndividual));

		// fill the PR-OWL table
		savePROWLTableOWLInstance(prowlTableIndividual, node, net, ontology, nodesInOntology);
	}

	/**
	 * Fills the content of the OWL individual of the class PR-OWLTable.
	 * 
	 * @param tableIndividual : individual to add assertions/content.
	 * @param node            : node with the conditional probability distribution.
	 * @param net             : reference to the network where the node resides.
	 * @param ontology        : the ontology to update
	 * @param nodesInOntology : references to other nodes (map from node name to
	 *                        respective OWL individual)
	 * @throws IOException
	 * @see IPROWL2ModelUser#PROWLTABLE
	 */
	protected void savePROWLTableOWLInstance(OWLIndividual tableIndividual, Node node, ProbabilisticNetwork net,
			OWLOntology ontology, Map<String, OWLNamedIndividual> nodesInOntology) throws IOException {

		// basic assertions
		if (!(node instanceof ProbabilisticNode)) {
			Debug.println(getClass(), node + " is expected to be a " + ProbabilisticNode.class);
			return;
		}
		if (ontology == null) {
			throw new IOException("Null ontology was provided");
		}
		if (nodesInOntology == null) {
			throw new IllegalArgumentException("No mapping between a node to its OWL individual was provided.");
		}
		if (tableIndividual == null) {
			throw new IllegalArgumentException("No individual of PR-OWLTable was provided.");
		}

		// extract the potential table of this node
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		if (table == null || table.tableSize() <= 0) {
			Debug.println(getClass(), node + " did not have a potential table to save.");
			return;
		}

		// extract the factory to access OWL classes and properties
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// prefix of current ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// prefix of pr-owl2
		PrefixManager prowlPrefix = getDefaultPrefixManager();

		// each cell of the table will be stored as an individual of
		// pr-owl:ProbabilityAssignment
		OWLClass probabilityAssignmentClass = factory.getOWLClass(PROBABILITYASSIGNMENT, prowlPrefix);

		// the header information (conditions) will be stored as individuals of
		// pr-owl-ssbn:SSBNConditioningState
		OWLClass ssbnConditioningStateClass = factory.getOWLClass(SSBNCONDITIONINGSTATE_CLASS,
				PROWL2_SSBN_DEFAULTPREFIXMANAGER);

		// this is the property that connects the PR-OWLTable to its 
		// probability assignment (cell in table)
		OWLObjectProperty hasProbabilityAssignmentProperty = factory.getOWLObjectProperty(HASPROBABILITYASSIGNMENT,
				prowlPrefix);

		// this is the property that connects a probability assignment (cell in table)
		// to information about parents (i.e., the conditions)
		OWLObjectProperty hasSSBNConditioningStateProperty = factory.getOWLObjectProperty(HASSSBNCONDITIONINGSTATE,
				PROWL2_SSBN_DEFAULTPREFIXMANAGER);
		// also prepare the inverse of the above property
		OWLObjectProperty isSSBNConditioningStateOfProperty = factory.getOWLObjectProperty(ISSSBNCONDITIONINGSTATEOF,
				PROWL2_SSBN_DEFAULTPREFIXMANAGER);

		// the owner's state is stored in the data property hasStateName
		OWLDataProperty hasStateNameProperty = factory.getOWLDataProperty(HASSTATENAME, prowlPrefix);

		// the probability in a cell is stored in the data property hasStateProbability
		OWLDataProperty hasStateProbabilityProperty = factory.getOWLDataProperty(HASSTATEPROBABILITY, prowlPrefix);

		// the condition (parent) is stored with this object property
		OWLObjectProperty hasParentInTableProperty = factory.getOWLObjectProperty(HASPARENTINTABLE,
				PROWL2_SSBN_DEFAULTPREFIXMANAGER);

		// the state of the condition/parent is stored with this data property
		OWLDataProperty hasParentStateInTableProperty = factory.getOWLDataProperty(HASPARENTSTATEINTABLE,
				PROWL2_SSBN_DEFAULTPREFIXMANAGER);

		// extract the number of states in this node
		// (this is the number of rows in current table)
		int numStates = node.getStatesSize();

		// extract the number of variables in this table.
		// this is 1 (owner at index 0) + number of parents (from index 1)
		int numVarsInTable = table.getVariablesSize();

		// iterate on columns in this potential table
		// cell base points to 1st cell in the column
		for (int cellBase = 0; cellBase < table.tableSize();
				// next iteration jumps to 1st cell in the next column
				cellBase += numStates) {

			// get the coordinate of the current cell
			// (i.e., the states of the parents/conditions)
			int[] coord = table.getMultidimensionalCoord(cellBase);

			// create the individuals that represents the conditions (header) in this table
			Collection<OWLNamedIndividual> conditioningStates = new ArrayList<>(numVarsInTable - 1);
			// Iterate on the parents in this table
			// to populate the conditions.
			// The index of parents in the table starts from 1.
			for (int parentIndex = 1; parentIndex < numVarsInTable; parentIndex++) {

				// get the parent in the current index
				INode parent = table.getVariableAt(parentIndex);

				// fill the header with the current conditions
				// (conditions = states of parents in the current column)
				// the name of the individual is:
				// "SSBNConditioningState_<owner name>_<parent name>_<number>"
				OWLNamedIndividual conditionIndividual = factory.getOWLNamedIndividual(SSBNCONDITIONINGSTATE_PREFIX
						+ node.getName() + "_" + parent.getName() + "_" + (cellBase / numStates), currentPrefix);

				// make sure the condition is an individual of SSBNConditioningState
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLClassAssertionAxiom(ssbnConditioningStateClass, conditionIndividual));

				// extract the individual associated with the parent node
				OWLNamedIndividual parentIndividual = nodesInOntology.get(parent.getName());
				if (parentIndividual == null) {
					// find by IRI if not found in the map
					parentIndividual = factory.getOWLNamedIndividual(
							RANDOMVARIABLE_PREFIX + SSBN_NAME_PREFIX + node.getName(), currentPrefix);
				}

				// save the link from the condition to the parent
				ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
						// SSBNConditioningState -> pr-owl-ssbn:hasParentInTable ->RandomVariable
						hasParentInTableProperty, conditionIndividual, parentIndividual));

				// extract the URI of the state of the parent in the condition
				int parentStateIndex = coord[parentIndex];
				String stateURI = getStateURI(parentStateIndex, (Node) parent, net, ontology);

				// save the state of the parent
				ontology.getOWLOntologyManager().addAxiom(ontology,
						// SSBNConditioningState -> pr-owl-ssbn:hasParentStateInTable -> xsd:anyURI
						factory.getOWLDataPropertyAssertionAxiom(hasParentStateInTableProperty, conditionIndividual,
								factory.getOWLLiteral(stateURI, OWL2Datatype.XSD_ANY_URI)));

				// keep track of all conditioning states in current header
				conditioningStates.add(conditionIndividual);
			} // end of iteration on parents/conditions

			// iterate on the cells (states) in the current column
			for (int stateIndex = 0; stateIndex < numStates; stateIndex++) {

				// the probability of current cell
				float prob = table.getValue(
						// current cell is index of 1st column + offset
						cellBase +
						// the current state is the offset
								stateIndex);

				// save the current cell as a ProbabilityAssignment
				OWLNamedIndividual probAssignIndividual = factory.getOWLNamedIndividual(
						// the name of this individual is "ProbabilityAssignment_<node name>_<cell>"
						PROBABILITY_ASSIGNMENT_PREFIX + node.getName() + "_" + (cellBase + stateIndex + 1),
						currentPrefix);

				// make sure the individual's class is ProbabilityAssignment
				ontology.getOWLOntologyManager().addAxiom(ontology,
						factory.getOWLClassAssertionAxiom(probabilityAssignmentClass, probAssignIndividual));

				// connect the ProbabilityAssignment to PR-OWLTable
				ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
						hasProbabilityAssignmentProperty, tableIndividual, probAssignIndividual));

				// connect the cell to all its conditions
				for (OWLNamedIndividual conditioningState : conditioningStates) {
					ontology.getOWLOntologyManager().addAxiom(ontology,
							// ProbabilityAssignment -> hasSSBNConditioningState -> SSBNConditioningState
							factory.getOWLObjectPropertyAssertionAxiom(hasSSBNConditioningStateProperty,
									probAssignIndividual, conditioningState));

					// also add the inverse property
					ontology.getOWLOntologyManager().addAxiom(ontology,
							// SSBNConditioningState -> isSSBNConditioningStateOf -> ProbabilityAssignment
							factory.getOWLObjectPropertyAssertionAxiom(isSSBNConditioningStateOfProperty,
									conditioningState, probAssignIndividual));
				}

				// save the state (of the current node) of this cell
				ontology.getOWLOntologyManager().addAxiom(ontology,
						// ProbabilityAssignment -> hasStateName -> state
						factory.getOWLDataPropertyAssertionAxiom(hasStateNameProperty, probAssignIndividual,
								// state is a string literal
								factory.getOWLLiteral(node.getStateAt(stateIndex))));

				// save the probability of this cell
				ontology.getOWLOntologyManager().addAxiom(ontology,
						// ProbabilityAssignment -> hasStateProbability -> prob
						factory.getOWLDataPropertyAssertionAxiom(hasStateProbabilityProperty, probAssignIndividual,
								// probability is a float literal
								factory.getOWLLiteral(prob)));
			} // end of iteration on owner's states (rows)
		} // end of iteration on columns
	}

	/**
	 * Save a conditional probability distribution as an individual of the
	 * pr-owl2:DeclarativeDistribution.
	 * 
	 * @param node            : owner of the conditional probability distribution.
	 * @param ontology        : ontology to update
	 * @param net             : network containing the node
	 * @param nodesInOntology : map from node name to respective OWL individual
	 * @throws IOException
	 * @see #saveBNCPTs(OWLOntology, ProbabilisticNetwork, Map)
	 */
	protected void saveBNDeclarativeDistribution(Node node, OWLOntology ontology, ProbabilisticNetwork net,
			Map<String, OWLNamedIndividual> nodesInOntology) throws IOException {

		// basic assertions
		if (node == null) {
			Debug.println(getClass(), "Cannot save declarative distribution of null node.");
			return;
		}
		if (ontology == null) {
			throw new IOException("Null ontology was provided");
		}
		if (nodesInOntology == null) {
			throw new IllegalArgumentException("No mapping between a node to its OWL individual was provided.");
		}

		OWLNamedIndividual nodeIndividual = nodesInOntology.get(node.getName());
		if (nodeIndividual == null) {
			throw new IllegalArgumentException("OWL individual of a node was not generated yet. Node = " + node);
		}

		// prefix of PR-OWL2 definition ontology
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager();
		// prefix of current ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// extract the factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// hasProbabilityDistribution
		OWLObjectProperty hasProbDist = factory.getOWLObjectProperty(HASPROBABILITYDISTRIBUTION, prowl2Prefix);

		// extract class for scripts (DeclarativeDistribution)
		OWLClass declarativeDist = factory.getOWLClass(IPROWL2ModelUser.DECLARATIVEDISTRIBUTION, prowl2Prefix);

		// get individual of DeclarativeDist
		OWLIndividual declarativeDistThisNode = factory
				.getOWLNamedIndividual(SSBN_NAME_PREFIX + node.getName() + DECLARATIVE_DISTRO_SUFIX, currentPrefix);

		// remove individual if it exists, because we want to overwrite an existing one,
		// instead of reusing all distributions
		if (ontology.containsIndividualInSignature(declarativeDistThisNode.asOWLNamedIndividual().getIRI(),
				Imports.INCLUDED)) {
			OWLEntityRemover remover = new OWLEntityRemover(Collections.singleton(ontology));
			declarativeDistThisNode.asOWLNamedIndividual().accept(remover);
			ontology.getOWLOntologyManager().applyChanges(remover.getChanges());
			declarativeDistThisNode = factory
					.getOWLNamedIndividual(SSBN_NAME_PREFIX + node.getName() + DECLARATIVE_DISTRO_SUFIX, currentPrefix);
		}

		// add axiom forcing that declarativeDistThisNode has declarativeDist as its
		// type
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLClassAssertionAxiom(declarativeDist, declarativeDistThisNode));

		// hasDeclaration
		OWLDataProperty hasDeclaration = factory.getOWLDataProperty(HASDECLARATION, prowl2Prefix);
		OWLDataProperty isRepresentedAs = factory.getOWLDataProperty(ISREPRESENTEDAS, prowl2Prefix);

		// use a Hugin NET script
		DeclarativeDistributionFormat scriptFormat = DeclarativeDistributionFormat.Hugin_NET;
		// extract the script
		String script = null;
		if (node instanceof IRandomVariable) {
			script = generateCPTScript((IRandomVariable) node, net, scriptFormat);
		}

		if (script != null) {
			// add axiom: declarativeDistThisNode -> hasDeclaration -> script
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLDataPropertyAssertionAxiom(hasDeclaration, declarativeDistThisNode, script));

			// add axiom: RandomVariable -> hasProbabilityDistribution ->
			// declarativeDistThisNode
			ontology.getOWLOntologyManager().addAxiom(ontology,
					factory.getOWLObjectPropertyAssertionAxiom(hasProbDist, nodeIndividual, declarativeDistThisNode));

			// add axiom: declarativeDistThisNode -> isRepresentedAs -> some script format
			ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(
					isRepresentedAs, declarativeDistThisNode, scriptFormat.toString()));
		} // else no script to save
	}

	/**
	 * Converts a {@link IRandomVariable#getProbabilityFunction()} to a script in
	 * the provided format.
	 * 
	 * @param node         : owner of the conditional probability table.
	 * @param net          : network containing the node
	 * @param scriptFormat : script format/syntax:
	 *                     {@link DeclarativeDistributionFormat}.
	 * @return {@link IRandomVariable#getProbabilityFunction()} converted to a
	 *         script in the provided format.
	 * @see #saveBNDeclarativeDistribution(Node, OWLOntology, ProbabilisticNetwork,
	 *      Map)
	 */
	protected String generateCPTScript(IRandomVariable node, ProbabilisticNetwork net,
			DeclarativeDistributionFormat scriptFormat) {

		// basic assertions
		if (node == null) {
			throw new IllegalArgumentException("Null node was provided.");
		}

		// check if the format is supported
		if (DeclarativeDistributionFormat.Hugin_NET.equals(scriptFormat)) {
			return generateHuginNetCPTScript(node, net);
		} else {
			throw new UnsupportedOperationException(
					"A declarative distribution in the '" + scriptFormat + "' format is not supported yet.");
		}
	}

	/**
	 * @param node : owner of the conditional probability table.
	 * @param net  : network containing the node
	 * @return a conditional probability script in Hugin NET format
	 * @see NetIO
	 * @see #generateCPTScript(IRandomVariable, ProbabilisticNetwork,
	 *      unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser.DeclarativeDistributionFormat)
	 */
	private String generateHuginNetCPTScript(@Nonnull IRandomVariable node, ProbabilisticNetwork net) {

		// save net script to this string
		StringBuilder stringBuilder = new StringBuilder();

		// reuse NetIO class
		NetIO io = new NetIO() {
			/**
			 * Just save the "Node" and "Potential" declaration of current node and ignore
			 * the rest
			 */
			@Override
			public void save(File output, Graph net) throws FileNotFoundException {
				PrintStream stream = getPrintStreamBuilder().getPrintStreamFromFile(output);
				saveNodeDeclaration(stream, (Node) node, (SingleEntityNetwork) net);
				savePotentialDeclaration(stream, (Node) node, (SingleEntityNetwork) net);
			}
		};
		// make sure the above NetIO will save to this string builder
		io.setPrintStreamBuilder(new StringPrintStreamBuilder(stringBuilder));

		// now, actually save the script to the string builder
		try {
			io.save(
					// no need to specify a file because the print stream won't use it
					null,
					// probably the net is not needed too
					net);
		} catch (FileNotFoundException e) {
			throw new UncheckedIOException(
					"Failed to generate the Hugin NET script of the conditional probability of node " + node, e);
		}

		// return the generated string
		return stringBuilder.toString();
	}

	/**
	 * Save the references from the SSBN object to MEBN object (and its contents,
	 * like the {@link ResidentNode}).
	 * 
	 * @param ontology        : the ontology to update
	 * @param net             : the network to save
	 * @param ssbn            : the {@link SSBN} object associated with the network
	 *                        to save.
	 * @param ssbnIndividual  : the {@link OWLNamedIndividual} which represents the
	 *                        {@link SSBN}
	 * @param nodesInOntology : a map from names of {@link Node} in the net to save
	 *                        to the {@link OWLNamedIndividual} that were created in
	 *                        {@link #saveBNNodes(OWLOntology, ProbabilisticNetwork, OWLNamedIndividual)}
	 * @see #saveBN(File, ProbabilisticNetwork)
	 * @see #saveSSBNIndividual(OWLOntology, ProbabilisticNetwork)
	 */
	protected void saveReferenceSSBNtoMEBN(OWLOntology ontology, ProbabilisticNetwork net, SSBN ssbn,
			OWLNamedIndividual ssbnIndividual, Map<String, OWLNamedIndividual> nodesInOntology) {

		// basic assertions
		if (ontology == null) {
			throw new NullPointerException("No ontology was provided while saving the Bayes net " + net);

		}
		if (ssbn == null) {
			throw new NullPointerException("The SSBN object was null while saving the references from the Bayes net '"
					+ net + "' to a MEBN object.");
		}
		if (ssbnIndividual == null) {
			Debug.println(getClass(),
					"No OWL individual for the SSBN " + ssbn + " was provided. A new individual will be created...");
			ssbnIndividual = this.saveSSBNIndividual(ontology, net);
		}
		if (nodesInOntology == null) {
			Debug.println(getClass(),
					"No mapping from nodes to OWL individuals was provided. References from nodes to MEBN elements will not be saved.");
			nodesInOntology = Collections.emptyMap();
		}

		// extract the mebn object
		MultiEntityBayesianNetwork mebn = ssbn.getMEBN();
		if (mebn == null) {
			throw new NullPointerException("No associated MEBN object found for the SSBN object '" + ssbn);
		}

		// extract the factory to access classes and properties
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// Extract the prefix of the current ontology.
		// This is different from the PR-OWL2 and PR-OWL2-SSBN prefixes.
		PrefixManager currentPrefix = getOntologyPrefixManager(ontology);

		// obtain the OWL individual that represents the MEBN object
		OWLNamedIndividual mebnIndividual = null;
		// check if we can extract the IRI from the MEBN object
		IRI mebnIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, mebn);
		if (mebnIRI != null) {
			// reuse the IRI.
			mebnIndividual = factory.getOWLNamedIndividual(mebnIRI);
		} else {
			// this may or may not create a new IRI/individual.
			mebnIndividual = factory.getOWLNamedIndividual(mebn.getName(), currentPrefix);
			Debug.println(getClass(),
					"No IRI was associated with the MEBN object" + mebn + ". Will use " + mebnIndividual);
		}

		// save the link from the SSBN to MEBN object
		// (ssbn:SSBN -> ssbn:isSSBNOf -> pr-owl:MTheory)
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(
						factory.getOWLObjectProperty(ISSSBNOF, PROWL2_SSBN_DEFAULTPREFIXMANAGER), ssbnIndividual,
						mebnIndividual));

		// iterate on each node in the ssbn
		// to save its reference to arguments and resident nodes
		for (SSBNNode ssbnNode : ssbn.getSsbnNodeList()) {
			if (ssbnNode == null || ssbnNode.getProbNode() == null
					|| !nodesInOntology.containsKey(ssbnNode.getProbNode().getName())) {
				Debug.println(getClass(),
						"Cannot resolve the references to/from the node " + ssbnNode + ". Skipping...");
				continue;
			}

			// extract the individual associated with the current node
			OWLNamedIndividual rvIndividual = nodesInOntology.get(ssbnNode.getProbNode().getName());
			// Note: nodesInOntology.containsKey was already checked,
			// so the individual should not be null.

			// get the MExpression that will hold the arguments of the ssbn node
			// and/or the reference to its original resident node
			OWLNamedIndividual mExpressionIndividual = factory.getOWLNamedIndividual(
					IPROWL2ModelUser.MEXPRESSION_PREFIX + SSBN_NAME_PREFIX + ssbnNode.getProbNode().getName(),
					currentPrefix);

			// extract the associated resident node
			ResidentNode resident = ssbnNode.getResident();

			// extract the arguments of the ssbn node itself
			List<OVInstance> arguments = ssbnNode.getArgumentsAsList();

			// if node has arguments or node has a reference to resident node
			// then connect the mexpression
			if ((arguments != null && !arguments.isEmpty()) || resident != null) {
				// if the node is Boolean, make sure this MExpression is a BooleanMExpression
				if (isBooleanNode(ssbnNode.getProbNode())
						// booleans in PR-OWL must have false, true, and absurd states
						&& ssbnNode.getActualValues().size() == 3) {
					ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLClassAssertionAxiom(
							// the "pr-owl:BooleanMExpression" OWL class
							factory.getOWLClass(BOOLEANMEXPRESSION, getDefaultPrefixManager()), mExpressionIndividual));
				} else {
					// use SimpleMExpression for non-booleans
					ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLClassAssertionAxiom(
							// the "pr-owl:SimpleMExpression" OWL class
							factory.getOWLClass(SIMPLEMEXPRESSION, getDefaultPrefixManager()), mExpressionIndividual));
				}

				// connect the node to the new MExpression
				// (pr-owl:RandomVariable -> pr-owl:isTypeOfMExpression ->
				// -> pr-owl:MExpression or pr-owl:BooleanMExpression)
				ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
						// pr-owl:isTypeOfMExpression
						factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, getDefaultPrefixManager()),
						// the subject
						rvIndividual,
						// the object
						mExpressionIndividual));
			}

			// save the arguments of the SSBNNode
			if (arguments != null && !arguments.isEmpty()) {
				for (int argIndex = 0; argIndex < arguments.size(); argIndex++) {
					OVInstance argInstance = arguments.get(argIndex);
					this.saveSSBNNodeArgument(argInstance, mExpressionIndividual, ssbnNode,
							// argument number should start with 1, so add 1 to index
							argIndex + 1, ssbn, ontology);
				}
			}

			// save the link to the resident node
			if (resident != null) {
				// extract the associated owl individual
				OWLNamedIndividual residentIndividual = null;

				// check if we can get the resident's IRI from the mebn object
				IRI residentIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, resident);
				if (residentIRI != null) {
					// reuse the existing one
					residentIndividual = factory.getOWLNamedIndividual(residentIRI);
				} else {
					Debug.println(getClass(), "No OWL individual associated with the resident node " + resident
							+ " was found. A new individual will be used.");
					residentIndividual = factory.getOWLNamedIndividual(RESIDENT_NAME_PREFIX + resident.getName(),
							currentPrefix);
				}

				// extract the MExpression associated with the resident node
				Collection<OWLIndividual> residentMExpressions = getObjectPropertyValues(residentIndividual,
						// pr-owl:DomainResidentNode -> pr-owl:hasMExpression -> pr-owl:MExpression
						factory.getOWLObjectProperty(getHasMExpressionPropertyName(), getDefaultPrefixManager()),
						ontology);

				// pick any MExpression.
				Optional<OWLIndividual> residentMExpression = residentMExpressions.stream().findAny();
				if (!residentMExpression.isPresent()) {
					// create a new MExpression if nothing was found
					OWLNamedIndividual exp = factory.getOWLNamedIndividual(MEXPRESSION_PREFIX + resident.getName(),
							currentPrefix);
					// create DomainResidentNode -> hasMExpression -> MExpression
					ontology.getOWLOntologyManager().addAxiom(ontology,
							factory.getOWLObjectPropertyAssertionAxiom(
									factory.getOWLObjectProperty(HASMEXPRESSION, getDefaultPrefixManager()),
									residentIndividual, exp));
					residentMExpression = Optional.of(exp);
				}

				// save the link from the SSBN node to resident nodes
				ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLObjectPropertyAssertionAxiom(
						// MExpression(SSBNnode)->ssbn:hasOriginalMExpression->MExpression(resident)
						factory.getOWLObjectProperty(HASORIGINALMEXPRESSION, PROWL2_SSBN_DEFAULTPREFIXMANAGER),
						mExpressionIndividual, residentMExpression
								// throw exception if the MExpression of resident node was not generated
								.orElseThrow(() -> new UncheckedIOException(new IOException(
										"Could not find/generate an OWL individual of resident node " + resident)))));
			} else {
				Debug.println(getClass(), "No resident node was associated with the SSBN node " + ssbnNode);
			}
		} // end of iteration on nodes in the ssbn
	}

	/**
	 * Save the argument instances associated with an {@link SSBNNode}
	 * 
	 * @param argInstance           : the argument instance to save
	 * @param mExpressionIndividual : the individual of
	 *                              {@link IPROWL2ModelUser#MEXPRESSION} to connect
	 *                              the arguments.
	 * @param ssbnNode              : the owner of the arguments
	 * @param argumentNumber        : a number (starting from 1) to be used to store
	 *                              the order of the arguments (because OWL may not
	 *                              retrieve the order in which property assertions
	 *                              were inserted).
	 * @param ssbn                  : a reference to the {@link SSBN} object where
	 *                              the node belongs to.
	 * @param ontology              : the ontology to update.
	 */
	protected void saveSSBNNodeArgument(OVInstance argInstance, OWLNamedIndividual mExpressionIndividual,
			SSBNNode ssbnNode, int argumentNumber, SSBN ssbn, OWLOntology ontology) {

		// initial assertions
		if (argInstance == null || mExpressionIndividual == null || ontology == null) {
			Debug.println(getClass(),
					"No argument instance was provided to the MExpression '" + mExpressionIndividual
							+ "' while adding the argument '" + argInstance + "' of the node " + ssbnNode
							+ " to the ontology " + ontology);
			return;
		}

		// prefix of PR-OWL2 definition ontology
		PrefixManager prowl2Prefix = this.getDefaultPrefixManager();

		// prefix of current ontology
		PrefixManager currentPrefix = this.getOntologyPrefixManager(ontology);

		// the name of new argument
		String nameOfArgumentIndividual = SSBN_NAME_PREFIX;
		if (ssbnNode == null || ssbnNode.getProbNode() == null) {
			// use MExpression's name as a base
			nameOfArgumentIndividual += this.extractName(mExpressionIndividual);
		} else {
			// use node's name as a base
			nameOfArgumentIndividual += ssbnNode.getProbNode().getName();
		}
		// add suffix to name of argument
		nameOfArgumentIndividual += IPROWL2ModelUser.ARGUMENT_NUMBER_SEPARATOR + argumentNumber;

		// extract factory
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// hasArgument
		OWLObjectProperty hasArgumentProperty = factory.getOWLObjectProperty(this.getHasArgumentPropertyName(),
				prowl2Prefix);

		// arguments of SSBNNodes are supposedly resolved to a single value
		// (i.e., they are constants)
		OWLClass argumentClass = factory.getOWLClass(CONSTANTARGUMENT, prowl2Prefix);

		// get new argument
		OWLIndividual argumentIndividual = factory.getOWLNamedIndividual(nameOfArgumentIndividual, currentPrefix);

		// specify that argumentClass is the type of argumentIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLClassAssertionAxiom(argumentClass, argumentIndividual));

		// add axiom: mExpressionIndividual -> hasArgument -> argumentIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology, factory
				.getOWLObjectPropertyAssertionAxiom(hasArgumentProperty, mExpressionIndividual, argumentIndividual));

		// add the inverse: argumentIndividual -> isArgumentOf -> mExpressionIndividual
		ontology.getOWLOntologyManager().addAxiom(ontology,
				// isArgumentOf
				factory.getOWLObjectPropertyAssertionAxiom(factory.getOWLObjectProperty(ISARGUMENTOF, prowl2Prefix),
						argumentIndividual, mExpressionIndividual));

		// add axiom: argumentIndividual -> hasArgumentNumber = argNumber
		ontology.getOWLOntologyManager().addAxiom(ontology,
				// hasArgumentNumber
				factory.getOWLDataPropertyAssertionAxiom(factory.getOWLDataProperty(HASARGUMENTNUMBER, prowl2Prefix),
						// subject
						argumentIndividual,
						// object
						argumentNumber));

		// extract the mebn object
		MultiEntityBayesianNetwork mebn = null;
		// try the SSBN object
		if (ssbn != null) {
			mebn = ssbn.getMEBN();
		}
		// if failed, try the node
		if (mebn == null && ssbnNode != null) {
			try {
				mebn = ssbnNode
						// extract the resident node associated with this node
						.getResident()
						// extract the MFrag where the resident node resides
						.getMFrag()
						// extract the MEBN object where the MFrag resides
						.getMultiEntityBayesianNetwork();
			} catch (NullPointerException e) {
				Debug.println(getClass(), "Could not retrieve the MEBN object from the SSBN node " + ssbnNode, e);
			}
		}
		if (mebn == null) {
			throw new IllegalArgumentException("Could not retrieve a MEBN object from the ssbn: " + ssbn);
		}

		// prepare the axiom: argumentIndividual -> typeOfArgument -> argument's value
		Collection<OWLAxiom> typeOfArgumentAxioms = new ArrayList<>();

		// extract/create the OWL individual/literal of the value of this argument
		OWLObject argValue = null;
		// check if the IRI of the instance is cached in the mebn object
		IRI argInstanceIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, argInstance);
		if (argInstanceIRI != null) {
			// reuse the cached IRI
			argValue = factory.getOWLNamedIndividual(argInstanceIRI);
		} else {
			// retry assuming that it is an instance of some object entity
			ObjectEntityInstance entityInstance = mebn.getObjectEntityContainer()
					.getEntityInstanceByName(argInstance.getEntity().getInstanceName());
			if (entityInstance != null) {
				// check cache
				argInstanceIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, entityInstance);
				if (argInstanceIRI != null) {
					// reuse cache
					argValue = factory.getOWLNamedIndividual(argInstanceIRI);
				} else {
					// create new owl individual for this entity instance
					argValue = factory.getOWLNamedIndividual(entityInstance.getInstanceName(), currentPrefix);
					// update cache
					IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, entityInstance,
							((OWLNamedIndividual) argValue).getIRI());
				}
			} else {
				// retry assuming that it is an instance of categorical entity
				Debug.println(getClass(), argInstance
						+ " was not an instance of some object entity. Retrying with categorical entities...");
				CategoricalStateEntity categoricalEntity = null;
				try {
					categoricalEntity = mebn.getCategoricalStatesEntityContainer()
							.getCategoricalState(argInstance.getEntity().getInstanceName());
				} catch (CategoricalStateDoesNotExistException e) {
					// no need to handle this exception
				}
				if (categoricalEntity != null) {
					// check cache
					argInstanceIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, categoricalEntity);
					if (argInstanceIRI != null) {
						// reuse cache
						argValue = factory.getOWLNamedIndividual(argInstanceIRI);
					} else {
						// create new owl individual for this entity instance
						argValue = factory.getOWLNamedIndividual(categoricalEntity.getName(), currentPrefix);
						// update cache
						IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, categoricalEntity,
								((OWLNamedIndividual) argValue).getIRI());
					}
				} else {
					// retry assuming that it is an instance of boolean entity
					Debug.println(getClass(),
							argInstance + " was not an instance of some categorical entity. Retrying as a boolean...");
					BooleanStateEntity booleanEntity = mebn.getBooleanStatesEntityContainer()
							.getBooleanStateEntityByName(argInstance.getEntity().getInstanceName());
					if (booleanEntity != null) {
						if (mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity().equals(booleanEntity)) {
							// absurd state is a special owl individual
							argValue = factory.getOWLNamedIndividual(ABSURD_INDIVIDUAL, prowl2Prefix);
						} else {
							// other booleans are xsd:boolean
							argValue = factory.getOWLLiteral(Boolean.parseBoolean(booleanEntity.getName()));
						}
					} else {
						// retry assuming that it is an instance of boolean entity
						Debug.println(getClass(),
								argInstance + " was not a boolean entity. It seems to be a new individual.");
					}
				}
			}
		}

		// if no individual was found, create a new object entity instance
		if (argValue == null) {
			// create an individual of root entity
			ObjectEntity root = mebn.getObjectEntityContainer().getRootObjectEntity();
			Debug.println(getClass(), argInstance + " was not an existing entity. It will be added to root = " + root);
			ObjectEntityInstance entityInstance;
			try {
				entityInstance = root.addInstance(argInstance.getEntity().getInstanceName());
			} catch (TypeException e) {
				throw new UnsupportedOperationException(
						"Could not create a new instance " + argInstance + " in the root entity " + root);
			}
			try {
				mebn.getObjectEntityContainer().addEntityInstance(entityInstance);
			} catch (EntityInstanceAlreadyExistsException e) {
				Debug.println(getClass(), argInstance + " was already an entity instance. Ignoring duplicates...", e);
			}

			// create the individual
			argValue = factory.getOWLNamedIndividual(entityInstance.getInstanceName(), currentPrefix);

			// make sure the new individual will be an instance of owl:Thing
			typeOfArgumentAxioms
					.add(factory.getOWLClassAssertionAxiom(factory.getOWLThing(), (OWLIndividual) argValue));

			// update cache
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, entityInstance,
					((OWLNamedIndividual) argValue).getIRI());
		}

		// different axioms must be created accordingly to the type of the domain
		if (argValue instanceof OWLIndividual) {
			// ConstantArgument -> pr-owl:typeOfArgument -> value
			typeOfArgumentAxioms.add(factory.getOWLObjectPropertyAssertionAxiom(
					factory.getOWLObjectProperty(TYPEOFARGUMENT, prowl2Prefix), argumentIndividual,
					(OWLIndividual) argValue));
			// add the inverse too
			typeOfArgumentAxioms.add(factory.getOWLObjectPropertyAssertionAxiom(
					factory.getOWLObjectProperty(ISTYPEOFARGUMENTIN, prowl2Prefix), (OWLIndividual) argValue,
					argumentIndividual));
		} else if (argValue instanceof OWLLiteral) {
			// ConstantArgument -> pr-owl:typeOfDataArgument -> value
			typeOfArgumentAxioms.add(factory.getOWLDataPropertyAssertionAxiom(
					factory.getOWLDataProperty(TYPEOFDATAARGUMENT, prowl2Prefix), argumentIndividual,
					(OWLLiteral) argValue));
			// there is no way to add the inverse (the value is a literal)
		} else {
			throw new UnsupportedOperationException("The owl object " + argValue + " is not supported.");
		}

		// create and commit the typeOfArgument axioms
		ontology.getOWLOntologyManager().addAxioms(ontology, typeOfArgumentAxioms.stream());
	}

	/**
	 * Simply checks if all states of this node are boolean.
	 * 
	 * @param node : node to check
	 * @return true if all states of this node was boolean. False otherwise.
	 * @see Node#getStateAt(int)
	 * @see BooleanStatesEntityContainer
	 */
	public boolean isBooleanNode(Node node) {

		if (node == null) {
			throw new IllegalArgumentException("Called isBooleanNode(null)");
		}

		// this object will be used to check if a state is boolean
		BooleanStatesEntityContainer booleanContainer = DEFAULT_BOOLEAN_STATES_ENTITY_CONTAINER;

		for (int stateIndex = 0; stateIndex < node.getStatesSize(); stateIndex++) {
			String state = node.getStateAt(stateIndex);
			if (booleanContainer.getBooleanStateEntityByName(state) == null) {
				// found a non-boolean state
				// use a boolean OWL class instead
				return false;
			}
		}
		return true;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.BaseIO#getSupportedFilesDescription(boolean)
	 */
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return "PR-OWL 2 (.owl)";
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.mebn.MebnIO#getFileExtension()
	 */
	public String getFileExtension() {
		return FILEEXTENSION;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.BaseIO#getSupportedFileExtensions(boolean)
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return SUPPORTED_EXTENSIONS;
	}

	/**
	 * Loads a {@link MultiEntityBayesianNetwork} from the specified file. It uses
	 * OWL reasoners to access OWL entities.
	 * 
	 * @param file : OWL file to load MTheory from.
	 * @return new instance created with {@link #getMEBNFactory()}
	 * @see #getReasonerFactory()
	 */
	public MultiEntityBayesianNetwork loadMebn(File file) throws IOException, IOMebnException {

		OtherFormatException.refuseRl(file); // before its import, which isn't on the web, stops the loading (#3838)

		// the main access point to OWLAPI is OWLOntology and OWLOntologyManager
		// Instantiate the manager to load and control ontologies
//		OWLOntologyManager manager = (getLastOWLOntology() == null) ? OWLManager.createOWLOntologyManager()
//				// ...or try reusing the existing manager
//				: getLastOWLOntology().getOWLOntologyManager();
		// Do not reuse the manager because if manager points to multiple MTheories
		// then current version of I/O component and the structural reasoner
		// will get confused about which MTheory to access.
		// TODO fix this class to support multiple MTheories in the OWL manager.
		// TODO similarly, also fix the structural reasoner to support multiple MTheories.
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();

		// converts the file to OWL ontology document source
		OWLOntologyDocumentSource documentSource = getDocumentSourceFactory().generateSource(file);

		// sets the mapper to, for example, new
		// AutoVersionIRIMapper(file.getParentFile(), false)
		// this should force owl:Imports to be resolved locally in same folder
		manager.getIRIMappers().add(getOntologyIRIMapperFactory().createMapper(documentSource));
		// imports of the PR-OWL 2 ontologies that are not in the same folder are read from local copies (#164):
		// pr-owl2.owl from the PR-OWL2 definition file, before going to the network and retrying
		// with setUpLocalPROWLSchema below, and the others (e.g. pr-owl-ssbn.owl) from the local copies
		if (this.getProwl2DefinitionIRIMapper() != null) {
			manager.getIRIMappers().add(this.getProwl2DefinitionIRIMapper());
		}
		this.addLocalPROWLIRIMapper(manager);

		// load ontology from file and set as active
		OWLOntology loadedOntology = null;
		// make sure the file is released after it's loaded
		try (InputStream stream = documentSource.getInputStream()
				.orElseThrow(() -> new IOMebnException("Failed to extract input stream (" + file + ")",
						documentSource.toString()))) {
			// actually load the ontology and keep reference to it
			loadedOntology = manager.loadOntologyFromOntologyDocument(stream);

			// following code may be required if OWLAPI uses google guice.
			// this is not required anymore in OWLAPI 5.1.11 or newer
//			if (Boolean.parseBoolean(System.getProperty(UNBBAYES_ENABLE_GOOGLE_GUICE_WORKAROUND, "false")) {
//				Injector injector = Guice.createInjector(
//						new OWLAPIImplModule(Concurrency.NON_CONCURRENT),
//						new OWLAPIParsersModule(), 
//						new OWLAPIServiceLoaderModule() {
//							/** Make sure injections for constructor of OWLOntologyFactoryImpl work */
//							protected void configure() {
//								// do not load instance of OWLOntologyFactory from service loader.
//								// let OWLAPIImplModule load it
////							new OWLOntologyFactoryImpl(ontologyBuilder);
//								
//								// do the same of superclass, except for loadInstancesFromServiceLoader(OWLOntologyFactory.class);
//								loadInstancesFromServiceLoader(OWLParser.class);
//								loadInstancesFromServiceLoader(OWLStorer.class);
//								loadInstancesFromServiceLoader(OWLOntologyIRIMapper.class);
//								loadFactories(OWLDocumentFormatFactory.class, OWLDocumentFormat.class);
//								loadFactories(OWLParserFactory.class, OWLParser.class);
//								loadFactories(OWLStorerFactory.class, OWLStorer.class);
//								loadOntologyManagerFactory();
//							}
//						}
//						);
//				OWLOntologyManager manager = OWLManager.createOWLOntologyManager(injector);
//				OWLOntology ontology = manager.loadOntologyFromOntologyDocument(file);
//				this.setLastOWLOntology(ontology);
//			}
		} catch (UnloadableImportException unloadableException) {

			// check if the error occurred because of import to www.pr-owl.org
			IRI importIRI = unloadableException.getImportsDeclaration().getIRI();
			if (importIRI.getNamespace().equalsIgnoreCase(IRI.create(PROWL2_NAMESPACEURI).getNamespace())) {

				Debug.println(getClass(),
						"Could not import PR-OWL 2 schema from default location. Retrying from local schema files...",
						unloadableException);

				// retry loading the ontology again and keep reference to it
				try {
					// set up the local pr-owl schema files
					this.setUpLocalPROWLSchema(manager);

					if (isClearOntologiesOnImportFailure()) {
						// clear the ontology cache to make sure there's no garbage in the manager.
						// Note: the import map may have garbage,
						// depending on the timing of the import error.
						manager.clearOntologies();
					}

					loadedOntology = manager.loadOntologyFromOntologyDocument(documentSource);

				} catch (OWLOntologyCreationException creationException) {
					throw new IllegalArgumentException(
							"Could not resolve PR-OWL 2 import from local file: " + importIRI, creationException);
				}
			} else {
				// this is not a problem of pr-owl import.
				// Just send the exception to the caller
				throw unloadableException;
			}
		} catch (OWLOntologyAlreadyExistsException | OWLOntologyDocumentAlreadyExistsException e) {
			Debug.println(getClass(), "Ontology is already in memory. It will not be loaded again...", e);
			// make sure the ontology won't be updated again
			loadedOntology = null;
		} catch (Exception e) {
			throw new IllegalArgumentException("Failed to load ontology file " + file, e);
		}

		if (loadedOntology != null) {
			if (this.getLastOWLReasoner() != null) {
				// The reasoner must be reset now
				// because the old reasoner is connected to the old ontology.
				this.setLastOWLReasoner(
						// Setting to null will force re-initialization later.
						null);
				resetCache();
			}
			this.setLastOWLOntology(loadedOntology);
			// it was read from a stream, so the manager doesn't know in what folder its imports are looked for
			manager.setOntologyDocumentIRI(loadedOntology, IRI.create(file));
			OWLAPIObjectEntityContainer.joinDividedClasses(this.getLastOWLOntology()); // before the reasoner starts (#3598)
		}

		// specify reasoner if it is not set
		try {
			if (this.getLastOWLReasoner() == null && this.getLastOWLOntology() != null) {
				OWLReasonerFactory factory = getReasonerFactory();
				this.setLastOWLReasoner(factory.createReasoner(this.getLastOWLOntology()));
				// initialize
				this.getLastOWLReasoner().precomputeInferences();
			}
		} catch (Exception e) {
			throw new IOMebnException("Failed to start reasoner", e);
		}

		// extract default name
		String defaultMEBNName = "MEBN";
		try {
			Optional<IRI> ontologyIRI = this.getLastOWLOntology().getOntologyID().getOntologyIRI();
			if (ontologyIRI.isPresent()) {
				defaultMEBNName = ontologyIRI.get().getFragment();
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Could not extract IRI fragment of ontology: " + this.getLastOWLOntology(), e);
		}

		// instantiate MEBN
		MultiEntityBayesianNetwork mebn = this.getMEBNFactory().createMEBN(defaultMEBNName);
		// force cache to be reset
		resetCache();

		// populate MEBN
		this.loadMEBNFromOntology(mebn, this.getLastOWLOntology(), this.getLastOWLReasoner());

		// populate SSBN
		this.loadSSBNsFromOntology(mebn);

		return mebn;
	}

	/**
	 * Loads the list of SSBNs associated with this ontology.
	 * 
	 * @param mebn : the MEBN object to update.
	 * @see #loadSSBNIndividual(OWLIndividual, MultiEntityBayesianNetwork,
	 *      OWLReasoner)
	 */
	public void loadSSBNsFromOntology(MultiEntityBayesianNetwork mebn) {

		// basic assertions
		if (mebn == null) {
			Debug.println(getClass(), "Attempted to load SSBN with MEBN = " + mebn);
			return;
		}

		// extract the ontology to use
		OWLOntology ontology = this.getLastOWLOntology();

		// extract the class that represents an SSBN
		OWLClass ssbnOWLClass = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(SSBN_OWL_CLASS,
				PROWL2_SSBN_DEFAULTPREFIXMANAGER);

		// extract the individuals of the SSBN class
		getOWLIndividuals(ssbnOWLClass, ontology)
				// load an SSBN from each extracted individual
				.forEach(individual -> {
					try {
						loadSSBNIndividual(individual, mebn);
					} catch (IOException e) {
						throw new UncheckedIOException(e);
					}
				});
	}

	/**
	 * Loads nodes and arcs from an individual of
	 * {@link IPROWL2SSBNIO#SSBN_OWL_CLASS}
	 * 
	 * @param ssbnIndividual : OWL individual of
	 *                       {@link IPROWL2SSBNIO#SSBN_OWL_CLASS} to read.
	 * @param mebn           : the {@link MultiEntityBayesianNetwork} to update.
	 * @param reasoner       : the reasoner to read for OWL properties and
	 *                       associated individuals.
	 * @throws IOException 
	 * @throws SSBNNodeGeneralException
	 * @see MultiEntityBayesianNetwork#addGeneratedSSBN(SSBN)
	 */
	protected void loadSSBNIndividual(OWLIndividual ssbnIndividual, MultiEntityBayesianNetwork mebn) throws IOException {

		// basic assertions
		if (ssbnIndividual == null || mebn == null) {
			Debug.println(getClass(),
					"Attempted to load an SSBN from OWL individual " + ssbnIndividual + ", MEBN = " + mebn);
			return;
		}

		// create a name for the SSBN
		String ssbnName = null;
		if (ssbnIndividual.isNamed()) {
			ssbnName = ssbnIndividual.asOWLNamedIndividual().getIRI().getFragment();
			// remove the prefix from its name
			if (ssbnName != null && ssbnName.startsWith(SSBN_NAME_PREFIX)) {
				ssbnName = ssbnName.substring(SSBN_NAME_PREFIX.length());
			}
		}
		if (ssbnName == null || ssbnName.trim().isEmpty()) {
			// use a default name
			ssbnName = mebn.getName() + System.currentTimeMillis();
		}

		// create an instance of SSBN
		SSBN ssbn = new SSBN();

		// associate it with a Bayes net object.
		// Usually, this method also adds a link from MEBN to ssbn,
		// but here the link won't be automatically created
		// because the MEBN was not referenced yet
		// (i.e., no reference to a resident node was added yet)
		ssbn.setNetwork(new ProbabilisticNetwork(ssbnName));

		// extract the ontology
		OWLOntology ontology = getLastOWLOntology();

		// Extract a mapping from OWL individual's IRI to an entry
		// containing the loaded inidvidual and the generated node
		Map<String, Entry<OWLIndividual, SSBNNode>> iriToSSBNNodeMap = loadSSBNNodeIndividuals(ssbnIndividual, ssbn,
				mebn, ontology);

		// load the edges
		loadSSBNNodeEdges(iriToSSBNNodeMap, ssbn, mebn, ontology);

		// load the conditional probabilities
		loadBNCPTs(iriToSSBNNodeMap, ssbn, mebn, ontology);

		// add the SSBN to MEBN
		// we need to ensure the link from mebn to ssbn is added here
		// because ssbn.setNetwork cannot do it
		// until a resident node is initialized
		// (so, the previous call to ssbn.setNetwork didn't add the link yet).
		mebn.addGeneratedSSBN(ssbn);
	}

	/**
	 * Iterate on individuals of {@link IPROWL2ModelUser#RANDOMVARIABLE} that are
	 * associated with the OWL individual of {@link IPROWL2SSBNIO#SSBN_OWL_CLASS}.
	 * 
	 * @param ssbnIndividual : OWL individual of
	 *                       {@link IPROWL2SSBNIO#SSBN_OWL_CLASS}
	 * @param ssbn           : the {@link SSBN} generated from the OWL individual of
	 *                       {@link IPROWL2SSBNIO#SSBN_OWL_CLASS}.
	 * @param mebn           : the {@link MultiEntityBayesianNetwork} under edit.
	 * @param ontology       : the ontology to read
	 * @return map from String IRI to the entry: key = individual of
	 *         {@link IPROWL2ModelUser#RANDOMVARIABLE} associated with the SSBN,
	 *         value = the generated {@link SSBNNode}.
	 * @see #loadSSBNIndividual(OWLIndividual, MultiEntityBayesianNetwork)
	 */
	protected Map<String, Entry<OWLIndividual, SSBNNode>> loadSSBNNodeIndividuals(OWLIndividual ssbnIndividual,
			SSBN ssbn, MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		Collection<OWLIndividual> rvIndividuals = getObjectPropertyValues(ssbnIndividual,
				factory.getOWLObjectProperty(HASSSBNNODE, PROWL2_SSBN_DEFAULTPREFIXMANAGER), ontology);

		Map<String, Entry<OWLIndividual, SSBNNode>> iriToSSBNNodeMap = new HashMap<>();

		// iterate on the nodes (individuals of RandomVariable)
		// we shall load the edges after all nodes are ready in the SSBN
		for (OWLIndividual rvIndividual : rvIndividuals) {

			// ignore null or anonymous individuals
			if (rvIndividual == null || rvIndividual.isAnonymous()) {
				continue;
			}

			// generate a name for the node
			String nodeName = rvIndividual.asOWLNamedIndividual().getIRI().getFragment();
			if (nodeName.startsWith(RANDOMVARIABLE_PREFIX + SSBN_NAME_PREFIX)) {
				// RVs generated from SSBN should have this prefix.
				nodeName = nodeName.substring((RANDOMVARIABLE_PREFIX + SSBN_NAME_PREFIX).length());
			} else if (nodeName.startsWith(RANDOMVARIABLE_PREFIX)) {
				// also support the default prefix for MEBN RVs
				nodeName = nodeName.substring(RANDOMVARIABLE_PREFIX.length());
			}

			// generate the node instance
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(nodeName);

			// load the description
			try {
				node.setDescription(getLabel(ontology, rvIndividual));
			} catch (Exception e) {
				Debug.println(getClass(),
						"Failed to load description of node " + node + " from rdf:label of " + rvIndividual, e);
			}

			// load the explanation
			try {
				node.setExplanationDescription(getComment(ontology, rvIndividual));
			} catch (Exception e) {
				Debug.println(getClass(),
						"Failed to load text explanation of node " + node + " from rdf:comment of " + rvIndividual, e);
			}
			
			// load the node positions
			try {
				Optional<SerializablePoint2D> position = this.loadNodePosition(ontology,
						rvIndividual.asOWLNamedIndividual());
				if (position.isPresent()) {
					node.setPosition(position.get().getX(), position.get().getY());
				}
			} catch (Exception e) {
				Debug.println(getClass(),
						"Failed to load the position of node " + node + " from the annotations of " + rvIndividual, e);
			}

			// load the states
			Collection<OWLLiteral> stateLiterals = getDataPropertyValues(rvIndividual,
					factory.getOWLDataProperty(HASPOSSIBLEVALUES, getDefaultPrefixManager()), ontology);
			if (stateLiterals == null || stateLiterals.isEmpty()) {
				// check if this is a boolean variable
				boolean isBooleanRandomVariable = false;
				if (this.getLastOWLReasoner() != null) {
					// use reasoner to decide whether this is a boolean variable
					isBooleanRandomVariable = getOWLTypes(rvIndividual, ontology, false)
							.anyMatch(factory.getOWLClass(BOOLEANRANDOMVARIABLE, getDefaultPrefixManager())::equals);
				} else {
					throw new UnsupportedOperationException("OWL DL reasoner is required");
				}
				if (isBooleanRandomVariable) {
					// fill with default boolean values: false, true, absurd.
					// extract such values from a boolean entity container
					BooleanStatesEntityContainer container = mebn.getBooleanStatesEntityContainer();
					if (container == null) {
						// use a default one if nothing was specified
						container = DEFAULT_BOOLEAN_STATES_ENTITY_CONTAINER;
					}
					node.appendState(container.getFalseStateEntity().getName());
					node.appendState(container.getTrueStateEntity().getName());
					node.appendState(container.getAbsurdStateEntity().getName());
				} else {
					Debug.println(getClass(), "Found a random variable with no states: " + rvIndividual);
				}
			} else {
				// resolve the symbolic links
				for (OWLLiteral symbolicLink : stateLiterals) {
					String stateName = this.extractName(symbolicLink);
					IRI linkIRI = null;
					try {
						linkIRI = IRI.create(stateName);
					} catch (Exception e) {
						Debug.println("Could not convert symbolic link '" + symbolicLink + "' to IRI. Using it as-is");
					}
					if (linkIRI != null && !linkIRI.getFragment().isEmpty()) {
						node.appendState(linkIRI.getFragment());
					} else {
						node.appendState(stateName);
					}
				}
			}

			// make sure the conditional probability table contains the node itself
			node.getProbabilityFunction().addVariable(node);

			// add to BN
			ssbn.getNetwork().addNode(node);

			// wrap the ProbabilisticNode with an instance of SSBNNode
			SSBNNode ssbnNode = SSBNNode.getInstance((ProbabilisticNetwork) ssbn.getNetwork(),
					// find associated resident node
					loadResidentNodeFromBNNode(rvIndividual, ssbn, mebn, ontology),
					// the ProbabilisticNode to wrap
					node,
					// do not automatically modify the content of the ProbabilisticNode
					false);
			// add the SSBNNode to SSBN
			ssbn.getSsbnNodeList().add(ssbnNode);

			// load the arguments (OVInstance) of the SSBN node itself
			loadSSBNNodeArguments(ssbnNode, rvIndividual, ssbn, ontology);

			// keep track of what node was generated from what individual
			iriToSSBNNodeMap.put(
					// the key is a string IRI
					rvIndividual.asOWLNamedIndividual().getIRI().toString(),
					// value is the Entry: key = OWLIndividual, value = SSBNNode
					Collections.singletonMap(rvIndividual, ssbnNode).entrySet().iterator().next());
		} // end of iteration to load the nodes only

		return iriToSSBNNodeMap;
	}

	/**
	 * This method will load a node's position as (X,Y) coordinates by reading some
	 * non-standard annotation properties.
	 * 
	 * @param ontology       : the ontology to read
	 * @param nodeIndividual : the individual associated with the node we're reading
	 *                       the position
	 * 
	 * @return the X and Y coordinate.
	 * 
	 * @see #loadSSBNNodeIndividuals(OWLIndividual, SSBN,
	 *      MultiEntityBayesianNetwork, OWLOntology)
	 * @see #saveNodePosition(OWLOntology, OWLNamedIndividual, Node)
	 * @see IPROWL2ModelUser#HASSSBNNODEPOSITION_X
	 * @see IPROWL2ModelUser#HASSSBNNODEPOSITION_Y
	 * @see IPROWL2SSBNIO#PROWL2_SSBN_DEFAULTPREFIXMANAGER
	 * @see Node#getPosition()
	 */
	protected Optional<SerializablePoint2D> loadNodePosition(OWLOntology ontology, OWLNamedIndividual nodeIndividual) {

		// basic assertions...
		if (nodeIndividual == null || ontology == null) {
			Debug.println(getClass(),
					"Cannot load position of node individual " + nodeIndividual + ", ontology " + ontology);
			return Optional.empty();
		}

		// extract the IRI of the individual
		// because annotations work directly with IRIs
		IRI nodeIRI = nodeIndividual.getIRI();
		if (nodeIRI == null) {
			throw new NullPointerException("The IRI of the node individual " + nodeIndividual + " was null.");
		}

		// extract the objects that will be used to extract some entities

		// use the PR-OWL-SSBN prefix for the annotations
		PrefixManager prowlSSBNPrefixManager = PROWL2_SSBN_DEFAULTPREFIXMANAGER;

		// use this annotation to load the X position
		OWLAnnotationProperty propertyX = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLAnnotationProperty(HASSSBNNODEPOSITION_X, prowlSSBNPrefixManager);
		// use this annotation to load the Y position
		OWLAnnotationProperty propertyY = ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLAnnotationProperty(HASSSBNNODEPOSITION_Y, prowlSSBNPrefixManager);

		// iterate on asserted annotation axioms
		Optional<OWLAnnotationAssertionAxiom> axiomX = ontology.annotationAssertionAxioms(nodeIRI, Imports.INCLUDED)
				// extract the X position
				.filter(axiom -> axiom.getProperty().equals(propertyX))
				// use any annotated value if multiple values were found
				.findAny();
		Optional<OWLAnnotationAssertionAxiom> axiomY = ontology.annotationAssertionAxioms(nodeIRI, Imports.INCLUDED)
				// extract the Y position
				.filter(axiom -> axiom.getProperty().equals(propertyY))
				// use any annotated value if multiple values were found
				.findAny();

		// extract the literal values associated with the respective annotations
		Optional<OWLLiteral> literalX;
		if (axiomX.isPresent()) {
			literalX = axiomX.get().getValue().literalValue();
		} else {
			literalX = Optional.empty();
		}
		Optional<OWLLiteral> literalY;
		if (axiomY.isPresent()) {
			literalY = axiomY.get().getValue().literalValue();
		} else {
			literalY = Optional.empty();
		}

		// return the (X,Y) coordinates
		try {
			return Optional.of(new SerializablePoint2D(literalX.get().parseDouble(), literalY.get().parseDouble()));
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to extract the (X,Y) coordinates of the node " + nodeIndividual
					+ " from the annotated literals " + literalX + " and " + literalY, e);
		}

		// by default, return empty if failed
		return Optional.empty();
	}

	/**
	 * Iterate on loaded SSBN nodes and build instances of {@link Edge}
	 * (parent-child relationships).
	 * 
	 * @param iriToSSBNNodeMap : map from string IRI to the entry: key = loaded OWL
	 *                         individual of
	 *                         {@link IPROWL2ModelUser#RANDOMVARIABLE}; value =
	 *                         generated {@link SSBNNode}. See
	 *                         {@link #loadSSBNNodeIndividuals(OWLIndividual, SSBN, MultiEntityBayesianNetwork, OWLOntology)}
	 * @param ssbn             : the {@link SSBN} under edit.
	 * @param mebn             : the {@link MultiEntityBayesianNetwork} being loaded
	 * @param ontology         : the ontology to read.
	 * @see #loadSSBNIndividual(OWLIndividual, MultiEntityBayesianNetwork)
	 */
	protected void loadSSBNNodeEdges(Map<String, Entry<OWLIndividual, SSBNNode>> iriToSSBNNodeMap, SSBN ssbn,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// load the edges by iterating on each node (RandomVariable) again
		for (Entry<OWLIndividual, SSBNNode> childEntry : iriToSSBNNodeMap.values()) {

			// extract the OWL individual
			OWLIndividual childIndividual = childEntry.getKey();

			// extract the SSBNNode instance
			SSBNNode childSSBNNode = childEntry.getValue();

			// ignore null or anonymous individuals
			if (childIndividual.isAnonymous() || childSSBNNode == null) {
				continue;
			}

			// Iterate on childIndividual -> hasSSBNParent -> parentIndividual
			for (OWLIndividual parentIndividual : getObjectPropertyValues(childIndividual,
					factory.getOWLObjectProperty(HASSSBNPARENT, PROWL2_SSBN_DEFAULTPREFIXMANAGER), ontology)) {

				// ignore null or anonymous individuals
				if (parentIndividual == null || parentIndividual.isAnonymous()) {
					continue;
				}

				// extract the SSBNNode instance
				Entry<OWLIndividual, SSBNNode> parentEntry = iriToSSBNNodeMap
						.get(parentIndividual.asOWLNamedIndividual().getIRI().toString());
				if (parentEntry == null) {
					throw new IllegalArgumentException(
							"Parent " + parentIndividual + " was not found. Child = " + childIndividual);
				}
				SSBNNode parentSSBNNode = parentEntry.getValue();

				// add the parent-child link.
				// this will also add an Edge to the network
				try {
					childSSBNNode.addParent(parentSSBNNode,
							// no need to assert that the parent has a resident node
							false);
				} catch (SSBNNodeGeneralException e) {
					throw new UnsupportedOperationException("Failed to connect the parent node " + parentIndividual
							+ " to the child " + childIndividual, e);
				}
			} // end of iteration on parent individuals
		} // end of iteration to load edges
	}

	/**
	 * Loads from the ontology the conditional probability distribution of a node
	 * 
	 * @param iriToSSBNNodeMap : map from String IRI to the entry: key = individual
	 *                         of {@link IPROWL2ModelUser#RANDOMVARIABLE} associated
	 *                         with the {@link SSBN}, value = the generated
	 *                         {@link SSBNNode}.
	 * @param ssbn             : the ssbn to fill
	 * @param mebn             : the {@link MultiEntityBayesianNetwork} to be used
	 *                         as a reference
	 * @param ontology         : the ontology to read.
	 * @throws IOException 
	 * 
	 * @see #loadSSBNDeclarativeDistribution(OWLIndividual, SSBNNode, OWLOntology,
	 *      SSBN, Map)
	 * @see #loadSSBNPROWLTable(OWLIndividual, SSBNNode, OWLOntology, SSBN, Map)
	 */
	protected void loadBNCPTs(Map<String, Entry<OWLIndividual, SSBNNode>> iriToSSBNNodeMap, SSBN ssbn,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) throws IOException {

		// extract the OWL factory to access classes/properties
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// extract the OWL class DeclarativeDistribution.
		// this will be used to check if we need to parse scripts
		OWLClass declarativeDistOWLClass = factory.getOWLClass(DECLARATIVEDISTRIBUTION, getDefaultPrefixManager());

		// iterate on each node
		for (Entry<OWLIndividual, SSBNNode> entry : iriToSSBNNodeMap.values()) {

			// extract the individual of RandomVariable
			OWLIndividual nodeIndividual = entry.getKey();

			// extract the SSBN node
			SSBNNode ssbnNode = entry.getValue();

			// extract the associated distributions
			Collection<OWLIndividual> distributions = getObjectPropertyValues(nodeIndividual,
					factory.getOWLObjectProperty(HASPROBABILITYDISTRIBUTION, getDefaultPrefixManager()), ontology);
			if (distributions.isEmpty()) {
				Debug.println(getClass(),
						"No conditional probability distribution was found for the node " + nodeIndividual);
				continue;
			}
			if (distributions.size() > 1) {
				Debug.println(getClass(),
						"More than one conditional probability distribution was found. This program will use the 1st. Node = "
								+ nodeIndividual);
			}
			// use the 1st one
			OWLIndividual distIndividual = distributions.iterator().next();

			// check the distribution type (PR-OWL table or Declarative Distribution)
			// and load the conditional probability accordingly to the type
			if (getOWLTypes(distIndividual, ontology, false).anyMatch(declarativeDistOWLClass::equals)) {
				// it has a script to parse
				loadSSBNDeclarativeDistribution(distIndividual, ssbnNode, ontology, ssbn, iriToSSBNNodeMap);
			} else {
				// no script to parse.
				// expect a PR-OWL Table by default
				loadSSBNPROWLTable(distIndividual, ssbnNode, ontology, ssbn, iriToSSBNNodeMap);
			}
		} // end of iteration on nodes
	}

	/**
	 * Load a conditional probability distribution as an individual of the
	 * pr-owl2:DeclarativeDistribution.
	 * 
	 * @param distIndividual   : individual of DeclarativeDistribution.
	 * @param ssbnNode         : owner of the conditional probability distribution
	 * @param ontology         : ontology to read
	 * @param ssbn             : reference to the network containing the owner of
	 *                         the distribution
	 * @param iriToSSBNNodeMap : map from string IRI to the entry: key = OWL
	 *                         individuals of RandomVariable; value = the respective
	 *                         {@link SSBNNode} generated in
	 *                         {@link #loadSSBNNodeIndividuals(OWLIndividual, SSBN, MultiEntityBayesianNetwork, OWLOntology)}.
	 * @see #saveBNDeclarativeDistribution(Node, OWLOntology, ProbabilisticNetwork,
	 *      Map)
	 */
	protected void loadSSBNDeclarativeDistribution(OWLIndividual distIndividual, SSBNNode ssbnNode,
			OWLOntology ontology, SSBN ssbn, Map<String, Entry<OWLIndividual, SSBNNode>> iriToSSBNNodeMap) {

		// prepare the factory to read classes/properties
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// read the script format
		Collection<OWLLiteral> formats = getDataPropertyValues(distIndividual,
				factory.getOWLDataProperty(ISREPRESENTEDAS, getDefaultPrefixManager()), ontology);

		// extract the format to use.
		DeclarativeDistributionFormat scriptFormat = null;
		if (formats != null && !formats.isEmpty()) {
			if (formats.size() > 1) {
				Debug.println(getClass(), "More than 1 script format found. Will use the 1st. Formats = " + formats);
			}
			OWLLiteral formatLiteral = formats.iterator().next();
			scriptFormat = DeclarativeDistributionFormat.valueOf(formatLiteral.getLiteral());
		}
		if (scriptFormat == null) {
			Debug.println(getClass(), "No valid format found for distribution " + distIndividual
					+ ". Will use default = " + DeclarativeDistributionFormat.Hugin_NET);
			// use Hugin NET format as default
			scriptFormat = DeclarativeDistributionFormat.Hugin_NET;
		}

		// extract the script
		Collection<OWLLiteral> scripts = getDataPropertyValues(distIndividual,
				factory.getOWLDataProperty(HASDECLARATION, getDefaultPrefixManager()), ontology);
		if (scripts != null && !scripts.isEmpty()) {
			if (scripts.size() > 1) {
				Debug.println(getClass(), "More than 1 script found. Will use the 1st. Scripts = " + scripts);
			}
			// parse the script accordingly to the format
			parseCPTScript(scripts.iterator().next().getLiteral(), ssbnNode.getProbNode(), ssbn, scriptFormat);
		} else {
			Debug.println(getClass(), "No valid script found for distribution " + distIndividual);
		}
	}

	/**
	 * Parses the provided script and fills the {@link PotentialTable} of the
	 * provided node.
	 * 
	 * @param script       : script to parse
	 * @param node         : node to fill the
	 *                     {@link ProbabilisticNode#getProbabilityFunction()}
	 * @param ssbn         : reference to the {@link SSBN} containing the node.
	 * @param scriptFormat : type/syntax of the script. Currently, only the
	 *                     {@link DeclarativeDistributionFormat#Hugin_NET} is
	 *                     supported.
	 * @see #generateCPTScript(IRandomVariable, ProbabilisticNetwork,
	 *      unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser.DeclarativeDistributionFormat)
	 */
	protected void parseCPTScript(String script, ProbabilisticNode node, SSBN ssbn,
			DeclarativeDistributionFormat scriptFormat) {

		if (DeclarativeDistributionFormat.Hugin_NET.equals(scriptFormat)) {
			parseHuginNetCPTScript(script, node, ssbn);
		} else {
			throw new UnsupportedOperationException("Script format " + scriptFormat + " is not supported yet.");
		}
	}

	/**
	 * @param script
	 * @param node
	 * @param ssbn
	 * @see NetIO
	 * @see #generateHuginNetCPTScript(IRandomVariable, ProbabilisticNetwork)
	 * @see #parseCPTScript(String, ProbabilisticNode, SSBN,
	 *      unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser.DeclarativeDistributionFormat)
	 */
	private void parseHuginNetCPTScript(String script, ProbabilisticNode node, SSBN ssbn) {

		// make sure the ssbn contains the node
		if (ssbn.getNetwork().getNode(node.getName()) == null) {
			throw new IllegalArgumentException(
					"A node must be included to the SSBN before updating its conditional probability distribution. The node was "
							+ node + ", the network was " + ssbn.getNetwork());
		}

		// clean the CPT before overwriting with the script
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			if (node.getProbabilityFunction().variableCount() == 0) {
				break;
			}
			node.getProbabilityFunction().removeVariable(node.getProbabilityFunction().getVariableAt(0), false);
		}

		// reuse the NetIO class. Extend it in this anonymous inner class.
		NetIO io = new NetIO() {
			/** Just load the "Node" and "Potential" declaration of current node */
			@Override
			public Graph load(File thisFileWillBeIgnored) throws IOException {

				// read the script instead of a file
				StreamTokenizer st = new StreamTokenizer(new StringReader(script.trim()));
				this.setUpStreamTokenizer(st);

				// read the "node" and "potential" declarations
				// The end of the file is the normal end of this loop, so read with getNextOrEof: since #776
				// getNext throws a LoadException at the end of the stream (it means a truncated declaration).
				while (getNextOrEof(st) != StreamTokenizer.TT_EOF) {

					// load the "node" declaration to a stub net just to sort the states,
					// to ensure the states are in the expected order.
					this.loadNodeDeclaration(st,
							// create a stub network so that we don't change the SSBN
							new ProbabilisticNetwork("") {
								private static final long serialVersionUID = -2052946310058955648L;

								/**
								 * Sort the states of the respective node in the SSBN when a new node is created
								 * by the loadNodeDeclaration method.
								 */
								@Override
								public void addNode(Node stubNode) {
									// name must match
									if (!node.getName().equals(stubNode.getName())) {
										throw new IllegalArgumentException("The script is declaring a node called "
												+ stubNode + ", but the expected name was " + node
												+ ". The script was: \n" + script);
									}
									// number of states must match
									if (node.getStatesSize() != stubNode.getStatesSize()) {
										throw new IllegalArgumentException("Expected number of states in node " + node
												+ " is " + node.getStatesSize() + ", but the script had "
												+ stubNode.getStatesSize() + ". The script was: \n" + script);
									}
									// just rename the states instead of actually sorting
									for (int stateIndex = 0; stateIndex < stubNode.getStatesSize(); stateIndex++) {
										node.setStateAt(stubNode.getStateAt(stateIndex), stateIndex);
									}
								}
							},
							// any builder should work here
							DefaultProbabilisticNetworkBuilder.newInstance());

					// load the potential directly to the SSBN
					this.loadPotentialDeclaration(st,
							// use network that delegates getNode to SSBN and does nothing in addEdge
							// so that loadPotentialDeclaration can load the probabilities
							// to nodes in the SSBN, without making changes to the structure.
							new ProbabilisticNetwork("") {
								private static final long serialVersionUID = -8494694197661392731L;

								/** Refer to the nodes in the original SSBN */
								@Override
								public Node getNode(String name) {
									return ssbn.getNetwork().getNode(name);
								}

								/** Let loadPotentialDeclaration only update the CPT */
								@Override
								public void addEdge(Edge edge) throws InvalidParentException {
									if (edge.getDestinationNode() instanceof IRandomVariable) {
										IRandomVariable v2 = (IRandomVariable) edge.getDestinationNode();
										IProbabilityFunction auxTab = v2.getProbabilityFunction();
										auxTab.addVariable(edge.getOriginNode());
									}
								}

								/** Do not let loadPotentialDeclaration update the network */
								@Override
								public void addNode(Node node) {
									// do nothing
								}
							});
				} // ignore other declarations

				return ssbn.getNetwork();
			}
		};

		// now, actually load the script
		try {
			// no need to specify a file because the reader won't use it
			io.load(null);
		} catch (IOException e) {
			throw new UncheckedIOException(
					"Failed to load the Hugin NET script of the conditional probability of node " + node, e);
		}
	}

	/**
	 * Reads a PR-OWL table to fill the conditional probability distribution of a
	 * node
	 * 
	 * @param distIndividual   : individual of PR-OWLTable
	 * @param ssbnNode         : the node to fill
	 * @param ontology         : the ontology to read
	 * @param ssbn             : reference to the {@link SSBN}
	 * @param iriToSSBNNodeMap : map from string IRI to the entry: key = OWL
	 *                         individuals of RandomVariable; value = the respective
	 *                         {@link SSBNNode} generated in
	 *                         {@link #loadSSBNNodeIndividuals(OWLIndividual, SSBN, MultiEntityBayesianNetwork, OWLOntology)}.
	 * @throws IOException 
	 * @see #saveBNPROWLTable(Node, OWLOntology, ProbabilisticNetwork, Map)
	 */
	protected void loadSSBNPROWLTable(OWLIndividual distIndividual, SSBNNode ssbnNode, OWLOntology ontology, SSBN ssbn,
			Map<String, Entry<OWLIndividual, SSBNNode>> iriToSSBNNodeMap) throws IOException {
		
		// extract the factory and prefixes to access classes/properties
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();
		PrefixManager prowlPrefix = getDefaultPrefixManager();
		PrefixManager prowlSSBNPrefix = PROWL2_SSBN_DEFAULTPREFIXMANAGER;
		
		// prepare the properties to use
		OWLObjectProperty hasProbabilityAssignment = factory.getOWLObjectProperty(HASPROBABILITYASSIGNMENT, prowlPrefix);
		OWLDataProperty hasStateName = factory.getOWLDataProperty(HASSTATENAME, prowlPrefix);
		OWLDataProperty hasStateProbability = factory.getOWLDataProperty(HASSTATEPROBABILITY, prowlPrefix);
		OWLObjectProperty hasSSBNConditioningState = factory.getOWLObjectProperty(HASSSBNCONDITIONINGSTATE, prowlSSBNPrefix);
		OWLObjectProperty hasParentInTable = factory.getOWLObjectProperty(HASPARENTINTABLE, prowlSSBNPrefix);
		OWLDataProperty hasParentStateInTable = factory.getOWLDataProperty(HASPARENTSTATEINTABLE, prowlSSBNPrefix);
		
		// extract the MEBN object to access entities (e.g., PR-OWL booleans)
		MultiEntityBayesianNetwork mebn = ssbn.getMEBN();
		
		// extract the conditional probability table to fill
		ProbabilisticNode child = ssbnNode.getProbNode();
		PotentialTable table = child.getProbabilityFunction();
		
		
		// iterate on the related individuals of pr-owl:ProbabilityAssignment
		for (OWLIndividual probAssignmentIndividual : getObjectPropertyValues(distIndividual, 
				// PR-OWLTable -> hasProbabilityAssignment -> ProbabilityAssignment
				hasProbabilityAssignment, ontology)) {

			// initialize a coordinate to be used to access the cells in the table
			int[] coord = table.getMultidimensionalCoord(0);

			// extract the values of the header (i.e., parents and their states)
			for (OWLIndividual condition : getObjectPropertyValues(
					// ProbabilityAssignment -> hasSSBNConditioningState -> SSBNConditioningState
					probAssignmentIndividual, hasSSBNConditioningState, ontology)) {

				// extract the parent node
				OWLIndividual parentIndividual = getObjectPropertyValues(condition, hasParentInTable, ontology).stream()
						.findAny().orElseThrow(() -> new IOException(
								"No parent was found in the PR-OWLTable's condition " + condition));

				// get the node instance from the OWL individual
				ProbabilisticNode parent = iriToSSBNNodeMap
						.get(parentIndividual.asOWLNamedIndividual().getIRI().toString()).getValue().getProbNode();

				// get the index of this parent in the coordinate
				int parentIndex = table.getVariableIndex(parent);
				if (parentIndex < 0) {
					throw new IOException(
							"Could not find parent " + parent + " in the conditional probability table " + table);
				}

				// extract the state of the parent node
				OWLLiteral parentStateName = getDataPropertyValues(condition, hasParentStateInTable, ontology).stream()
						.findAny().orElseThrow(() -> new IOException(
								"No parent's state was found in the PR-OWLTable's condition " + condition));

				// get the index of the parent's state accordingly to the extracted state's name
				int parentStateIndex = -1;
				// check if it's boolean
				BooleanStateEntity booleanState = mebn.getBooleanStatesEntityContainer()
						.getBooleanStateEntityByName(parentStateName.getLiteral());
				if (booleanState != null) {
					// this is boolean. Just use the literal as-is (the literal is the name)
					parentStateIndex = parent.getStateIndex(parentStateName.getLiteral());
				} else {
					// if not boolean, resolve literal as URI
					parentStateIndex = parent.getStateIndex(
							// use the same method that generates names from entity individuals
							extractName(factory.getOWLNamedIndividual(parentStateName.getLiteral())));
				}
				if (parentStateIndex < 0) {
					throw new IOException("Could not find state " + parentStateName + " of parent " + parent
							+ " in the PR-OWLTable's condition " + condition);
				}

				// update the coordinate of this parent
				coord[parentIndex] = parentStateIndex;
			}

			// extract the name of the state of the child
			OWLLiteral stateName = getDataPropertyValues(
					// ProbabilityAssignment -> hasStateName -> xsd:string
					probAssignmentIndividual, hasStateName, ontology).stream().findAny()
							.orElseThrow(() -> new IOException("No state name was found in the probability assignment "
									+ probAssignmentIndividual));

			// find the index of this state
			int stateIndex = child.getStateIndex(stateName.getLiteral());
			if (stateIndex < 0) {
				throw new IOException(stateName + " is not a valid state of the node " + child);
			}

			// set the respective coordinate to the above index.
			// By default, 0 is the position of the owner of the table
			coord[0] = stateIndex;

			// extract the probability of this cell
			Optional<OWLLiteral> probLiteral = getDataPropertyValues(
					// ProbabilityAssignment -> hasStateProbability -> xsd:float
					probAssignmentIndividual, hasStateProbability, ontology).stream().findAny();
			if (probLiteral.isPresent()) {
				// set the probability of current cell
				table.setValue(coord, probLiteral.get().parseFloat());
			} else {
				throw new IOException("No probability was found in the  probability assignment "
						+ probAssignmentIndividual + " of node " + child);
			}
		} // end of iteration on probability assignment individuals
	}

	/**
	 * Loads the resident node associated with the provided ssbn node
	 * 
	 * @param rvIndividual : individual of {@link IPROWL2ModelUser#RANDOMVARIABLE}
	 * @param ssbn         : {@link SSBN} under edit
	 * @param mebn         : {@link MultiEntityBayesianNetwork} under edit
	 * @param ontology     : the ontology we are loading
	 * 
	 * @return the loaded resident node
	 * 
	 * @see #loadSSBNNodeIndividuals(OWLIndividual, SSBN,
	 *      MultiEntityBayesianNetwork, OWLOntology)
	 */
	protected ResidentNode loadResidentNodeFromBNNode(OWLIndividual rvIndividual, SSBN ssbn,
			MultiEntityBayesianNetwork mebn, OWLOntology ontology) {

		// prepare a stub node which only contains minimal information.
		// This will be returned if the SSBN node has no link to a resident node.
		ResidentNode stub = new ResidentNode(
				// at least make sure the names are unique in the SSBN
				// because SSBNNode#equals compares resident's names as well.
				(rvIndividual == null ? ABSURD : extractName(rvIndividual)),
				// the MFrag can be anything,
				// given that it has a reference to the MEBN object
				new MFrag(ABSURD, mebn));

		// extract the factory to get the OWL classes/properties
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// load the MExpression associated with the random variable
		Optional<OWLIndividual> mExpression = getObjectPropertyValues(rvIndividual,
				// RandomVariable -> pr-owl:isTypeOfMExpression -> MExpression
				factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, getDefaultPrefixManager()), ontology).stream()
						.findAny();
		if (!mExpression.isPresent()) {
			Debug.println(getClass(), "No associated MExpression was found from the individual " + rvIndividual);
			return stub;
		}

		// load the MExpression associated with the related resident node
		Optional<OWLIndividual> originalMExpression = getObjectPropertyValues(mExpression.get(),
				// MExpression -> pr-owl-ssbn:hasOriginalMExpression -> MExpression
				factory.getOWLObjectProperty(HASORIGINALMEXPRESSION, PROWL2_SSBN_DEFAULTPREFIXMANAGER), ontology)
						.stream().findAny();
		if (!originalMExpression.isPresent()) {
			Debug.println(getClass(),
					"No original/resident MExpression was found from the individual " + mExpression.get());
			return stub;
		}

		// load the resident node associated with the MExpression
		Optional<OWLIndividual> residentIndividual = getObjectPropertyValues(originalMExpression.get(),
				// MExpression -> pr-owl:isMExpressionOf -> Node
				factory.getOWLObjectProperty(ISMEXPRESSIONOF, getDefaultPrefixManager()), ontology).stream().findAny();
		if (!residentIndividual.isPresent()) {
			Debug.println(getClass(), "No resident node was found from the individual " + originalMExpression.get());
			return stub;
		}

		// extract the resident node's name.
		// remove prefixes, if any
		String residentName = this.extractName(residentIndividual.get().asOWLNamedIndividual());
		if (residentName.startsWith(RESIDENT_NAME_PREFIX)) {
			residentName = residentName.substring(RESIDENT_NAME_PREFIX.length());
		}

		// find the node instance from its name
		ResidentNode resident = mebn.getDomainResidentNode(residentName);
		if (resident == null) {
			Debug.println(getClass(), "No resident node object was found in " + mebn + ". The OWL individual was "
					+ residentIndividual.get());
			return stub;
		}

		return resident;
	}

	/**
	 * Load the arguments ({@link OVInstance}) of the {@link SSBNNode} (i.e., an
	 * instantiation of the arguments of the associated resident node).
	 * 
	 * @param ssbnNode     : node to add arguments. {@link SSBNNode#getResident()}
	 *                     must point to a valid {@link ResidentNode}.
	 * @param rvIndividual : individual of {@link IPROWL2ModelUser#RANDOMVARIABLE}
	 * @param ssbn         : the {@link SSBN} where the {@link SSBNNode} resides.
	 * @param ontology     : the ontology to read
	 */
	protected void loadSSBNNodeArguments(SSBNNode ssbnNode, OWLIndividual rvIndividual, SSBN ssbn,
			OWLOntology ontology) {

		// basic assertions
		if (ssbnNode == null || rvIndividual == null || ssbnNode.getResident() == null) {
			Debug.println(getClass(), "Ignoring an attempt to fill the arguments of an invalid SSBN node '" + ssbnNode
					+ "'. The OWL individual was " + rvIndividual);
			return;
		}
		if (ontology == null) {
			throw new NullPointerException("No ontology was provided. No argument will be loaded.");
		}

		// extract the factory to get the OWL classes/properties
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();

		// load the MExpression associated with the random variable
		Optional<OWLIndividual> mExpression = getObjectPropertyValues(rvIndividual,
				// RandomVariable -> pr-owl:isTypeOfMExpression -> MExpression
				factory.getOWLObjectProperty(ISTYPEOFMEXPRESSION, getDefaultPrefixManager()), ontology).stream()
						.findAny();
		if (!mExpression.isPresent()) {
			Debug.println(getClass(),
					"Arguments will not be loaded: no associated MExpression was found from the individual "
							+ rvIndividual);
			return;
		}

		// extract the resident node so that we can retrieve
		// the ordinary variables of the arguments
		ResidentNode resident = ssbnNode.getResident();

		// prepare a collection of arguments to fill
		// also keep track of the ordering number
		Map<OVInstance, Integer> ssbnArgumentsOrder = new HashMap<>();

		// prepare some properties to be accessed in a loop

		// Argument -> pr-owl:hasArgumentNumber -> xsd:integer
		OWLDataProperty hasArgumentNumberProperty = factory.getOWLDataProperty(HASARGUMENTNUMBER,
				getDefaultPrefixManager());
		// Argument -> pr-owl:typeOfArgument -> owl:Thing
		OWLObjectProperty typeOfArgumentProperty = factory.getOWLObjectProperty(TYPEOFARGUMENT,
				getDefaultPrefixManager());
		// Argument -> pr-owl:typeOfDataArgument -> owl:Literal
		OWLDataProperty typeOfDataArgumentProperty = factory.getOWLDataProperty(TYPEOFDATAARGUMENT,
				getDefaultPrefixManager());

		// iterate on associated arguments
		for (OWLIndividual argIndividual : getObjectPropertyValues(mExpression.get(),
				// MExpression -> pr-owl:hasArgument -> Argument
				factory.getOWLObjectProperty(getHasArgumentPropertyName(), getDefaultPrefixManager()), ontology)) {

			// obtain the argument number (order of the argument)
			int argNumber = -1;
			Optional<OWLLiteral> argNumberLiteral = getDataPropertyValues(argIndividual, hasArgumentNumberProperty,
					ontology).stream().findAny();
			if (argNumberLiteral.isPresent()) {
				argNumber = argNumberLiteral.get().parseInteger();
			} else {
				Debug.println(getClass(), "Argument " + argIndividual + " has no argument number.");
			}

			if ((argNumber - 1) < 0 || resident.getOrdinaryVariableList().size() <= (argNumber - 1)) {
				Debug.println(getClass(), "Resident " + resident + " has no argument at position " + argNumber);
				continue;
			}

			// extract the ordinary variable in this position
			OrdinaryVariable ov = resident.getOrdinaryVariableByIndex(
					// argument number starts from 1, so subtract 1 to get the index
					argNumber - 1);

			// extract the value of the argument: owl individual or literal
			// try pr-owl:typeOfArgument first
			Optional<OWLObject> valueIndividual = getObjectPropertyValues(argIndividual, typeOfArgumentProperty,
					ontology).stream().map(ind -> (OWLObject) ind).findAny();
			if (!valueIndividual.isPresent()) {
				// retry pr-owl:typeOfDataArgument
				getDataPropertyValues(argIndividual, typeOfDataArgumentProperty, ontology).stream().findAny();
			}

			// add the value and the argument number to the mapping
			ssbnArgumentsOrder.put(
					// create a new instance of OVInstance
					OVInstance.getInstance(ov, LiteralEntityInstance.getInstance(
							// convert OWL individual or OWL Literal to String
							extractName(valueIndividual
									// arguments must be associated with some value...
									.orElseThrow(() -> new IllegalArgumentException(
											"No value was found for the SSBN node argument " + argIndividual))),
							// use the same type of the Ordinary Variable
							ov.getValueType())),
					argNumber);
		}

		// sort the arguments by its argument number
		List<OVInstance> ssbnArguments = new ArrayList<>(ssbnArgumentsOrder.keySet());
		Collections.sort(ssbnArguments,
				(arg1, arg2) -> ssbnArgumentsOrder.get(arg1).intValue() - ssbnArgumentsOrder.get(arg2).intValue());

		// set the arguments in the ssbn node object
		ssbnNode.setArguments(ssbnArguments);

	}

	/**
	 * This is used in {@link #loadMebn(File)} to pre-load pr-owl schema from local
	 * file.
	 * 
	 * @param manager
	 * 
	 * @return loaded location
	 * @throws OWLOntologyCreationException : if the pr-owl schema could not be added to the manager.
	 * 
	 * @see IPROWL2ModelUser#PROWL2_MODEL_FILE_PATH
	 * @see #getDocumentSourceFactory()
	 * @see #getOntologyIRIMapperFactory()
	 */
	protected String setUpLocalPROWLSchema(OWLOntologyManager manager) throws OWLOntologyCreationException {

		// configure the manager to load the pr-owl2 schema from a local file
		File schemaFile = null;

		// try the classpath root
		try {
			schemaFile = new File(
					getClass().getClassLoader().getResource(IPROWL2ModelUser.PROWL2_MODEL_FILE_PATH).toURI());
			if (!schemaFile.exists()) {
				Debug.println(getClass(), "Could not find local pr-owl schema in the project's classpath: "
						+ IPROWL2ModelUser.PROWL2_MODEL_FILE_PATH);
				// make sure we are not pointing to any resource.
				schemaFile = null;
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to force the manager to load the pr-owl schema from classpath root.", e);
		}
		if (schemaFile == null) {
			Debug.println(getClass(),
					"Forcing the manager to load the pr-owl schema from the project's root directly...");
			// try the root directory
			schemaFile = new File(IPROWL2ModelUser.PROWL2_MODEL_FILE_PATH).getAbsoluteFile();
			if (!schemaFile.exists()) {
				Debug.println(getClass(),
						"Could not find a local pr-owl schema file in the project's root directory: " + schemaFile);
				// make sure we are not pointing to any resource.
				schemaFile = null;
			}
		}

		if (schemaFile == null) {
			throw new OWLOntologyCreationException(
					"Could not find any local pr-owl schema. Base: " + IPROWL2ModelUser.PROWL2_MODEL_FILE_PATH);
		}

		// the PR-OWL2 schema document source
		OWLOntologyDocumentSource prowlSchemaSource = getDocumentSourceFactory().generateSource(schemaFile);
		
		// sets the mapper to, for example, new
		// AutoVersionIRIMapper(file.getParentFile(), false)
		// this should force owl:Imports to be resolved locally in same folder too
		manager.getIRIMappers().add(getOntologyIRIMapperFactory().createMapper(prowlSchemaSource));
		
		// eagerly load the pr-owl schema if flag is on
		if (isEagerLoadLocalPROWLSchema()) {
			manager.loadOntologyFromOntologyDocument(prowlSchemaSource);
		}
		
		Debug.println(getClass(),
				"Added " + schemaFile + " and its parent " + schemaFile.getParent() + " to IRI mapper.");
		
		return schemaFile.toString();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.BaseIO#supports(java.io.File, boolean)
	 */
	public boolean supports(File file, boolean isLoadOnly) {
		String fileExtension = null;
		try {
			int index = file.getName().lastIndexOf(".");
			if (index >= 0) {
				fileExtension = file.getName().substring(index + 1);
			}
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
		return this.supports(fileExtension, isLoadOnly);
	}

	/**
	 * Checks file extension compatibility.
	 * 
	 * @param extension
	 * @param isLoadOnly
	 * @return whether extension matches with {@link #getFileExtension()}
	 * @see #supports(File, boolean)
	 */
	public boolean supports(String extension, boolean isLoadOnly) {
		return getFileExtension().equalsIgnoreCase(extension);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.BaseIO#load(java.io.File)
	 */
	public Graph load(File input) throws LoadException, IOException {
		return this.loadMebn(input);
	}

	/**
	 * @return the format generated by this factory will be used in
	 *         {@link #saveMebn(File, MultiEntityBayesianNetwork)} in order to save
	 *         the OWL ontology in a specific format. By default, this is a
	 *         {@link RDFXMLDocumentFormatFactory} (so it will save in RDF/OWL
	 *         format by default).
	 * @see org.semanticweb.owlapi.formats.OWLXMLDocumentFormatFactory
	 */
	public OWLDocumentFormatFactory getOntologyFormatFactory() {
		return ontologyFormatFactory;
	}

	/**
	 * @param ontologyFormatFactory : the format generated by this factory will be
	 *                              used in
	 *                              {@link #saveMebn(File, MultiEntityBayesianNetwork)}
	 *                              in order to save the OWL ontology in a specific
	 *                              format. By default, this is a
	 *                              {@link RDFXMLDocumentFormatFactory} (so it will
	 *                              save in RDF/OWL format by default).
	 * @see org.semanticweb.owlapi.formats.OWLXMLDocumentFormatFactory
	 */
	public void setOntologyFormatFactory(OWLDocumentFormatFactory ontologyFormatFactory) {
		this.ontologyFormatFactory = ontologyFormatFactory;
	}

	/**
	 * @return if true,
	 *         {@link #getDataPropertyValues(OWLIndividual, OWLDataPropertyExpression, OWLOntology)}
	 *         will use {@link #getLastOWLReasoner()} and perform DL reasoning to
	 *         retrieve data property values/literals. If false, then only the
	 *         asserted (explicitly specified) values will be retrieved.
	 */
	public boolean isToInferDataPropertyValues() {
		return isToInferDataPropertyValues;
	}

	/**
	 * @param isToInferDataPropertyValues : if true,
	 *                                    {@link #getDataPropertyValues(OWLIndividual, OWLDataPropertyExpression, OWLOntology)}
	 *                                    will use {@link #getLastOWLReasoner()} and
	 *                                    perform DL reasoning to retrieve data
	 *                                    property values/literals. If false, then
	 *                                    only the asserted (explicitly specified)
	 *                                    values will be retrieved.
	 */
	public void setToInferDataPropertyValues(boolean isToInferDataPropertyValues) {
		this.isToInferDataPropertyValues = isToInferDataPropertyValues;
	}

	/**
	 * @return the reasonerFactory : factory to be used to instantiate OWL
	 *         reasoners.
	 * @see OWLAPIStorageImplementorDecorator#DEFAULT_REASONER_FACTORY
	 * @see #loadMebn(File)
	 */
	public OWLReasonerFactory getReasonerFactory() {
		if (reasonerFactory == null) {
			reasonerFactory = OWLAPIStorageImplementorDecorator.DEFAULT_REASONER_FACTORY;
		}
		return reasonerFactory;
	}

	/**
	 * @param reasonerFactory factory to be used to instantiate OWL reasoners.
	 * @see OWLAPIStorageImplementorDecorator#DEFAULT_REASONER_FACTORY
	 * @see #loadMebn(File)
	 */
	public void setReasonerFactory(OWLReasonerFactory reasonerFactory) {
		this.reasonerFactory = reasonerFactory;
	}

	/**
	 * @return the ontologyIRIMapperFactory Factory that will instantiate a
	 *         {@link OWLOntologyIRIMapper} at {@link #load(File)} in order to solve
	 *         owl:Imports. This is useful when owl:imports starting from http
	 *         should not be downloaded from web.
	 */
	public IRIMapperFactory getOntologyIRIMapperFactory() {
		if (ontologyIRIMapperFactory == null) {
			ontologyIRIMapperFactory = new AutoVersionIRIMapperFactory();
		}
		return ontologyIRIMapperFactory;
	}

	/**
	 * @param ontologyIRIMapperFactory Factory that will instantiate a
	 *                                 {@link OWLOntologyIRIMapper} at
	 *                                 {@link #load(File)} in order to solve
	 *                                 owl:Imports. This is useful when owl:imports
	 *                                 starting from http should not be downloaded
	 *                                 from web.
	 */
	public void setOntologyIRIMapperFactory(IRIMapperFactory ontologyIRIMapperFactory) {
		this.ontologyIRIMapperFactory = ontologyIRIMapperFactory;
	}

	/**
	 * @return the documentSourceFactory. This can be used for extra control/layer
	 *         over files provided in {@link #loadMebn(File)}, because
	 *         implementations of {@link PROWLOntologyDocumentSourceFactory} may
	 *         simply return the file itself, or a file nearby, or a file in same
	 *         folder, or a random text (and ignore the file) when loading an
	 *         ontology at {@link #loadMebn(File)} with
	 *         {@link OWLOntologyManager#loadOntologyFromOntologyDocument(OWLOntologyDocumentSource)}.
	 *         Special attention is required, because this source is also used by
	 *         {@link #getOntologyIRIMapperFactory()}.
	 */
	public PROWLOntologyDocumentSourceFactory getDocumentSourceFactory() {
		return documentSourceFactory;
	}

	/**
	 * @param documentSourceFactory : This can be used for extra control/layer over
	 *                              files provided in {@link #loadMebn(File)},
	 *                              because implementations of
	 *                              {@link PROWLOntologyDocumentSourceFactory} may
	 *                              simply return the file itself, or a file nearby,
	 *                              or a file in same folder, or a random text (and
	 *                              ignore the file) when loading an ontology at
	 *                              {@link #loadMebn(File)} with
	 *                              {@link OWLOntologyManager#loadOntologyFromOntologyDocument(OWLOntologyDocumentSource)}.
	 *                              Special attention is required, because this
	 *                              source is also used by
	 *                              {@link #getOntologyIRIMapperFactory()}.
	 */
	public void setDocumentSourceFactory(PROWLOntologyDocumentSourceFactory documentSourceFactory) {
		this.documentSourceFactory = documentSourceFactory;
	}

	/**
	 * @return the knownDLReasonerNames
	 */
	public String[] getKnownDLReasonerNames() {
		return knownDLReasonerNames;
	}

	/**
	 * @param knownDLReasonerNames the knownDLReasonerNames to set
	 */
	public void setKnownDLReasonerNames(String[] knownDLReasonerNames) {
		this.knownDLReasonerNames = knownDLReasonerNames;
	}

	/**
	 * @return if true, {@link #loadMebn(File)} will call
	 *         {@link OWLOntologyManager#clearOntologies()} before attempting to
	 *         reload an ontology whose an owl:Import has failed to load another
	 *         ontology. This will make sure no garbage is left in the cache, but
	 *         the manager will lose track of the ontologies that were previously
	 *         loaded.
	 */
	public boolean isClearOntologiesOnImportFailure() {
		return isClearOntologiesOnImportFailure;
	}

	/**
	 * @param clear : if true, {@link #loadMebn(File)} will call
	 *              {@link OWLOntologyManager#clearOntologies()} before attempting
	 *              to reload an ontology whose an owl:Import has failed to load
	 *              another ontology. This will make sure no garbage is left in the
	 *              cache, but the manager will lose track of the ontologies that
	 *              were previously loaded.
	 */
	public void setClearOntologiesOnImportFailure(boolean clear) {
		this.isClearOntologiesOnImportFailure = clear;
	}

	/**
	 * @return true if {@link #saveBNCPTs(OWLOntology, ProbabilisticNetwork, Map)}
	 *         shall save the conditional probabilities as a script. False if the
	 *         conditional probabilities shall be saved as a PR-OWL table. Default
	 *         is true (scripts are generally faster to parse).
	 */
	public boolean isSaveSSBNDeclarativeDistribution() {
		return saveSSBNDeclarativeDistribution;
	}

	/**
	 * @param isDeclarativeDist : true if
	 *                          {@link #saveBNCPTs(OWLOntology, ProbabilisticNetwork, Map)}
	 *                          shall save the conditional probabilities as a
	 *                          script. False if the conditional probabilities shall
	 *                          be saved as a PR-OWL table. Default is true (scripts
	 *                          are generally faster to parse).
	 */
	public void setSaveSSBNDeclarativeDistribution(boolean isDeclarativeDist) {
		this.saveSSBNDeclarativeDistribution = isDeclarativeDist;
	}

	/**
	 * @return if true, {@link #loadMebn(File)} will attempt to eagerly load the
	 *         PR-OWL schema file from a local file. This is false by default.
	 * 
	 * @see #setUpLocalPROWLSchema(OWLOntologyManager)
	 */
	public boolean isEagerLoadLocalPROWLSchema() {
		return eagerLoadLocalPROWLSchema;
	}

	/**
	 * @param eagerLoadLocalPROWLSchema : if true, {@link #loadMebn(File)} will
	 *                                  attempt to eagerly load the PR-OWL schema
	 *                                  file from a local file. This is false by
	 *                                  default.
	 * 
	 * @see #setUpLocalPROWLSchema(OWLOntologyManager)
	 */
	public void setEagerLoadLocalPROWLSchema(boolean eagerLoadLocalPROWLSchema) {
		this.eagerLoadLocalPROWLSchema = eagerLoadLocalPROWLSchema;
	}

	/**
	 * @return if true,
	 *         {@link #saveBNNodes(OWLOntology, ProbabilisticNetwork, OWLNamedIndividual)}
	 *         will save the position of the nodes by calling
	 *         {@link #saveNodePosition(OWLOntology, OWLEntity, Node)}. If
	 *         false, the positions won't be saved.
	 */
	public boolean isSaveNodePosition() {
		return isSaveNodePosition;
	}

	/**
	 * @param save : if true,
	 *             {@link #saveBNNodes(OWLOntology, ProbabilisticNetwork, OWLNamedIndividual)}
	 *             will save the position of the nodes by calling
	 *             {@link #saveNodePosition(OWLOntology, OWLEntity, Node)}.
	 *             If false, the positions won't be saved.
	 */
	public void setSaveNodePosition(boolean save) {
		this.isSaveNodePosition = save;
	}

	/**
	 * @return if true, then
	 *         {@link #loadMEBNFromOntology(MultiEntityBayesianNetwork, OWLOntology, OWLReasoner)}
	 *         will make sure the order of {@link IResidentNode#getArgumentList()}
	 *         is the same of {@link IResidentNode#getOrdinaryVariableList()}
	 * 
	 * @see #sortResidentNodeArguments(MultiEntityBayesianNetwork)
	 */
	public boolean isForceDeterministicArgumentOrder() {
		return isForceDeterministicArgumentOrder;
	}

	/**
	 * @param force : if true, then
	 *              {@link #loadMEBNFromOntology(MultiEntityBayesianNetwork, OWLOntology, OWLReasoner)}
	 *              will make sure the order of
	 *              {@link IResidentNode#getArgumentList()} is the same of
	 *              {@link IResidentNode#getOrdinaryVariableList()}
	 * 
	 * @see #sortResidentNodeArguments(MultiEntityBayesianNetwork)
	 */
	public void setForceDeterministicArgumentOrder(boolean force) {
		this.isForceDeterministicArgumentOrder = force;
	}

}
