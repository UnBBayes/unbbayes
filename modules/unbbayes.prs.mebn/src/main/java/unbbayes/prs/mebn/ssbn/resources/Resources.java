package unbbayes.prs.mebn.ssbn.resources;

import java.util.*;

/**
 * @author Shou Matsumoto
 * @author Laecio Lima dos Santos
 * 
 * @version 1.0
 * @since September, 11, 2007
 */

public class Resources extends ListResourceBundle {

    /**
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * The resources
	 */
	static final Object[][] contents =
	{	{"ArgumentTypeMismatch","Resident node was not expecting this type as argument. Check argument order."}, 
		{"PossibleValueMismatch","The possible value expected was not matching."},
		{"CycleFound","A cycle was found when creating SSBN."},
		{"UnknownException","An unknown error has occurred. We suggest you to store your work and close the program"},
		{"NoNetworkDefined","No Probabilistic Network was defined. Create it first."},
		{"DefaultNetworkName","AutomaticallyCreatedNet"},
		{"IncompatibleNetworks","Parents and childs belong to different networks"},
		{"TooManyNodes", "The question needs more than {0} nodes, so it was stopped. To allow more, raise \"{1}\" in the options of the window, in the settings of the algorithm."},
		{"RecursiveLimit","Recursivity limit has been overlapped"}, 
		{"OrdVariableProblemLimit","For this implementation only one ord. variable search is possible"}, 
		{"ContextNodeSearchDontFound","Search context node dont found"}, 
		{"MoreThanOneOrdereableVariable","More than one ordinary variable was found for the recursive resident node. This implementation only works with one recursive variable."},
		{"MoreThanOneContextNodeFather", "A node can not have more than one context node as father!"},
		{"NoContextNodeFather", "Context node necessary for search not found!"},
		{"RVNotRecursive","The resident node is not recursive because it does not have ordereable ordinary variable. Cycle found!"}, 	
		{"StepsWithoutOrder","The steps of {0} have no order, so nobody can tell which one is before another. These have none before them: {1}. Only the first step may have none."},
		{"StepsSavedWithoutOrder","The steps of {0} had no order. The file has them as {1}. Check that this is the right order."},
		{"InvalidContextNodeFormula","Invalid Context node Formula"}, 
		{"FindingNotHaveParent","An finding don't should have a parent"}, 
		{"IncompleteInformation","Impossible find variables that validate the context nodes"},
		{"InternalError","Internal Error"},
		{"InconsistencyError","Inconsistenty found"},
		{"TwoContextFathersError", "One node couldn't have two context nodes fathers!"}, 
		{"OnlyOneFreeVariableRestriction", "The search context node can not have more than one free variable!"}, 
		{"NotNodeInSSBN", "The SSBN did not contain any node. "},
		{"MaxNodeLimit", "Number max of nodes created in ssbn generation"},
				
		//ImplementationRestrictionException
		{"OnlyOneOVInstanceForOV", "Should have only one instance for each ordinary variable."},
		{"MoreThanOneContextNodeSearh","More than one context node search found for the ord. variable. This implementation treat only the trival case of one node"}, 
		{"MoreThanOneValueForOVSearchFormula","More than one value for ordinary variable used in a search formula."}, 
		
		//SSBNWarning
		{"OVProblem", "Entities for variables ordinaries don't should be determinated"}, 
		{"contextInputNodeProblem", "Evaluation of context nodes fail because don't found all entities that match the ordinary variables."}, 
		{"OVProblemResidentChild", "Entity instance fault for evaluation the resident node child"}, 
		{"contextNodeFailure", "The context nodes of an MFrag instance could not be evaluated, so it uses the default distribution."}, 
		{"unknownVariableInTable", "A probability table names a variable that its MFrag doesn't have, perhaps because the variable was renamed.\nThe answer may leave out evidence. Please correct the name in the table, and ask again."},
		{"tableWarnings", "Some conditions in the tables name something that isn't there at the moment. The answer was calculated without it.\nIf you didn't expect this, check the names."},
		{"missedNumbers", "{0} didn''t end on your numbers. You gave: {1}. In the answer: {2}."},
		{"missedNumbersWhy", "You gave probabilities to several nodes. Each was set to your numbers by itself, and together they move each other. A node ends on your numbers when it is the only one with probabilities that you gave."},
		{"unknownLink", "Nobody knows {2}, so every possible value counted."},
		{"unknownLinks", "Nobody knows {0} for {1} entities ({2}), so every possible value counted."},
		{"unknownLinkWithoutTable", "{0} has no table, so each possible value counts with the same chance. That is an assumption."},
		{"unknownLinkAdvice", "If you know more, enter it as a finding."},
		{"linkLeftOut", "MEBN left something out, because nobody knows {2}."},
		{"linksLeftOut", "MEBN left {1} entities out ({2}), because nobody knows {0} for them."},
		{"bayesBall", "The Bayes-Ball Algorithm can miss a finding, so this answer can be wrong."},
		{"bayesBallAdvice", "Choose the Default Algorithm in MEBN Options."},
		{"findingsNotChecked", "The findings weren't checked together: the check was too large, or this algorithm doesn't make it."},
		{"findingsNotCheckedAdvice", "Findings that this question doesn't depend on may contradict each other."},
		{"linkLeftOutAdvice", "The answer can be wrong."},
		{"tableOfNode", "Table of {0} in {1}"},
		
		//ImpossibleNumbersException (#3482)
		{"impossibleNumbers", "{0} can''t be {1}, because of the other evidence, but you gave it {2}. Set that number to 0, or remove an observation."},
		
		//MFragContextFailException
		{"EmptyTree", "The new values for context node ordinary variables are inconsistent with previous. Empty evaluation tree."},
		
		//SSBNTableTooLargeException (#2592)
		{"TableOverBudget", "The table of SSBN node {0} would have {2} cells ({1} ground parents), more than the budget of {3} cells (the default is the heap, here {5} MB, over 2048 bytes a cell, and at least 1048576), so the SSBN was not built. Query with fewer entities or findings that narrow the parents, or raise the budget with -D{4}=<cells> (0 turns it off)."},
		{"JunctionTreeOverBudget", "The junction tree of this SSBN would need more than {0} table cells (its largest clique, {1}, alone has {2}), so it was not compiled (the heap is {4} MB). Query with fewer entities, or raise the budget with -D{3}=<cells> (0 turns it off)."},
		
		//Others 
		{"_", "End"}, 
		
		
		{"NoCountingChain"," It has no chain of smaller tables either: {0}."},
		{"ChainNodeDescription","Helper node of {0}: after {1} of its {2} instances, which line of its script applies so far. It replaces direct arrows from the parents of {0}."},
		{"InstanceNodeDescription","Helper node of {0}: which conditions of its script instance {1} of {2} meets. It replaces direct arrows from the parents of {0}."},
		{"NoChain.ContextParent","an undecided context node is one of its parents"},
		{"NoChain.DefaultDistribution","it uses the default distribution"},
		{"NoChain.VirtualNode","the option that limits the number of parents already splits it"},
		{"NoChain.TwoNamings","the parent {0} is a parent under more than one set of variables"},
		{"NoChain.Compiler","another compiler fills its table"},
		{"NoChain.NotNormalized","its compiler is set not to make the probabilities of a column add up to 1"},
		{"NoChain.ExactMatch","its compiler is set to read a parent only when it has exactly the variables of the condition"},
		{"NoChain.Lpd2","the script is in LPD 2, which has no chains yet"},
		{"NoChain.Script","its script cannot be read"},
		{"NoChain.TableOverBudget","one table of the chain would have {0} cells"},
		{"IncompleteConditions","In this model, parts of conditions are missing. Each one shows as \"\u2026\".\nAn earlier version of UnBBayes may have left them out of the file."},
		{"IncompleteConditionLine","\u2022 {0} in {1}: {2}"},
		{"IncompleteConditionsMore","\u2022 and {0} more"},
		{"IncompleteConditionsRepair","Write what is missing and save the model. Until then, a question that needs such a condition can't be answered."},
		{"IncompleteConditionInQuestion","This question can''t be answered, because a part of the condition {0} in {1} is missing: {2}. Write what is missing and ask again."},
		{"IncompleteConditionsTitle","Incomplete conditions"},
		{"NumbersNotAnswered","This question can''t be answered in this way, because these nodes are numbers: {0}. Only the usual way of building the network, Laskey''s algorithm with a junction tree, knows numbers."},
		{"DecisionNotAnswered","{0} is a decision or a utility, and this algorithm can''t answer a question about it. Choose SSID generator in the MEBN options, tab SSBN Algorithm, and ask for the decision: its answer has the expected utilities."},
		{"NumbersWithoutType","This question can''t be answered, because the model doesn''t say whether these numbers are whole or real: {0}. Choose a type for each."},
		{"NumberWithoutTable","{0} can''t be calculated. It has no table, and a number without limits can''t have the same probability everywhere. Write a table for it, or give it limits."},
		{"NumberTableTooLarge","{0} can''t be calculated. Its table would have {1} cells, and the limit is {2} (system property {3}). What helps: a finding for one of its parents, or a table that reads fewer."},
		{"TooManySteps","{0} can''t be calculated. It would have {1} steps, and the limit is {2} (system property {3}). What helps: give {4} 32 steps."},
		{"TooManyLinks","{0} can''t be calculated: there are more than {2} combinations of the links that nobody observed ({1}). A finding on one of them helps."},
		{"LinkNeedsLaskey","{0} can''t be calculated with this method: {1} is unknown. Choose Laskey''s method, or enter {1} as a finding."},
		{"SearchHelperNone", "doesn't count"},
		{"SearchHelperDescription", "Says whether {0} counts for {1}, and if so, its state."},
		{"SearchHelperTogether", "Says whether {0} counts for {1}, and if so, the values of the parents that belong to it."},
		{"LinkCycle","{0} is unknown, and {1} would depend on itself through it. MEBN can''t calculate that. Enter {0} as a finding."},
		{"LinkAndUncertainCondition","{0} can''t be calculated: nobody observed the link {1}, and nobody observed what the condition {2} needs. MEBN can''t combine both. Enter one of them as a finding, or turn off the option for uncertain conditions."},
		{"InLinkCase","If {0}: {1}"},
		{"LinkTableTooLarge","{0} can''t be calculated. Nobody observed {1}, so its table needs the parents of every entity that this can be. It would have {2} cells, and the limit is {3} (system property {4}). What helps most: a finding on {1}."},
		{"ValuesTableTooLarge","{0} can''t be calculated. Its formula uses the values of numbers that nobody observed ({1}): {2}. Its table would have {3} cells, and the limit is {4} (system property {5}). What helps: observe one of them."},
		{"RangesTableTooLarge","{0} can''t be calculated. It compares numbers that nobody observed ({1}), and its table would have {2} cells. The limit is {3} (system property {4})."},
		{"ObserveSomeNumbers","What helps: observe some of these numbers. Each one makes the table at most half as large."},
		{"ObserveOtherParents","Most of the size comes from its other parents. What helps: observe some of them, or use a table that needs fewer of them."},
		{"GiveFewerSteps","Or give {0} {1} steps."},
		{"UncertainFindingWithNumbers","This question can''t be answered. The finding of {0} gives probabilities, and that isn''t possible in a network with a number. What helps: a node for the reading, with a table that says how often it is wrong."},
		{"NumberRefused","{0} can''t be calculated. {1}"},
		{"UsesTheValue","{0} uses the value of {1}"},
		{"ObservedNumberStays","{0} comes from the findings of the model. To change it, change the finding and ask again."},
		{"SavedWithObservedNumbers","This file is right only with these observed numbers entered:{1}{0}.{1}Without any one of them, its answers are wrong."},
		{"AndMore","{0} and {1} more"},
		{"AnyOtherValue","any other value"},
		{"OrLess","{0} or less"},
		{"OrMore","{0} or more"},
		{"FromTo","{0} to {1}"},
		{"AboveTo","above {0} to {1}"},
		{"Above","above {0}"},
		{"ByLimits","{0}, by limits"},
		{"CloseNotExact","\u2248 Close, not exact: {0} uses the value of {1} in a formula. UnBBayes calculates it in {2} steps."},
		{"FarOff","! This can be far off: most of the answer is in one step, {0}. Give {1} more calculation steps."},
		{"ObserveInModel","To observe this number, add a finding to the model and ask again."},
		{"IncompleteConditionCut","(and more)"},
	};
}
