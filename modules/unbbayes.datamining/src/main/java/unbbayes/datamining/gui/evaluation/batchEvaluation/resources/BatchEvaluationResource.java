package unbbayes.datamining.gui.evaluation.batchEvaluation.resources;

import java.util.ListResourceBundle;

public class BatchEvaluationResource extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		/*********************************************************************/
		/* BatchEvaluationMain */
		{"mainTitle", "Batch Evaluation"},
		{"selectProgram", "Select Program"},
		{"file", "File"},
		{"openScript", "Open script"},
		{"saveScript", "Save script"},
		{"runScript", "Run script"},
		{"help", "Help"},
		{"helpTopics", "Help Topics"},
		{"status", "Status"},
		{"welcome", "Welcome"},
		{"exit", "Exit"},
		
		{"fileMnemonic", Character.valueOf('F')},
		{"helpMnemonic", Character.valueOf('H')},
		{"helpTopicsMnemonic", Character.valueOf('T')},
		{"fileExitMnemonic", Character.valueOf('E')},
		{"openScriptMnemonic", Character.valueOf('O')},
		{"saveScriptMnemonic", Character.valueOf('S')},
		{"runScriptMnemonic", Character.valueOf('R')},

		/* Open and save script dialog window */
		{"openScriptDialog", "Open script"},
		{"saveScriptDialog", "Save script"},
		{"runScriptDialog", "Run script"},
		{"openScriptSuccessDialog", "Script opened successfuly"},
		{"saveScriptSuccessDialog", "Script saved successfuly"},
		{"canceledDialog", "Canceled by user"},
		{"scriptFilterText", "BatchEvaluationScriptFiles (*.bes)"},
		
		/* Error messages */
		{"runScriptError", "Error running script!"},
		
		/* Success messages */
		{"runScriptRunning", "Running script. Please wait!"},
		{"runScriptSuccess", "Script finalized successfuly!"},
		
		
		
		/*********************************************************************/
		/* Datasets tab */
		{"datasetsTabTitle", "Choose datasets"},
		{"newButtonText", "New"},
		{"deleteButtonText", "Delete"},
		{"editButtonText", "Edit"},
		{"detailsButtonText", "Details"},
		
		{"openDatasetDialog", "Add dataset file"},
		{"openDatasetSuccessDialog", "Datasets added successfuly"},

		
		
		/*********************************************************************/
		/* InitializePreprocessors tab */
		{"preprocessorsTabTitle", "Choose preprocessors"},
		{"configurationButtonText", "Config"},
		{"preprocessorsOptionsTitle", "Set preprocessor options"},
		
		
		
		/*********************************************************************/
		/* InitializePreprocessors Config */
		{"ratio", "Ratio"},
		{"cluster", "Cluster"},
		{"oversamplingThreshold", "Oversampling threshold"},
		{"positiveThreshold", "Positive threshold"},
		{"negativeThreshold", "Negative threshold"},
		{"cleanType", "Cleaning options"},
		{"cleanActivated", "Activated"},
		{"cleanDeactivated", "Deactivated"},
		{"cleanBoth", "Both"},
		{"start", "Start"},
		{"end", "End"},
		{"step", "Step"},
		
		
		
		/*********************************************************************/
		/* Classifiers tab */
		{"classifiersTabTitle", "Choose classifiers"},
		
		
		
		/*********************************************************************/
		/* Evaluations tab */
		{"evaluationsTabTitle", "Choose evaluations"},
		
		
		
		/*********************************************************************/
		/* Log tab */
		{"logTabTitle", "Log"},
		{"copyButtonText", "Copy"},
		{"clearButtonText", "Clear"},
	};
}