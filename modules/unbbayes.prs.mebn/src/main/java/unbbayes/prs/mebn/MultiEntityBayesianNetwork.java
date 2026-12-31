package unbbayes.prs.mebn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;

import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.entity.BooleanStatesEntityContainer;
import unbbayes.prs.mebn.entity.CategoricalStatesEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.util.ApplicationPropertyHolder;
import unbbayes.util.Debug;
import unbbayes.util.IBridgeImplementor;

/**
 * This class represents a MultiEntityBayesianNetwork
 * and here it is going to have the same semantics as a
 * MTheory.
 */

public class MultiEntityBayesianNetwork extends Network {

	/* contains all Domain MFrags and Input MFrags: each MFrag in this list
	 * or is in the domainMFragList or in the findingMFragList */ 
	private List<MFrag> mFragList; 
	
	private List<MFrag> domainMFragList;
	
	//TODO find another way to save built-in RVs, since they are related to software, not each MTheory.
	private List<BuiltInRV> builtInRVList; 
	
	/* aponta para a MFrag atualmente sendo trabalhada/visualisada/criada */
	private MFrag currentMFrag;
	
	/* Entidades */
	TypeContainer typeContainer; 
	private ObjectEntityContainer objectEntityContainer; 
	
	BooleanStatesEntityContainer booleanStatesEntityContainer; 
	CategoricalStatesEntityContainer categoricalStatesEntityContainer; 
	
	private String description; 
	
	/* 
	 * Counters for indicate what is the automatic number for the next name
	 * generated.
	 *  
	 **/
	
	private int domainMFragNum = 1; 
	private int generativeInputNodeNum = 1; 
	private int domainResidentNodeNum = 1; 	
	private int contextNodeNum = 1; 
    private int entityNum = 1; 
	
    /** The property with a {@link Supplier} of what the format of this model's file adds to it: see {@link #getFormatContent()}. */
    public static final String FORMAT_CONTENT_PROPERTY = MultiEntityBayesianNetwork.class.getName() + ".formatContent";

    // Bridge pattern: separates this mebn representation and how mebn should be saved
    IBridgeImplementor storageImplementor = null;
    
    private boolean useStorageImplementor = true;
    
    //Controller of the names of the objects in this MTheory for avoid duplicated names. 
    private Set<String> namesUsed; 

	// whether to automatically add prefixes to names of resident node in case of
	// name conflicts.
//    private boolean isToAutoPrefix = true;

    /** This is lazily instantiated at {@link #getGeneratedSSBNs()} */
	private Set<SSBN> generatedSSBNs = null;

	/** What the model held when it was opened, created or last saved; null while nobody asked to know its changes. */
	private transient MTheoryContent savedContent;

	private transient Consumer<String> saveNotices;

	private transient List<String> openingNotices;

	/** What the user removed (#4947). Transient, so that the Undo of a step doesn't bring back an older record. */
	transient RemovedObservations removedObservations;

    /**
	 * Contructs a new MEBN with empty mFrag's lists.
	 * @param name The name of the MEBN.
	 */
	public MultiEntityBayesianNetwork(String name) {
		super(name);
		mFragList = new ArrayList<MFrag>();
		domainMFragList = new ArrayList<MFrag>(); 
		builtInRVList = new ArrayList<BuiltInRV>(); 
		
		typeContainer = new TypeContainer(); 
		objectEntityContainer = new ObjectEntityContainer(typeContainer); 
		booleanStatesEntityContainer = new BooleanStatesEntityContainer(); 
		categoricalStatesEntityContainer = new CategoricalStatesEntityContainer(); 
		namesUsed = new TreeSet<String>();
		try {
			this.setUseStorageImplementor(Boolean.valueOf(
					// TODO stop using UnBBayes' global application.properties and start using plugin-specific config
					ApplicationPropertyHolder.getProperty().get(
							this.getClass().getCanonicalName()+".useStorageImplementor").toString()));
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to load storage implementor configuration from application.properties. Using default.");
		}
	}
	
	/*------------------------ Unsaved changes ------------------------------*/

