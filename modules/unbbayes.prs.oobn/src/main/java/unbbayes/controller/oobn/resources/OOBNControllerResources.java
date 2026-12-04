package unbbayes.controller.oobn.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.controller.oobn package. Localization = english.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 16/11/2008
 */

public class OOBNControllerResources extends ListResourceBundle {
	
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
		{"statusEvidenceException","Evidence is not consistent, or there was some underflow"},
		{"statusError","Error!"},
		{"printLogToolTip","Print compilation log"},
		{"previewLogToolTip","Print preview"},
		{"okButtonLabel"," Ok "},
		{"closeButtonLabel","Close"},
		{"statusTotalTime","Total Time: "},
		{"statusSeconds"," seconds"},
		{"stateProbabilisticName","State "},
		{"stateDecisionName","Action "},
		{"stateUtilityName","Utility "},
		{"firstStateProbabilisticName","State 0"},
		{"firstStateDecisionName","Action 0"},
		{"nodeName","Node: "},
		
		//status
		{"statusLoadingKB","Loading knowledge base..."},
		{"statusSavingKB","Loading knowledge base..."},
		{"statusGeneratingSSBN","Generating SSBN..."},
		{"statusReady","Ready"},
		{"statusEdittingClass","You are editting class: "},
		
		
		//MainController
		{"NewPNName","New BN"},
		{"NewMSBNName","New MSBN"},
		{"NewOOBNName","NewOOBN"},
		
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
		{"previewButtonLabel","Preview"},
		{"nextButtonLabel","Next"},
		{"fitToPageButtonLabel","Fit to Page"},
		{"loading","Loading "},
		{"cancel","Cancel"},
		{"of"," of "},
		{"numberFormatError","The value must be a real number."},
		

		{"JAXBExceptionFound", "Sintaxe error..."},
		
		/* Numeric attribute node */
		{"mean", "Mean"},
		{"stdDev", "Standard Dev"}, 
			
		/* Java helper */
		{"helperDialogTitle", "Help"},
		
		//Network Controller
		{"logDialogTitle", "Log"}, 
		
		//Result Dialog
		{"ResultDialog", "Result"}, 
		
		/* load/save */
		{"saveSucess", "File saved"},
		{"bnDontExists", "Failed: no active Bayesian Network"},
		{"msbnDontExists", "Failed: No active MSBN"},
		{"sucess", "Sucess"}, 
		{"error", "Error"},
		{"loadHasError", "The file has been loaded with some errors"},
		{"withoutPosfixe", "The type of the file wasn't provided"},

		/* Likelihood Weighting Inference */
		{"sampleSizeInputMessage", "Please enter the sample size (number of trials)."},
		{"sampleSizeInputTitle", "Sample size"}, 
		{"sampleSizeInputError", "The sample size must be an integer number greater than zero."},
		{"likelihoodWeightingNotApplicableError", "The Likelihood Weighting algorithm can only be used with a Bayesian network. Please choose another algorithm."},
		
		
		// OOBN controller's error messages
		
		{"OOBNClassCycle", "An OOBN class cannot contain itself"},
		
	};
}

