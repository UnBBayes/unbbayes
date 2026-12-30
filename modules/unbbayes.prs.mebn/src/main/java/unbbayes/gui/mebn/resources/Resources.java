package unbbayes.gui.mebn.resources;

import java.util.ArrayList;

import unbbayes.gui.resources.GuiResources;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.gui.mebn package. Localization = english.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/13/2010
 * 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @version 1.0 06/18/2011 - (feature:3317031) Added turnToMTheoryViewModeToolTip
 * 
 * TODO gradually move mebn-specific resources from {@link GuiResources} to here.
 */

public class Resources extends GuiResources {
 
    /** 
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		ArrayList<Object[]> list = new ArrayList<Object[]>();
		for (Object[] objects : super.getContents()) {
			list.add(objects);
		}
		for (Object[] objects2 : this.contents) {
			list.add(objects2);
		}
		return list.toArray(new Object[0][0]);
	}
 
	/**
	 * The particular resources for this class
	 */
	static final Object[][] contents =
	{	
		{"nameStartsWithDigit", "A name can't start with a digit: the saved model could not be opened again. Put a letter or _ first."},
		{"defaultMEBNEditor" , "MTheory"},
		{"defaultMEBNEditorTip" , "Default MTheory Editor"},
		{"MEBNModuleName" , "Multi Entity Bayesian Network"},
		{"newMebnToolTip", "New MEBN"}, 
        {"newMEBN","New MEBN"},
        {"newMEBNMn","E"},

		/* Exceptions MEBN */
		{"withoutMFrag", "No MFrag Found"},
		
		// Entity warnings
		{"warning","Warning"},
		{"selectEntityFirst","First select a Entity that you want to add a Child"},
		{"removingEntityWarning","Removing this node will also remove all its descendants. Continue?"},
		{"removeRootWarning","Root node cannot be removed!"},
		
		// before something is deleted that a context node's formula names (#3245)
		{"deletedNodeInFormulas", "These context nodes have {0} in their formulas:"},
		{"formulaOfContextNode", "- {0} in {1}: {2}"},
		{"moreFormulas", "- and {0} more"},
		{"tablesLeft", "{0} is now called {1}. These probability tables still say {0}, because\nthey have an error or the name could mean something else there:"},
		{"tableOfNode", "- {0} in {1}"},
		{"tablesLeftRepair", "Please correct the name in them by hand."},
		{"deleteAndRepair", "These formulas will be incomplete, and the model may not be saved\nuntil you change or delete them. Delete anyway?"},
		{"deletedArgument", "{0} is an argument of {1}.\nThese nodes use it, and will lose that argument too:"},
		{"deleteAndShorten", "The model can still be saved, but these nodes will say something else.\nDelete anyway?"},
		{"deletedNodeOfInputs", "These input nodes stand for {0},\nand will be empty:"},
		{"deleteAnyway", "Delete anyway"},
		{"cancelDeleting", "Cancel"},
		
		//Menus MEBN
		{"menuDelete", "Delete"}, 
		{"menuAddContext", "Add Context"}, 
		{"menuAddInput", "Add Input"},
		{"menuAddResident", "Add Resident"}, 
		{"menuAddDomainMFrag", "Add MFrag"}, 
		
		// option dialog
		{"openMEBNOptions", "Open MEBN Options"}, 
		{"mebnOptionTitle", "MEBN Options"}, 
		{"kbTab", "Knowledge Base"}, 
		{"kbParameters", "Parameters for the Knowledge Base"}, 
		{"availableKB", "Available Knowledge Bases"},  
		{"defaultKB", "Default"},  
		{"availableSSBN", "SSBN generation algorithms"},  
		{"ssbnParameters", "Parameters for Situation Specific Bayesian Network generation"},
		{"ssbnTab", "SSBN Algorithm"},
		{"defaultSSBN", "Default Algorithm"}, 

		// SSBN option panel
		{"initializationCheckBoxLabel" , " Execute initialization phase "},
		{"buildCheckBoxLabel" , " Execute build phase "},
		{"pruneCheckBoxLabel" , " Execute graph pruning phase "},
		{"sanityCheckBoxLabel" , " Execute sanity check phase "},
		{"cptGenerationCheckBoxLabel" , " Execute CPT generation phase "},
		{"userInteractionCheckBoxLabel" , " Enable interactive mode "},
		{"pruneConfigurationBorderTitle" , " Pruning options "},
		{"barrenNodePrunerCheckBoxLabel" , " Prune barren nodes "},
		{"dseparatedNodePrunerCheckBoxLabel" , " Prune nodes d-separated from queries "},
		{"mainPanelBorderTitle" , "Choose the functionalities to be enabled"},
		{"recursiveLimitRefused", "\"{0}\" is not a positive whole number. Use digits only, such as 200000. The limit stays {1}."},
		{"recursiveLimitBorderTitle" , "Most nodes for one question"},
		{"simpleContextUncertaintyLabel" , " Enable uncertainty of context nodes with boolean predicates "},
		
		/* PLM file manager */
		/* TODO transfer it to IO package? */
		{"FileSaveOK" , "Knowledge Base was successfully saved"},
		{"FileLoadOK" , "Knowledge Base was successfully loaded"},
		{"NoSSBN" , "No previously generated SSBN found."},
		{"KBClean" , "Knowledge base successfully cleared"},
		{"NotImplemented" , "Not implemented yet."}, 
		{"loadedWithErrors" , "File loaded, but some errors may have occurred"},
		
		// MTheory view mode
		{"turnToMTheoryViewModeToolTip" , "See MTheory"},
		{"showTitleBorder" , "Show Title Border"},
		{"showBodyBorder" , "Show Body Border"},
		{"showRoundBorder" , "Show Round Border"},
		
		
		// miscellaneous messages
		{"selectOnlyOneEntry" , "Please, select only one entry"},
		{"stepsWithoutOrder", "These have no order yet. Move one up or down to set the order you see."},
		
		{"useNewLPDEditor" , "Use new LPD script editor (under test)."},
		
		// messages about simple soft evidence
		{"enableSoftEvidence" , "Enable soft/likelihood evidence (under test)"},
		{"softEvidence" , "Soft Evidence (Jeffrey's Rule)"},
		{"likelihoodEvidence" , "Likelihood Evidence"},
		{"csvSoftEvidence" , "Please, provide the evidence (probabilities/likelihoods separated by comma)"},
		{"nonNegativeError" , "Only non-negative numbers are allowed"},
		
		{"isPolymorphismEnabled" , "Enable node aliases/polymorphism (beta)"},
		{"openInClassicEditor" , "Open models in the classic editor"},
		{"openInClassicEditorToolTip" , "Counts for the models that you open or create from now on."},
		
		{"btnEquivalentPolymorphicNodeTip" , "Edit node aliases (polymorphism)"},
		{"AliasTitle" , "Aliases (polymorphism)"},
		{"EquivalentNodesTitle" , "Current aliases"},
		{"SelectAliasBorderLabel" , "Select node to include"},
		
		{"AddAliasToolTip" , "Add selected node to alias"},
		{"RemoveAliasToolTip" , "Remove selected node from alias"},


        {"addInstanceTip", "Add constants (categorical values or instances of entities"}, 
        
        {"filter", "Filter"}, 
		
		{"scriptErrors", "Errors in the script: {0}"},
		{"scriptWarnings", "The script compiles, with warnings: {0}"},
		{"numberTip", "A number"},
		{"numberSteps", "Calculation steps"},
		{"numberMake", "Make it a number"},
		{"numberChange", "Change"},
		{"numberStepsProblem", "Type a whole number from 1 to {0}."},
		{"numberMakeTitle", "Make {0} a number?"},
		{"numberKeepStates", "Keep the states"},
		{"numberStateGoes", "Its state goes away: {1}."},
		{"numberStatesGo", "Its {0} states go away: {1}."},
		{"numberFindingGoes", "{0} finding goes away: {1}."},
		{"numberFindingsGo", "{0} findings go away: {1}."},
		{"numberFindingGoesToo", "{0} finding goes away too: {1}."},
		{"numberFindingsGoToo", "{0} findings go away too: {1}."},
		{"numberTableStays", "The table stays as it is and must be written for a number."},
		{"numberTableStaysForStates", "The table stays as it is and must be written for states."},
		{"numberTablesOfOthers", "These tables may use its states and need a look: {0}."},
		{"numberTablesOfOthersForStates", "These tables may use its value and need a look: {0}."},
		{"numberNoWayBack", "This can''t be undone."},
		{"numberChangeTitle", "Change {0}?"},
		{"numberChangeAndRemoveOne", "Change and remove it"},
		{"numberChangeAndRemove", "Change and remove them"},
		{"numberKeepAsItIs", "Keep it as it is"},
		{"numberStatesTitle", "Give {0} states?"},
		{"numberGiveStates", "Give it states"},
		{"numberKeep", "Keep the number"},
		{"numberAndMore", "{0} and {1} more"},
		{"numberValue", "Value:"},
		{"numberGoesFromTo", "{0} goes from {1} to {2}."},
		{"numberNoneBelow", "{0} has no value below {1}."},
		{"numberNoneAbove", "{0} has no value above {1}."},
	};
	
}