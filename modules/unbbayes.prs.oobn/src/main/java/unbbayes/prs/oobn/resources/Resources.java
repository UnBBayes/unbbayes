/**
 * 
 */
package unbbayes.prs.oobn.resources;

import java.util.ListResourceBundle;

/**
 * @author Shou Matsumoto
 *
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
	{	{"OOBNExceptionMessage","General OOBN exception"},
		//{"compileToolTip","Compile OOBN using current class"},
		

		{"DuplicateOOBNClassExceptionMessage","Duplicate OOBN class found"},
		
		{"InputNodeHasNoParents", "Input node should have no parents"},
		{"InstanceOutputNodeHasNoParents", "Output node of an instance should have no parents"},
		{"InstanceInputNodeHasNoMultipleParents", "Input node of an instance should not have multiple parents"},
		{"instancesInCircle", "Not compiled: instances share their nodes in a circle, and this can''t be calculated.\nThe node {0} is in {1} and in {2},\nbut it is not used in between, in: {3}.\nPut the nodes of these instances into one class."},
		{"partsNotConnected", "Not compiled: the parts of the class aren''t all connected.\nThe node \"{2}\" ({3}) has no connection with the node \"{0}\" ({1}).\nConnect their parts, or put them in separate classes."},
		{"sameFullName", "Not compiled: two nodes would have the same name, {0},\nbecause a node in an instance gets the name of the instance in front.\nThey are {1} and {2}.\nGive one of them, or its instance, another name."},
		{"sameNodeInTwoInputs", "Not compiled: in the instance {0}, the inputs \"{1}\" and \"{2}\" are both bound to the node \"{3}\".\nOne node can be bound to only one input of an instance. Bind one of the two inputs to another node."},
		{"NoNodeIsParentOf2InstanceInput","No node should be parent of 2 or more instance input node"},
		{"PleaseAddParentToInstanceInputNodes","Please, add an edge to an input node"},
		{"PleaseAddChildToInstanceOutputNodes", "Please, add an edge to an output node"},
		{"InstanceInputTypeCompatibilityFailed", "Node types are not compatible. Please, check number and name of states"},
		{"ClassCycleFound", "There is a cycle: class contains itself"},
	};
	
}
