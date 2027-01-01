package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import java.util.ArrayList;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import java.util.WeakHashMap;
import java.util.Map;
import java.lang.ref.WeakReference;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.io.exception.UBIOException;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.prowl2.owlapi.ManchesterOWLExpressionParserFacade;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.util.Debug;

/**
 * This class extends {@link OWL2KnowledgeBase} in order to fulfill
 * PR-OWL2 specific reasoning requirements.
 * @author Shou Matsumoto
 *
 */
public class PROWL2KnowledgeBase extends OWL2KnowledgeBase {
	
	private boolean isToUseSameOntology = true;
	
	private OWLAPICompatiblePROWL2IO prowlIO = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();

	private MultiEntityBayesianNetwork lastLoadedOntologyAsMEBNInstance;

	private boolean isToCheckLocalFile = true;

	/**
	 * The default constructor is only visible in order to allow inheritance
	 * @deprecated use {@link #getInstance(MultiEntityBayesianNetwork, IMEBNMediator)} instead
	 */
	protected PROWL2KnowledgeBase() {
		super();
	}
	/**
	 * This is just a call to {@link #getInstance(null, MultiEntityBayesianNetwork, IMEBNMediator)}
	 */
	/**
	 * The MTheory whose findings were last copied from its ontology by
	 * {@link #createGenerativeKnowledgeBase(MultiEntityBayesianNetwork)}, so they are copied once.
	 */
	private MultiEntityBayesianNetwork mtheoryWithOntologyFindings;
	/** Takes out of the ontology the observations that the user removed (#4947). */
	private final OntologyObservations observations = new OntologyObservations();
	/** Collects what would be written for a finding, while not null; nothing is written then. */
	private Set<OWLAxiom> collected;