	/**
	 * Takes the model as it is now as the one without unsaved changes, unless that is known already. An editor calls it when it
	 * opens a model. A second editor of the same model changes nothing here, so changes stay unsaved when a model moves
	 * from one window to another (#3068).
	 */
	public void startTrackingChanges() {
		if (savedContent == null) {
			savedContent = contentNow();
			if (savedContent.equals(MTheoryContent.unknown())) {
				// nothing could tell a later change, so it counts as changed until it is saved (#3314)
				savedContent = MTheoryContent.neverSaved();
			}
		}
	}

	/**
	 * Call after the model was written to a file, if that worked. The file formats do it in
	 * {@link unbbayes.io.BaseIO#save(java.io.File, unbbayes.prs.Graph)}.
	 * <p>
	 * An .owl file doesn't keep where the nodes are drawn, and it still counts as saved: the main window can't say why it would
	 * ask again.
	 */
	public void markSaved() {
		savedContent = contentNow();
	}

	/**
	 * Sets who hears what the user should check after this model was saved, such as steps that had no order (#3550). A window shows
	 * it. Without a call to this method it goes to the error stream.
	 *
	 * @param saveNotices gets a text in the user's language; null for the error stream
	 */
	public void setSaveNotices(Consumer<String> saveNotices) {
		this.saveNotices = saveNotices;
	}

	/** For the file formats: passes on what the user should check in the file that was just written. */
	public void giveSaveNotice(String text) {
		if (saveNotices == null) {
			System.err.println(text);
		} else {
			saveNotices.accept(text);
		}
	}

	/** For the file formats: keeps what the user should know about the file this model was opened from. It goes to the error stream too. */
	public void addOpeningNotice(String text) {
		if (openingNotices == null) {
			openingNotices = new ArrayList<String>();
		}
		openingNotices.add(text);
		System.err.println(text);
	}

	/**
	 * What was missing in the file this model was opened from, such as steps without a place in the order (#3584). A window shows it.
	 *
	 * @return texts in the user's language; empty for a complete file
	 */
	public List<String> getOpeningNotices() {
		return openingNotices == null ? Collections.<String>emptyList() : Collections.unmodifiableList(openingNotices);
	}

	/**
	 * Whether closing would lose something the user changed: it compares what the files keep of the model with how it was when it
	 * was opened, created or last saved. Findings, the knowledge base and generated networks don't count, because those files
	 * don't have them.
	 *
	 * @return true if there are unsaved changes; false if there are none or nobody called {@link #startTrackingChanges()}
	 */
	public boolean hasUnsavedChanges() {
		return savedContent != null && !contentNow().equals(savedContent);
	}

	/**
	 * What the model holds only because of its file format, such as the OWL properties of PR-OWL 2, for
	 * {@link #hasUnsavedChanges()}. A format with a kind of model of its own overrides this. For a model of another kind that is
	 * saved in the format, such as a new one, the format adds a {@link Supplier} as {@link #FORMAT_CONTENT_PROPERTY}.
	 *
	 * @return a value that later changes of the model don't change, and with equals by content; null if there is nothing
	 */
	protected Object getFormatContent() {
		Object content = getProperty(FORMAT_CONTENT_PROPERTY);
		return content instanceof Supplier ? ((Supplier<?>) content).get() : null;
	}

	/** @return what the model holds; a model that can't be read counts as changed, so that nothing is lost silently */
	private MTheoryContent contentNow() {
		try {
			return MTheoryContent.of(this);
		} catch (RuntimeException e) {
			Debug.println(getClass(), "Could not read the model to tell its changes", e);
			return MTheoryContent.unknown();
		}
	}

	/*------------------------ Names of objects in this MTheory ------------*/
	public Set<String> getNamesUsed(){
		return namesUsed; 
	}
	
	public void initListNamesUsedWithReservatedNames(){
		
		if(namesUsed==null){
			namesUsed =new TreeSet<String>();
		}
		
		namesUsed.add("true"); 
		namesUsed.add("false"); 
		namesUsed.add("absurd"); 
		
		for(String typesNames : typeContainer.getTypesNames()){
			namesUsed.add(typesNames); 
		}
		
		//TODO complete this with the classes of the Pr-OWL...
		
	}
	
