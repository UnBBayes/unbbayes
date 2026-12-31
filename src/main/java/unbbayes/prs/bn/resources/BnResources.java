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
		{"DecisionOrderException","The arcs don't give an order for all decisions. JunctionTreeAlgorithm.run() also calculates a network where the arcs show that the order makes no difference."},
		{"decisionOrderMissing","The order of the decisions {0} and {1} can make a difference here, and no arc gives it.\nIf you decide {0} first, add an arc from {0} to {1}: then {1} knows what {0} knew.\nIf you decide {1} first, add it from {1} to {0}.\nAfter that, other decisions can still need an order."},
		{"variableName","Variable "},
		{"hasChildName"," has child(s)"},
		{"linkedName"," linked to "},
		{"copyName","Copy of "},
		// why compiling refuses a table (#4250)
		{"tablesRefusedOne","Not compiled: a column doesn''t add up to 1"},
		{"tablesRefusedMany","Not compiled: {0} columns don''t add up to 1"},
		{"tablesRefusedCorrect","Not compiled: a table needs correcting"},
		{"columnRefusedSum","In the table of {0}, the column {1} adds up to {2}."},
		{"columnRefusedZeros","In the table of {0}, the column {1} has only zeros."},
		{"columnRefusedNegative","In the table of {0}, the column {1} has a negative number."},
		{"columnRefusedNotANumber","In the table of {0}, the column {1} has a cell without a number."},
		{"tableRefusedSum","The table of {0} adds up to {2}."},
		{"tableRefusedZeros","The table of {0} has only zeros."},
		{"tableRefusedNegative","The table of {0} has a negative number."},
		{"tableRefusedNotANumber","The table of {0} has a cell without a number."},
		{"utilityName","Utility"},
		{"likelihoodOnDecision","The decision {0} can''t have a likelihood. Choose one of its options, or rule one out."},
		{"compileAfterRemoval","The node {0} had children and was removed after the network was compiled. Compile the network again."},
		{"impossibleEvidence","These findings can't all be true: together they have probability 0 in this network. Remove or change one of them."},
		{"tooImprobableEvidence","These findings are so improbable together that UnBBayes can't compute an answer. Remove or change some of them."},
		{"secondOrderNoCounts","Node \"{0}\" has a column without any counts, and there is no virtual count either, so nothing says how likely its states are. Set Prior virtual counts above 0."},
		{"secondOrderNoSample","No sample of the tables allows the evidence, because a state that was never counted has the probability 0. Set Prior virtual counts above 0, or remove the evidence."},
		{"noFit","UnBBayes found no probabilities that fit all of these numbers: {0}."},
		{"noFitHint","Change or remove one of them."},
		{"noFitWithOthers","UnBBayes found no probabilities that fit all of these numbers together with your other evidence: {0}."},
		{"noFitWithOthersHint","Change or remove one of them, or remove other evidence."},
		{"andMore","and {0} more"},
		{"and","and"},
		{"onlyJustFit","Your numbers only just fit together. The answer is close to them, not exact: no more than 0.1 percentage points away."},
		{"impossibleNewProbability","{0} can't be {1}, because of the other evidence, but you gave it {2}."},
		{"impossibleNewProbabilityHint","Set that number to 0, or remove an observation."},
		{"dependsAndOther","The new probabilities for {0} depend on {1}, so UnBBayes can't combine them with new probabilities for another node: {2}."},
		{"dependsAndOtherHint","Remove the ones for {0} or for {2}, or give {0} probabilities that don't depend on {1}."},
		{"dependsAndOthers","The new probabilities for {0} depend on {1}, so UnBBayes can't combine them with new probabilities for other nodes: {2}."},
		{"dependsAndOthersHint","Remove the ones for {0} or for all the others, or give {0} probabilities that don't depend on {1}."},
		{"numbersWithoutFindings","Until then, the other nodes show their probabilities without any findings."},
		{"statusWithoutFindings","No answer for these findings. The numbers shown don't include them."},
		{"utilitiesTooMany","No expected values for {0} yet. This network is too large to calculate them while {1} is open, so decide {1} first."},
		{"utilitiesMissing","No expected values for {0} yet. Decide {1}, {2}, or {3}."},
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
		
		// the algorithm's own, so that it loads no text of the window (#54)
		{"dummyState","DummyState"},
		{"expectedSize","Expected size: "},
		{"noCliqueForNodes","No clique was found for the following nodes: "},
		{"sizeOfLikelihoodException","The size of likelihood must be sufficient for filling the potentials of one of the states of the virtual evidence. "},
		{"softEvidenceState","VirtualEvidence"},

		{"absurdStateName","absurd"},
	};
}