	/**
	 * Loads the generative MTheory, then, the first time for a given MTheory, copies the findings its
	 * ontology asserts (e.g. the sensor reports of an ABox) into the MTheory's resident nodes.
	 * <p>
	 * The GUI's Execute Query ({@code MEBNQueryService#fillKnowledgeBase}) clears the knowledge base,
	 * calls this method, and then inserts the findings the MTheory holds; without the copy, findings that
	 * exist only in the ontology were lost, and the GUI answered a different question than
	 * {@code PROWL2TextModeRunner}, which copies them the same way before querying (issue #586).
	 * Copying only once keeps findings the user deletes in the GUI deleted, and doing it here rather
	 * than when the knowledge base is built keeps the Options dialog, which builds every knowledge base
	 * to list it, from changing the MTheory. Resident nodes skip findings they already have.
	 *
	 * @see OWL2KnowledgeBase#createGenerativeKnowledgeBase(MultiEntityBayesianNetwork)
	 */
	@Override
	public void createGenerativeKnowledgeBase(MultiEntityBayesianNetwork mebn) {
		followIndividuals(mebn);
		super.createGenerativeKnowledgeBase(mebn);
		if (mebn == null || mebn == mtheoryWithOntologyFindings) {
			return;
		}
		mtheoryWithOntologyFindings = mebn;
		// what the user removed isn't read again; a load that the user asks for reads it
		List<RandomVariableFinding> removed = RemovedObservations.of(mebn).get();
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			try {
				fillFindings(resident);
			} catch (Exception e) {
				// one node whose findings cannot be read must not stop the others (as in TextModeRunner)
				Debug.println(getClass(), "Could not read the findings of " + resident + " from the ontology", e);
			}
		}
		removed.forEach(one -> one.getNode().getRandomVariableFindingList().removeIf(one::equals));
	}

	/** Lets the ontology know of the individuals that the user renamed or deleted since it was last read or saved. */
	private void followIndividuals(MultiEntityBayesianNetwork mebn) {
		if (mebn == null || !(mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator)) {
			return;
		}
		OWLReasoner reasoner = ((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor()).getOWLReasoner();
		if (reasoner == null) {
			return;
		}
		OWLAPICompatiblePROWL2IO.followIndividualsBeforeQuestion(mebn, reasoner.getRootOntology());
		// an observation about a deleted individual is not one, as in the saved model
		Set<ObjectEntityInstance> deleted = RemovedObservations.of(mebn).getIndividuals();
		mebn.getDomainResidentNodes().forEach(node -> node.getRandomVariableFindingList()
				.removeIf(one -> Arrays.stream(one.getArguments())
						.anyMatch(argument -> deleted.contains(argument) && !argument.getInstanceOf().getInstanceList().contains(argument))));
		reasoner.flush();
		setDefaultMEBN(mebn);
		setIsToResetCache(true); // or a renamed or deleted individual is still found in what was read before
		resetCache();
	}

	/** A fact about an entity that the model doesn't have, such as after Clear, gives no observation. */
	@Override
	public void fillFindings(ResidentNode resident) {
		super.fillFindings(resident);
		resident.getRandomVariableFindingList()
				.removeIf(one -> one.getState() == null || Arrays.asList(one.getArguments()).contains(null));
	}

	@Override
	public void takeOutRemovedFindings(MultiEntityBayesianNetwork mebn, List<RandomVariableFinding> removed) {
		setDefaultMEBN(mebn); // also before the first question
		observations.takeOut(mebn, removed, RemovedObservations.of(mebn)::original, this::axiomsOf, getDefaultOWLReasoner(), () -> {
			setIsToResetCache(true); // or a removed observation is still found in what was read before
			resetCache();
		});
	}

	@Override
	public void takeBackCleared(MultiEntityBayesianNetwork mebn) {
		if (!RemovedObservations.of(mebn).hasCleared()) {
			return;
		}
		setDefaultMEBN(mebn);
		if (putBack(mebn, getDefaultOWLReasoner().getRootOntology())) {
			getDefaultOWLReasoner().flush();
			setIsToResetCache(true);
			resetCache();
		}
	}

	/** The individuals come back too, unless another file is loaded: the facts of the model's ontology name them. */
	@Override
	public void takeBackClearedToLoad(MultiEntityBayesianNetwork mebn, File file) {
		if (!RemovedObservations.of(mebn).hasCleared()) {
			return;
		}
		takeBackCleared(mebn);
		OWLOntology ontology = getDefaultOWLReasoner().getRootOntology();
		if (file == null || IRI.create(file).equals(ontology.getOWLOntologyManager().getOntologyDocumentIRI(ontology))) {
			RemovedObservations.of(mebn).takeBackIndividuals();
		}
	}

	/** @return whether facts of cleared observations were put back into the ontology */
	private static boolean putBack(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		Set<OWLAxiom> back = new HashSet<OWLAxiom>();
		RemovedObservations.of(mebn).takeBack(ontology).forEach(one -> back.add((OWLAxiom) one));
		if (!back.isEmpty()) {
			ontology.getOWLOntologyManager().addAxioms(ontology, back);
		}
		return !back.isEmpty();
	}

	/**
	 * Takes what the user removed out of the ontology that is about to be written as the model's file, whichever knowledge base is
	 * chosen, and writes what the model has now in its place. It asks no reasoner and reports nothing: what an imported ontology
	 * states can't stop a save (#4947).
	 */
	public static void takeOutBeforeSave(MultiEntityBayesianNetwork mebn, OWLOntology ontology) {
		putBack(mebn, ontology);
		// what Clear took stays in the file
		List<RandomVariableFinding> gone = RemovedObservations.of(mebn).get().stream()
				.filter(one -> !RemovedObservations.of(mebn).isCleared(one)).collect(Collectors.toList());
		// what a question or an earlier save took out isn't taken out again, or a fact that the user put back would go
		Set<RandomVariableFinding> done = RemovedObservations.of(mebn).takenOutOf(ontology);
		Set<RandomVariableFinding> settled = RemovedObservations.of(mebn).settledIn(ontology);
		List<RandomVariableFinding> removed = gone.stream().filter(one -> !done.contains(one) && !settled.contains(one))
				.collect(Collectors.toList());
		// every observation: the ones that were added since the ontology was read are written too (#5022)
		// not into the file of a model whose facts are in a file or a store of another knowledge base
		List<RandomVariableFinding> present = !RemovedObservations.of(mebn).isFactsInModel() ? new ArrayList<>()
				: mebn.getDomainResidentNodes().stream()
						.flatMap(node -> node.getRandomVariableFindingList().stream()).collect(Collectors.toList());
		present.addAll(RemovedObservations.of(mebn).inPlace());
		if (removed.isEmpty() && present.isEmpty()) {
			return;
		}
		PROWL2KnowledgeBase knowledgeBase = writerFor(mebn);
		knowledgeBase.setIsToResetCache(true); // entities may have been renamed since the last save
		knowledgeBase.resetCache();
		List<Set<OWLAxiom>> axioms = removed.stream().map(RemovedObservations.of(mebn)::original).map(knowledgeBase::axiomsOf)
				.collect(Collectors.toList());
		knowledgeBase.observations.remove(ontology, removed, axioms, knowledgeBase::axiomsOf);
		done.addAll(removed);
		knowledgeBase.setIsToResetCache(true);
		knowledgeBase.resetCache(); // what was removed isn't there any more
		knowledgeBase.catchUp(); // or what an earlier save took out would still seem to follow
		for (RandomVariableFinding now : present) {
			// uncertain evidence is written as "true", which the file may not have said
			if (!(now.getState() instanceof SoftEvidenceEntity)) {
				Set<OWLAxiom> written = knowledgeBase.axiomsOf(now);
				if (saysWhole(now, written) && ontology.getImportsClosure().stream()
						.allMatch(one -> knowledgeBase.observations.statements.of(one, written).isEmpty())
						&& !knowledgeBase.follows(written)) {
					ontology.getOWLOntologyManager().addAxioms(ontology, written);
				}
			}
		}
	}

	@Override
	public boolean keepsFactsInModel() {
		// not with "Keep the facts in a separate ontology file", nor in a subclass, as a triplestore's is
		return getClass() == PROWL2KnowledgeBase.class && isToUseSameOntology();
	}

	/**
	 * @return false if an argument is missing from what would be written, as with a variable of two arguments that the
	 *         ontology has no properties for: such a fact would be lost, so it counts as not in the file (#5022)
	 */
	private static boolean saysWhole(RandomVariableFinding finding, Set<OWLAxiom> axioms) {
		if (finding.getArguments().length < 2) {
			return true;
		}
		List<String> named = axioms.stream().flatMap(axiom -> axiom.individualsInSignature())
				.map(individual -> individual.getIRI().toString()).collect(Collectors.toList());
		return Arrays.stream(finding.getArguments()).allMatch(argument -> named.stream()
				.anyMatch(iri -> iri.endsWith("#" + argument.getName()) || iri.endsWith("/" + argument.getName())));
	}

	/** Lets the reasoner see what has changed in the ontology since it was last asked. */
	private void catchUp() {
		try {
			getDefaultOWLReasoner().flush();
		} catch (RuntimeException e) { // the reasoner can't tell
			Debug.println(getClass(), "The reasoner can't be brought up to date", e);
		}
	}

	/** @return whether the ontology already says this without stating it, as with an inferred fact, which isn't written */
	private boolean follows(Set<OWLAxiom> axioms) {
		try {
			return !axioms.isEmpty() && getDefaultOWLReasoner().isEntailed(axioms);
		} catch (RuntimeException e) { // the reasoner can't tell
			Debug.println(getClass(), "Written without asking the reasoner: " + axioms, e);
			return false;
		}
	}

	/** @return those of these observations that the model's ontology states, as it was last written (#5022) */
	public static List<RandomVariableFinding> statedInModel(MultiEntityBayesianNetwork mebn,
			Collection<RandomVariableFinding> findings) {
		PROWL2KnowledgeBase knowledgeBase = writerFor(mebn);
		knowledgeBase.setIsToResetCache(true); // entities may have been renamed since
		knowledgeBase.resetCache();
		knowledgeBase.catchUp();
		OWLOntology ontology = knowledgeBase.getDefaultOWLReasoner().getRootOntology();
		return findings.stream().filter(one -> !(one.getState() instanceof SoftEvidenceEntity)).filter(one -> {
			Set<OWLAxiom> written = knowledgeBase.axiomsOf(one);
			if (!saysWhole(one, written)) {
				return false;
			}
			return !written.isEmpty() && ontology.getImportsClosure().stream()
					.anyMatch(imported -> !knowledgeBase.observations.statements.of(imported, written).isEmpty())
					|| !written.isEmpty() && knowledgeBase.follows(written);
		}).collect(Collectors.toList());
	}

	private static final Map<MultiEntityBayesianNetwork, WeakReference<PROWL2KnowledgeBase>> writers = new WeakHashMap<>();

	/**
	 * One knowledge base for a model's saves, because each one listens to the ontology, which keeps it as long as the model is open.
	 */
	static synchronized PROWL2KnowledgeBase writerFor(MultiEntityBayesianNetwork mebn) {
		WeakReference<PROWL2KnowledgeBase> kept = writers.get(mebn);
		PROWL2KnowledgeBase writer = kept == null ? null : kept.get();
		if (writer == null) {
			writer = (PROWL2KnowledgeBase) getInstance(mebn);
			writers.put(mebn, new WeakReference<>(writer));
		}
		return writer;
	}

	private Set<OWLAxiom> axiomsOf(RandomVariableFinding finding) {
		Set<OWLAxiom> axioms = new HashSet<OWLAxiom>();
		collected = axioms;
		try {
			insertRandomVariableFinding(finding);
		} catch (RuntimeException e) {
			Debug.println(getClass(), "Nothing is written for " + finding, e);
		} finally {
			collected = null;
		}
		return axioms;
	}

	@Override
	protected void addFindingAxioms(RandomVariableFinding finding, Set<OWLAxiom> axioms) {
		if (collected != null) {
			collected.addAll(axioms);
			return;
		}
		for (OWLOntology ontology : getDefaultOWLReasoner().getRootOntology().getImportsClosure()) {
			if (!observations.statements.of(ontology, axioms).isEmpty()) {
				return; // it is stated already, maybe by an individual with another name
			}
		}
		super.addFindingAxioms(finding, axioms);
	}

	/** A type is written directly, so a removed one stays (#4947). */
	@Override
	public void insertTypeRandomVariableFinding(RandomVariableFinding finding, IRI type) {
		if (collected == null) {
			super.insertTypeRandomVariableFinding(finding, type);
		}
	}

	public static KnowledgeBase getInstance(MultiEntityBayesianNetwork mebn, IMEBNMediator mediator) {
		OWLReasoner reasoner = null;
		if (mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
			IOWLAPIStorageImplementorDecorator decorator = (IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor();
			if (decorator != null) {
				reasoner = decorator.getOWLReasoner();
			}
		}
		return getInstance(reasoner, mebn, mediator);
	}
	
	/**
	 * This is just a call to {@link #getInstance(MultiEntityBayesianNetwork, IMEBNMediator)}
	 * with {@link IMEBNMediator} set to null.
	 */
	public static KnowledgeBase getInstance(MultiEntityBayesianNetwork mebn) {
		return getInstance(mebn, null);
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
		OWL2KnowledgeBase ret = new PROWL2KnowledgeBase();
		ret.setDefaultOWLReasoner(reasoner);
		ret.setDefaultMediator(mediator);
		ret.setDefaultMEBN(mebn);
		return ret;
	}
	
	

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.extension.ontology.protege.OWL2KnowledgeBase#supportsLocalFile(boolean)
	 */
	public boolean supportsLocalFile(boolean isLoad) {
		if (isToUseSameOntology()) {
			// just delegate to superclass
			return super.supportsLocalFile(isLoad);
		}
		return true;	// allow saving as separate file
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.extension.ontology.protege.OWL2KnowledgeBase#getSupportedLocalFileExtension(boolean)
	 */
	public String[] getSupportedLocalFileExtension(boolean isLoad) {
		if (isToUseSameOntology() || !isLoad) {
			// if we are saving an ontology, or if we should re-use ontology, then just delegate to superclass
			return super.getSupportedLocalFileExtension(isLoad);
		}
		// this knowledge base supports OWL files
		String[] ret = {"owl"};
		return ret;
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.kb.extension.ontology.protege.OWL2KnowledgeBase#getSupportedLocalFileDescription(boolean)
	 */
	public String getSupportedLocalFileDescription(boolean isLoad) {
		if (isToUseSameOntology()  || !isLoad) {
			// if we are saving an ontology, or if we should re-use ontology, then just delegate to superclass
			return super.getSupportedLocalFileDescription(isLoad);
		}
		// this knowledge base supports OWL files
		return "OWL ontology (.owl)";
	}
	
	/**
	 * @return the isToUseSameOntology : if true, then the ontology in {@link unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator#getAdaptee()} 
	 * at {@link unbbayes.prs.mebn.MultiEntityBayesianNetwork#getStorageImplementor()} will be re-used in order to load or save findings and entity instances.
	 * If false, then a new ontology must be selected for loading or saving findings and entity instances.
	 */
	public boolean isToUseSameOntology() {
		return isToUseSameOntology;
	}
	
	/**
	 * @param isToUseSameOntology : if true, then the ontology in {@link unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator#getAdaptee()} 
	 * at {@link unbbayes.prs.mebn.MultiEntityBayesianNetwork#getStorageImplementor()} will be re-used in order to load or save findings and entity instances.
	 * If false, then a new ontology must be selected for loading or saving findings and entity instances.
	 */
	public void setToUseSameOntology(boolean isToUseSameOntology) {
		this.isToUseSameOntology = isToUseSameOntology;
	}
	
	/**
	 * This method loads an ontology file and stores it to {@link #setLastLoadedOntology(MultiEntityBayesianNetwork)}.
	 * All other methods in this class will then potentially reference the loaded MEBN instance 
	 * (i.e. the object representing a PR-OWL 2 ontology -- which can also represent an OWL 2 ontology).
	 * @see unbbayes.prs.mebn.kb.extension.ontology.protege.OWL2KnowledgeBase#loadModule(java.io.File, boolean)
	 * @see #getLastLoadedOntology()
	 * @see #setLastLoadedOntology(MultiEntityBayesianNetwork)
	 */
	public void loadModule(File file, boolean findingModule) throws UBIOException {
		// a load that the user asks for reads the facts again, or what was removed since the last one stays away (#4947)
		setIsToResetCache(true);
		resetCache();
		if (file == null) {
			super.loadModule(file, findingModule);
			return;
		}
		if (!file.exists() || !file.isFile()) {
			throw new UBIOException(file.getName() + " either does not exist or it is not a valid file.");
		}
		// extract the IO class to be used to load the file
		OWLAPICompatiblePROWL2IO io = getPROWLIO();
		if (io == null) {
			throw new NullPointerException("No I/O object was specified. File = " + file.getName());
		} else if (file.getName().lastIndexOf('.') >= 0 && file.getName().length() > 1) {
			// extract the file extension
			String fileExtension = file.getName().substring(file.getName().lastIndexOf('.')+1, file.getName().length());
			if (fileExtension.isEmpty()) {
				throw new IllegalArgumentException(file.getName() + " is not a valid file name.");
			}
			// check if this I/O class can handle this file extension.
			boolean found = false;
			for (String extension : io.getSupportedFileExtensions(true)) {
				if (fileExtension.equalsIgnoreCase(extension)) {
					found = true;
					break;
				}
			}
			if (!found) {
				throw new IllegalArgumentException(file.getName() + " cannot be handled by the I/O class " + io.getClass().getName() );
			}
		}
		
		
		// load the ontology as a MEBN project (it may not be actually a correct/complete MEBN theory, but we consider a PR-OWL 2 project as an instance of MultiEntityBayesianNetwork class);
		try {
			
			
			// check if we are loading same ontology. If so, reuse reasoner and all other references
			MultiEntityBayesianNetwork findingMEBN = getLastLoadedOntology();
			// but not once facts were taken out of the one in memory, which the user now asks to read again. The mappers of a folder
			// may also name any of two files with one IRI, so the ontology in memory has to come from this file (#4947).
			OWLOntology inMemory = getDefaultOWLReasoner().getRootOntology();
			if (!isSameReference(findingMEBN, file) || observations.hasTakenOut()
					|| !IRI.create(file).equals(inMemory.getOWLOntologyManager().getOntologyDocumentIRI(inMemory))) {
				findingMEBN = io.loadMebn(file);
				observations.readAnew(); // what the file states of a removed observation has to come out again
			}
			
			// other methods in this class will start referencing the new MEBN object instead of the MTheory currently being edited
			this.setLastLoadedOntology(findingMEBN);
			
			// make sure the finding ontology (the one we just loaded) imports the current MTheory (the ontology being edited by the user now);
//			
//			// this is where we will look for imports
//			OWLOntology findingOntology = ((IOWLAPIStorageImplementorDecorator)findingMEBN.getStorageImplementor()).getAdaptee();
//			
//			// this is the ontology we will be looking for
//			OWLOntology baseOntology = getDefaultOWLReasoner().getRootOntology();
//			
//			// search the import closure to see if the finding ontology imports the current base ontology
//			boolean hasImport = false;
//			for (OWLOntology importedOntology : findingOntology.getImportsClosure()) {
//				// compare the IRI to check if they are equal
//				if (importedOntology.getOntologyID().getOntologyIRI().equals(baseOntology.getOntologyID().getOntologyIRI())) {
//					hasImport = true;
//					break;
//				}
//			}
//			if (!hasImport) {
//				// force the finding ontology (the one we just loaded frojm I/O class) to import the base ontology (the one currently edited by the user)
//				OWLImportsDeclaration importDeclaration = findingOntology.getOWLOntologyManager().getOWLDataFactory().getOWLImportsDeclaration(baseOntology.getOntologyID().getOntologyIRI());
//				findingOntology.getOWLOntologyManager().applyChange(new AddImport(findingOntology, importDeclaration));
//			}
			// The above restriction (abox declaring OWL:import to tbox) is relaxed in current version
			
			// load entity instances (from findingMEBN to current MTheory)
			// because caller doesn't seem to be loading them.

			// extract the object entity container of the finding ontology 
			// (the one we just loaded)
			ObjectEntityContainer entityContainerInFinding = findingMEBN.getObjectEntityContainer();

			// extract the object entity container of the MTheory (the one that is being
			// edited by the user now) and iterate on object entities
			ObjectEntityContainer entityContainerInTBOX = getDefaultMEBN().getObjectEntityContainer();

			final OWLReasoner findingReasoner = ((IOWLAPIStorageImplementorDecorator) findingMEBN
					.getStorageImplementor()).getOWLReasoner();

			// iterate on all entities and then on their instances
			for (ObjectEntity entityInFinding : entityContainerInFinding.getListEntity()) {

				// look for object entity with same name in tbox
				ObjectEntity entityInTBOX = entityContainerInTBOX.getObjectEntityByName(entityInFinding.getName());
				
				if (entityInTBOX == null && supportsRDFType()) {
					// Did not find equivalent class, but since supportsRDFType == true,
					// types should be dynamically resolved as individuals (as OWL punning),
					// so dynamically add a new object entity now.

					// Find a candidate for parent entity in TBox
					ObjectEntity parentInTBox = null;
					Collection<ObjectEntity> candidatesInABox = entityContainerInFinding
							.getParentsOfObjectEntity(entityInFinding);

					// Recursively visit ancestors until we find a match.
					// I'm just using a "for" loop with max 32767 loops to avoid infinite loop
					for (int i = 0; ((i < 32767) && parentInTBox == null); i++) {

						// if no candidate was found, then use owl:Thing as default parent
						if (candidatesInABox == null || candidatesInABox.isEmpty()
						// or if the only candidate is the root, then also use owl:Thing as default
								|| (candidatesInABox.size() == 1 && entityContainerInFinding.getRootObjectEntity()
										.equals(candidatesInABox.iterator().next()))) {
							parentInTBox = entityContainerInTBOX.getRootObjectEntity();
						} else {
							// find equivalent parent entity in TBox
							parentInTBox = candidatesInABox.stream()
									// convert to a stream of entities present in the TBox
									.map(entity -> entityContainerInTBOX.getObjectEntityByName(entity.getName()))
									// ignore null entries
									// (getObjectEntityByName returns null if no match was found)
									.filter(Objects::nonNull)
									// any match would work
									.findAny()
									// return null if no match was found at all
									.orElse(null);

							// if no parent was found, go 1 level above in the hierarchy
							if (parentInTBox == null) {
								candidatesInABox = candidatesInABox.stream()
										// convert to a stream of parents of current candidates
										.flatMap(entity -> entityContainerInFinding.getParentsOfObjectEntity(entity)
												.stream())
										// remove null entries (if any)
										.filter(Objects::nonNull)
										// use a set to avoid duplicates
										.collect(Collectors.toSet());
							}
						}
					} // end of for loop to find proper parent for new entity

					// dynamically create the new entity
					try {
						entityInTBOX = entityContainerInTBOX.createObjectEntity(entityInFinding.getName(),
								parentInTBox);
					} catch (TypeException e) {
						Debug.println(getClass(), "Could not dynamically create new object entity '" + entityInFinding
								+ "'. Skipping...");
					}
				}

				if (entityInTBOX == null) {
					// still, could not find nor create equivalent class at all...
					Debug.println(getClass(),
							"Could not find object entity " + entityInFinding + " in TBox. Ignoring...");
					continue;
				}

				// register the individual to the entity in TBox
				for (ObjectEntityInstance instanceInFinding : entityInFinding.getInstanceList()) {
					// avoid duplicates
					ObjectEntityInstance instanceInTBox = entityContainerInTBOX
							.getEntityInstanceByName(instanceInFinding.getName());
					if (instanceInTBox != null) {
						Debug.println(getClass(), "Instance was already inserted for another entity: " + instanceInTBox
								+ ". Avoiding duplicates.");
						// make sure instance can be accessed from entity
						if (entityInTBOX.getInstanceByName(instanceInTBox.getInstanceName()) == null) {
							entityInTBOX.getInstanceList().add(instanceInTBox);
						}
					} else {
						// create a new instance in TBox
						try {
							instanceInTBox = entityInTBOX.addInstance(instanceInFinding.getInstanceName());
							entityContainerInTBOX.addEntityInstance(instanceInTBox);
						} catch (TypeException | EntityInstanceAlreadyExistsException e) {
							Debug.println(getClass(), "Could not add instance" + instanceInFinding, e);
						}
					}
				} // end of loop on instances
			} // end of loop on entities
			
			// update reasoner
//			this.setDefaultOWLReasoner(buildOWLReasoner(ProtegeOWLReasonerInfoAdapter.getInstance(currentReasonerInfo)));
			this.setDefaultOWLReasoner(findingReasoner);
			
			// force this KB to use a class expression parser which is linked to finding ontology
			this.setOwlClassExpressionParserDelegator(ManchesterOWLExpressionParserFacade.getInstance(((IOWLAPIStorageImplementorDecorator)findingMEBN.getStorageImplementor()).getAdaptee()));

			// answers cached for the previous ontology (findings per node, class expressions, individuals
			// per type) are stale now: e.g. a node filled while only the TBox was loaded would keep
			// reporting no findings (issue #586)
			this.resetCache();
			
		} catch (IOException e) {
			throw new UBIOException(e);
		}
		
		
		// resync reasoner if not synchronized already
		// false := do not resync if synchronized already
		this.syncReasoner(getDefaultOWLReasoner(), false);	
		
	}
	
	/**
	 * Empties the caches at each question, whatever happened before: nothing is written for observations that the ontology states
	 * already, so a change since the last question may not show in the ontology, and the question before would answer (#4947).
	 */
	@Override
	public void clearKnowledgeBase() {
		setIsToResetCache(true);
		super.clearKnowledgeBase();
	}

	/**
	 * Determines if the provided file is actually a reference to same MTheory
	 * @param file : this file will be checked agains
	 * @param mebn : MTheory to compare
	 * @return : true if file and mebn are referring to same document
	 */
	protected boolean isSameReference(MultiEntityBayesianNetwork mebn, File file) {
		if (mebn == null ) {
			throw new IllegalArgumentException("Must provide MTheory to compare with file.");
		}
		if (file == null ) {
			throw new IllegalArgumentException("Must provide a file to compare with MTheory.");
		}
		
		// extract the IRI of MTheory
		IRI mebnIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, mebn);
		
		if (isToCheckLocalFile()) {
			// extract the IRI of the file, not the ontology
			IRI fileDocumentIRI = IRI.create(file);
			
			for (OWLOntologyIRIMapper mapper : getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getIRIMappers()) {
				if (mapper == null) {
					// ignore null entries
					continue;
				}
				IRI mebnDocumentIRI = mapper.getDocumentIRI(mebnIRI);
				if (mebnDocumentIRI != null 
						&& mebnDocumentIRI.equals(fileDocumentIRI)) {
					// if they are the same file, then they are the same ontology
					return true;
				}
			}
		} else {
			// extract information about the file
			// TODO find out a way that we don't have to load full resource
			OWLOntology fileOntology = null;
			try {
				OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
				manager.getIRIMappers().add(getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getIRIMappers());
				fileOntology = manager.loadOntologyFromOntologyDocument(file);
			} catch (OWLOntologyCreationException e) {
				throw new RuntimeException("Failed to extract information from file: " + file.getPath(), e);
			}
			// extract the relevant information from ontology id
			IRI fileIRI = fileOntology.getOntologyID().getOntologyIRI().orElse(IRI.create(file));
			IRI fileVersion = fileOntology.getOntologyID().getVersionIRI().orElse(IRI.create(file));
			
			
			// they are same ontology if the IRI are matching
			return mebnIRI.equals(fileIRI) || mebnIRI.equals(fileVersion);
		}
		
		return false;
	}
	/**
	 * Recursively obtains parents of given object entity
	 * @param container
	 * @param entity
	 * @return
	 */
	protected Collection<ObjectEntity> getAncestorObjectEntities(ObjectEntityContainer container, ObjectEntity entity) {
		Collection<ObjectEntity> ret = new HashSet<ObjectEntity>();
		
		for (ObjectEntity parent : container.getParentsOfObjectEntity(entity)) {
			ret.add(parent);
			ret.addAll(getAncestorObjectEntities(container, parent));
		}
		
		return ret;
	}
	/**
	 * @return the prowlIO : this is the I/O class used to load OWL entities.
	 * @see #loadModule(File, boolean).
	 */
	public OWLAPICompatiblePROWL2IO getPROWLIO() {
		return prowlIO;
	}
	
	/**
	 * @param prowlIO :  this is the I/O class used to load OWL entities.
	 * @see #loadModule(File, boolean).
	 */
	public void setPROWLIO(OWLAPICompatiblePROWL2IO io) {
		this.prowlIO = io;
	}
	
	/**
	 * @return the ontology loaded at {@link #loadModule(File, boolean)}.
	 * This is an instance of {@link MultiEntityBayesianNetwork}, but it may not be necessarily a valid/complete MTheory.
	 * A PR-OWL 2 ontology (which is an extension of OWL 2 ontology) is generally represented as an instance of {@link MultiEntityBayesianNetwork} here.
	 * All other methods in this class will potentially reference the content of this object.
	 * This will return {@link #getDefaultMEBN()} if {@link #setLastLoadedOntology(MultiEntityBayesianNetwork)} was never called.
	 */
	public MultiEntityBayesianNetwork getLastLoadedOntology() {
		if (lastLoadedOntologyAsMEBNInstance == null) {
			return getDefaultMEBN();
		}
		return lastLoadedOntologyAsMEBNInstance;
	}
	
	/**
	 * @param lastLoadedOntologyAsMEBNInstance :  the ontology loaded at {@link #loadModule(File, boolean)}.
	 * This is an instance of {@link MultiEntityBayesianNetwork}, but it may not be necessarily a valid/complete MTheory.
	 * A PR-OWL 2 ontology (which is an extension of OWL 2 ontology) is generally represented as an instance of {@link MultiEntityBayesianNetwork} here.
	 * All other methods in this class will potentially reference the content of this object.
	 */
	public void setLastLoadedOntology(MultiEntityBayesianNetwork lastLoadedOntologyAsMEBNInstance) {
		this.lastLoadedOntologyAsMEBNInstance = lastLoadedOntologyAsMEBNInstance;
	}
	
	/**
	 * @return the isToCheckLocalFile : if true, then
	 * {@link #isSameReference(MultiEntityBayesianNetwork, File)} will
	 * check if MTheory and KB are same local files.
	 * If not, then other means such as IRI comparison will
	 * be used.
	 * @see #isSameReference(MultiEntityBayesianNetwork, File)
	 */
	public boolean isToCheckLocalFile() {
		return isToCheckLocalFile;
	}
	
	/**
	 * @param isToCheckLocalFile : if true, then
	 * {@link #isSameReference(MultiEntityBayesianNetwork, File)} will
	 * check if MTheory and KB are same local files.
	 * If not, then other means such as IRI comparison will
	 * be used.
	 */
	public void setToCheckLocalFile(boolean isToCheckLocalFile) {
		this.isToCheckLocalFile = isToCheckLocalFile;
	}
	
	
	
	
}
