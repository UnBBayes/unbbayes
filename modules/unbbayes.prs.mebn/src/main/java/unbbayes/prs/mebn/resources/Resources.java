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
	};
}
