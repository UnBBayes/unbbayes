/**
 * 
 */
package unbbayes.prs.mebn.entity.ontology.owlapi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyID;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.util.OWLEntityRemover;
import org.semanticweb.owlapi.util.OWLEntityRenamer;

import unbbayes.io.mebn.owlapi.IOWLAPIObjectEntityBuilder;
import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.IObjectEntityBuilder;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeDoesNotExistException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.util.Debug;

/**
 * 
 * This is an extension of {@link ObjectEntityContainer} which instantiates and manages
 * {@link OWLAPIObjectEntity} instead of {@link ObjectEntity}.
 * @author Shou Matsumoto
 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO
 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWL2IO
 *
 */
public class OWLAPIObjectEntityContainer extends ObjectEntityContainer {

	private MultiEntityBayesianNetwork mebn;
	
//	private boolean isToCreateOWLEntity = true;
	

	/**
	 * Default constructor initializing fields.
	 *  This is an extension of {@link ObjectEntityContainer} which instantiates and manages
	 *  {@link OWLAPIObjectEntity} instead of {@link ObjectEntity}.
	 * @param _typeConteiner : responsible for instantiating and managing {@link Type}
	 * @param mebn : the instance of {@link MultiEntityBayesianNetwork} related to entities to be managed by {@link OWLAPIObjectEntityContainer}.
	 * Fields like {@link MultiEntityBayesianNetwork#getStorageImplementor()} and {@link MultiEntityBayesianNetwork#getTypeContainer()} will be referenced.
	 * @see ObjectEntityContainer#ObjectEntityContainer(TypeContainer)
	 */
	public OWLAPIObjectEntityContainer(MultiEntityBayesianNetwork mebn) {
		super(mebn.getTypeContainer(),OWLAPIObjectEntityBuilder.getInstance(mebn, true));
		this.setDefaultRootEntityName(OWLAPIObjectEntity.THING);
		this.setMEBN(mebn);
		if (getRootObjectEntity() == null) {
			createRootObjectEntity();
		}
			
	}

	/**
	 * @return the mebn
	 */
	public MultiEntityBayesianNetwork getMEBN() {
		return mebn;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.entity.ObjectEntityContainer#createRootObjectEntity()
	 */
	protected void createRootObjectEntity() {
		if (getMEBN() == null) {
			return;
		}
		super.createRootObjectEntity();
	}

	/**
	 * @param mebn the mebn to set
	 */
	public void setMEBN(MultiEntityBayesianNetwork mebn) {
		if (this.mebn == mebn) {
			return;	// there is no change
		}
		this.mebn = mebn;
		
		// extract the old container, so that we can copy its content to this container
		ObjectEntityContainer oldContainer = mebn.getObjectEntityContainer();
		if (oldContainer == this) {
			return;	// there is no need to change
		}
		
		// reset the content of this container
//		for (ObjectEntity entity : new ArrayList<ObjectEntity>(this.getListEntity())) {	// iterate on cloned list, because original list will be changed
//			this.clearAllInstances(entity);
//			try {
//				this.removeEntity(entity);
//			} catch (Exception e) {
//				e.printStackTrace();
//			}
//		}
		this.getListEntity().clear();
		this.getListEntityInstances().clear();
		
		// fill this_ container with content of old container;
		this.setTypeContainer(oldContainer.getTypeContainer());
		
		try {
			oldContainer.getRootObjectEntity().setName(this.getDefaultRootEntityName());
		} catch (TypeAlreadyExistsException e) {
			Debug.println(getClass(), "Could not rename root entity.", e);
		}
		this.setRootObjectEntity(oldContainer.getRootObjectEntity());
		// make sure MEBN knows the IRI of this root entity is the same of owl:Thing
		IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, this.getRootObjectEntity(), OWLManager.getOWLDataFactory().getOWLThing().getIRI());
		
		// copy the entities
		for (ObjectEntity entity : oldContainer.getListEntity()) {
			List<ObjectEntity> parents = oldContainer.getParentsOfObjectEntity(entity);
			if (parents == null || parents.isEmpty()) {
				// this will also force root node, and those with no parents explicitly specified, to be managed by this container
				this.addEntity(entity, null);
			} else {
				for (ObjectEntity parent : parents) {
					this.addEntity(entity, parent);
				}
			}
		}
		
		
		// copy the instances
//		this.getListEntityInstances().addAll(oldContainer.getListEntityInstances());
		// the above may not work, because there is no guarantee that getListEntityInstances is mutable and will return original instance
		List<ObjectEntityInstance> failedToInclude = new ArrayList<ObjectEntityInstance>();
		for (ObjectEntityInstance instance : oldContainer.getListEntityInstances()) {
			try {
				this.addEntityInstance(instance);
			} catch (EntityInstanceAlreadyExistsException e) {
				Debug.println(getClass(), "Failed to include " + instance, e);
				failedToInclude.add(instance);
			}
		}
		// try to add instances in other way, if the "official" way has failed.
		this.getListEntityInstances().addAll(failedToInclude);
		
		this.setEntityNum(oldContainer.getEntityNum());
		this.refreshTreeModel(); // MEBN's own .ubf format is written from the tree; without it, that save failed (#3564)
		
	}
	
//	/**
//	 * @see unbbayes.prs.mebn.entity.ObjectEntityContainer#createObjectEntity(java.lang.String)
//	 * @return an instance created by {@link #createObjectEntity(String, boolean)}. 
//	 * The boolean argument will be filled with the value returned from {@link #isToCreateOWLEntity()} 
//	 */
//	public ObjectEntity createObjectEntity(String name) throws TypeException {
//		return this.createObjectEntity(name, isToCreateOWLEntity());
//	}

