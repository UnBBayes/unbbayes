package unbbayes.prs.mebn.kb;

import java.io.File;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import unbbayes.io.exception.UBIOException;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.exception.OVInstanceFaultException;

/**
 * This interface defines all methods necessary for a KB in UnBBayes, so it can
 * evaluate context node formulas, in other words, FOL sentences.
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @author Rommel Novaes Carvalho (rommel.carvalho@gmail.com)
 * @version 1.0 (2007/12/26)
 */
public interface KnowledgeBase {
	
	/**
	 * It clears all knowledge base.
	 */
	public void clearKnowledgeBase();

	/**
	 * It clear the findings of the knowledge base; 
	 */
	public void clearFindings();
	
	/**
	 * Fill the generative Knowledge Base with the terms of the mebn. 
	 * 
	 * @param mebn Multi Entity Bayesian Network that contains the terms
	 */
	public void createGenerativeKnowledgeBase(
			MultiEntityBayesianNetwork mebn); 
	
	/**
	 * It inserts the entity into KB as a definition.
	 * This method may be called more than once, so, 
	 * it must avoid duplicate definition.
	 * 
	 * @param entity
	 *            the entity to insert as a definition.
	 */
	public void createEntityDefinition(ObjectEntity entity);

	/**
	 * It inserts the resident random variable and its states into KB as a
	 * definition.
	 * This method may be called more than once, so, 
	 * it must avoid duplicate definition.
	 * 
	 * @param resident
	 *            the resident node to insert as a definition.
	 */
	public void createRandomVariableDefinition(ResidentNode resident);

	/**
	 * The method is responsible for inserting the entity as a finding into KB.
	 * 
	 * This method may be called more than once, so, 
	 * it must avoid duplicate definition.
	 * 
	 * @param entityInstance
	 *            the entity to insert as finding.
	 */
	public void insertEntityInstance(ObjectEntityInstance entityInstance);

	/**
	 * The method is responsible for inserting the random variable and its
	 * states as a finding into KB.
	 * This method may be called more than once, so, 
	 * it must avoid duplicate definition.
	 * 
	 * @param randomVariableFinding
	 *            the random variable to insert as finding.
	 */
	public void insertRandomVariableFinding(
			RandomVariableFinding randomVariableFinding);

	/**
	 * The method is responsible for saving in the given file the concepts
	 * designed in the given MEBN.
	 * 
	 * @param mebn
	 *            the MEBN where the concepts are designed.
	 * @param file
	 *            the file to save the concepts. If {@link #supportsLocalFile(boolean)} is false, a null
	 *            value will be passed.
	 * @throws java.io.UncheckedIOException as in {@link #saveFindings(MultiEntityBayesianNetwork, File)}
	 */
	public void saveGenerativeMTheory(MultiEntityBayesianNetwork mebn, File file);

	/**
	 * The method is responsible for saving in the given file all findings
	 * present in the given MEBN.
	 * 
	 * @param mebn
	 *            the MEBN where the findings are defined.
	 * @param file
	 *            the file to save the findings. 
	 *            If {@link #supportsLocalFile()} is false, a null value
	 *            will be passed.
	 * @throws java.io.UncheckedIOException if the file can't be written, for example because the disk is full. Its message is for
	 *            the user.
	 */
	public void saveFindings(MultiEntityBayesianNetwork mebn, File file);

	/**
	 * The method is responsible for loading the module defined in the given
	 * file.
	 * 
	 * @param file
	 *            the file that contains the module's definition to be loaded.
	 *            If {@link #supportsLocalFile()} is false, a null value
	 *            will be passed.
	 * @param findingModule if set to false, this method should load generative
	 * modules (i.e. rules instead of findings).
	 * @throws UBIOException 
	 */
	public void loadModule(File file, boolean findingModule) throws UBIOException;

	/**
	 * Reads what a file of findings says, without loading it (#3388): loading can drop a line without a word.
	 *
	 * @param file the file
	 * @return its statements; null if this knowledge base has no lines to read, such as an ontology
	 * @throws FindingsFile.UnreadableException if the file stops making sense
	 * @throws UBIOException                    if it can't be read
	 * @see FindingsLoad
	 */
	public default FindingsFile readFindings(File file) throws UBIOException {
		return null;
	}

