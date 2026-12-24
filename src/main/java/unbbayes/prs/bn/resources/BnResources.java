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
		{"likelihoodOnDecision","The decision {0} can''t have a likelihood. Choose one of its options, or rule one out."},
		{"impossibleEvidence","These findings can't all be true: together they have probability 0 in this network. Remove or change one of them."},
		{"tooImprobableEvidence","These findings are so improbable together that UnBBayes can't compute an answer. Remove or change some of them."},
		{"numbersWithoutFindings","Until then, the other nodes show their probabilities without any findings."},
		{"statusWithoutFindings","No answer for these findings. The numbers shown don't include them."},
		{"utilitiesTooMany","No expected utilities for {0} yet. This network is too large to calculate them while {1} is open, so decide {1} first."},
		{"utilitiesMissing","No expected utilities for {0} yet. Decide {1}, {2}, or {3}."},
		{"utilitiesMissingEnter","add evidence on {0}"},
		{"utilitiesMissingEnterAll","add evidence on everything that is known at {0}"},
		{"utilitiesMissingRemove","remove the evidence on {0}"},
		{"utilitiesMissingRemoveAll","remove the evidence that depends on {0}"},
		{"noBestOption","No best option for {0}: {1} on this decision. The numbers answer a what-if. They don''t say which option to choose."},
		{"noBestOptionOn","the evidence on {0} depends"},
		{"noBestOptionSome","some of the evidence depends"},
		{"twoNames","{0} and {1}"},
		{"InconsistencyUnderflowException","Inconsistency or Underflow found."},
		{"mandatoryNodeName","Name is mandatory"},
		{"duplicateNodeName","This name is already present"},
		
		{"absurdStateName","absurd"},
	};
}