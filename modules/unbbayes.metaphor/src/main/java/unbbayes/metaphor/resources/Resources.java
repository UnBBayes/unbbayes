package unbbayes.metaphor.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes medical metaphor package. Localization = english.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 01/29/2010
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
	{	
		{"frameTitle","Metaphor"},
		{"saveFile","Save Medical Metaphor Project"},
		{"supportedFileDescription","Medical Metaphor (.net, .xml)"},
		{"moduleName","Medical Metaphor"},
		{"propagationError","Could not propagate the findings: {0}"},
	};
}