	/**
	 * Whether this knowledge base stores a number as the value of a finding (#2595). One that doesn't isn't given any, so that 28.4 doesn't
	 * become the name of an entity.
	 *
	 * @return false unless it says otherwise
	 * @see unbbayes.prs.mebn.entity.NumberEntity
	 */
	public default boolean keepsNumbers() {
		return false;
	}

	/**
	 * Whether this knowledge base can't store a value, because it keeps the word for itself (#3388).
	 *
	 * @param value the name of a state or an entity
	 * @return true if a finding with it would be refused; false if it is stored, or if nobody knows
	 */
	public default boolean refuses(String value) {
		return false;
	}

	/**
	 * Evaluate a simple formula. A simple formula is a formula that doesn't have 
	 * variables not instanciated and the result is a boolean value (true/false). <p>
	 * 
	 * Examples: <br>
	 * <i>IsOwnStarship(!ST0).</i><br>
	 * <i>Exists(!ST0)</i><br>
	 * <i>Z1! = StarshipZone(!SR2)</i><br>
	 * 
	 * @param context
	 *            the context node that has the formula.
	 * @param ovInstances
	 *            the list of ovInstances that have to have all the ov's used in
	 *            the context node's formula.
	 * @return the result of the evaluation (true or false)
	 */
	public Boolean evaluateContextNodeFormula(ContextNode context,
			List<OVInstance> ovInstances);

	/**
	 * This method is responsible for evaluating a single search formula. A search
	 * formula is a formula that returns a list of entities that satisfies a
	 * restriction. A single search formula is a formula with only one search 
	 * variable <p>
	 * 
	 * Example:<br>
	 * <i>z = StarshipZone(!ST0)</i> return the zones that
	 * satisfies <i>StarshipZone(!ST0)</i>.
	 * 
	 * @param context
	 *            the context node that has the formula.
	 * @param ovInstances
	 *            the list of OVInstance. It does not have an ovInstance for the
	 *            parameter that will be searched for (z in the example above).
	 * @return 
	 *            the list of entities' names that satisfies the restriction (an
	 *            empty list if it does not find any entity).
	 * @throws OVInstanceFaultException 
	 *            For this implementation, only is permited
	 *            one search variable. For all others variables of the context formula, 
	 *            one ov instance should be present in ovInstances list, otherside
	 *            this exception will be throw.  
	 */
	public List<String> evaluateSingleSearchContextNodeFormula(ContextNode context,
			List<OVInstance> ovInstances) throws OVInstanceFaultException;
	
	/**
	 * This method is responsible for evaluating a search formula. A search
	 * formula is a formula that returns a list of entities that satisfies a
	 * restriction. <p>
	 * 
	 * Example:<br>
	 * <i>z = StarshipZone(!ST0)</i> return the zones that
	 * satisfies <i>StarshipZone(!ST0)</i>.
	 * 
	 * @param context
	 *            the context node that has the formula.
	 *            
	 * @param ovInstances
	 *            the list of OVInstance. 
	 * @return 
	 *        The values for each fault variable that satisfies the context node, 
	 *        or null if not exists valuese that satisfies the context node. 
	 */
	public SearchResult evaluateSearchContextNodeFormula(ContextNode context,
			List<OVInstance> ovInstances);
	
	
	/**
	 * Try to recover the entity values that satisfies all the context nodes.
	 * (evaluate the free variables) 
	 * 
	 * @param contextList 
	 * @param ovInstances Values for the know variables
	 * @return The values for each fault variable that satisfies all the 
	 *         context nodes. 
	 */
	public Map<OrdinaryVariable, List<String>> evaluateMultipleSearchContextNodeFormula(
			List<ContextNode> contextList, List<OVInstance> ovInstances);
	
	
	
    /*-------------------------------------------------------------------------*/
	/* Facade Methods                                                          */
	/*-------------------------------------------------------------------------*/
	
	/** 
	 * Verify it exists the entity in the base
	 */
	public boolean existEntity(String name);

	/**
	 * Verify if exists a findings in the knowledge base. Return the finding if its
	 * exists (a finding is a state for the randon variables with the arguments). 
	 * Return null otherside. 
	 * @param randonVariable The resident variable to be tested 
	 * @param listArguments  The arguments (in the some order that the arguments of the node)
	 * @return
	 */
    public StateLink searchFinding(ResidentNode randonVariable, Collection<OVInstance> listArguments); 

