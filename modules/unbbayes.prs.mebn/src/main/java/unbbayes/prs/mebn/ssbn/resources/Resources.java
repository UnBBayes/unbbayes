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
		{"RecursiveLimit","Recursivity limit has been overlapped"}, 
		{"OrdVariableProblemLimit","For this implementation only one ord. variable search is possible"}, 
		{"ContextNodeSearchDontFound","Search context node dont found"}, 
		{"MoreThanOneOrdereableVariable","More than one ordinary variable was found for the recursive resident node. This implementation only works with one recursive variable."},
		{"MoreThanOneContextNodeFather", "A node can not have more than one context node as father!"},
		{"NoContextNodeFather", "Context node necessary for search not found!"},
		{"RVNotRecursive","The resident node is not recursive because it does not have ordereable ordinary variable. Cycle found!"}, 	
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
		{"tableOfNode", "Table of {0} in {1}"},
		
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
		{"NoChain.Script","its script cannot be read"},
		{"NoChain.TableOverBudget","one table of the chain would have {0} cells"},
		{"IncompleteConditions","Something is missing in these conditions:"},
		{"IncompleteConditionLine","- {0} in {1}: {2}"},
		{"IncompleteConditionsMore","- and {0} more"},
		{"IncompleteConditionsRepair","Write them again and save the model. Until then, a question that needs one of them has no answer.\nEarlier versions of UnBBayes left parts of some conditions out of the file."},
		{"IncompleteConditionInQuestion","The question has no answer, because something is missing in the condition {0} in {1}: {2}. Write the condition again and ask once more."},
	};
}