	/** 
	 * This method returns an instance of {@link OWLAPIObjectEntity} instead of {@link ObjectEntity}
	 * @param name : the name of the new object entity to create.
	 * @param isToCreateOWLEntity : if true, an OWL entity will be created in the owl ontology.
	 * @see unbbayes.prs.mebn.entity.ObjectEntityContainer#createObjectEntity(java.lang.String)
	 * @see OWLAPIObjectEntity#OWLAPIObjectEntity(String, MultiEntityBayesianNetwork, boolean)
	 * @deprecated invoke {@link #setToCreateOWLEntity(boolean)} and then use {@link #createObjectEntity(String)}.
	 */
	public ObjectEntity createObjectEntity(String name, boolean isToCreateOWLEntity) throws TypeException {
//		OWLAPIObjectEntity objEntity = new OWLAPIObjectEntity(name, getMEBN(), isToCreateOWLEntity);
//		objEntity.getType().addUserObject(objEntity); 
//		
//		//	the following line is the same of superclass' private method addEntity(objEntity)
//		getListEntity().add(objEntity);
//	
//		plusEntityNum(); 
//		
//		return objEntity; 
		// TODO synchronize (i.e. use synchronized(Object)) this and other methods that either creates entities or sets configurations
		boolean backup = this.isToCreateOWLEntity();
		try {
			this.setToCreateOWLEntity(isToCreateOWLEntity);
			return this.createObjectEntity(name);
		} catch (Throwable t) {
			throw new RuntimeException(t);
		} finally  {
			this.setToCreateOWLEntity(backup);
		}
	}

	/**
	 * @return the isToCreateOWLEntity : if true, then an OWL entity will be created in the owl ontology
	 * when {@link #createObjectEntity(String)} is called.
	 * @see #createObjectEntity(String, boolean)
	 * @see #getOWLAPIObjectEntityBuilder()
	 */
	public boolean isToCreateOWLEntity() {
		return getOWLAPIObjectEntityBuilder().isToCreateOWLEntity();
	}

	/**
	 * @param isToCreateOWLEntity : if true, then an OWL entity will be created in the owl ontology
	 * when {@link #createObjectEntity(String)} is called.
	 * @see #createObjectEntity(String, boolean)
	 */
	public void setToCreateOWLEntity(boolean isToCreateOWLEntity) {
		getOWLAPIObjectEntityBuilder().setToCreateOWLEntity(isToCreateOWLEntity);
	}