	/**
	 * Return all the entities of one type. 
	 * @param type
	 * @return
	 */
	public List<String> getEntityByType(String type);
	

	
	/**
	 * Searches the KB for findings of a resident node and adds those findings as
	 * new RandomVariableFindings
	 * @param resident resident node which name is going to be searched inside kb
	 * @see RandomVariableFinding
	 */
	public void fillFindings(ResidentNode resident); 
	
	/**
	 * This method can be used to tell UnBBayes that a filechooser may be used
	 * to select a local file and store the knowledge base. If a knowledge base
	 * does not support local file management (e.g. if a knowledge base only
	 * supports data base usage), this method must return false and all references
	 * to {@link File} must be ignored, since it will carry a null value.
	 * 
	 * If this method returns false, you may use options obtained from IKBOptionPanelBuilder
	 * in order to set up a location to save the knowledge base
	 * 
	 * @param isLoad : tells if this is loading phase (true) or saving phase (false). 
	 * This is useful if this knowledge base
	 * has different support profile for load and save.
	 * 
	 * @return : true if this knowledge base can store its information into a local
	 * file. False otherwise.
	 */
	public boolean supportsLocalFile(boolean isLoad);

	/**
	 * @return true if the facts of a model are kept in the model's own ontology, so that saving the model writes the
	 * observations there (#5022); false for a knowledge base with a file or a store of its own
	 */
	default boolean keepsFactsInModel() {
		return false;
	}
	
	/**
	 * If {@link #supportsLocalFile()}, then returns an array
	 * of all supported file formats for this knowledge base.
	 * This information will be used by UnBBayes for file filters.
	 * 
	 * @param isLoad : tells if this is loading phase (true) or saving phase (false). 
	 * This is useful if this knowledge base
	 * has different support profile for load and save.
	 * 
	 * @return file extensions. (e.g. {"plm", "txt"})
	 * @see #supportsLocalFile()
	 * @see #loadModule(File, boolean)
	 * @see #saveFindings(MultiEntityBayesianNetwork, File)
	 * @see #getSupportedLocalFileDescription(boolean)
	 */
	public String[] getSupportedLocalFileExtension(boolean isLoad);
	
	/**
	 * If {@link #supportsLocalFile()}, then returns a string describing
	 * the supported file formats obtained from {@link #getSupportedLocalFileExtension(boolean)}.
	 * This information will be used by UnBBayes for file filters.
	 * 
	 * @param isLoad : tells if this is loading phase (true) or saving phase (false). 
	 * This is useful if this knowledge base
	 * has different support profile for load and save.
	 * 
	 * @return file extensions' description. (e.g. "Power Loom File (.plm)")
	 * @see #supportsLocalFile()
	 * @see #getSupportedLocalFileExtension(boolean)
	 * @see #loadModule(File, boolean)
	 * @see #saveFindings(MultiEntityBayesianNetwork, File)
	 */
	public String getSupportedLocalFileDescription(boolean isLoad);

	/**
	 * Takes out observations that the user removed or changed, so that they no longer count and are not saved. It is called right
	 * before a question and before saving, only when there are any. A knowledge base that has nothing but what the model gives it
	 * needs nothing here.
	 *
	 * @param mebn    the model that has them no more
	 * @param removed the observations, as the model had them
	 */
	public default void takeOutRemovedFindings(MultiEntityBayesianNetwork mebn, List<RandomVariableFinding> removed) {
	}

	/**
	 * Puts back what {@link #takeOutRemovedFindings} took out for observations that <i>Clear</i> took, before a save writes it (#5126).
	 *
	 * @param mebn the model
	 */
	public default void takeBackCleared(MultiEntityBayesianNetwork mebn) {
	}

	/**
	 * Called before evidence is loaded. A knowledge base whose facts are still where they were before <i>Clear</i> puts back what
	 * it needs to read them again, the individuals included (#5126).
	 *
	 * @param mebn the model
	 * @param file the file to load, or null for a knowledge base that isn't in a file
	 */
	public default void takeBackClearedToLoad(MultiEntityBayesianNetwork mebn, File file) {
	}

}
