package unbbayes.prs.bn.cpt.impl.resources;


import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.prs.bn.cpt.impl package. Localization = english.</p>
 * <p>Company: UnB</p>
 * @author Rommel Novaes Carvalho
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
	{	{"normalizeFunction","Normalize table"},
		{"uniformFunction","Create uniform distribution"},
		{"fillUniformFunction","Replace zeros with uniform distribution"}
	};
}