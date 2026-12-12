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
		{"frameTitle","Medical Metaphor"},
		{"tabEvidenceEntry","Evidence entry"},
		{"tabReport","Report"},
		{"tabWhyNot","Why not?"},
		{"currentVariable","Current variable characteristics"},
		{"evidences","Evidences"},
		{"statusTitle","Status"},
		{"welcome","Welcome"},
		{"fileOpened","File opened successfully"},
		{"fileFilter","Networks (*.net) or XML-BIF (*.xml)"},
		{"openTip","Open a network"},
		{"saveTip","Save the network"},
		{"diagnosticTip","Show the diagnostic report"},
		{"likelyList","Likely diagnoses:"},
		{"unlikelyList","Unlikely diagnoses:"},
		{"diagnosisDescription","Diagnosis description:"},
		{"triggerPhrase","(Trigger phrase)"},
		{"essentialPhrase","(Essential phrase)"},
		{"complementaryPhrase","(Complementary phrase)"},
		{"exclusionPhrase","(Excluding phrase)"},
		{"saveFile","Save Medical Metaphor Project"},
		{"supportedFileDescription","Medical Metaphor (.net, .xml)"},
		{"moduleName","Medical Metaphor"},
		{"propagationError","Could not propagate the findings: {0}"},
	};
}