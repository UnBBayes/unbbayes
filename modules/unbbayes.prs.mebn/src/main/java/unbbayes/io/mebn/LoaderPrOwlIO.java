package unbbayes.io.mebn;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.gui.InternalErrorDialog;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.prs.Edge;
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
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;
import unbbayes.util.Debug;
import unbbayes.util.longtask.ILongTaskProgressObservable;
import unbbayes.util.longtask.ILongTaskProgressObserver;
import unbbayes.util.longtask.LongTaskProgressChangedEvent;

import com.hp.hpl.jena.util.FileUtils;

import edu.stanford.smi.protegex.owl.ProtegeOWL;
import edu.stanford.smi.protegex.owl.jena.JenaOWLModel;
import edu.stanford.smi.protegex.owl.model.OWLDatatypeProperty;
import edu.stanford.smi.protegex.owl.model.OWLModel;
import edu.stanford.smi.protegex.owl.model.OWLNamedClass;
import edu.stanford.smi.protegex.owl.model.OWLObjectProperty;
import edu.stanford.smi.protegex.owl.model.RDFIndividual;
import edu.stanford.smi.protegex.owl.model.RDFResource;
import edu.stanford.smi.protegex.owl.model.RDFSLiteral;

/**
 * Make the loader from a file pr-owl for the mebn structure.
 * 
 * Version PR-OWL: 1.06 (November, 2020) (http://www.pr-owl.org/pr-owl1.owl)
 * 
 * @author Laecio Lima dos Santos
 * @author Shou Matsumoto
 * @version 1.1
 */

public class LoaderPrOwlIO extends PROWLModelUser implements
		ILongTaskProgressObservable {

	/* MEBN Structure */

	private MultiEntityBayesianNetwork mebn = null;

	private Collection instances;
	private Iterator itAux;

	private HashMap<String, MFrag> mapDomainMFrag = new HashMap<String, MFrag>();
	private HashMap<String, OrdinaryVariable> mapOVariable = new HashMap<String, OrdinaryVariable>();

	/*
	 * the first contains the context nodes of the MTheory while the second
	 * contains the context nodes inner terms (exists only in the pr-owl, not in
	 * the mebn structure)
	 */
	private HashMap<String, ContextNode> mapContextNode = new HashMap<String, ContextNode>();
	private HashMap<String, ContextNode> mapContextNodeInner = new HashMap<String, ContextNode>();

	private List<ContextNode> listContextNode = new ArrayList<ContextNode>();

	private HashMap<ContextNode, Object> mapIsContextInstanceOf = new HashMap<ContextNode, Object>();

	private HashMap<String, ResidentNode> mapDomainResidentNode = new HashMap<String, ResidentNode>();
	private HashMap<String, InputNode> mapGenerativeInputNode = new HashMap<String, InputNode>();
	private HashMap<String, Argument> mapArgument = new HashMap<String, Argument>();
	private HashMap<String, MultiEntityNode> mapMultiEntityNode = new HashMap<String, MultiEntityNode>();
	private HashMap<String, BuiltInRV> mapBuiltInRV = new HashMap<String, BuiltInRV>();

	private HashMap<String, ObjectEntity> mapObjectEntity = new HashMap<String, ObjectEntity>();
	private HashMap<String, CategoricalStateEntity> mapCategoricalStates = new HashMap<String, CategoricalStateEntity>();
	private HashMap<String, BooleanStateEntity> mapBooleanStates = new HashMap<String, BooleanStateEntity>();
	/** The entities' instances, by the name of their individual in the file. */
	private Map<String, ObjectEntityInstance> mapEntityInstances = new HashMap<String, ObjectEntityInstance>();

	private HashMap<String, List<String>> mapObjectEntityGloballyObjects = new HashMap<String, List<String>>();
	private HashMap<String, List<String>> mapCategoricalStateGloballyObjects = new HashMap<String, List<String>>();
	private HashMap<String, List<String>> mapBooleanStateGloballyObjects = new HashMap<String, List<String>>();

	private HashMap<String, ObjectEntity> mapTypes = new HashMap<String, ObjectEntity>();

	/* Protege API Structure */

	private JenaOWLModel owlModel;

	/** Load resource file from this package */
	private ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance().getBundle(
					unbbayes.io.mebn.resources.IoMebnResources.class.getName());

	// private static final String PROWLMODELFILE = "pr-owl/pr-owl.owl";

	public static final String ORDINARY_VAR_SCOPE_SEPARATOR = "\\.";
	public static final String POSSIBLE_VALUE_SCOPE_SEPARATOR = ".";

	/** What a formula shows where the file doesn't say what was there. */
	private static final String MISSING = "\u2026";

	// names of the classes in PR_OWL FIle
	// private static final String CATEGORICAL_STATE = "CategoricalRVState";
	// private static final String BOOLEAN_STATE = "BooleanRVState";
	// private static final String OBJECT_ENTITY = "ObjectEntity";
	// private static final String META_ENTITY = "MetaEntity";

	public void cancel() {
		Debug.println("Stop");
	}

	/**
	 * Make the load from file to MEBN structure. The same loader can load several files, one after the other.
	 * 
	 * @param file
	 *            The pr-owl file.
	 * @return the <MultiEntityBayesianNetwork> build from the pr-owl file
	 * @throws IOException
	 * @throws IOMebnException
	 */
	public MultiEntityBayesianNetwork loadMebn(File file) throws IOException,
			IOMebnException {

		List<String> listWarnings = new ArrayList<String>();

		updateProgress(0, "");
		resetLoadedElements();
		owlModel = ProtegeOWL.createJenaOWLModel();

		Debug.println("[DEBUG]" + this.getClass() + " -> Load begin");

		// File filePrOwl = new File(PROWLMODELFILE);
		// FileInputStream inputStreamOwl = new FileInputStream(filePrOwl);
		//
		// owlModel.getRepositoryManager().addProjectRepository(
		// new LocalFileRepository(filePrOwl, true));
		//
		// try{
		// owlModel.load(inputStreamOwl, FileUtils.langXMLAbbrev);
		// Debug.println("-> Load of model file PR-OWL successful");
		// }
		// catch(Exception e){
		// throw new IOMebnException(resource.getString("ErrorReadingFile") +
		// ": " + PROWLMODELFILE);
		// }

		FileInputStream inputStream = new FileInputStream(file);

		try {
			owlModel.load(inputStream, FileUtils.langXMLAbbrev);
			updateProgress(5, "");
		} catch (Exception e) {
			throw new IOMebnException(resource.getString("ErrorReadingFile")
					+ ": " + file.getAbsolutePath());
		}

		/*------------------- MTheory -------------------*/
		loadMTheoryClass();
		updateProgress(6, "");

		/*------------------- Entities -------------------*/

		loadObjectEntity();
		updateProgress(7, "");

		loadMetaEntitiesClasses();
		updateProgress(9, "");

		loadCategoricalStateEntity();
		updateProgress(11, "");

		loadBooleanStateEntity();
		updateProgress(13, "");

		/*-------------------MTheory elements------------*/
		loadDomainMFrag();
		updateProgress(20, "");

		loadBuiltInRV();
		updateProgress(25, "");

		loadContextNode();
		updateProgress(35, "");

		loadDomainResidentNode();
		updateProgress(45, "");

		loadGenerativeInputNode();
		updateProgress(55, "");

		/*---------------------Arguments-------------------*/
		loadOrdinaryVariable();
		updateProgress(65, "");

		// Load object entity individuals (ObjectEntityInstances), which the arguments of a formula can be
		try {
			loadObjectEntityIndividuals();
			updateProgress(70, "");
		} catch (TypeException te) {
			te.printStackTrace();
			throw new IOMebnException(te.getMessage());
		}

		loadArgRelationship();
		updateProgress(75, "");

		loadSimpleArgRelationship();
		updateProgress(85, "");

		ajustArgumentOfNodes();
		updateProgress(90, "");

		setFormulasOfContextNodes();
		updateProgress(100, "");

		restoreNamesThatStartWithDigit(file);

		return mebn;
	}

	/** An rdf:ID or rdf:about whose name starts with a digit, with or without a _ before it. */
	private static final Pattern DIGIT_NAME = Pattern.compile("rdf:(?:ID=\"|about=\"[^\"#]*#)(_?[0-9]\\w*)\"");

	/**
	 * Gives the model and its entities the names that they have in the file. XML allows no digit at the start of a name, so
	 * the library that reads the file puts a _ before one: 1abc is read as _1abc. Older versions of the editor took such
	 * names (#3243). With the other name, the .ubf file's order of an entity's instances was lost (#3246).
	 *
	 * @param file the file that was just loaded
	 */
	private void restoreNamesThatStartWithDigit(File file) throws IOException {
		List<ObjectEntity> entities = new ArrayList<ObjectEntity>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			if (hasDigitAfterUnderscore(entity.getName())) {
				entities.add(entity);
			}
		}
		if (entities.isEmpty() && !hasDigitAfterUnderscore(mebn.getName())) {
			return; // almost every file
		}
		Set<String> namesInFile = new HashSet<String>();
		// the names are ASCII, which every encoding of an .owl file here shares with this one
		Matcher matcher = DIGIT_NAME.matcher(new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1));
		while (matcher.find()) {
			namesInFile.add(matcher.group(1));
		}
		if (wasRenamed(mebn.getName(), namesInFile)) {
			String name = mebn.getName().substring(1);
			mebn.getNamesUsed().remove(mebn.getName());
			mebn.setName(name);
			mebn.getNamesUsed().add(name);
		}
		for (ObjectEntity entity : entities) {
			if (wasRenamed(entity.getName(), namesInFile)) {
				String name = entity.getName().substring(1);
				try {
					mebn.getNamesUsed().remove(entity.getName());
					mebn.getNamesUsed().add(name);
					mebn.getObjectEntityContainer().renameEntity(entity, name);
					for (MFrag mfrag : mebn.getMFragList()) {
						for (OrdinaryVariable variable : mfrag.getOrdinaryVariableList()) {
							variable.updateLabel(); // it shows the type's name
						}
					}
				} catch (TypeAlreadyExistsException e) {
					Debug.println(getClass(), "The entity stays " + entity.getName() + ": there is a type for " + name, e);
				}
			}
		}
	}

	private static boolean hasDigitAfterUnderscore(String name) {
		return name != null && name.length() > 1 && name.charAt(0) == '_' && name.charAt(1) >= '0' && name.charAt(1) <= '9';
	}

	/** A name with its own _ in the file, such as _1abc, is the one that the user gave. */
	private static boolean wasRenamed(String name, Set<String> namesInFile) {
		return hasDigitAfterUnderscore(name) && namesInFile.contains(name.substring(1)) && !namesInFile.contains(name);
	}

	/**
	 * Forgets the elements of the file loaded before, so that one loader can open several files (#2997). Without this, the
	 * nodes of the previous file stayed in the maps and {@link #ajustArgumentOfNodes()} went through them again.
	 * {@link #loadMebn(File)} calls it at the start of each load. The maps are replaced and not cleared, because a caller may
	 * still hold those of the previous load.
	 */
	private void resetLoadedElements() {
		mapDomainMFrag = new HashMap<String, MFrag>();
		mapOVariable = new HashMap<String, OrdinaryVariable>();
		mapContextNode = new HashMap<String, ContextNode>();
		mapContextNodeInner = new HashMap<String, ContextNode>();
		listContextNode = new ArrayList<ContextNode>();
		mapIsContextInstanceOf = new HashMap<ContextNode, Object>();
		mapDomainResidentNode = new HashMap<String, ResidentNode>();
		mapGenerativeInputNode = new HashMap<String, InputNode>();
		mapArgument = new HashMap<String, Argument>();
		mapMultiEntityNode = new HashMap<String, MultiEntityNode>();
		mapBuiltInRV = new HashMap<String, BuiltInRV>();
		mapObjectEntity = new HashMap<String, ObjectEntity>();
		mapCategoricalStates = new HashMap<String, CategoricalStateEntity>();
		mapBooleanStates = new HashMap<String, BooleanStateEntity>();
		mapEntityInstances = new HashMap<String, ObjectEntityInstance>();
		mapObjectEntityGloballyObjects = new HashMap<String, List<String>>();
		mapCategoricalStateGloballyObjects = new HashMap<String, List<String>>();
		mapBooleanStateGloballyObjects = new HashMap<String, List<String>>();
		mapTypes = new HashMap<String, ObjectEntity>();
	}

	/**
	 * Load the MTheory and the MFrags objects
	 * 
	 * Pre-requisites: - Only one MTheory per file - The MFrags have different
	 * names
	 */
	protected void loadMTheoryClass() throws IOMebnException {

		MFrag domainMFrag;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLNamedClass owlNamedClass;
		OWLObjectProperty objectProperty;

		owlNamedClass = owlModel.getOWLNamedClass(MTHEORY);

		instances = owlNamedClass.getInstances(false);
		itAux = instances.iterator();

		if (!itAux.hasNext()) {
			throw new IOMebnException(resource.getString("MTheoryNotExist"));
		}

		individualOne = (RDFIndividual) itAux.next();
		mebn = new MultiEntityBayesianNetwork(individualOne.getBrowserText());
		mebn.getNamesUsed().add(individualOne.getBrowserText());

		Debug.println("MTheory loaded: " + individualOne.getBrowserText());

		// Properties
		String comment = null;

		comment = getDescription(individualOne);

		mebn.setDescription(comment);
		mebn.setLabel(getLabel(individualOne));

		/* hasMFrag */
		objectProperty = (OWLObjectProperty) owlModel
				.getOWLObjectProperty("hasMFrag");
		instances = individualOne.getPropertyValues(objectProperty);

		for (Iterator it = instances.iterator(); it.hasNext();) {
			individualTwo = (RDFIndividual) it.next();

			// remove prefixes from name
			String name = individualTwo.getBrowserText();
			if (name.startsWith(SaverPrOwlIO.MFRAG_NAME_PREFIX)) {
				try {
					name = name.substring(SaverPrOwlIO.MFRAG_NAME_PREFIX
							.length());
				} catch (Exception e) {
					// We can still try the name with the prefixes.
					e.printStackTrace();
				}
			}
			Debug.println("hasDomainMFrag: " + name);
			domainMFrag = new MFrag(name, mebn);
			mebn.addDomainMFrag(domainMFrag);
			mebn.getNamesUsed().add(name);

			// the mapping still contains the original name (with no prefix
			// removal)
			mapDomainMFrag.put(individualTwo.getBrowserText(), domainMFrag);

		}

	}

	/**
	 * @deprecated use {@link #getDescription(RDFResource)} instead
	 */
	protected String getDescription(RDFIndividual individualOne) {
		return this.getDescription((RDFResource)individualOne);
	}
	
	/**
	 * Extracts rdfs:comment.
	 * 
	 * @param resource : resource to extract rdfs:comment
	 * @return : null or 1st comment found.
	 */
	protected String getDescription(RDFResource resource) {
		String comment = null;
		Collection comments = resource.getComments();
		if (comments.size() > 0) {
			if (comments.toArray()[0] instanceof String) {
				comment = (String) comments.toArray()[0];
			}
		}
		return comment;
	}
	
	protected String getLabel(RDFResource resource) {
		String label = null;
		Collection labels = resource.getLabels();
		if (labels.size() > 0) {
			if (labels.toArray()[0] instanceof String) {
				label = (String) labels.toArray()[0];
			}
		}
		return label;
	}

	/**
	 * Load the MetaEntities for types of the mebn structure.
	 */
	protected void loadMetaEntitiesClasses() {

		OWLNamedClass metaEntityClass;
		Collection instances;
		RDFIndividual individualOne;

		metaEntityClass = owlModel.getOWLNamedClass(META_ENTITY);

		instances = metaEntityClass.getInstances(false);

		for (Object RDFIndividual : instances) {
			individualOne = (RDFIndividual) RDFIndividual;

			try {
				Type type = mebn.getTypeContainer().createType(
						individualOne.getBrowserText());

				mebn.getNamesUsed().add(individualOne.getBrowserText());
			} catch (TypeAlreadyExistsException exception) {
				// OK...  remember that basic types already exist...
			}

			Debug.println("Meta Entity Loaded: "
					+ individualOne.getBrowserText());

		}
	}

	/**
	 * Load the Object Entities of the file.
	 * 
	 * Note: the type of the object entity don't is read of the file pr-owl...
	 * it is create automaticaly when the object entity is created (default name
	 * for a type of a object entity).
	 */
	// Using List implementation in ObjectEntityContainer