	/*--------------------------- MFrags ---------------------*/
	
	/**
	 * Method responsible for adding a new Domain MFrag .
	 * @param domainMFrag The new DomainMFrag to be added.
	 */
	public void addDomainMFrag(MFrag domainMFrag) {
		mFragList.add(domainMFrag);
		domainMFragList.add(domainMFrag); 
		currentMFrag = domainMFrag; 
		
		domainMFragNum++; 
	}
	
	/**
	 * Method responsible for removing the given Domain MFrag.
	 * Set the current MFrag to null. 
	 * @param mFrag The DomainMFrag to be removed.
	 */
	public void removeDomainMFrag(MFrag domainMFrag) {
		domainMFrag.delete();
		mFragList.remove(domainMFrag);
		domainMFragList.remove(domainMFrag); 
		currentMFrag = null; 
	}
	
	/**
	 * Return a MFrag with the name if it exists or null otherwise. 
	 */
	public MFrag getMFragByName(String name){
		
		for(MFrag test: domainMFragList){
			if (test.getName().equals(name)){
				return test; 
			}
		}
		
		return null; 
	}
	
	/**
	 * Get the MFrag list of this MEBN.
	 * @return The MFrag list of this MEBN.
	 */
	public List<MFrag> getMFragList() {
		return mFragList;
	}
	
	/**
	 * Get the Domain MFrag list of this MEBN.
	 * @return The MFrag list of this MEBN.
	 */
	public List<MFrag> getDomainMFragList() {
		return domainMFragList;
	}
	
	/**
	 * Get total number of MFrags.
	 * @return The total number of MFrags.
	 */
	public int getMFragCount() {
		return mFragList.size();
	}
	
	/**
	 * Gets the current MFrag. In other words, 
	 * the MFrag being edited at the present moment.
	 * @return The current MFrag.
	 */
	public MFrag getCurrentMFrag() {
		return currentMFrag;
	}
	
	/**
	 * Sets the current MFrag. In other words, 
	 * the MFrag being edited at the present moment.
	 * @param currentMFrag The current MFrag.
	 */
	public void setCurrentMFrag(MFrag currentMFrag) {
		this.currentMFrag = currentMFrag; 
	}	
	
	
	
	/*--------------------------- BuiltInRV ---------------------*/
		
	/**
	 * Get the BuiltIn randon variables list of this MEBN.
	 * @return The built in list of this MEBN.
	 */
	public List<BuiltInRV> getBuiltInRVList() {
		return builtInRVList;
	}
	
	/**
	 * Add a built-in rv to mebn
	 */
	//TODO substituir por um m�todo que crie as built in rvs as quais h� suporte... 
	public void addBuiltInRVList(BuiltInRV builtInRV){
		builtInRVList.add(builtInRV); 
	}
	

	/*--------------------------- Nodes ---------------------*/
		
	/**
	 * Returns the NodeList of the current MFrag
	 */	
	public ArrayList<Node> getNodeList(){
		if (currentMFrag != null){
		    return this.currentMFrag.getNodeList();
		}
		else{
			return null; 
		}
	}
	
	/**
	 * Return the number for put in the name of the next MFrag build.
	 */
	
	public int getDomainMFragNum(){
		return domainMFragNum; 
	}

	public int getContextNodeNum() {
		return contextNodeNum;
	}

	public void setContextNodeNum(int contextNodeNum) {
		this.contextNodeNum = contextNodeNum;
	}
	
	public void plusContextNodeNul(){
		contextNodeNum++; 
	}

	public int getDomainResidentNodeNum() {
		return domainResidentNodeNum;
	}
	

	public void setDomainResidentNodeNum(int domainResidentNodeNum) {
		this.domainResidentNodeNum = domainResidentNodeNum;
	}
	
	public void plusDomainResidentNodeNum() {
		domainResidentNodeNum++;
	}
	

