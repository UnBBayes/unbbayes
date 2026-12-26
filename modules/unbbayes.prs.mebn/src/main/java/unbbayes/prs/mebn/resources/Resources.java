package unbbayes.prs.mebn.resources;

import java.util.ListResourceBundle;

/**
 * @author Laecio Lima dos Santos
 * @version 1.0
 * @since 12/04/2006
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
	{	{"InvalidEdgeException","Invalid Edge"}, 
		{"CycleFoundException","Cycle found"},
		{"SingleArgumentAllowed","Only 1 argument allowed"},
		{"IdentityNode","Identity node"},
		{"IdentityNodeInputInstanceError","Please, include a new identity node instead of referencing it with an input node."},
		{"CouldNotExtractTypeEntity","Unable to extract object entity associated with this ordinary variable."},
		{"NumberForStates","{0} has states, so it can''t have the number {1}."},
		{"UncertainNumber","{0} is a number, so it can''t have an uncertain finding. Add a node for the reading instead, such as Reading with normal(mean: {0}, sd: 1)."},
		{"NotANumber","{0} is a number, so it can''t be {1}."},
		{"NumberNotKept","This knowledge base can''t store a number, and {0} has the finding {1}. PowerLoom can store it."},
		{"NumberNotInType","{0} can''t be {1}: its type is {2}."},
	};
}
