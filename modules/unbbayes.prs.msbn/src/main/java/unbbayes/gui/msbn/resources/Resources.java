package unbbayes.gui.msbn.resources;

import java.util.ArrayList;

import unbbayes.gui.resources.GuiResources;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.gui.msbn package. Localization = english.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/14/2010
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
	 * The resources
	 */
	static final Object[][] contents =
	{	
		{"newMsbnToolTip", "New MSBN"}, 
        {"newMSBN", "New MSBN"},
        {"newMSBNMn","M"},
		{"MSBNModuleName" , "Multiple Sectioned Bayesian Network"},
		// MSBNController: the question before moving to another section, and the compile error title (#514)
		{"shiftAttentionQuestion", "Shift Attention?"},
		{"compilationErrorTitle", "Compilation error"},
		{"decisionInSection", "The node {0} in the section {1} is a decision or a utility. An MSBN can only have probability nodes."},
		{"sectionsInCircle", "Not compiled: the sections share their nodes in a circle.\nThe node {0} is in the sections {1} and {2},\nbut it is missing in between, in: {3}.\nAdd {0} there, or put sections together."},
		{"sectionsNotConnected", "Not compiled: the sections aren''t all connected.\nThe section {1} shares no node with the section {0},\nnot even through other sections.\nShare a node between them, or make separate MSBNs."},
		{"findingsErrorTitle", "No answer for the findings"},
		{"numberInSection", "A number can't be observed in an MSBN, because the other sections would not know of it. Choose one of its steps instead."},
		{"impossibleFindings", "The findings of all sections together can't all be true, or they are too improbable for UnBBayes to compute an answer. Remove or change one of them."},

	};
	
}