	public int getGenerativeInputNodeNum() {
		return generativeInputNodeNum;
	}

	public void setGenerativeInputNodeNum(int generativeInputNodeNum) {
		this.generativeInputNodeNum = generativeInputNodeNum;
	}	
	
	public void plusGenerativeInputNodeNum() {
		generativeInputNodeNum++;
	}		
	
	public int getEntityNum() {
		return entityNum;
	}

	public void setEntityNum(int entityNum) {
		this.entityNum = entityNum;
	}
	
	public void plusEntityNul(){
		entityNum++; 
	}

	public void setDomainMFragNum(int domainMFragNum) {
		this.domainMFragNum = domainMFragNum;
	}
	 
	public String toString(){
		return name;
	}

	public BooleanStatesEntityContainer getBooleanStatesEntityContainer() {
		return booleanStatesEntityContainer;
	}

	public CategoricalStatesEntityContainer getCategoricalStatesEntityContainer() {
		return categoricalStatesEntityContainer;
	}

	/**
	 * @return an object that controls how instances of {@link ObjectEntity} are created and managed.
	 */
	public ObjectEntityContainer getObjectEntityContainer() {
		return objectEntityContainer;
	}
	
	/**
	 * @param container : this object controls how instances of {@link ObjectEntity} are created and managed.
	 */
	public void setObjectEntityContainer(ObjectEntityContainer container) {
		this.objectEntityContainer = container;
	}

	public TypeContainer getTypeContainer() {
		return typeContainer;
	}
	
	
	
	
	/*--------------------- Searchs using the unique names -------------------*/
	
	
	/**
	 * Searches for a domain mfrag containing a resident node with a name passed by its argument.
	 * @param nodeName: a name for a resident node to look for
	 * @return if found, a DomainMFrag. If not found, null.
	 */
	public MFrag getDomainMFragByNodeName(String nodeName) {
		for (MFrag mfrag : this.domainMFragList) {
			if (mfrag.getDomainResidentNodeByName(nodeName) != null) {
				return mfrag;
			}
		}
		return null;
	}
	
	/**
	 * searches for a MFrag containing a node
	 * @param node: the node to search for
	 * @return a MFrag containing the required node
	 */
	public MFrag getMFragByNode(MultiEntityNode node) {
		for (MFrag element : this.mFragList) {
			if (element.containsNode(node)) {
				return element;
			}
		}
		return null;
	}
	
	/**
	 * Search the context node with the name. 
	 * @param name Name of context node
	 * @return the context node if it exists and null otherside. 
	 */
	public ContextNode getContextNode(String name){
		for(MFrag mfrag: domainMFragList){
			for(ContextNode node: mfrag.getContextNodeList()){
				if(node.getName().equals(name)){
					return node; 
				}
			}
		}
		return null; 
	}

	/**
	 * Search the DomainResidentNode node with the name. 
	 * @param name Name of DomainResidentNode 
	 * @return the DomainResidentNode  if it exists and null otherside. 
	 */
	public ResidentNode getDomainResidentNode(String name){
		for(MFrag mfrag: domainMFragList){
			for(ResidentNode node: mfrag.getResidentNodeList()){
				if(node.getName().equalsIgnoreCase(name)){
					return node; 
				}
			}
		}
		return null; 
	}
	
	/**
	 * Obtains every resident nodes declared in a MTheory
	 * @return list containing resident nodes.
	 */
	public List<ResidentNode> getDomainResidentNodes() {
		List<ResidentNode> nodes = new ArrayList<ResidentNode>();
		for (MFrag mfrag : this.domainMFragList) {
			 nodes.addAll(mfrag.getResidentNodeList());
		}
		return nodes;
	}
	
	/**
	 * Search the GenerativeInputNode  with the name. 
	 * @param name Name of GenerativeInputNode
	 * @return the GenerativeInputNode if it exists and null otherwise. 
	 */
	public InputNode getInputNode(String name){
		for(MFrag mfrag: domainMFragList){
			for(InputNode node: mfrag.getInputNodeList()){
				if(node.getName().equals(name)){
					return node; 
				}
			}
		}
		return null; 
	}	
	
	
	/*	This method should never be used by this project
	public MFrag getMFragByNodeName(String nodeName) {
		for (MFrag element : this.mFragList) {
			if (element.containsNode(nodeName) != null) {
				return element;
			}
		}
		return null;
	}
	*/
	