	/**
	 * @return {@link #getOWLAPIObjectEntityBuilder()} cast to {@link IOWLAPIObjectEntityBuilder}.
	 */
	public IOWLAPIObjectEntityBuilder getOWLAPIObjectEntityBuilder() {
		
		// check if we can retrieve some builder from getObjectEntityBuilder()
		IObjectEntityBuilder builder = getObjectEntityBuilder();
		// check if builder is compatible. TODO see if there is a better way of doing this check.
		if (builder != null && (builder instanceof IOWLAPIObjectEntityBuilder)) {
			// return the instance itself
			return (IOWLAPIObjectEntityBuilder) builder;
		}
		
		// return an adapted version of getObjectEntityBuilder()
		return new IOWLAPIObjectEntityBuilder() {
			public ObjectEntity getObjectEntity(String name) { return getObjectEntityBuilder().getObjectEntity(name); }
			public boolean isToCreateOWLEntity() { return false; }
			public void setToCreateOWLEntity(boolean isToCreateOWLEntity) {
				if (isToCreateOWLEntity) {
					// do not allow this to be true
					throw new UnsupportedOperationException(); 
				}
			}
		};
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.entity.ObjectEntityContainer#addEntity(unbbayes.prs.mebn.entity.ObjectEntity, unbbayes.prs.mebn.entity.ObjectEntity)
	 */
	protected void addEntity(ObjectEntity entity, ObjectEntity parentObjectEntity) {
		super.addEntity(entity, parentObjectEntity);
		
		
//		if (parentObjectEntity == null) {
//			if (entity.equals(getRootObjectEntity())) {
//				// this is the 1st time we are adding a new entity (the root) to mebn
//				return;
//			}
//			parentObjectEntity = getRootObjectEntity();
//		}
//		
//		// update the type of root object entity, so that subtypes are considered
//		Type supertype = parentObjectEntity.getType();
//		Debug.println(getClass(), "Adding " + entity.getType() + " to list of types compatible with " + supertype);
//		if (supertype instanceof EquivalentTypeWrapper) {
//			// just consider child entity to have a "compatible" type (regarding Object#equals())
//			((EquivalentTypeWrapper) supertype).addEquivalentType(entity.getType());
//		} else {
//			// substitute type with a wrapper that can let Object#equals() to return true for all "compatible" types
//			Debug.println(getClass(), "Attempting to substitute old type " + supertype);
//			try {
//				getTypeContainer().removeType(supertype);
//			} catch (TypeDoesNotExistException e1) {
//				e1.printStackTrace();
//			}
//			try {
//				EquivalentTypeWrapper wrapper = new EquivalentTypeWrapper(supertype, getTypeContainer(), null);
//				wrapper.addEquivalentType(supertype);
//				getTypeContainer().getListOfTypes().add(wrapper);
//			} catch (TypeAlreadyExistsException e) {
//				throw new RuntimeException(e);
//			}
//		}
		
		// we may need to handle hierarchy in OWL
		if (parentObjectEntity == null
				|| getRootObjectEntity().equals(parentObjectEntity)) {
			return;	// no need to handle hierarchy in OWL if parent was not specified or parent is default (root is the default)
		}
		
		// extract owl ontology where superclass/subclass assertions will be included
		OWLOntology ontology = getOWLOntology();
		if (ontology == null) {
			throw new IllegalArgumentException("Could not extract OWL ontology from MEBN instance: " + getMEBN());
		}
		
		// TODO migrate the following to ObjectEntity or OWLAPIObjectEntity
		
		// extract the OWL class of entity, but in order to do so, extract the IRI first
		IRI entityIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(getMEBN(), entity);
		if (entityIRI == null) {	// generate IRI if it was not mapped in mebn
			entityIRI = newClassIRI(ontology, entity.getName());
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(getMEBN(), entity, entityIRI);
		}
		OWLClassExpression entityClass = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(entityIRI);
		
		// extract the OWL class of entity
		IRI parentIRI = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(getMEBN(), parentObjectEntity);
		if (parentIRI == null) {	// generate IRI if it was not mapped in mebn
			parentIRI = newClassIRI(ontology, parentObjectEntity.getName());
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(getMEBN(), parentObjectEntity, parentIRI);
		}
		OWLClassExpression parentClass = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(parentIRI);
		
		
		if (!isToCreateOWLEntity()) {
			return;
		}
		
		
		// include "subclassof" assertion
		ontology.getOWLOntologyManager().addAxiom(	// add axiom and commit
				ontology, 	// ontology where axiom will be added
				ontology.getOWLOntologyManager().getOWLDataFactory().getOWLSubClassOfAxiom(	
						entityClass, 	
						parentClass		
				)
		);
	}
	
	/** @return the address of the class that a save writes for an entity of this name; the writer and this container must agree (#3598) */
	private static IRI newClassIRI(OWLOntology ontology, String name) {
		return ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(name, OWLAPIObjectEntity.DEFAULT_MODEL_USER_DELEGATOR.getOntologyPrefixManager(ontology)).getIRI();
	}

	/** @return the address of the entity's class: the one it was read from or, for a new entity, the one a save gives it */
	private IRI getClassIRI(ObjectEntity entity, OWLOntology ontology) {
		IRI known = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(getMEBN(), entity);
		return known != null ? known : newClassIRI(ontology, entity.getName());
	}

	/**
	 * Puts the two classes of each entity together again, in a file that an older version saved (#3598). In the PR-OWL 2
	 * plug-in, this container left the file's name out of a new class's address, and the writer did not. So the file has
	 * <code>file:/folder/#Truck</code> with the parents, and <code>file:/folder/model.owl#Truck</code> with everything else.
	 * <br/>
	 * Call it before a reasoner starts. A class at the old address that has no second class is left as it is.
	 *
	 * @param ontology the ontology that was just read; the ones it imports aren't changed
	 */
	public static void joinDividedClasses(OWLOntology ontology) {
		OWLOntologyID id = ontology == null ? null : ontology.getOntologyID();
		if (id == null || id.getOntologyIRI() == null) {
			return;
		}
		String oldStart = id.getOntologyIRI().getStart() + "#";
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLEntityRenamer renamer = new OWLEntityRenamer(manager, Collections.singleton(ontology));
		for (OWLClass divided : new ArrayList<OWLClass>(ontology.getClassesInSignature())) {
			String address = divided.getIRI().toString();
			if (!address.startsWith(oldStart) || address.length() == oldStart.length()) {
				continue;
			}
			IRI right = newClassIRI(ontology, address.substring(oldStart.length()));
			if (!right.equals(divided.getIRI()) && ontology.containsClassInSignature(right)) {
				manager.applyChanges(renamer.changeIRI(divided.getIRI(), right));
			}
		}
	}

	/**
	 * Also renames the entity's class. {@link OWLAPIObjectEntity#setName(String)} does it only for an entity that was made after
	 * the model had an ontology: without this, the old name was back after a save (#3598).
	 */
	@Override
	public void renameEntity(ObjectEntity entity, String name) throws TypeAlreadyExistsException {
		OWLOntology ontology = getOWLOntology();
		String oldName = entity.getName();
		IRI oldIRI = getClassIRI(entity, ontology);
		super.renameEntity(entity, name);
		if (entity.equals(getRootObjectEntity()) || oldName.equals(entity.getName())
				|| !ontology.containsClassInSignature(oldIRI)) {
			return;	// owl:Thing, the same name, or a class that is only in an imported ontology or was renamed already
		}
		IRI newIRI = newClassIRI(ontology, entity.getName());
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		manager.applyChanges(new OWLEntityRenamer(manager, Collections.singleton(ontology)).changeIRI(oldIRI, newIRI));
		IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(getMEBN(), entity, newIRI);
	}

	/**
	 * Also removes the classes of the entity and of those below it. {@link OWLAPIObjectEntity#delete()} does it only for an entity
	 * that was made after the model had an ontology: without this, the others were back after a save (#3598).
	 */
	@Override
	public void removeEntity(ObjectEntity entity) throws TypeDoesNotExistException, Exception {
		OWLOntology ontology = getOWLOntology();
		Map<ObjectEntity, IRI> removed = new LinkedHashMap<ObjectEntity, IRI>();
		for (ObjectEntity one : getDescendantsAndSelf(entity)) {
			if (!one.equals(getRootObjectEntity())) {
				removed.put(one, getClassIRI(one, ontology));
			}
		}
		super.removeEntity(entity);
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLEntityRemover remover = new OWLEntityRemover(manager, Collections.singleton(ontology));
		for (Map.Entry<ObjectEntity, IRI> one : removed.entrySet()) {
			if (ontology.containsClassInSignature(one.getValue())) {	// not the classes of imported ontologies
				remover.visit(manager.getOWLDataFactory().getOWLClass(one.getValue()));
			}
			IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(getMEBN(), one.getKey(), null);
		}
		manager.applyChanges(remover.getChanges());
	}

	/**
	 * @return the owlOntology : an ontology will be extracted from {@link IOWLAPIStorageImplementorDecorator#getAdaptee()}
	 * at {@link MultiEntityBayesianNetwork#getStorageImplementor()}.
	 * @see #getMEBN();
	 */
	private OWLOntology getOWLOntology() {
		MultiEntityBayesianNetwork mebn = getMEBN();
		if (mebn == null) {
			return null;
		}
		OWLOntology ontology = null;
		// extract storage implementor of MEBN 
		// (a reference to an object that loaded/saved the mebn last time - such object is likely to contain a reference to owl owlOntology)
		if (mebn.getStorageImplementor() != null  && mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
			ontology = ((IOWLAPIStorageImplementorDecorator)mebn.getStorageImplementor()).getAdaptee();
		}  else {
			System.err.println("Unable to extract OWL ontology from MEBN " + mebn);
			System.err.println("Creating new ontology...");
			OWLOntologyManager m = OWLManager.createOWLOntologyManager();
			try {
				ontology = m.createOntology();
			} catch (OWLOntologyCreationException e) {
				throw new RuntimeException(e);
			}
		}
		return ontology;
	}

}