//	protected void loadObjectEntity() {
//
//		OWLNamedClass objectEntityClass;
//		Collection subClasses;
//		OWLNamedClass subClass;
//		OWLObjectProperty objectProperty;
//
//		OWLObjectProperty isGloballyExclusive = (OWLObjectProperty) owlModel
//				.getOWLObjectProperty("isGloballyExclusive");
//
//		objectEntityClass = owlModel.getOWLNamedClass(OBJECT_ENTITY);
//
//		subClasses = objectEntityClass.getSubclasses(true);
//
//		for (Object owlClass : subClasses) {
//
//			subClass = (OWLNamedClass) owlClass;
//
//			objectProperty = (OWLObjectProperty) owlModel
//					.getOWLObjectProperty("hasType");
//
//			try {
//				ObjectEntity objectEntityMebn = mebn.getObjectEntityContainer()
//						.createObjectEntity(subClass.getBrowserText());
//				mapObjectEntity
//						.put(subClass.getBrowserText(), objectEntityMebn);
//				mapTypes.put(objectEntityMebn.getType().getName(),
//						objectEntityMebn);
//
//				mebn.getNamesUsed().add(subClass.getBrowserText());
//			} catch (TypeException typeException) {
//				typeException.printStackTrace();
//			}
//		}
//	}
	
	
	// Using Tree implementation in ObjectEntityContainer
	private void loadChildsObjectEntity(OWLNamedClass rootNamedClass, ObjectEntity parent) {
		
		int i = 0;
		
		OWLNamedClass objectEntityClass;
		Collection subClasses;
		OWLNamedClass subClass;
		OWLObjectProperty objectProperty;
		
		OWLObjectProperty isGloballyExclusive = (OWLObjectProperty) owlModel
				.getOWLObjectProperty("isGloballyExclusive");
		
		subClasses = rootNamedClass.getSubclasses(false);
		
		for (Object owlClass : subClasses) {

			if (!(owlClass instanceof OWLNamedClass) || mebn.getObjectEntityContainer().getRootObjectEntity().getName()
					.equals(((OWLNamedClass) owlClass).getBrowserText())) {
				continue; // an rdfs:Class, an unnamed class of an imported ontology or Thing isn't an entity below this one
			}
			subClass = (OWLNamedClass) owlClass;
			
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasType");
			
			try {
				
				ObjectEntity objectEntityMebn = mebn.getObjectEntityContainer()
						.createObjectEntity(subClass.getBrowserText(), parent);
				
				if(objectEntityMebn != null){
					
					mapObjectEntity
					.put(subClass.getBrowserText(), objectEntityMebn);
			
					mapTypes.put(objectEntityMebn.getType().getName(),
							objectEntityMebn);
					

					// the explanation (description and alternative label)
					objectEntityMebn.setDescription(getDescription(subClass));
					objectEntityMebn.setLabel(getLabel(subClass));

					mebn.getNamesUsed().add(subClass.getBrowserText());
				}
				
				
				loadChildsObjectEntity(subClass,objectEntityMebn);
				
				i++;
				
			} catch (TypeException typeException) {
				typeException.printStackTrace();
			}
		}
		
	}
	
	// Using Tree implementation in ObjectEntityContainer
	protected void loadObjectEntity() {

		OWLNamedClass objectEntityClass = owlModel.getOWLNamedClass(OBJECT_ENTITY);
		
		loadChildsObjectEntity( objectEntityClass,
				mebn.getObjectEntityContainer().getRootObjectEntity());
	}
	
	protected void loadCategoricalStateEntity() {

		OWLNamedClass categoricalStateClass;
		Collection instances;
		Collection globallyExclusiveObjects;
		RDFIndividual individualOne;
		OWLObjectProperty isGloballyExclusive = (OWLObjectProperty) owlModel
				.getOWLObjectProperty("isGloballyExclusive");

		categoricalStateClass = owlModel.getOWLNamedClass(CATEGORICAL_STATE);

		instances = categoricalStateClass.getInstances(false);

		for (Object RDFIndividual : instances) {
			individualOne = (RDFIndividual) RDFIndividual;

			CategoricalStateEntity state = mebn
					.getCategoricalStatesEntityContainer()
					.createCategoricalEntity(stateName(individualOne));
			
			// the explanation (description and alternative label)
			state.setDescription(getDescription(individualOne));
			state.setLabel(getLabel(individualOne));

			mebn.getNamesUsed().add(state.getName());
			mapCategoricalStates.put(individualOne.getBrowserText(), state); // for the formulas

			globallyExclusiveObjects = individualOne
					.getPropertyValues(isGloballyExclusive);
			ArrayList<String> listObjects = new ArrayList<String>();
			for (Object object : globallyExclusiveObjects) {
				RDFIndividual nodeIndividual = (RDFIndividual) object;
				listObjects.add(nodeIndividual.getBrowserText());

			}

			mapCategoricalStateGloballyObjects
					.put(state.getName(), listObjects);

			Debug.println("Categorical State Entity Loaded: "
					+ individualOne.getBrowserText());

		}
	}

	protected void loadBooleanStateEntity() {

		OWLNamedClass booleanStateClass;
		Collection instances;
		Collection globallyExclusiveObjects;
		RDFIndividual individualOne;
		OWLObjectProperty isGloballyExclusive = (OWLObjectProperty) owlModel
				.getOWLObjectProperty("isGloballyExclusive");

		booleanStateClass = owlModel.getOWLNamedClass(BOOLEAN_STATE);

		instances = booleanStateClass.getInstances(false);

		for (Object RDFIndividual : instances) {
			individualOne = (RDFIndividual) RDFIndividual;

			BooleanStateEntity state = null;

			if (individualOne.getBrowserText().equals("true")) {
				state = mebn.getBooleanStatesEntityContainer()
						.getTrueStateEntity();
				mebn.getNamesUsed().add(individualOne.getBrowserText());

			} else {
				if (individualOne.getBrowserText().equals("false")) {
					state = mebn.getBooleanStatesEntityContainer()
							.getFalseStateEntity();
					mebn.getNamesUsed().add(individualOne.getBrowserText());

				} else {
					if (individualOne.getBrowserText().equals("absurd")) {
						state = mebn.getBooleanStatesEntityContainer()
								.getAbsurdStateEntity();
						mebn.getNamesUsed().add(individualOne.getBrowserText());

					} else {
						//
					}
				}
			}

			if (state != null) {
				globallyExclusiveObjects = individualOne
						.getPropertyValues(isGloballyExclusive);
				ArrayList<String> listObjects = new ArrayList<String>();
				for (Object object : globallyExclusiveObjects) {
					try {
						RDFIndividual nodeIndividual = (RDFIndividual) object;
						listObjects.add(nodeIndividual.getBrowserText());
					} catch (ClassCastException e) {
						e.printStackTrace();
					}
				}

				mapBooleanStateGloballyObjects
						.put(state.getName(), listObjects);
			}

			Debug.println("Boolean State Entity Loaded: "
					+ individualOne.getBrowserText());
		}

	}

	protected void loadDomainMFrag() throws IOMebnException {

		MFrag domainMFrag;
		OrdinaryVariable oVariable;
		ContextNode contextNode;
		ResidentNode domainResidentNode;
		InputNode generativeInputNode;
		BuiltInRV builtInRV;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLNamedClass owlNamedClass;
		OWLObjectProperty objectProperty;

		owlNamedClass = owlModel.getOWLNamedClass(DOMAIN_MFRAG);
		instances = owlNamedClass.getInstances(false);

		for (Iterator it = instances.iterator(); it.hasNext();) {
			individualOne = (RDFIndividual) it.next();
			domainMFrag = mapDomainMFrag.get(individualOne.getBrowserText());
			if (domainMFrag == null) {
				throw new IOMebnException(
						resource.getString("DomainMFragNotExistsInMTheory"),
						individualOne.getBrowserText());
			}

			Debug.println("DomainMFrag loaded: "
					+ individualOne.getBrowserText());

			domainMFrag.setDescription(getDescription(individualOne));
			domainMFrag.setLabel(getLabel(individualOne));

			/* -> hasResidentNode */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasResidentNode");
			instances = individualOne.getPropertyValues(objectProperty);
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				Object itInNext = itIn.next();
				if (!(itInNext instanceof RDFIndividual)) {
					try {
						System.err.println(itInNext + " != RDFIndividual");
					} catch (Throwable t) {
						t.printStackTrace();
					}
					continue;
				}
				individualTwo = (RDFIndividual) itInNext;

				// remove prefixes from the name
				String name = individualTwo.getBrowserText();
				if (name.startsWith(SaverPrOwlIO.RESIDENT_NAME_PREFIX)) {
					try {
						name = name.substring(SaverPrOwlIO.RESIDENT_NAME_PREFIX
								.length());
					} catch (Exception e) {
						// ignore, because we can still try the original name
						e.printStackTrace();
					}
				}

				domainResidentNode = new ResidentNode(name, domainMFrag);
				mebn.getNamesUsed().add(name);

				domainMFrag.addResidentNode(domainResidentNode);

				// the mappings uses the original names (no prefix removal)
				mapDomainResidentNode.put(individualTwo.getBrowserText(),
						domainResidentNode);
				mapMultiEntityNode.put(individualTwo.getBrowserText(),
						domainResidentNode);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> hasInputNode */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasInputNode");
			instances = individualOne.getPropertyValues(objectProperty);
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				generativeInputNode = new InputNode(
						individualTwo.getBrowserText(), domainMFrag);
				mebn.getNamesUsed().add(individualTwo.getBrowserText());
				domainMFrag.addInputNode(generativeInputNode);
				mapGenerativeInputNode.put(individualTwo.getBrowserText(),
						generativeInputNode);
				mapMultiEntityNode.put(individualTwo.getBrowserText(),
						generativeInputNode);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> hasContextNode */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasContextNode");
			instances = individualOne.getPropertyValues(objectProperty);
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				contextNode = new ContextNode(individualTwo.getBrowserText(),
						domainMFrag);
				mebn.getNamesUsed().add(individualTwo.getBrowserText());
				domainMFrag.addContextNode(contextNode);
				mapContextNode.put(individualTwo.getBrowserText(), contextNode);
				mapMultiEntityNode.put(individualTwo.getBrowserText(),
						contextNode);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> hasOVariable */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasOVariable");
			instances = individualOne.getPropertyValues(objectProperty);
			String ovName = null;
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				ovName = individualTwo.getBrowserText(); // Name of the OV
															// individual
				// Remove MFrag name from ovName. MFrag name is a scope
				// identifier
				try {
					ovName = ovName.split(domainMFrag.getName()
							+ this.getOrdinaryVarScopeSeparator())[1];
				} catch (java.lang.ArrayIndexOutOfBoundsException e) {
					// Use the original name...
					ovName = ovName; // If its impossible to split, then no
										// Scope id was found
				}
				// Debug.println("> Internal OV name is : " + ovName);
				// Create instance of OV w/o scope identifier
				oVariable = new OrdinaryVariable(ovName, mebn
						.getTypeContainer().getDefaultType(), domainMFrag);
				domainMFrag.addOrdinaryVariable(oVariable);
				// let's map objects w/ scope identifier included
				mapOVariable.put(individualTwo.getBrowserText(), oVariable);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}
		}
	}

	protected void loadContextNode() throws IOMebnException {

		MFrag domainMFrag;
		ContextNode contextNode;
		Argument argument;
		MultiEntityNode multiEntityNode;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLObjectProperty objectProperty;

		OWLNamedClass contextNodePr = owlModel.getOWLNamedClass(CONTEXT_NODE);
		instances = contextNodePr.getInstances(false);

		for (Iterator it = instances.iterator(); it.hasNext();) {

			individualOne = (RDFIndividual) it.next();
			contextNode = mapContextNode.get(individualOne.getBrowserText());
			if (contextNode == null) {
				throw new IOMebnException(
						resource.getString("ContextNodeNotExistsInMTheory"),
						individualOne.getBrowserText());
			}

			Debug.println("Context Node loaded: "
					+ individualOne.getBrowserText());

			contextNode.setDescription(getDescription(individualOne));
			contextNode.setAlternativeLabel(getLabel(individualOne));

			/* -> isContextNodeIn */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isContextNodeIn");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();
			individualTwo = (RDFIndividual) itAux.next();
			domainMFrag = mapDomainMFrag.get(individualTwo.getBrowserText());
			if (domainMFrag.containsContextNode(contextNode) == false) {
				throw new IOMebnException(
						resource.getString("ContextNodeNotExistsInMFrag"),
						contextNode.getName() + ", " + domainMFrag.getName());
			}

			Debug.println("-> " + individualOne.getBrowserText() + ": "
					+ objectProperty.getBrowserText() + " = "
					+ individualTwo.getBrowserText());

			/* -> isNodeFrom */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isNodeFrom");
			instances = individualOne.getPropertyValues(objectProperty);
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itAux.next();
				domainMFrag = mapDomainMFrag
						.get(individualTwo.getBrowserText());
				if (domainMFrag.containsNode(contextNode) == false) {
					throw new IOMebnException(
							resource.getString("NodeNotExistsInMFrag"),
							contextNode.getName() + ", "
									+ domainMFrag.getName());
				}
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> hasArgument */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasArgument");
			instances = individualOne.getPropertyValues(objectProperty);
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				argument = new Argument(individualTwo.getBrowserText(),
						contextNode);
				contextNode.addArgument(argument);
				mapArgument.put(individualTwo.getBrowserText(), argument);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> isContextInstanceOf */

			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isContextInstanceOf");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();

			if (itAux.hasNext() != false) {
				Object itAuxNext = itAux.next();
				if (!(itAuxNext instanceof RDFIndividual)) {
					System.err.println(itAuxNext + " != RDFIndividual");
					continue;
				}
				individualTwo = (RDFIndividual) itAuxNext;

				if (mapBuiltInRV.get(individualTwo.getBrowserText()) != null) {
					mapIsContextInstanceOf.put(contextNode,
							mapBuiltInRV.get(individualTwo.getBrowserText()));
				} else {
					if (mapDomainResidentNode.get(individualTwo
							.getBrowserText()) != null) {
						mapIsContextInstanceOf.put(contextNode,
								mapDomainResidentNode.get(individualTwo
										.getBrowserText()));
					}
				}

			}

			/*
			 * objectProperty =
			 * (OWLObjectProperty)owlModel.getOWLObjectProperty(
			 * "isContextInstanceOf"); instances =
			 * individualOne.getPropertyValues(objectProperty);
			 * 
			 * for (Iterator itIn = instances.iterator(); itIn.hasNext(); ){
			 * individualTwo = (RDFIndividual) itIn.next(); contextNode =
			 * mapContextNode.get(individualTwo.getBrowserText());
			 * if(contextNode == null){ throw new
			 * IOMebnException(resource.getString
			 * ("ContextNodeNotExistsInMTheory"),
			 * individualTwo.getBrowserText()); }
			 * builtInRV.addContextInstance(contextNode); Debug.println("-> " +
			 * individualOne.getBrowserText() + ": " +
			 * objectProperty.getBrowserText() + " = " +
			 * individualTwo.getBrowserText()); }
			 */

			/* -> isInnerTermOf */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isInnerTermOf");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();

			// the context is only inner term of other...
			if (itAux.hasNext()) {

				domainMFrag.removeContextNode(contextNode);

				for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
					individualTwo = (RDFIndividual) itIn.next();
					multiEntityNode = mapMultiEntityNode.get(individualTwo
							.getBrowserText());
					contextNode.addInnerTermFromList(multiEntityNode);
					multiEntityNode.addInnerTermOfList(contextNode);
					Debug.println("-> " + individualOne.getBrowserText() + ": "
							+ objectProperty.getBrowserText() + " = "
							+ individualTwo.getBrowserText());
				}
			} else {
				listContextNode.add(contextNode);
			}
		}

		/* the property isContextIntanceOf is fill in the mathod <loadBuiltInRV> */

	}

	/**
	 * 
	 * 
	 * Note: shoud be executed after loadContextNode.
	 * 
	 * @throws IOMebnException
	 */

	protected void loadBuiltInRV() throws IOMebnException {

		InputNode generativeInputNode;
		BuiltInRV builtInRV = null;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLObjectProperty objectProperty;

		OWLNamedClass builtInPr = owlModel.getOWLNamedClass(BUILTIN_RV);
		instances = builtInPr.getInstances(false);

		for (Iterator it = instances.iterator(); it.hasNext();) {
			individualOne = (RDFIndividual) it.next();

			String nameBuiltIn = individualOne.getBrowserText();

			if (nameBuiltIn.equals("and")) {
				builtInRV = new BuiltInRVAnd();
			} else if (nameBuiltIn.equals("or")) {
				builtInRV = new BuiltInRVOr();
			} else if (nameBuiltIn.equals("equalto")) {
				builtInRV = new BuiltInRVEqualTo();
			} else if (nameBuiltIn.equals("exists")) {
				builtInRV = new BuiltInRVExists();
			} else if (nameBuiltIn.equals("forall")) {
				builtInRV = new BuiltInRVForAll();
			} else if (nameBuiltIn.equals("not")) {
				builtInRV = new BuiltInRVNot();
			} else if (nameBuiltIn.equals("iff")) {
				builtInRV = new BuiltInRVIff();
			} else if (nameBuiltIn.equals("implies")) {
				builtInRV = new BuiltInRVImplies();
			} else {
				// TODO exception?
			}

			if (builtInRV != null) {

				mebn.addBuiltInRVList(builtInRV);
				mapBuiltInRV.put(individualOne.getBrowserText(), builtInRV);
				Debug.println("BuiltInRV loaded: "
						+ individualOne.getBrowserText());

				/* -> hasInputInstance */
				objectProperty = (OWLObjectProperty) owlModel
						.getOWLObjectProperty("hasInputInstance");
				instances = individualOne.getPropertyValues(objectProperty);
				for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
					individualTwo = (RDFIndividual) itIn.next();
					generativeInputNode = mapGenerativeInputNode
							.get(individualTwo.getBrowserText());
					if (generativeInputNode == null) {
						throw new IOMebnException(
								resource.getString("GenerativeInputNodeNotExistsInMTheory"),
								individualTwo.getBrowserText());
					}
					builtInRV.addInputInstance(generativeInputNode);
					Debug.println("-> " + individualOne.getBrowserText() + ": "
							+ objectProperty.getBrowserText() + " = "
							+ individualTwo.getBrowserText());
				}
			}

		}
	}

	/** For the loaders that read resident nodes: whether the node stands for a number (#2595). Its type is in the .ubf file. */
	protected void readNumberMark(RDFIndividual individual, ResidentNode node) {
		OWLDatatypeProperty isNumber = owlModel.getOWLDatatypeProperty(SaverPrOwlIO.IS_NUMBER);
		node.setNumberWithoutType(isNumber != null && Boolean.TRUE.equals(individual.getPropertyValue(isNumber)));
	}

	protected void loadDomainResidentNode() throws IOMebnException {

		MFrag domainMFrag;
		ResidentNode domainResidentNode;
		InputNode generativeInputNode;
		Argument argument;
		MultiEntityNode multiEntityNode;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLObjectProperty objectProperty;

		OWLNamedClass domainResidentNodePr = owlModel
				.getOWLNamedClass(DOMAIN_RESIDENT);
		instances = domainResidentNodePr.getInstances(false);
		MFrag mFragOfNode = null;

		for (Iterator it = instances.iterator(); it.hasNext();) {

			individualOne = (RDFIndividual) it.next();
			domainResidentNode = mapDomainResidentNode.get(individualOne
					.getBrowserText());
			if (domainResidentNode == null) {
				throw new IOMebnException(
						resource.getString("DomainResidentNotExistsInMTheory"),
						individualOne.getBrowserText());
			}

			Debug.println("Domain Resident loaded: "
					+ individualOne.getBrowserText());

			domainResidentNode.setDescription(getDescription(individualOne));
			domainResidentNode.setAlternativeLabel(getLabel(individualOne));

			/* -> isResidentNodeIn */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isResidentNodeIn");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();
			individualTwo = (RDFIndividual) itAux.next();
			domainMFrag = mapDomainMFrag.get(individualTwo.getBrowserText());
			if (domainMFrag.containsDomainResidentNode(domainResidentNode) == false) {
				throw new IOMebnException(
						resource.getString("DomainResidentNotExistsInDomainMFrag"));
			}
			mFragOfNode = domainMFrag;
			Debug.println("-> " + individualOne.getBrowserText() + ": "
					+ objectProperty.getBrowserText() + " = "
					+ individualTwo.getBrowserText());

			/* -> hasArgument */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasArgument");
			instances = individualOne.getPropertyValues(objectProperty);
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				argument = new Argument(individualTwo.getBrowserText(),
						domainResidentNode);
				domainResidentNode.addArgument(argument);
				mapArgument.put(individualTwo.getBrowserText(), argument);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> hasParent */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasParent");
			instances = individualOne.getPropertyValues(objectProperty);
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				if (mapDomainResidentNode.containsKey(individualTwo
						.getBrowserText())) {
					ResidentNode aux = mapDomainResidentNode.get(individualTwo
							.getBrowserText());

					Edge auxEdge = new Edge(aux, domainResidentNode);
					try {
						mFragOfNode.addEdge(auxEdge);
					} catch (Exception e) {
						Debug.println("Erro: arco invalido!!!");
					}
				} else {
					if (mapGenerativeInputNode.containsKey(individualTwo
							.getBrowserText())) {
						InputNode aux = mapGenerativeInputNode
								.get(individualTwo.getBrowserText());

						Edge auxEdge = new Edge(aux, domainResidentNode);
						try {
							mFragOfNode.addEdge(auxEdge);
						} catch (Exception e) {
							Debug.println("Erro: arco invalido!!!");
						}

					} else {
						throw new IOMebnException(
								resource.getString("NodeNotFound"),
								individualTwo.getBrowserText());
					}
				}
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> hasInputInstance */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasInputInstance");
			instances = individualOne.getPropertyValues(objectProperty);

			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				generativeInputNode = mapGenerativeInputNode.get(individualTwo
						.getBrowserText());
				try {
					generativeInputNode.setInputInstanceOf(domainResidentNode);
				} catch (Exception e) {
					System.err.println("Warning: unable to find input node instance of " + domainResidentNode + ". Input instance was " + individualTwo);
					System.err.println("The following is the stack trace:");
					e.printStackTrace();
				}
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> isInnerTermOf */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isInnerTermOf");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				multiEntityNode = mapMultiEntityNode.get(individualTwo
						.getBrowserText());
				domainResidentNode.addInnerTermFromList(multiEntityNode);
				multiEntityNode.addInnerTermOfList(domainResidentNode);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			readNumberMark(individualOne, domainResidentNode);

			/* -> hasPossibleValues */
			{
				// a state's mark names the node as the file does: SaverPrOwlIO writes it with a prefix, older files have none (#3293)
				String nameInFile = individualOne.getBrowserText();
				CategoricalStateEntity state = null;
				objectProperty = (OWLObjectProperty) owlModel
						.getOWLObjectProperty("hasPossibleValues");
				instances = individualOne.getPropertyValues(objectProperty);
				itAux = instances.iterator();
				for (Object instance : instances) {
					individualTwo = (RDFIndividual) instance;
					String stateName = individualTwo.getBrowserText();
					/* case 1: booleans states */
					if (stateName.equals("true")) {
						StateLink link = domainResidentNode
								.addPossibleValueLink(mebn
										.getBooleanStatesEntityContainer()
										.getTrueStateEntity());
						List<String> globallyObjects = mapBooleanStateGloballyObjects
								.get("true");
						if (globallyObjects.contains(nameInFile)) {
							link.setGloballyExclusive(true);
						} else {
							link.setGloballyExclusive(false);
						}
						domainResidentNode
								.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
					} else {
						if (stateName.equals("false")) {
							StateLink link = domainResidentNode
									.addPossibleValueLink(mebn
											.getBooleanStatesEntityContainer()
											.getFalseStateEntity());
							List<String> globallyObjects = mapBooleanStateGloballyObjects
									.get("false");
							if (globallyObjects.contains(nameInFile)) {
								link.setGloballyExclusive(true);
							} else {
								link.setGloballyExclusive(false);
							}
							domainResidentNode
									.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
						} else {
							if (stateName.equals("absurd")) {
								StateLink link = domainResidentNode
										.addPossibleValueLink(mebn
												.getBooleanStatesEntityContainer()
												.getAbsurdStateEntity());
								List<String> globallyObjects = mapBooleanStateGloballyObjects
										.get("absurd");
								if (globallyObjects.contains(nameInFile)) {
									link.setGloballyExclusive(true);
								} else {
									link.setGloballyExclusive(false);
								}
								domainResidentNode
										.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
							} else {
								if (mapTypes.get(stateName) != null) {

									/* case 2:object entities */

									StateLink link = domainResidentNode
											.addPossibleValueLink(mapTypes
													.get(stateName));
									// the writer keeps the mark of an entity too
									link.setGloballyExclusive(individualTwo.getPropertyValues(
											owlModel.getOWLObjectProperty("isGloballyExclusive")).contains(individualOne));
									domainResidentNode
											.setTypeOfStates(IResidentNode.OBJECT_ENTITY);

								} else {
									/* case 3: categorical states */
									state = mapCategoricalStates.get(individualTwo.getBrowserText());
									if (state != null) { // a value that no state of the file has is left out
										StateLink link = domainResidentNode
												.addPossibleValueLink(state);

										List<String> globallyObjects = mapCategoricalStateGloballyObjects
												.get(state.getName());
										if (globallyObjects.contains(nameInFile)) {
											link.setGloballyExclusive(true);
										} else {
											link.setGloballyExclusive(false);
										}
										domainResidentNode
												.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
									}
								}

							}
						}
					}
				} /* for */

			}

			/* hasProbDist */

			OWLObjectProperty hasProbDist = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasProbDist");
			OWLDatatypeProperty hasDeclaration = owlModel
					.getOWLDatatypeProperty("hasDeclaration");
			String cpt = null;
			for (Iterator iter = individualOne.getPropertyValues(hasProbDist)
					.iterator(); iter.hasNext();) {
				RDFIndividual element = (RDFIndividual) iter.next();
				try {
					cpt = (String) element.getPropertyValue(hasDeclaration);
				} catch (Exception e) {
					cpt = "";
				}
				domainResidentNode.setTableFunction(cpt);
			}

			/* isArgTermIn don't checked */

		}

	}

	protected void loadGenerativeInputNode() throws IOMebnException {

		ResidentNode domainResidentNode;
		InputNode generativeInputNode;
		Argument argument;
		MultiEntityNode multiEntityNode;
		BuiltInRV builtInRV;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLObjectProperty objectProperty;

		OWLNamedClass inputNodePr = owlModel.getOWLNamedClass(GENERATIVE_INPUT);
		instances = inputNodePr.getInstances(false);

		for (Iterator it = instances.iterator(); it.hasNext();) {

			individualOne = (RDFIndividual) it.next();
			Debug.println("  - Input Node loaded: "
					+ individualOne.getBrowserText());
			generativeInputNode = mapGenerativeInputNode.get(individualOne
					.getBrowserText());
			if (generativeInputNode == null) {
				throw new IOMebnException(
						resource.getString("GenerativeInputNodeNotExistsInMTheory"),
						individualOne.getBrowserText());
			}

			generativeInputNode.setDescription(getDescription(individualOne));
			generativeInputNode.setAlternativeLabel(getLabel(individualOne));

			// loadHasPositionProperty(individualOne, generativeInputNode);

			/* -> isInputInstanceOf */

			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isInputInstanceOf");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();

			if (itAux.hasNext() != false) {
				individualTwo = (RDFIndividual) itAux.next();

				if (mapDomainResidentNode.containsKey(individualTwo
						.getBrowserText())) {
					domainResidentNode = mapDomainResidentNode
							.get(individualTwo.getBrowserText());
					try {
						generativeInputNode
								.setInputInstanceOf(domainResidentNode);
					} catch (Exception e) {
						e.printStackTrace();
					}
					Debug.println("   - isInputInstanceOf "
							+ domainResidentNode.getName());
				} else {
					if (mapBuiltInRV
							.containsKey(individualTwo.getBrowserText())) {
						builtInRV = mapBuiltInRV.get(individualTwo
								.getBrowserText());
						generativeInputNode.setInputInstanceOf(builtInRV);
						Debug.println("   - isInputInstanceOf "
								+ builtInRV.getName());
					}
				}
			}

			/* -> hasArgument */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasArgument");
			instances = individualOne.getPropertyValues(objectProperty);
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				argument = new Argument(individualTwo.getBrowserText(),
						generativeInputNode);
				generativeInputNode.addArgument(argument);
				mapArgument.put(individualTwo.getBrowserText(), argument);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* isParentOf */
			// already checked in DomainResident load process.
			// objectProperty =
			// (OWLObjectProperty)owlModel.getOWLObjectProperty("isParentOf");
			// instances = individualOne.getPropertyValues(objectProperty);
			// for (Iterator itIn = instances.iterator(); itIn.hasNext(); ){
			// individualTwo = (RDFIndividual) itIn.next();
			// domainResidentNode =
			// mapDomainResidentNode.get(individualTwo.getBrowserText());
			// if(domainResidentNode == null){
			// throw new
			// IOMebnException(resource.getString("DomainMFragNotExistsInMTheory"),
			// individualTwo.getBrowserText());
			// }
			// generativeInputNode.addResidentNodeChild(domainResidentNode);
			// Debug.println("-> " + individualOne.getBrowserText() + ": " +
			// objectProperty.getBrowserText() + " = " +
			// individualTwo.getBrowserText());
			// }

			/* -> isInnerTermOf */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isInnerTermOf");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();
			for (Iterator itIn = instances.iterator(); itIn.hasNext();) {
				individualTwo = (RDFIndividual) itIn.next();
				multiEntityNode = mapMultiEntityNode.get(individualTwo
						.getBrowserText());
				generativeInputNode.addInnerTermFromList(multiEntityNode);
				multiEntityNode.addInnerTermOfList(generativeInputNode);
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* hasProbDist don't checked */

		}
	}

	protected void loadOrdinaryVariable() throws IOMebnException {

		MFrag domainMFrag;
		OrdinaryVariable oVariable;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLObjectProperty objectProperty;

		OWLNamedClass ordinaryVariablePr = owlModel
				.getOWLNamedClass(ORDINARY_VARIABLE);
		instances = ordinaryVariablePr.getInstances(false);
		for (Iterator it = instances.iterator(); it.hasNext();) {
			individualOne = (RDFIndividual) it.next();
			oVariable = mapOVariable.get(individualOne.getBrowserText());
			if (oVariable == null) {
				throw new IOMebnException(
						resource.getString("OVariableNotExistsInMTheory"),
						individualOne.getBrowserText());
			}
			Debug.println("Ordinary Variable loaded: "
					+ individualOne.getBrowserText());

			oVariable.setDescription(getDescription(individualOne));
			oVariable.setAlternativeLabel(getLabel(individualOne));

			/* -> isOVariableIn */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isOVariableIn");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();
			individualTwo = (RDFIndividual) itAux.next();
			domainMFrag = mapDomainMFrag.get(individualTwo.getBrowserText());
			if (domainMFrag != oVariable.getMFrag()) {
				throw new IOMebnException(
						resource.getString("isOVariableInError"),
						individualOne.getBrowserText());
			}
			Debug.println("-> " + individualOne.getBrowserText() + ": "
					+ objectProperty.getBrowserText() + " = "
					+ individualTwo.getBrowserText());

			/* -> isSubsBy */

			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isSubsBy");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();
			if (itAux.hasNext()) {
				individualTwo = (RDFIndividual) itAux.next();
				Type type = mebn.getTypeContainer().getType(
						individualTwo.getBrowserText());
				if (type != null) {
					oVariable.setValueType(type);
					oVariable.updateLabel();
				} else {
					// TODO Erro no arquivo Pr-OWL...

				}
			}

			/* isRepBySkolen don't checked */

		}
	}

	/**
	 * 
	 * @throws IOMebnException
	 */
	protected void loadArgRelationship() throws IOMebnException {

		OrdinaryVariable oVariable;
		Argument argument;
		MultiEntityNode multiEntityNode;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLObjectProperty objectProperty;

		OWLNamedClass argRelationshipPr = owlModel
				.getOWLNamedClass(ARGUMENT_RELATIONSHIP);
		instances = argRelationshipPr.getInstances(false);

		for (Iterator it = instances.iterator(); it.hasNext();) {
			individualOne = (RDFIndividual) it.next();
			argument = mapArgument.get(individualOne.getBrowserText());

			if (argument == null) {
				throw new IOMebnException(
						resource.getString("ArgumentNotFound"),
						individualOne.getBrowserText());
			}

			Debug.println("-> ArgRelationship loaded: "
					+ individualOne.getBrowserText());

			/* -> hasArgTerm */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasArgTerm");

			individualTwo = (RDFIndividual) individualOne
					.getPropertyValue(objectProperty);

			if (individualTwo != null) {
				// TODO if null, then the ontology is supposedly inconsistent

				/*
				 * check: - node - entity //don't checked in this version -
				 * oVariable - skolen // don't checked in this version
				 */

				if ((multiEntityNode = mapMultiEntityNode.get(individualTwo
						.getBrowserText())) != null) {
					try {
						if (multiEntityNode instanceof IResidentNode) {
							argument.setArgumentTerm(multiEntityNode);
							argument.setType(Argument.RESIDENT_NODE);
						} else {
							if (multiEntityNode instanceof ContextNode) {
								argument.setArgumentTerm(multiEntityNode);
								argument.setType(Argument.CONTEXT_NODE);
							}
						}
					} catch (Exception e) {
						throw new IOMebnException(
								resource.getString("ArgumentTermError"),
								individualTwo.getBrowserText());
					}
				} else {
					if ((oVariable = mapOVariable.get(individualTwo
							.getBrowserText())) != null) {
						try {
							argument.setOVariable(oVariable);
							argument.setType(Argument.ORDINARY_VARIABLE);
						} catch (Exception e) {
							throw new IOMebnException(
									resource.getString("ArgumentTermError"),
									individualTwo.getBrowserText());
						}
					} else {
						CategoricalStateEntity state;
						if ((state = mapCategoricalStates.get(individualTwo
								.getBrowserText())) != null) {
							argument.setEntityTerm(state);
							argument.setType(Argument.ORDINARY_VARIABLE);
						} else {
							if (individualTwo.getBrowserText().equals("true")) {
								argument.setEntityTerm(mebn
										.getBooleanStatesEntityContainer()
										.getTrueStateEntity());
								argument.setType(Argument.BOOLEAN_STATE);
							} else {
								if (individualTwo.getBrowserText().equals(
										"false")) {
									argument.setEntityTerm(mebn
											.getBooleanStatesEntityContainer()
											.getFalseStateEntity());
									argument.setType(Argument.BOOLEAN_STATE);
								} else {
									if (individualTwo.getBrowserText().equals(
											"absurd")) {
										argument.setEntityTerm(mebn
												.getBooleanStatesEntityContainer()
												.getAbsurdStateEntity());
										argument.setType(Argument.BOOLEAN_STATE);
									} else if (mapEntityInstances.containsKey(individualTwo.getBrowserText())) {
										argument.setEntityTerm(mapEntityInstances.get(individualTwo.getBrowserText()));
										argument.setType(Argument.OBJECT_ENTITY_INSTANCE_STATE);
									}
								}
							}

						}
					}
				}
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());

			}

			/* has Arg Number */
			OWLDatatypeProperty hasArgNumber = (OWLDatatypeProperty) owlModel
					.getOWLDatatypeProperty("hasArgNumber");
			Integer argNumber = (Integer) individualOne
					.getPropertyValue(hasArgNumber);
			if (argNumber != null) {
				argument.setArgNumber(argNumber);
			}

			/* -> isArgumentOf */
			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("isArgumentOf");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();
			individualTwo = (RDFIndividual) itAux.next();
			multiEntityNode = mapMultiEntityNode.get(individualTwo
					.getBrowserText());
			if (argument.getMultiEntityNode() != multiEntityNode) {
				throw new IOMebnException(
						resource.getString("isArgumentOfError"),
						individualTwo.getBrowserText());
			}
			Debug.println("-> " + individualOne.getBrowserText() + ": "
					+ objectProperty.getBrowserText() + " = "
					+ individualTwo.getBrowserText());
		}

	}

	protected void loadSimpleArgRelationship() throws IOMebnException {

		OrdinaryVariable oVariable = null;
		Argument argument;
		IMultiEntityNode multiEntityNode;

		RDFIndividual individualOne;
		RDFIndividual individualTwo;
		OWLObjectProperty objectProperty;

		OWLNamedClass argRelationshipPr = owlModel
				.getOWLNamedClass(SIMPLE_ARGUMENT_RELATIONSHIP);
		instances = argRelationshipPr.getInstances(false);
		for (Iterator it = instances.iterator(); it.hasNext();) {
			individualOne = (RDFIndividual) it.next();
			argument = mapArgument.get(individualOne.getBrowserText());
			if (argument == null) {
				throw new IOMebnException(
						resource.getString("ArgumentNotFound"),
						individualOne.getBrowserText());
			}
			Debug.println("SimpleArgRelationship loaded: "
					+ individualOne.getBrowserText());

			/* -> hasArgTerm */

			objectProperty = (OWLObjectProperty) owlModel
					.getOWLObjectProperty("hasArgTerm");
			instances = individualOne.getPropertyValues(objectProperty);
			itAux = instances.iterator();
			if (itAux.hasNext()) {
				individualTwo = (RDFIndividual) itAux.next();

				oVariable = mapOVariable.get(individualTwo.getBrowserText());
				if (oVariable == null) {
					throw new IOMebnException(
							resource.getString("ArgumentTermError"),
							individualTwo.getBrowserText());
				}

				try {
					argument.setOVariable(oVariable);
				} catch (Exception e) {
					throw new IOMebnException(
							resource.getString("ArgumentTermError"),
							individualTwo.getBrowserText());
				}
				Debug.println("-> " + individualOne.getBrowserText() + ": "
						+ objectProperty.getBrowserText() + " = "
						+ individualTwo.getBrowserText());
			}

			/* -> hasArgNumber */

			OWLDatatypeProperty hasArgNumber = (OWLDatatypeProperty) owlModel
					.getOWLDatatypeProperty("hasArgNumber");

			if (individualOne.getPropertyValue(hasArgNumber) != null) {
				argument.setArgNumber((Integer) individualOne
						.getPropertyValue(hasArgNumber));
			}

			/* -> isArgumentOf */

			// objectProperty =
			// (OWLObjectProperty)owlModel.getOWLObjectProperty("isArgumentOf");
			// instances = individualOne.getPropertyValues(objectProperty);
			// itAux = instances.iterator();
			// individualTwo = (RDFIndividual) itAux.next();
			// multiEntityNode =
			// mapMultiEntityNode.get(individualTwo.getBrowserText());
			//
			// if(multiEntityNode instanceof ResidentNode){
			// try{
			// ((ResidentNode) multiEntityNode).addArgument(oVariable);
			// }
			// catch(Exception e){
			// new InternalErrorDialog();
			// e.printStackTrace();
			// }
			// }
			// else{
			// if(multiEntityNode instanceof InputNode){
			//
			// }
			// }
			//
			// if (argument.getMultiEntityNode() != multiEntityNode){
			// throw new
			// IOMebnException(resource.getString("isArgumentOfError"),
			// individualTwo.getBrowserText());
			// }
			//
			// Debug.println("-> " + individualOne.getBrowserText() + ": " +
			// objectProperty.getBrowserText() + " = " +
			// individualTwo.getBrowserText());
		}
	}

	/**
	 * This complex mechanism is necessary in order for the arguments of
	 * the resident nodes to be inserted in the same ordering as when it
	 * was previously stored. This is useful for synchronizing the
	 * arguments with input nodes.
	 * This is not very inefficient though.
	 * TODO make it more efficient
	 */
	protected void ajustArgumentOfNodes() {

		for (ResidentNode resident : mapDomainResidentNode.values()) {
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
					new InternalErrorDialog();
				} else {
					try {
						resident.addArgument(argumentOfPosition.getOVariable(),
								false);
					} catch (Exception e) {
						new InternalErrorDialog();
						e.printStackTrace();
					}
				}
				argNumberActual++;
			}
		}

		for (InputNode input : mapGenerativeInputNode.values()) {

			if (input.getInputInstanceOf() instanceof IResidentNode) {
				input.updateResidentNodePointer();
				for (Argument argument : input.getArgumentList()) {
					try {
						input.getResidentNodePointer().addOrdinaryVariable(
								argument.getOVariable(),
								argument.getArgNumber() - 1);
						input.updateLabel();
					} catch (OVDontIsOfTypeExpected e) {
						new InternalErrorDialog();
						e.printStackTrace();
					} catch (Exception e) {
						Debug.println("Error: Arguemt " + argument.getName()
								+ " do input " + input.getName()
								+ " don't setted...");
						// TODO... problens when the arguments of the resident
						// node aren't set...
					}

				}
			}

		}
	}

	protected void setFormulasOfContextNodes() {
		for (ContextNode context : this.listContextNode) {
			context.setFormulaTree(buildFormulaTree(context));
		}
	}

	/**
	 * 
	 * @param contextNode
	 */

	protected NodeFormulaTree buildFormulaTree(ContextNode contextNode) {

		NodeFormulaTree nodeFormulaRoot;

		nodeFormulaRoot = new NodeFormulaTree("formula", EnumType.FORMULA,
				EnumSubType.NOTHING, null);

		Debug.println(getClass(), "Building formula tree of context node: " + contextNode.getName());

		//The root is set as the builtIn in which contextnode was instantiated

		Object obj = mapIsContextInstanceOf.get(contextNode);

		if ((obj instanceof BuiltInRV)) {
			BuiltInRV builtIn = (BuiltInRV) obj;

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
			}
			;

			nodeFormulaRoot = new NodeFormulaTree(builtIn.getName(), type,
					subType, builtIn);
			nodeFormulaRoot.setMnemonic(builtIn.getMnemonic());

			List<Argument> argumentList = putArgumentListInOrder(contextNode.getArgumentList());
			if (type == EnumType.QUANTIFIER_OPERATOR) {
				addQuantifierParts(nodeFormulaRoot, argumentList, contextNode);
			} else {
				// each argument goes to its place, also when the file has nothing for one of the others
				for (int number = 1; number <= builtIn.getNumOperandos(); number++) {
					Argument atPlace = null;
					for (Argument argument : argumentList) {
						if (argument.getArgNumber() == number) {
							atPlace = argument;
							break;
						}
					}
					argumentList.remove(atPlace);
					nodeFormulaRoot.addChild(buildOperand(atPlace, contextNode));
				}
				for (Argument argument : argumentList) { // too many, or without a number: the condition isn't complete
					nodeFormulaRoot.addChild(buildOperand(argument, contextNode));
				}
			}

		} else {
			if ((obj instanceof IResidentNode)) {
				ResidentNodePointer residentNodePointer = new ResidentNodePointer(
						(ResidentNode) obj, contextNode);
				nodeFormulaRoot = new NodeFormulaTree(
						((ResidentNode) obj).getName(), EnumType.OPERAND,
						EnumSubType.NODE, residentNodePointer);

				List<Argument> argumentList = putArgumentListInOrder(contextNode
						.getArgumentList());
				for (Argument argument : argumentList) {

					if (argument.getOVariable() != null) {
						OrdinaryVariable ov = argument.getOVariable();
						try {
							residentNodePointer.addOrdinaryVariable(ov,
									argument.getArgNumber() - 1);
						} catch (Exception e) {
							e.printStackTrace();
						}
					} else {

					}
				}

			}
		}

		return nodeFormulaRoot;
	}

	/**
	 * Put the list of argument in order (for the argNumber atribute of the
	 * <Argument>.
	 * 
	 * pos-conditions: the <argumentListOriginal> will be empty
	 * 
	 * @param argumentListOriginal
	 *            the original list
	 * @return a new list with the arguments in order
	 */
	protected List<Argument> putArgumentListInOrder(
			List<Argument> argumentListOriginal) {
		// a file can lack a number or have one twice, so counting up to find each one might never end
		List<Argument> argumentList = new ArrayList<Argument>(argumentListOriginal);
		argumentListOriginal.clear();
		Collections.sort(argumentList, new Comparator<Argument>() {
			public int compare(Argument one, Argument other) {
				return Integer.compare(one.getArgNumber(), other.getArgNumber());
			}
		});
		return argumentList;
	}

	/**
	 * Adds the variables and the formula of &#8704; or &#8707;. In the file, the last argument is the formula and the ones before
	 * it are the variables (#3545). Files of the MEBN module up to 1.23.0 have one empty argument in place of the variables: then
	 * the quantifier gets none, and the condition isn't complete. The variables aren't guessed from the formula, because one in it
	 * can also be free.
	 */
	private void addQuantifierParts(NodeFormulaTree quantifier, List<Argument> arguments, ContextNode contextNode) {
		NodeFormulaTree variables = new NodeFormulaTree("Var", EnumType.VARIABLE_SEQUENCE, EnumSubType.NOTHING, null);
		quantifier.addChild(variables);
		int last = arguments.size() - 1;
		if (last == 0 && arguments.get(0).getOVariable() != null) {
			last = 1; // only a variable, and no formula
		}
		for (Argument argument : arguments.subList(0, Math.max(last, 0))) {
			OrdinaryVariable variable = argument.getOVariable();
			if (variable != null || last > 1) { // a missing one among others shows as a gap
				variables.addChild(new NodeFormulaTree(variable == null ? MISSING : variable.getName(), EnumType.VARIABLE,
						EnumSubType.VARIABLE, variable));
			}
		}
		quantifier.addChild(buildOperand(last >= 0 && last < arguments.size() ? arguments.get(last) : null, contextNode));
	}

	/**
	 * @param argument an argument of an operator; null when the file has none at this place
	 * @return the part of the formula for it. When the file doesn't say what the argument is, it is an empty place, as in the
	 *         formula editor, so that the condition opens and is known to be incomplete
	 */
	private NodeFormulaTree buildOperand(Argument argument, ContextNode contextNode) {
		if (argument != null && argument.getOVariable() != null) {
			return new NodeFormulaTree(argument.getOVariable().getName(), EnumType.OPERAND, EnumSubType.OVARIABLE,
					argument.getOVariable());
		}
		if (argument != null && argument.getArgumentTerm() instanceof IResidentNode) {
			ResidentNode resident = (ResidentNode) argument.getArgumentTerm();
			return new NodeFormulaTree(resident.getName(), EnumType.OPERAND, EnumSubType.NODE,
					new ResidentNodePointer(resident, contextNode));
		}
		if (argument != null && argument.getArgumentTerm() instanceof ContextNode) {
			return buildFormulaTree((ContextNode) argument.getArgumentTerm());
		}
		if (argument != null && argument.getEntityTerm() != null) {
			return new NodeFormulaTree(argument.getEntityTerm().getName(), EnumType.OPERAND, EnumSubType.ENTITY,
					argument.getEntityTerm());
		}
		return new NodeFormulaTree(MISSING, EnumType.OPERAND, EnumSubType.NOTHING, null);
	}

	/**
	 * Test that print the mtheory structure.
	 */

	protected void checkMTheory() {

		Debug.println("\n\n\n\n-------   Test Begin --------");

		Debug.println("-> MTheory: " + mebn.getName());

		List<MFrag> mFragList = mebn.getDomainMFragList();

		int desvio = 0;

		for (MFrag mFrag : mFragList) {

			desvio++;

			Debug.println(printSpace(desvio, 3) + "->MFrag: " + mFrag.getName());

			List<ContextNode> contextNodeList = mFrag.getContextNodeList();

			for (ContextNode contextNode : contextNodeList) {

				desvio++;
				Debug.println(printSpace(desvio, 3) + "-> ContextNode: "
						+ contextNode.getName());

				for (Argument argument : contextNode.getArgumentList()) {
					desvio++;
					Debug.println(printSpace(desvio, 3) + "-> Argument: "
							+ argument.getName());
					{
						desvio++;
						Debug.println(printSpace(desvio, 3) + "- IsSimpleArg: "
								+ argument.isSimpleArgRelationship());
						if (!argument.isSimpleArgRelationship()) {
							Debug.println(printSpace(desvio, 3) + "- ArgTerm: "
									+ argument.getArgumentTerm().getName());
						}
						desvio--;
					}
					desvio--;
				}

				desvio--;
			}

			desvio--;
		}

		Debug.println("-------   Test End --------\n\n\n\n");
	}

	protected String printSpace(int numSpaces, int size) {

		String stringSize = "";
		String stringReturn = "";

		for (int i = 0; i < size; i++) {
			stringSize += " ";
		}

		for (int i = 0; i < numSpaces; i++) {
			stringReturn += stringSize;
		}

		return stringReturn;
	}

	/**
	 * @return Returns the ordinaryVarScopeSeparator.
	 */
	public String getOrdinaryVarScopeSeparator() {
		return ORDINARY_VAR_SCOPE_SEPARATOR;
	}

	/**
	 * Reads the OWL's ObjectEntity's individuals and fills the MEBN's
	 * OrdinaryVariableInstance
	 */
	protected void loadObjectEntityIndividuals() throws TypeException {
		OWLNamedClass objectEntityClass = owlModel
				.getOWLNamedClass(OBJECT_ENTITY);
		// the instances that have the name of their individual go first: another one can't take it then
		List<Runnable> renamed = new ArrayList<Runnable>();
		// an individual of two entities has one name in both (#3764)
		Map<String, String> renamedTo = new HashMap<String, String>();
		// TODO the for below has a dangerous unchecked class cast - solve it
		// using more charming way
		for (Object owlClass : objectEntityClass.getSubclasses(true)) {
			if (!(owlClass instanceof OWLNamedClass)) {
				continue;
			}
			OWLNamedClass subClass = (OWLNamedClass) owlClass;
			ObjectEntity mebnEntity = this.mebn.getObjectEntityContainer()
					.getObjectEntityByName(subClass.getName());
			// TODO the for below has a dangerous unchecked class cast - solve
			// it using more charming way
			for (Object instance : subClass.getInstances(false)) {
				if (!(instance instanceof RDFIndividual)) {
					continue; // the instances of rdf:Property and the like, from an imported ontology
				}
				RDFIndividual individual = (RDFIndividual) instance;
				for (String name : instanceNames(individual, mebnEntity)) {
					if (name.equals(individual.getName())) {
						addInstance(individual, mebnEntity, name);
					} else {
						renamed.add(() -> addInstance(individual, mebnEntity,
								renamedTo.computeIfAbsent(individual.getName() + " " + name,
										key -> mebn.getObjectEntityContainer().getEntityInstanceByName(name) == null ? name : individual.getName())));
					}
				}
			}
		}
		renamed.forEach(Runnable::run);
	}

	/** The state's name: the one in its hasUID when the file has it under another one, because it was taken (#3764). */
	private String stateName(RDFIndividual individual) {
		for (Object value : individual.getPropertyValueLiterals(owlModel.getOWLDatatypeProperty("hasUID"))) {
			String uid = ((RDFSLiteral) value).getString();
			if (uid != null && uid.startsWith("!") && SaverPrOwlIO.isIndividualOf(individual.getName(), uid.substring(1))) {
				return uid.substring(1);
			}
		}
		return individual.getBrowserText();
	}

	/**
	 * The name that the user gave an instance. It is in hasUID, after a "!": the individual has another one if XML doesn't allow
	 * this one, such as _9 for 9 (#3264). A hasUID that doesn't fit the individual's name is what is left of an older name.
	 *
	 * @return the names. Older versions wrote 9 and _9 so that they are read as one individual; it has both names in hasUID.
	 */
	private List<String> instanceNames(RDFIndividual individual, ObjectEntity entity) {
		List<String> names = new ArrayList<String>();
		String last = null;
		try {
			for (Object value : individual.getPropertyValueLiterals(owlModel.getOWLDatatypeProperty("hasUID"))) {
				String uid = ((RDFSLiteral) value).getString();
				if (uid == null || uid.trim().isEmpty()) {
					continue;
				}
				last = uid.startsWith("!") ? uid.substring(1) : uid;
				if (SaverPrOwlIO.isIndividualOf(individual.getName(), last) && !names.contains(last)) {
					names.add(last);
				}
			}
		} catch (RuntimeException e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		if (names.size() > 1) {
			boolean oneEntity = individual.getRDFTypes().size() == 1;
			String notice = MessageFormat.format(resource.getString(oneEntity ? "InstancesSavedAsOne" : "InstancesOfTwoEntitiesSavedAsOne"),
					String.join(", ", names), individual.getName());
			if (!mebn.getOpeningNotices().contains(notice)) { // it comes once for each entity
				mebn.addOpeningNotice(notice);
			}
			if (!oneEntity) {
				names.clear(); // nobody can tell which name belongs to which entity
			}
		}
		if (names.isEmpty()) {
			names.add(last == null || entity.isValidInstanceName(individual.getName()) ? individual.getName() : last);
		}
		return names;
	}

	/** Makes an instance of an entity for an individual of the file, with its explanation. */
	private void addInstance(RDFIndividual individual, ObjectEntity entity, String name) {
		try {
			ObjectEntityInstance instance = entity.addInstance(name);
			this.mebn.getObjectEntityContainer().addEntityInstance(instance);
			mapEntityInstances.putIfAbsent(individual.getBrowserText(), instance);

			// the explanation (description and alternative label)
			instance.setDescription(getDescription(individual));
			instance.setLabel(getLabel(individual));

		} catch (EntityInstanceAlreadyExistsException eiaee) {
			mapEntityInstances.putIfAbsent(individual.getBrowserText(),
					mebn.getObjectEntityContainer().getEntityInstanceByName(name));
			// Duplicated instance/individuals are not a major problem
			// for now
			Debug.println("Duplicated instance/individual declaration found at OWL Loader");
		} catch (TypeException e) {
			throw new IllegalStateException(e); // addInstance only declares it
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.mebn.IProtegeOWLModelUser#getLastOWLModel()
	 */
	public OWLModel getLastOWLModel() {
		return this.owlModel;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.io.mebn.IProtegeOWLModelUser#setOWLModelToUse(edu.stanford.smi
	 * .protegex.owl.model.OWLModel)
	 */
	public void setOWLModelToUse(OWLModel model) {
		// this class should work only with internally loaded OWL models
		return;
	}

	/* LONG TASK BEGIN */

	private List<ILongTaskProgressObserver> observers = new ArrayList<ILongTaskProgressObserver>();

	public void registerObserver(ILongTaskProgressObserver observer) {
		observers.add(observer);
	}

	public void removeObserver(ILongTaskProgressObserver observer) {
		observers.remove(observer);
	}

	public void notityObservers(LongTaskProgressChangedEvent event) {
		for (ILongTaskProgressObserver observer : observers) {
			observer.update(event);
		}
	}

	protected int maxProgress = 100;

	public int getMaxProgress() {
		return maxProgress;
	}

	protected int currentProgress = 0;

	public int getCurrentProgress() {
		return currentProgress;
	}

	public int getPercentageDone() {
		return Math.round((float) currentProgress / maxProgress * 10000);
	}

	protected String currentProgressStatus = "";

	public String getCurrentProgressStatus() {
		return currentProgressStatus;
	}

	protected void updateProgress(int progress, String progressStatus) {
		currentProgress = progress;
		currentProgressStatus = progressStatus;
		LongTaskProgressChangedEvent event = new LongTaskProgressChangedEvent(
				getCurrentProgressStatus(), getPercentageDone());
		notityObservers(event);
	}

	protected void updateProgress(int progress) {
		updateProgress(progress, "");
	}

	/**
	 * @return the resource
	 */
	protected ResourceBundle getResource() {
		return resource;
	}

	/**
	 * @param resource
	 *            the resource to set
	 */
	protected void setResource(ResourceBundle resource) {
		this.resource = resource;
	}

	/**
	 * @return the mebn
	 */
	protected MultiEntityBayesianNetwork getMebn() {
		return mebn;
	}

	/**
	 * @param mebn
	 *            the mebn to set
	 */
	protected void setMebn(MultiEntityBayesianNetwork mebn) {
		this.mebn = mebn;
	}

	/**
	 * @return the instances
	 */
	protected Collection getInstances() {
		return instances;
	}

	/**
	 * @param instances
	 *            the instances to set
	 */
	protected void setInstances(Collection instances) {
		this.instances = instances;
	}

	/**
	 * @return the itAux
	 */
	protected Iterator getItAux() {
		return itAux;
	}

	/**
	 * @param itAux
	 *            the itAux to set
	 */
	protected void setItAux(Iterator itAux) {
		this.itAux = itAux;
	}

	/**
	 * @return the mapDomainMFrag
	 */
	protected HashMap<String, MFrag> getMapDomainMFrag() {
		return mapDomainMFrag;
	}

	/**
	 * @param mapDomainMFrag
	 *            the mapDomainMFrag to set
	 */
	protected void setMapDomainMFrag(HashMap<String, MFrag> mapDomainMFrag) {
		this.mapDomainMFrag = mapDomainMFrag;
	}

	/**
	 * @return the mapOVariable
	 */
	protected HashMap<String, OrdinaryVariable> getMapOVariable() {
		return mapOVariable;
	}

	/**
	 * @param mapOVariable
	 *            the mapOVariable to set
	 */
	protected void setMapOVariable(
			HashMap<String, OrdinaryVariable> mapOVariable) {
		this.mapOVariable = mapOVariable;
	}

	/**
	 * @return the mapContextNode
	 */
	protected HashMap<String, ContextNode> getMapContextNode() {
		return mapContextNode;
	}

	/**
	 * @param mapContextNode
	 *            the mapContextNode to set
	 */
	protected void setMapContextNode(HashMap<String, ContextNode> mapContextNode) {
		this.mapContextNode = mapContextNode;
	}

	/**
	 * @return the mapContextNodeInner
	 */
	protected HashMap<String, ContextNode> getMapContextNodeInner() {
		return mapContextNodeInner;
	}

	/**
	 * @param mapContextNodeInner
	 *            the mapContextNodeInner to set
	 */
	protected void setMapContextNodeInner(
			HashMap<String, ContextNode> mapContextNodeInner) {
		this.mapContextNodeInner = mapContextNodeInner;
	}

	/**
	 * @return the listContextNode
	 */
	protected List<ContextNode> getListContextNode() {
		return listContextNode;
	}

	/**
	 * @param listContextNode
	 *            the listContextNode to set
	 */
	protected void setListContextNode(List<ContextNode> listContextNode) {
		this.listContextNode = listContextNode;
	}

	/**
	 * @return the mapIsContextInstanceOf
	 */
	protected HashMap<ContextNode, Object> getMapIsContextInstanceOf() {
		return mapIsContextInstanceOf;
	}

	/**
	 * @param mapIsContextInstanceOf
	 *            the mapIsContextInstanceOf to set
	 */
	protected void setMapIsContextInstanceOf(
			HashMap<ContextNode, Object> mapIsContextInstanceOf) {
		this.mapIsContextInstanceOf = mapIsContextInstanceOf;
	}

	/**
	 * @return the mapDomainResidentNode
	 */
	protected HashMap<String, ResidentNode> getMapDomainResidentNode() {
		return mapDomainResidentNode;
	}

	/**
	 * @param mapDomainResidentNode
	 *            the mapDomainResidentNode to set
	 */
	protected void setMapDomainResidentNode(
			HashMap<String, ResidentNode> mapDomainResidentNode) {
		this.mapDomainResidentNode = mapDomainResidentNode;
	}

	/**
	 * @return the mapGenerativeInputNode
	 */
	protected HashMap<String, InputNode> getMapGenerativeInputNode() {
		return mapGenerativeInputNode;
	}

	/**
	 * @param mapGenerativeInputNode
	 *            the mapGenerativeInputNode to set
	 */
	protected void setMapGenerativeInputNode(
			HashMap<String, InputNode> mapGenerativeInputNode) {
		this.mapGenerativeInputNode = mapGenerativeInputNode;
	}

	/**
	 * @return the mapArgument
	 */
	protected HashMap<String, Argument> getMapArgument() {
		return mapArgument;
	}

	/**
	 * @param mapArgument
	 *            the mapArgument to set
	 */
	protected void setMapArgument(HashMap<String, Argument> mapArgument) {
		this.mapArgument = mapArgument;
	}

	/**
	 * @return the mapMultiEntityNode
	 */
	protected HashMap<String, MultiEntityNode> getMapMultiEntityNode() {
		return mapMultiEntityNode;
	}

	/**
	 * @param mapMultiEntityNode
	 *            the mapMultiEntityNode to set
	 */
	protected void setMapMultiEntityNode(
			HashMap<String, MultiEntityNode> mapMultiEntityNode) {
		this.mapMultiEntityNode = mapMultiEntityNode;
	}

	/**
	 * @return the mapBuiltInRV
	 */
	protected HashMap<String, BuiltInRV> getMapBuiltInRV() {
		return mapBuiltInRV;
	}

	/**
	 * @param mapBuiltInRV
	 *            the mapBuiltInRV to set
	 */
	protected void setMapBuiltInRV(HashMap<String, BuiltInRV> mapBuiltInRV) {
		this.mapBuiltInRV = mapBuiltInRV;
	}

	/**
	 * @return the mapObjectEntity
	 */
	protected HashMap<String, ObjectEntity> getMapObjectEntity() {
		return mapObjectEntity;
	}

	/**
	 * @param mapObjectEntity
	 *            the mapObjectEntity to set
	 */
	protected void setMapObjectEntity(
			HashMap<String, ObjectEntity> mapObjectEntity) {
		this.mapObjectEntity = mapObjectEntity;
	}

	/**
	 * @return the mapCategoricalStates
	 */
	protected HashMap<String, CategoricalStateEntity> getMapCategoricalStates() {
		return mapCategoricalStates;
	}

	/**
	 * @param mapCategoricalStates
	 *            the mapCategoricalStates to set
	 */
	protected void setMapCategoricalStates(
			HashMap<String, CategoricalStateEntity> mapCategoricalStates) {
		this.mapCategoricalStates = mapCategoricalStates;
	}

	/**
	 * @return the mapBooleanStates
	 */
	protected HashMap<String, BooleanStateEntity> getMapBooleanStates() {
		return mapBooleanStates;
	}

	/**
	 * @param mapBooleanStates
	 *            the mapBooleanStates to set
	 */
	protected void setMapBooleanStates(
			HashMap<String, BooleanStateEntity> mapBooleanStates) {
		this.mapBooleanStates = mapBooleanStates;
	}

	/**
	 * @return the mapObjectEntityGloballyObjects
	 */
	protected HashMap<String, List<String>> getMapObjectEntityGloballyObjects() {
		return mapObjectEntityGloballyObjects;
	}

	/**
	 * @param mapObjectEntityGloballyObjects
	 *            the mapObjectEntityGloballyObjects to set
	 */
	protected void setMapObjectEntityGloballyObjects(
			HashMap<String, List<String>> mapObjectEntityGloballyObjects) {
		this.mapObjectEntityGloballyObjects = mapObjectEntityGloballyObjects;
	}

	/**
	 * @return the mapCategoricalStateGloballyObjects
	 */
	protected HashMap<String, List<String>> getMapCategoricalStateGloballyObjects() {
		return mapCategoricalStateGloballyObjects;
	}

	/**
	 * @param mapCategoricalStateGloballyObjects
	 *            the mapCategoricalStateGloballyObjects to set
	 */
	protected void setMapCategoricalStateGloballyObjects(
			HashMap<String, List<String>> mapCategoricalStateGloballyObjects) {
		this.mapCategoricalStateGloballyObjects = mapCategoricalStateGloballyObjects;
	}

	/**
	 * @return the mapBooleanStateGloballyObjects
	 */
	protected HashMap<String, List<String>> getMapBooleanStateGloballyObjects() {
		return mapBooleanStateGloballyObjects;
	}

	/**
	 * @param mapBooleanStateGloballyObjects
	 *            the mapBooleanStateGloballyObjects to set
	 */
	protected void setMapBooleanStateGloballyObjects(
			HashMap<String, List<String>> mapBooleanStateGloballyObjects) {
		this.mapBooleanStateGloballyObjects = mapBooleanStateGloballyObjects;
	}

	/**
	 * @return the mapTypes
	 */
	protected HashMap<String, ObjectEntity> getMapTypes() {
		return mapTypes;
	}

	/**
	 * @param mapTypes
	 *            the mapTypes to set
	 */
	protected void setMapTypes(HashMap<String, ObjectEntity> mapTypes) {
		this.mapTypes = mapTypes;
	}

	/**
	 * @return the owlModel
	 */
	protected JenaOWLModel getOwlModel() {
		return owlModel;
	}

	/**
	 * @param owlModel
	 *            the owlModel to set
	 */
	protected void setOwlModel(JenaOWLModel owlModel) {
		this.owlModel = owlModel;
	}

	/**
	 * @return the observers
	 */
	protected List<ILongTaskProgressObserver> getObservers() {
		return observers;
	}

	/**
	 * @param observers
	 *            the observers to set
	 */
	protected void setObservers(List<ILongTaskProgressObserver> observers) {
		this.observers = observers;
	}

	/**
	 * @param maxProgress
	 *            the maxProgress to set
	 */
	protected void setMaxProgress(int maxProgress) {
		this.maxProgress = maxProgress;
	}

	/**
	 * @param currentProgress
	 *            the currentProgress to set
	 */
	public void setCurrentProgress(int currentProgress) {
		this.currentProgress = currentProgress;
	}

	/**
	 * @param currentProgressStatus
	 *            the currentProgressStatus to set
	 */
	public void setCurrentProgressStatus(String currentProgressStatus) {
		this.currentProgressStatus = currentProgressStatus;
	}

	/* LONG TASK END */
}