	/* This method should never be used by this project
	public DomainMFrag getDomainMFragByNode(MultiEntityNode node) {
		MFrag ret = this.getMFragByNode(node);
		if (ret instanceof DomainMFrag) {
			return (DomainMFrag) ret;
		}
		return null;
	}
	*/
	
	/* This method should never be used by this project
	public MFrag getDomainMFragByNodeName(String nodeName) {
		MFrag ret = this.getMFragByNodeName(nodeName);
		if (ret instanceof DomainMFrag) {
			return (DomainMFrag) ret;
		}
		return null;
	}
	*/
	
	
	/**
	 * If any MFrag has been set to use default CPT, this method would be
	 * usefull to clear it all (set isUsingDefaultCPT flag to false)
	 */
	public void clearMFragsIsUsingDefaultCPTFlag() {
		for (MFrag mfrag : this.getDomainMFragList()) {
			mfrag.setAsUsingDefaultCPT(false);
		}
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	/**
	 * Obtains a class which should be responsible for saving the MTheory by calling execute().
	 * It might be useful if you are implementing a "save current" feature.
	 * @return the storageImplementor. If {@link #isUseStorageImplementor()} == false, return null.
	 * @see #isUseStorageImplementor()
	 */
	public IBridgeImplementor getStorageImplementor() {
		if (!this.isUseStorageImplementor()) {
			return null;
		}
		return storageImplementor;
	}

	/**
	 * Sets a class which should be responsible for saving the MTheory by calling execute().
	 * It might be useful if you are implementing a "save current" feature.
	 * If {@link #isUseStorageImplementor()} != true, this method does nothing.
	 * @param storageImplementor the storageImplementor to set
	 * @see #isUseStorageImplementor()
	 */
	public void setStorageImplementor(IBridgeImplementor storageImplementor) {
		if (!this.isUseStorageImplementor()) {
			return;
		}
		this.storageImplementor = storageImplementor;
	}

	/**
	 * @return the useStorageImplementor
	 */
	public boolean isUseStorageImplementor() {
		return useStorageImplementor;
	}

	/**
	 * @param useStorageImplementor the useStorageImplementor to set
	 */
	public void setUseStorageImplementor(boolean useStorageImplementor) {
		this.useStorageImplementor = useStorageImplementor;
	}


	/** 
	 * This method overwrites {@link unbbayes.prs.Network#addNode(Node)} just in order
	 * to be able to add nodes with duplicate names.
	 * TODO check whether we shall really allow nodes to have duplicate names in MEBN.
	 * @see unbbayes.prs.Network#addNode(unbbayes.prs.Node)
	 */
	public void addNode(Node node) {
		// TODO check if this is really the proper way to overwrite this method, especially because #getNodes() is not returning the content of nodeList anymore...
		if (node.getName() == null || node.getName().trim().isEmpty() || !nodeIndexes.containsKey(node.getName())) { 
			// Note: if node.getName() == null || node.getName().trim().isEmpty(), the superclass will supposedly throw the correct exception, with multi-language support for error messages
			super.addNode(node);
		} else {
			// just add it without updating the index of names
			nodeList.add(node);
			// do not forget to add listener to be called when name is changed.
			// TODO check if this listener is useful in MEBN or not
			node.addNodeNameChangedListener(nodeNameChangedListener);
		}
	}

	/**
	 * This method overwrites {@link unbbayes.prs.Network#removeNode(Node)} just in order
	 * to be able to remove nodes from a network when there are duplicate names.
	 * TODO check whether we shall really allow nodes to have duplicate names in MEBN.
	 * @see unbbayes.prs.Network#removeNode(unbbayes.prs.Node)
	 */
	public void removeNode(Node element) {
		if (element.getName() != null) {
			int index = this.getNodeIndex(element.getName());
			if (index >= 0) {
				super.removeNode(element);
				return;
			}
		}
		// at this point, node is not indexed, or its name is null (which is also not indexed). No need to update index then.
		nodeList.remove(element);
	    
		// TODO check if we need to remove edge containing node, if there is
	    
	}

	/**
	 * Takes this very object out, also when another node has its name. {@link #removeNode(Node)} goes by the name, and could
	 * take the other one.
	 * @see MFrag#takeOut(Node)
	 */
	void takeOut(Node node) {
		if (nodeList.removeIf(one -> one == node)) {
			node.removeNodeNameChangedListener(nodeNameChangedListener);
			nodeIndexes.clear();
			for (int i = 0; i < nodeList.size(); i++) {
				nodeIndexes.putIfAbsent(nodeList.get(i).getName(), i); // the first of two with one name is the one that counts
			}
		}
	}

	/**
	 * Adds a reference from self to {@link SSBN}
	 * 
	 * @param ssbn : the {@link SSBN} to refer to.
	 * 
	 * @see SSBN#SSBN_NETWORK_PROPERTY_KEY
	 * @see SSBN#getNetwork()
	 * @see SSBN#setNetwork(Network)
	 * @see #getGeneratedSSBNs()
	 */
	public void addGeneratedSSBN(SSBN ssbn) {
		getGeneratedSSBNs().add(ssbn);
	}

	/**
	 * Retrieves the {@link SSBN} generated from this MTheory.
	 * 
	 * @return {@link Map} whose key is a {@link String} (i.e., the ID of the
	 *         {@link SSBN}) and the value is an {@link SSBN} object.
	 * @see #addGeneratedSSBN(SSBN)
	 * @see #removeGeneratedSSBN(SSBN)
	 * @see #clearGeneratedSSBN()
	 */
	public synchronized Collection<SSBN> getGeneratedSSBNs() {
		if (generatedSSBNs == null) {
			generatedSSBNs = new HashSet<>();
		}
		return generatedSSBNs;
	}

	/**
	 * Removes the reference to {@link SSBN} generated with
	 * {@link #addGeneratedSSBN(SSBN)}.
	 * 
	 * @param ssbn : the {@link SSBN} to remove.
	 * @return true if there were changes. False otherwise.
	 * @see #getGeneratedSSBNs()
	 * @see #addGeneratedSSBN(SSBN)
	 * @see #clearGeneratedSSBN()
	 */
	public boolean removeGeneratedSSBN(SSBN ssbn) {
		return getGeneratedSSBNs().remove(ssbn);
	}

	/**
	 * Clears all references from this MTheory to the generated {@link SSBN}
	 * objects.
	 * 
	 * @see #getGeneratedSSBNs()
	 * @see #addGeneratedSSBN(SSBN)
	 * @see #removeGeneratedSSBN(SSBN)
	 */
	public void clearGeneratedSSBN() {
		getGeneratedSSBNs().clear();
	}

	/**
	 * @param generatedSSBNs : a set of SSBNs generated from this MTheory.
	 * @see #addGeneratedSSBN(SSBN)
	 * @see #getGeneratedSSBNs()
	 * @see #removeGeneratedSSBN(SSBN)
	 * @see #clearGeneratedSSBN()
	 */
	protected synchronized void setGeneratedSSBNs(Set<SSBN> generatedSSBNs) {
		this.generatedSSBNs = generatedSSBNs;
	}

//	/**
//	 * @return true if prefixes should be added automatically to names of resident
//	 *         node when there are conflicts in names. False otherwise.
//	 */
//	public boolean isToAutoPrefix() {
//		return isToAutoPrefix;
//	}
//
//	/**
//	 * @param isToAutoPrefix : true if prefixes should be added automatically to
//	 *                       names of resident node when there are conflicts in
//	 *                       names. False otherwise.
//	 */
//	public void setToAutoPrefix(boolean isToAutoPrefix) {
//		this.isToAutoPrefix = isToAutoPrefix;
//	}




}