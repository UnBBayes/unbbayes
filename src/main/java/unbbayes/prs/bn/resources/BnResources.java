package unbbayes.prs.bn.resources;


import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.prs.bn package. Localization = english.</p>
 * @author Rommel Novaes Carvalho
 * @author Michael Onishi
 * @version 1.0
 * @since 02/05/2002
 */

public class BnResources extends ListResourceBundle {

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
	{	{"CicleNetException","Network with cicle:"},
		{"DisconectedNetException","Disconected network"},
		{"TableSizeException","Table size does not match with expected"},
		{"OperatorException","Unknown operator"},
		{"moralizeLabel","Moralized with arcs:\n"},
		{"triangulateLabel","\nTriangulation and Elimination Order (links):\n"},
		{"EmptyNetException","The net is empty!"},		
		{"DecisionOrderException","There is no ordenation of the decision variables"},
		{"variableName","Variable "},
		{"hasChildName"," has child(s)"},
		{"linkedName"," linked to "},
		{"copyName","Copy of "},
		{"variableTableName","Variable Table "},
		{"inconsistencyName"," inconsistency -> "},
		{"utilityName","Utility"},
		{"impossibleEvidence","These findings can't all be true: together they have probability 0 in this network. Remove or change one of them."},
		{"tooImprobableEvidence","These findings are so improbable together that UnBBayes can't compute an answer. Remove or change some of them."},
		{"numbersWithoutFindings","Until then, the other nodes show their probabilities without any findings."},
		{"statusWithoutFindings","No answer for these findings. The numbers shown don't include them."},
		{"InconsistencyUnderflowException","Inconsistency or Underflow found."},
		{"mandatoryNodeName","Name is mandatory"},
		{"duplicateNodeName","This name is already present"},
		
		{"absurdStateName","absurd"},
	};
}