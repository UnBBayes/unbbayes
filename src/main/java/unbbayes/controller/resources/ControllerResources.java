package unbbayes.controller.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.controller package. Localization = english.</p>
 * @author Rommel Novaes Carvalho
 * @author Michael Onishi
 * @author Shou Matsumoto
 * @author Laecio
 * @version 1.0
 * @since 05/04/2002
 */

public class ControllerResources extends ListResourceBundle {
	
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
	{	{"imageFileFilter","PNG (.png), JPEG (.jpg), GIF (.gif), BMP (.bmp)"},
		{"likelihoodName","Likelihood"},
		{"likelihoodException","There are only zeros!"},
		{"statusEvidenceProbabilistic","Total Evidence Probabilistic: "},
		{"statusEvidenceException","Inconsistent evidence or underflow was found"},
		{"statusError","Error!"},
		{"compileUnsupportedNodes","The selected inference algorithm cannot compile this network. It probably contains a type of node that the algorithm does not support (for example a continuous node)."},
		// MessageFormat, {0} the junction tree's name: what to do about a network that the algorithm can't calculate (#3847)
		{"distributionRefusedCompile","Open Global Option (the gear in the toolbar), choose \"{0}\" under Inference Algorithm and press Confirm. Then compile the network again."},
		{"distributionRefusedPropagate","Return to edit mode and open Global Option (the gear in the toolbar). Choose \"{0}\" under Inference Algorithm and press Confirm. Then compile the network again."},
		{"distributionRefusedChoose","\"{0}\" stays chosen."},
		{"compileAlgorithm","Selected algorithm:"},
		{"compileNodeTypes","Node types it does not support:"},
		{"printLogToolTip","Print compilation log"},
		{"previewLogToolTip","Print preview"},
		{"okButtonLabel"," Ok "},
		{"closeButtonLabel","Close"},
		{"statusTotalTime","Total Time: "},
		{"statusSeconds"," seconds"},
		{"stateProbabilisticName","State "},
		{"stateDecisionName","Action "},
		{"stateUtilityName","Utility "},
		{"firstStateProbabilisticName","false"},
		{"secondStateProbabilisticName","true"},
		{"newNodeName","Node_"},
		{"newNodeFullName","Node "},
		{"newNodeFirstState","yes"},
		{"newNodeSecondState","no"},
		{"firstStateDecisionName","Action 0"},
		{"nodeName","Node: "},
		
		// Error message
		{"noNodeSelectedError","A node must be selected."},
		
		//Barra de status
		{"statusLoadingKB","Loading knowledge base..."},
		{"statusSavingKB","Loading knowledge base..."},
		{"statusGeneratingSSBN","Generating SSBN..."},
		{"statusReady","Ready"},
		
		//MainController
		{"NewPNName","New BN"},
		{"newNetworkName","New network"},
		{"NewMSBNName","New MSBN"},
		
		{"probabilisticNodeName","C"},
		{"decisionNodeName","D"},
		{"utilityNodeName","U"},
		{"contextNodeName","CX"},
		{"residentNodeName","RX"},
		{"inputNodeName","IX"},
		{"ordinaryVariableName", "OX"}, 
		{"entityName", "EX"}, 			
		
		{"domainMFragName","DMFrag"},	
		{"findingMFragName","FMFrag"},				
		
		{"copiedNodeName","Copy of"},
		{"askTitle","Type a title for the net"},
		{"informationText","Information"},
		{"printException","Print Error: "},
		{"loadNetException","Error to load net file"},
		{"cancelOption","Cancel"},
		{"printerStatus","Printer Status"},
		{"initializingPrinter","Initializing printer..."},
		{"printingPage","Printing page "},
		{"previewButtonLabel","Previous"},
		{"nextButtonLabel","Next"},
		{"fitToPageButtonLabel","Fit to Page"},
		{"loading","Loading "},
		{"cancel","Cancel"},
		{"fitting","Fitting the network to your numbers\u2026 {0} s"},
		{"calculatingProbabilities","Calculating the probabilities\u2026 {0} s"},
		{"evidenceTakenBackTitle","Uncertain evidence taken back"},
		{"newProbabilitiesTakenBack","The new probabilities for {0} were taken back, because the algorithm chosen now reads such numbers as likelihoods. The other evidence stays. To use uncertain evidence again, enter likelihoods."},
		{"likelihoodsTakenBack","The likelihoods for {0} were taken back, because the algorithm chosen now reads such numbers as new probabilities. The other evidence stays. To use uncertain evidence again, enter new probabilities."},
		{"uncertainOfOldStatesTakenBack","The uncertain evidence for {0} was taken back, because states or nodes that it is about were changed. The other evidence stays."},
		{"uncertainBesideStateTakenBack","The uncertain evidence for {0} was taken back, because the algorithm chosen now cannot use it together with a state of the same node. The states and the other evidence stay."},
		{"fileEvidenceTitle","Evidence of the file"},
		{"fileEvidenceWaits","These beliefs don't count your evidence yet."},
		{"copyUsualSettings","This copy uses {0} with its usual settings."},
		{"copyOtherAlgorithm","This copy uses {0}, not {1}."},
		{"fileEvidenceEntered","{0,choice,1#1 finding|1<{0} findings} of the file entered."},
		{"fileEvidenceGone","The evidence of the file for {1} was not entered, because {0,choice,1#this node was|1<these nodes were} deleted or got other states after the file was opened."},
		{"fileEvidenceUnclear","The likelihoods of the file for {0} were not entered. The algorithm in the options does not take numbers as likelihoods. To count them, choose {1} with likelihood evidence there, and open the file again."},
		{"fileEvidenceImpossible","The evidence of the file is impossible in this network, so none of it was entered. The numbers shown do not include it."},
		{"fileEvidenceFailed","The evidence of the file was not entered: {0}"},
		{"fitStopping","Stopping\u2026"},
		{"fitCanceled","Canceled. Your evidence is as it was before."},
		{"of"," of "},
		{"numberFormatError","The value must be a real number."},
		

		{"JAXBExceptionFound", "Sintax error..."},
		
		/* Numeric attribute node */
		{"mean", "Mean"},
		{"stdDev", "Standard Dev"}, 
			
		/* Java helper */
		
		//Network Controller
		{"logDialogTitle", "Log"}, 
		
		//Result Dialog
		{"ResultDialog", "Result"}, 
		
		/* load/save */
		{"saveSucess", "File saved."},
		{"bnDontExists", "Failed: no active Bayesian Network."},
		{"msbnDontExists", "Failed: No active MSBN."},
		{"windowDontExists", "Failed: No active window."},
		{"sucess", "Success"}, 
		{"error", "Error"},
		{"loadHasError", "The file has been loaded with some errors"},
		{"withoutPosfixe", "The type of the file wasn't provided"},

		/* Likelihood Weighting Inference */
		{"sampleSizeInputMessage", "Please enter the sample size (number of trials)."},
		{"sampleSizeInputTitle", "Sample size"}, 
		{"sampleSizeInputError", "The sample size must be an integer number greater than zero."},
		{"likelihoodWeightingNotApplicableError", 
			"The Likelihood Weighting algorithm can only be used with \n" +
			"a Bayesian network. Please choose another algorithm."},
		
		/* Continuous Inference */
		{"continuousInferenceNotApplicableError", 
			"The inference algorithm for networks with continuous \n" +
			"nodes can only be used with a hybrid Bayesian network \n" +
			"(with at least one continuous node). Please choose \n" +
			"another algorithm."},
		
		/* Junction Tree Inference */
		{"junctionTreeNotApplicableError", 
			"The Junction Tree algorithm can only be used with a Bayesian \n" +
			"network or an influence diagram. Please choose another algorithm."},
			
		// file managing	
		{"cannotHandleFileFormat", "This module cannot handle this file format."},
		{"cannotHandleFileFormatExpected", "Expected format"},
		
		// Saving graph as image
		{"useTransparencyTitle", "Transparency"},
		{"useTransparencyMessage", "Do you want transparency?"},
		{"useShadowTitle", "Shadow"},
		{"useShadowMessage", "Do you want shadow?"},
		{"shadowSizeInputMessage", "Please, enter shadow's size.\n(It must be an integer)"},
		{"shadowSizeInputErrorTitle", "Shadow Size Error"},
		{"shadowSizeInputErrorMessage", "Input must be an integer."},
		{"shadowOpacityInputMessage", "Please, enter shadow's opacity.\n(It must be a number between 0 and 1)"},
		{"shadowOpacityInputErrorTitle", "Shadow Opacity Error"},
		{"shadowOpacityInputErrorMessage", "Input must be a number between 0 and 1."},
		{"wrongImageFormat", "Invalid format. Try jpg, png or bmp."},
		{"invalidImageName", "Invalid file name."},
		{"saveImageError", "Error trying to save image."},
				
		{"sizeOfLikelihoodException","The size of likelihood must be sufficient for filling the potentials of one of the states of the virtual evidence. "},
		{"expectedSize","Expected size: "},
		{"noCliqueForNodes","No clique was found for the following nodes: "},
		
		// soft evidence
		{"softEvidenceState","VirtualEvidence"},
		{"dummyState","DummyState"},
		
		{"duplicateName","Duplicate name"},
	};
	
}
