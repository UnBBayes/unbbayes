package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashSet;

import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.io.exception.UBIOException;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.prowl2.owlapi.ManchesterOWLExpressionParserFacade;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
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
	public static KnowledgeBase getInstance(MultiEntityBayesianNetwork mebn, IMEBNMediator mediator) {
		return getInstance(null, mebn, mediator);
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
			
			// other methods in this class will start referencing the new MEBN object instead of the MTheory currently being edited
			MultiEntityBayesianNetwork findingMEBN = io.loadMebn(file);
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
			
			
			// load entity instances (from findingMEBN to current MTheory), because caller doesn't seem to be loading them.
			
			// extract the object entity container of the finding ontology (the one we just loaded)
			ObjectEntityContainer entityContainerInFinding = findingMEBN.getObjectEntityContainer();
			
			// extract the object entity container of the MTheory (the one that is being edited by the user now) and iterate on object entities
			ObjectEntityContainer entityContainerInTBOX = getDefaultMEBN().getObjectEntityContainer();
			

			final OWLReasoner findingReasoner = ((IOWLAPIStorageImplementorDecorator)findingMEBN.getStorageImplementor()).getOWLReasoner();
			for (ObjectEntityInstance instanceInFinding : entityContainerInFinding.getListEntityInstances()) {
				// look for object entity with same name in tbox
				ObjectEntity entityInFinding = instanceInFinding.getInstanceOf();
				ObjectEntity respectiveEntityInTBOX = entityContainerInTBOX.getObjectEntityByName(entityInFinding.getName());
				if (respectiveEntityInTBOX == null) {
					// did not find equivalent class
					System.err.println("Could not find object entity of " + instanceInFinding + " in TBox. Ignoring.");
					continue;
				}
				
				Collection<ObjectEntity> compatibleEntitiesInTBox = this.getAncestorObjectEntities(entityContainerInTBOX,respectiveEntityInTBOX);
				compatibleEntitiesInTBox.add(respectiveEntityInTBOX);	// also consider self
				
				// register individuals to all compatible classes in TBox
				for (ObjectEntity entityInTBOX : compatibleEntitiesInTBox) {
					ObjectEntityInstance instanceInTBox = entityContainerInTBOX.getEntityInstanceByName(instanceInFinding.getName());
					if (instanceInTBox != null) {
						Debug.println(getClass(), "Instance was already inserted for another entity: " + instanceInTBox + ". Avoiding duplicates.");
						// make sure instance can be accessed from entity
						entityInTBOX.getInstanceList().add(instanceInTBox);
					} else {
						try {
							instanceInTBox = entityInTBOX.addInstance(instanceInFinding.getInstanceName());
							entityContainerInTBOX.addEntityInstance(instanceInTBox);
						} catch (TypeException | EntityInstanceAlreadyExistsException e) {
							Debug.println(getClass(),"Could not add instance" + instanceInFinding, e);
						}
					}
				}
				
				
			}
			
			
			// init reasoner
//			this.setDefaultOWLReasoner(buildOWLReasoner(ProtegeOWLReasonerInfoAdapter.getInstance(currentReasonerInfo)));
			this.setDefaultOWLReasoner(findingReasoner);
			
			// force this KB to use a class expression parser which is linked to finding ontology
			this.setOwlClassExpressionParserDelegator(ManchesterOWLExpressionParserFacade.getInstance(((IOWLAPIStorageImplementorDecorator)findingMEBN.getStorageImplementor()).getAdaptee()));
			
		} catch (IOException e) {
			throw new UBIOException(e);
		}
		
		
		
		// call superclass.
		super.loadModule(file, findingModule);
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
	
	
	
	
}
