package unbbayes.metaphor.afin.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes AFIN metaphor package. Localization = english.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 06/04/2002
 */

public class AFINMetaphorResources extends ListResourceBundle {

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
		{"File","File"},
		{"Help","Help"},
		{"OpenButton","Opens a Bayesian Network"},
		{"Propagate","Obtains the result"},
		{"Status","Status"},
		{"StatusInitialized","Program initialized"},
		{"FindingEntry","Finding entry"},
		{"Report","Report"},
		{"FileTypes","Networks (*.net) or XML-BIF(*.xml)"},
		{"HighestProb", "Highest probability values:"},
		{"LowestProb", "Lowest probability values:"},
		{"Description" , "Description:"},
		{"WhyNot","Why Not?"},
		{"FileOpened","File opened successfully"},
		{"Conditionant","Comments about conditionants."},
		{"OpenItem", "Open File"},
		{"ExitItem", "Exit"},
		{"AboutItem", "About"},
		{"UnBBayesMetaphor","UnBBayes Metaphor"},
		{"propagationError","Could not propagate the findings: {0}"},
	};
}