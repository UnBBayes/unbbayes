package unbbayes.gui.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.gui package. Localization = english.</p>
 * @author Rommel Novaes Carvalho, Michael Onishi
 * @version 1.0
 * @since 06/04/2002
 */

public class GuiResources extends ListResourceBundle {
 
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
		//Types of files
		{"fileDirectoryType","Directory"},
		{"fileARFFType","Arff file"},
		{"fileTXTType","TXT file"},
		{"fileNETType","Baysian Netwotk File NET"},
		{"fileGenericType","Generic File"},
		
		{"allNetFileFilter","All Supported Network Files"},
		{"textFileFilter","Text (.txt)"},
		{"fileUntitled","Untitled.txt"},
		
		//Titles of the file choosers
		{"saveTitle","Save"}, 
		{"openTitle","Open"}, 
		
		{"unbbayesTitle","UnBBayes"},
		{"internalError","Internal error... Please report it to the developers"},
		
		//main toll bar tips 
		{"newToolTip","New net"},
		{"newOobnToolTip", "New OOBN"}, 
		{"openToolTip","Open net"},
		{"saveToolTip","Save net"},
		{"learningToolTip","Learning mode"},
		{"metalToolTip","Metal Look And Feel"},
		{"motifToolTip","Motif Look And Feel"},
		{"windowsToolTip","Windows Look And Feel"},
		{"homeSystemToolTip","Home System Look And Feel"},
		{"tileToolTip","Organize windows from top to bottom"},
		{"tileHorizontallyToolTip","Organize windows side by side"},
		{"cascadeToolTip","Organize windows in cascade"},
		
		{"globalOptionTitle","Global Option"},
		{"hierarchyToolTip","Hierarchy definition"},
        
		{"usaName","USA"},
		{"chinaName","China"},
		{"japanName","Japan"},
		{"ukName","UK"},
		{"koreaName","Korea"},
		{"italyName","Italy"},
		{"canadaName","Canada"},
		{"brazilName","Brazil"},
		
		{"nodeName","Node: "},
		{"radiusLabel","Radius:"},
		{"radiusToolTip","Node radius"},
		{"netLabel","Net"},
		{"netToolTip","Net size"},
		{"probabilisticDescriptionNodeColorLabel","Description"},
		{"probabilisticDescriptionNodeColorToolTip","Select probabilistic description node color"},
		{"probabilisticExplanationNodeColorLabel","Explanation"},
		{"probabilisticExplanationNodeColorToolTip","Select probabilistic explanation node color"},
		{"decisionNodeColorLabel","Decision"},
		{"decisionNodeColorToolTip","Select decision node color"},
		{"utilityNodeColorLabel","Utility"},
		{"utilityNodeColorToolTip","Select utility node color"},
		{"nodeColorLabel","Node Color"},
                {"arcColor","Arc Color"},
                {"selectionColor","Selection Color"},
                {"backGroundColor","Background Color"},
                {"arcColorLabel","Arc"},
		{"arcColorToolTip","Select arc color"},
		{"selectionColorLabel","Selection"},
		{"selectionColorToolTip","Select selection color"},
		{"backgroundColorLabel","Background"},
		{"backgroundColorToolTip","Select background color"},
		{"edgeColor","Edge's color"},
		
		{"confirmLabel","Confirm"},
		{"confirmToolTip","Corfim modifications"},
		{"cancelLabel","Cancel"},
		{"cancelToolTip","Cancel modifications"},
		{"resetLabel","Reset"},
		{"resetToolTip","Reset default values"},
		{"decimalPatternTab","Decimal Pattern"},
		{"colorControllerTab","Color Controller"},
		{"sizeControllerTab","Size Controller"},
		{"logTab","Log"},
		{"miscellaneousTab","Miscellaneous"},
		{"createLogLabel","Create Log"},
		{"groupCPTHeaderLabel","Group headers of conditional probability tables"},
		{"floatingColumnLabel","Freeze 1st column of CPT (1st column will follow the scroll bar)"},
		{"descriptionLabelCheckBoxLabel","Use the 'description' field as the labels of the nodes"},
		{"usePagedCPTCheckBoxLabel","Use paged CPTs"},
		
		
		{"nodeGraphName","Node"},
		{"closeButton", "Close"},
		
		{"likelihoodName", "Likelihood"},
		
		{"LookAndFeelUnsupportedException","It does not support this LookAndFeel: "},
		{"LookAndFeelClassNotFoundException","This LookAndFeel class was not found: "},
		{"LookAndFeelInstantiationException","It was not possible to load this LookAndFeel: "},
		{"LookAndFeelIllegalAccessException","This LookAndFeel can not be used: "},
		{"nameError","Inacceptable name"},	
		{"operationFail","Operation was not accepted"},
		{"nameAlreadyExists","An object with this name already exists."},	
		{"objectEntityHasInstance","The selected entity contains instances. Remove them and try again."},
		{"error","Error..."},	
		{"argumentMissing","Missing arguments"},	
		{"stateUnmarked","State is not marked"},	
		
		{"loadNetException","Error to load net file"},
		{"JAXBExceptionFound", "Sintax error..."},
		{"SaveNetException", "Error trying to save the net"},
		{"saveSucess", "File saved"},
		
		{"helpToolTip","Open the UnBBayes user guide (website)"},
		{"propagateToolTip","Propagate evidence"},
		{"expandToolTip","Expand evidence tree"},
		{"collapseToolTip","Collapse evidence tree"},
		{"editToolTip","Return to edit mode"},
		{"logToolTip","Information about Compilation (Log)"},
		{"resetBeliefsToolTip","Reset beliefs"},
		{"removeEvidenceToolTip","Remove evidence of selected node"},
		{"printNetToolTip","Print graph"},
		{"previewNetToolTip","Print graph preview"},
		{"saveNetImageToolTip","Save graph as an image"},
		{"nameLabel", "Name:"}, 
		{"labelLabel", "Label:"}, 
		{"typeLabel", "Type:"}, 
		{"descriptionLabel","Description:"},
		{"ordereableLabel", "Is Ordenable"}, 
		{"evaluateToolTip","Evaluate probabilistic network"},
		{"compileToolTip","Compile Bayesian Network"},
		{"moreToolTip","Add state"},
		{"lessToolTip","Remove state"},
		{"arcToolTip","Insert edge"},
		{"continuousNodeLabel","Continuous variable"},
		{"continuousNodeInsertToolTip","Insert continuous variable"},
		{"probabilisticNodeInsertToolTip","Insert probabilistic variable"},
		{"decisionNodeInsertToolTip","Insert decision variable"},
		{"utilityNodeInsertToolTip","Insert utility variable"},
		{"contextNodeInsertToolTip","Insert Context Node"},
		{"inputNodeInsertToolTip","Insert Input Node"},
		{"residentNodeInsertToolTip","Insert Resident Node"},
		{"mFragInsertToolTip","Insert MFrag"},
		{"selectObjectToolTip","Select Object"},
		{"ordinaryVariableInsertToolTip","Insert Ordinary Variable"},
		{"inputActiveToolTip","Input Node Selected"},  
		{"mFragActiveToolTip","MFrag Selected"}, 		
		{"contextActiveToolTip","Context Node Selected"}, 
		{"residentActiveToolTip","Resident Node Selected"}, 		
		{"addArgumentToolTip","Add Argumment"}, 
		{"editFormulaToolTip","Edit formula"},		
		{"selectToolTip","Select various nodes and edges"},
		{"printTableToolTip","Print table"},
		{"previewTableToolTip","Print table preview"},
		{"saveTableImageToolTip","Save table as an image"},
		{"newEntityToolTip","Create new entity"},		
		{"delEntityToolTip","Delete entity"},
		{"newOVariableToolTip","Create new ord. variable"},
		{"delOVariableToolTip", "Delete ord. variable"}, 	
		{"newArgumentToolTip","Add new ord. variable to argument list"},
		{"delArgumentToolTip", "Remove ord. variable from argument list"}, 	
		{"downArgumentToolTip", "Add to argument list ord. variable selected"}, 
		{"mTheoryEditionTip", "Edit the MTheory"}, 	
		{"isGloballyExclusive", "Globally exclusive"},		
		{"resetToolTip", "Reset"},	
		{"deleteSelectedItemToolTip", "Delete Item"},	
		{"menuOpen", "Open"},	
		
		{"showMTheoryToolTip","Show MTheory tree"},	
		{"showEntitiesToolTip","Show entities of the MTheory"},
		{"showOVariablesToolTip","Show ord. variables of the MFrag"},			
		{"showEntityInstancesToolTip","Show entity instance editing pane"},			
		{"showFingingsToolTip","Show findings editing pane"},		
		
		{"executeQueryToolTip","Execute Query"},
		{"turnToSSBNModeToolTip","Turn to SSBN Mode"},
		{"clearKBToolTip","Clear Knowledge Base"},
		{"loadKBToolTip","Load Knowledge Base"},
		{"saveKBToolTip","Save Knowledge Base"},
		
		{"formula","Formula:"},	
		{"inputOf","Input of:"},	
		{"arguments", "Args: "}, 
		{"statusReadyLabel","Ready"},
		{"closeWhileCompilingTitle","Compilation running"},
		{"closeWhileCompilingMessage","The network is being compiled. Wait for the compilation to finish before closing this window."},
		{"closeMainWhileCompilingMessage","A network is being compiled. Wait for the compilation to finish before closing UnBBayes."},
		
		{"andToolTip", "'and' operator"}, 
		{"orToolTip", "'or' operator"},
		{"notToolTip", "'not' operator"},
		{"equalToToolTip", "'equal to' operator"},
		{"impliesToolTip", "'implies' operator"},
		{"iffToolTip", "'iff' operator"},
		{"forallToolTip", "'for all' quantifier"},
		{"existsToolTip", "'exists' quantifier"},		
		
		
		
		//Titles for tab panel
		{"ResidentTabTitle", "Resident Node"}, 
		{"InputTabTitle", "Input Node"}, 
		{"ContextTabTitle", "Context Node"}, 
		{"MTheoryTreeTitle", "MTheory Tree"}, 
		{"EntityTitle", "Entity"}, 
		{"OVariableTitle", "Ord. Variable"}, 
		{"ArgumentTitle", "Arguments"}, 
		{"StatesTitle", "States"}, 	
		{"FathersTitle", "Parent Nodes"}, 		
		{"AddFinding", "Finding"}, 	
		
		//Label for buttons of tab selection
		/* Don't use names with more than fifteen letters */
		{"MTheoryButton", "MTheory"}, 
		{"ResidentButton", "Resident"}, 
		{"NodesTitle", "Nodes"}, 	
		{"InputButton", "Input"}, 
		{"ContextButton", "Context"}, 
		{"MFragButton", "MFrag"}, 	
		{"ArgumentsButton", "Arguments"}, 			
		{"OrdVariableButton", "Variable"}, 
		
		{"whithotMFragActive","No active MFrag"},			
		{"previewTitle","Preview"},
		{"filesText"," files"},
		{"aprendizagemTitle","Edit the Learned Network"},
		{"calculateProbabilitiesFromLearningToEditMode","Rebuild net structure and return to edit mode"},
        {"fileMenu","File"},
        {"lafMenu","Look and Feel"},
        {"viewMenu","View"},
        {"recentFilesMenu","Recent Files"},
        {"tbMenu","Toolbars"},
        {"showGridItem","Show Grid"},
        {"zoomInItem","Zoom In"},
        {"zoomOutItem","Zoom Out"},
        {"actualSizeItem","Actual Size"},
        {"zoomToFitItem","Zoom to Fit"},
        {"zoomIndicatorToolTip","Zoom level. Click to go back to 100%."},
        {"cptColumnSumWarning","This column sums to {0}, not 1."},
        {"evidenceTreeOrderMenu","Evidence Tree Order"},
        {"evidenceTreeOrderGraph","Graph Position"},
        {"evidenceTreeOrderAlphabetical","Alphabetical"},
        {"evidenceTreeOrderEvidenceFirst","Evidence First"},
        {"evidenceTreeOrderFile","File Order"},
        {"toolsMenu","Tools"},
        {"samplingMenu","Sampling"},
        {"windowMenu","Window"},
        {"helpMenu","Help"},
        {"newMenu","New..."},
        {"newBN", "BN"},
        {"newOOBN","New OOBN"},
        {"openItem","Open..."},
        {"galleryOpenItem","Open from Gallery..."},
        {"galleryOpenItemMn","G"},
        {"galleryTitle","Open from Gallery"},
        {"gallerySearch","Search models..."},
        {"galleryAModel","A gallery model"},
        {"galleryAUrl","A URL"},
        {"galleryUrlWarning","A file from any address opens without a check."},
        {"galleryDownloadNote","Downloaded from the source on this computer, then checked."},
        {"galleryOpen","Open"},
        {"galleryCancel","Cancel"},
        {"galleryTryAgain","Try again"},
        {"galleryNodesArcs","{0} nodes - {1} arcs"},
        {"galleryModelBy","Model by"},
        {"gallerySource","Source"},
        {"galleryLicence","Licence"},
        {"galleryLicenceFiles","Files"},
        {"galleryLicencePages","Pages"},
        {"galleryNote","Note"},
        {"galleryDownloading","Downloading {0}..."},
        {"galleryChecking","Checking the file against its pinned SHA-256..."},
        {"galleryOpened","Opened {0}. Credit: {1}."},
        {"galleryErrOffline","No network connection."},
        {"galleryErrSourceDown","The source did not answer. Try again later, or open the model from its source page."},
        {"galleryErrChecksum","The file at the source is not the one UnBBayes expects, so nothing was opened. The source may have changed it."},
        {"galleryErrTooLarge","The file is larger than the limit, so nothing was opened."},
        {"galleryErrBadAddress","Only https addresses can be opened."},
        {"galleryErrUnreadable","The file could not be read as a network."},
        {"galleryErrOther","Could not open the model: {0}"},
        {"saveItem","Save"},
        {"saveAsItem","Save as..."},
        {"exitItem","Exit"},
        {"tbNewProject","New Project Toolbar"},
        {"tbFile","File Toolbar"},
        {"tbView","View Toolbar"},
        {"tbTools","Tools Toolbar"},
        {"tbWindow","Window Toolbar"},
        {"tbHelp","Help Toolbar"},
        {"tbPlugin","Plugin Toolbar"},
        {"editMenu","Edit"},
        {"editMenuMn","E"},
        {"undoItem","Undo"},
        {"redoItem","Redo"},
        {"cutItem","Cut"},
        {"copyItem","Copy"},
        {"pasteItem","Paste"},
        {"deleteItem","Delete"},
        {"addNodeEdit","Add Node"},
        {"addArcEdit","Add Arc"},
        {"moveEdit","Move"},
        {"resizeEdit","Resize"},
        {"renameEdit","Rename"},
        {"editDescriptionEdit","Edit Description"},
        {"addStateEdit","Add State"},
        {"removeStateEdit","Remove State"},
        {"renameStateEdit","Rename State"},
        {"editTableEdit","Edit Table"},
        {"tableFunctionEdit","Apply Table Function"},
        {"selectAllItem","Select All"},
        {"pasteWarningTitle","Paste"},
        {"pasteMissingParents","{0} is not linked to {1}, which is not in this network. Its table now averages over {1}."},
        {"pasteUnsupportedNode","{0} was not pasted: this kind of node cannot be copied yet."},
        {"lightThemeItem","Light"},
        {"darkThemeItem","Dark"},
        {"systemThemeItem","Match System"},
        {"lightThemeToolTip","Light theme"},
        {"darkThemeToolTip","Dark theme"},
        {"metalItem","Metal"},
        {"motifItem","Motif"},
        {"windowsItem","Home"},
        {"learningItem","Learning"},
        {"tanItem","TAN"},
        {"banItem","BAN"},
        {"logicItem","Logic"},
        {"likelihoodWeightingItem","Likelihood Weighting"},
        {"gibbsItem","Gibbs"},
        {"ILearningItem","Incremental Learning"},
        {"MetaphorItem","Metaphor"},
        {"MedicalMetaphorItem","Medical Metaphor"},
        {"UnBMinerItem","UnBMiner"},
        {"cascadeItem","Cascade"},
        {"tileItem","Tile top to bottom"},
        {"tileHorizontallyItem","Tile side by side"},
        {"helpItem","User guide"},
        {"docsNotOpened","No web browser could be opened. The user guide is at:"},
        {"docsNotOpenedTitle","User guide"},
        {"aboutItem","About UnBBayes"},
        
        {"recentFilesMn", "R"},
        {"fileMenuMn","F"},
        {"newMenuMn","N"},
        {"lafMenuMn","L"},
        {"viewMenuMn","V"},
        {"tbMenuMn","T"},
        {"showGridItemMn","G"},
        {"zoomInItemMn","I"},
        {"zoomOutItemMn","O"},
        {"actualSizeItemMn","A"},
        {"zoomToFitItemMn","F"},
        {"evidenceTreeOrderMenuMn","E"},
        {"evidenceTreeOrderGraphMn","P"},
        {"evidenceTreeOrderAlphabeticalMn","A"},
        {"evidenceTreeOrderEvidenceFirstMn","E"},
        {"evidenceTreeOrderFileMn","F"},
        {"toolsMenuMn","T"},
        {"windowMenuMn","W"},
        {"helpMenuMn","H"},
        {"newItemMn","N"},
        {"openItemMn","O"},
        {"saveItemMn","S"},
        {"saveAsItemMn","I"},
        {"exitItemMn","X"},
        {"metalItemMn","M"},
        {"motifItemMn","O"},
        {"windowsItemMn","H"},
        {"cascadeItemMn","C"},
        {"tileItemMn","T"},
        {"tileHorizontallyItemMn","S"},
        {"helpItemMn","U"},
        {"aboutItemMn","A"},
        {"newBNMn","B"},
        {"newOOBNMn","O"},
        
        {"learningItemMn","L"},
        {"tanItemMn","T"},
        {"banItemMn","B"},
        {"ILearningItemMn","I"},
        
        {"logicItemMn","L"},
        {"likelihoodWeightingItemMn","W"},
        {"gibbsItemMn","G"},
 
        {"operationError","Operation Error"},        
        {"oVariableAlreadyIsArgumentError","Ord. Variable is already an argument of this node!"},
        {"properties","Properties..."},
        {"nameException","Name Error"},
        {"nameDuplicated", "The name already exists..."}, 
        {"nameReserved", "Name is a reserved word."},
        {"nameEmpty","The name cannot be empty"},
        {"nameError","The name must be non-empty, and shall contain only letters, numbers, and underscores."},
        {"descriptionError","The description must have only letters, numbers, parenthesis, punctuations and spaces."}, 
        
        /* Resident Panel */
        {"stateEditionTip", "Edit States"}, 
        {"argumentEditionTip", "Edit Arguments"}, 
        {"tableEditionTip", "Edit Table"}, 
        {"existentStatesDialogTip", "Existent States"}, 
        
        {"addSelectedStatesTip", "Add selected states"}, 
        
        /* Input Panel */
        {"inputOf", "Origin node"}, 
        
        /* Arguments Typed Pane */
        {"nodeLabel", "Node"}, 
        {"openTip", "Open"}, 
        
        /* Formula Pane */
        {"addOVariableTip", "Add ordinary variable"}, 
        {"addNodeTip", "Add node"}, 
        {"addEntityTip", "Add entity"}, 
        {"addSkolenTip", "Add skolen"}, 
        
        /* Query Panel*/
        {"queryPanelTitle","Query"}, 
        {"queryBtnBack","Back"}, 
        {"queryBtnSelect","Select"},
        {"queryBtnExecute","Execute"},
        
        {"argumentFault","Incomplete arguments. Query should not be executed."}, 
        {"inconsistentArgument","Inconsistent arguments. Query should not be executed."},         
        {"selectOneVariable","Select a random variable:"}, 
        {"selectArgsValues","Select the arguments' values:"}, 
        
        /* Findings Panel */
        {"stateLabel","State:"}, 
        {"booleanLabel","Boolean"}, 
        {"categoricalLabel","Categorical"}, 
        
        /* Randon Variable Finding Panel */
        {"editNodeFindingTip","Edit findings of selected node"}, 
        {"removeFindingTip","Remove selected finding"}, 
        {"backToNodeSelectionTip","Back to node selection pane"}, 
        {"addFindingTip","Add finding"}, 
        
        /* FormulaTreeConstructionException */
        {"notOperator", "Operator is not acceptable at this position"},  
		
		{"sucess", "Success"}, 
		{"error", "Error"},
        
		/* Tips for buttons of the table edition */
		{"clear", "clear"}, 
		{"ifAny", "if any"}, 
		{"ifAll", "if all"}, 
		{"else", "else"}, 
		{"default", "default"}, 
		{"equal", " = "}, 
		{"and", " & "}, 
		{"or", " | "}, 
		{"not", " ~ "}, 
		{"card", "card"}, 
		{"max", "max"}, 
		{"min", "min"}, 
		
		{"deleteTip", "Delete selected text"}, 
		{"anyTip", "Insert statement \"If any\""}, 
		{"allTip", "Insert statement \"If all\""}, 
		{"defaultTip", "Insert statement \"default probability\""}, 
		{"elseTip", "Insert \"else\""}, 
		{"equalTip", "Insert equal operator"}, 
		{"andTip", "Insert statement AND"}, 
		{"orTip", "Insert statement OR"}, 
		{"notTip", "Insert statement NOT"}, 
		{"cadinalityTip", "Insert statement CARDINALITY"}, 
		{"maxTip", "Insert statement MAX"}, 
		{"minTip", "Insert statement MIN"}, 
		{"saveTip", "Save the table"}, 
		{"statesTip", "Show states of the node"}, 
		{"fatherTip", "Show parents of the node"}, 
		{"argTip", "Show arguments of the node"}, 
		{"exitTip", "Exit whithout save"}, 
		{"compileCPTTip", "Compile table"},
		{"saveCPTTip", "Save table"},
		{"exitCPTTip", "Close table"},
		{"fatherCPTTip", "Open list of parents/parents' states"},
		{"argumentCPTTip", "Open list of arguments"},
		{"statesCPTTip", "Open list of states of this node"},
		
		{"position", "Position"},
		
		/* CPT Edition messages */
		{"compileCPT", "Compile"},
		{"saveCPT", "Save"},
		{"exitCPT", "Exit"},
		{"fatherCPT", "Parents"},
		{"argumentCPT", "Arguments"},
		{"statesCPT", "States"},
		
		{"CptSaveOK", "Table successfully saved"},
		{"CptCompileOK", "Table successfully compiled"},
		
		{"apply", "Apply"},
		
		
		/* Edition of states */
		{"insertBooleanStates", "Insert boolean states"}, 
		{"categoryStatesTip", "Insert category states"}, 
		{"objectStatesTip", "Insert object entity states"}, 
		{"booleanStatesTip", "Insert boolean states"}, 
		{"addStateTip", "Add state(s)"}, 
		{"removeState", "Remove state(s)"}, 
		{"addPreDefinedState", "Add a pre-defined state"}, 
		{"confirmation", "Confirmation"}, 
		{"warningDeletStates", "The previous states will be removed. Are you sure you want to proceed with this operation?"},
		
		
		
		/* Aboult pane */
		{"AboultPane" , "About"},			
		
		{"ReadLicense" , "License"},
		{"Features" , "Features"},
		{"VersionHistory" , "History"},
		{"CloseAboultPane" , "Close"},
		
		{"Collaborators" , "Collaborators"},
		{"Version" , "Version"},	
		{"Buildid" , "Build ID"},	
		
		{"stableStatusAlpha" , "Alpha"},	
		{"stableStatusBeta" , "Beta"},	
		{"stableStatusStable" , "Stable"},	
	
		//Warning panel
		{"warningFound" , "Warnings"},	
		{"openWarningDialogToolTip" , "Open warning list"},
		{"nodeCause" , "Warning during evaluation of node"},
		
		//SSBN panel
		{"saveSSBNToolTip" , "Save generated SSBN"},
		{"openWarningDialogToolTip" , "Open warning list"},
		
        //Splash loader */
		{"loading" , "loading"},
		
		/* Inference Algorithm Option Pane */
		{"algorithmTab" , "Inference Algorithm"},
		{"junctionTreeAlgorithmName" , "Junction Tree"},
		{"likelihoodWeightingAlgorithmName" , "Likelihood Weighting"},
		{"gibbsAlgorithmName" , "Gibbs"},
		{"gaussianMixtureAlgorithmName" , "Gaussian Mixture"},
		
		/* Continuous Normal Distribution Pane */
		{"meanLabel" , "Mean"},
		{"varianceLabel" , "Variance"},
		{"constantLabel" , "k"},
		{"followsLabel" , "~"},
		{"normalFunctionLabel" , "N(mean,variance)"},
		{"continuousNormalDistributionParamError" , "The values must be real numbers."},
		

		/* Plugin Support */
		{"pluginMenu" , "Plugins"},
		{"newPlugin" , "New "},
		{"reloadPlugin" , "Reload Plugins"},
		{"reloadPluginToolTip" , "Refresh loaded plugins, located at \"plugins\" folder."},
		{"noModuleDesktop" , "This module/plugin has no associated java desktop environment."},
		{"unsupportedGraphFormat" , "This format is not supported by this module/plugin."},
		{"moduleLoadingError" , "An error has occurred while loading a module/plugin. "},
		{"moduleConflict" , "There was a conflict between modules/plugins"},
		{"moduleConflictMessage" , "More than one module/plugin can handle this element. Choose one."},
		
		// list of modules/plugins which are already incorporated into core
		{"PNModuleName" , "Probabilistic Network"},
		
		
		{"sampleSizeInputMessage", "Please enter the sample size (number of trials)."},
//		{"sampleSizeInputTitle", "Sample size"}, 
		{"algorithmParameters", "Parameters for the algorithm"},
		{"availableAlgorithms", "Available algorithms"},
		
		{"selectNodeType", "Select a type of node"},
		
		{"CPFTableTitle", "Table"},
		{"CPFTableToolTip", "Edit the conditional probability using a table"},
		

		{"IOConflictTitle", "I/O extension conflict"},
		{"IOConflictMessage", "More than one I/O component can handle this file extension. Please, choose one."},
		
		// log dialogue
		{"printLogToolTip", "Print this log"},
		{"previewLogToolTip", "Preview the log"},
		{"closeButtonLabel", "Close the log"},
		{"logDialogTitle", "System Log"},
		{"printException", "Error while printing"},
		
		// plugin dependency logs
		{"pluginDependencyLogTitle", "Plugin dependency error"},
		{"pluginDependencyLogKeyMessage", "Could not solve the following plugins' dependencies:"},
		{"pluginDependencyLogID", "Plugin ID: "},
		{"pluginDependencyLogDependencies", "Unsolved dependencies: "},
		{"pluginDependencyLogPleaseCheck", "Please, add these dependencies into your plugins folder."},
		
		{"addNodeInConditionalEvidence","Add other nodes in the clique as an assumption in a conditional soft evidence"},
		{"removeNodeInConditionalEvidence","Delete last condition"},
		{"addConditionsSoftEvidence","Conditions: "},
		{"softEvidence","Change probabilities to edit soft evidence"},
		
		
		{"searchNodeToolTip","Search for a node (Ctrl + F)"},
		{"regexSearch","Regular expression search"},
		
		{"resizeCanvasToolTip","Expand canvas size"},
		
		{"filterNodeToolTip", "Filter Node (Ctrl + L)"},
		
		{"evaluationUnsampledTargetStates", "Never sampled: {0}. Raise the sample size."},
		{"evaluationUnsampledTargetStatesToolTip", "These target states did not occur in any trial: their confusion matrix columns are zeros instead of estimates, the PCC is too low and the error cannot be estimated."},
		
		// Evaluation dialog, unbbayes.evaluation.gui.EvaluationPane and its controller (#74)
		{"evaluationTitle", "Evaluation"},
		{"evaluationSampleSize", "Sample Size:"},
		{"evaluationError", "Error:"},
		{"evaluationRun", "Run"},
		{"evaluationCancel", "Cancel"},
		{"evaluationPCC", "Probability of Correct Classification:"},
		{"evaluationNodeColumn", "Node"},
		{"evaluationTargetColumn", "Target"},
		{"evaluationEvidenceColumn", "Evidence"},
		{"evaluationCostColumn", "Cost"},
		{"evaluationConditionColumn", "Condition"},
		{"evaluationMPCCColumn", "MPCC (%)"},
		{"evaluationMPCCColumnToolTip", "Marginal PCC (%)"},
		{"evaluationMIColumn", "MI (%)"},
		{"evaluationMIColumnToolTip", "Marginal Improvement (%)"},
		{"evaluationIPCCColumn", "IPCC (%)"},
		{"evaluationIPCCColumnToolTip", "Individual PCC (%)"},
		{"evaluationMarginalCostColumn", "Marginal Cost"},
		{"evaluationMarginalCostColumnToolTip", "Individual Marginal Cost"},
		{"evaluationSampleSizeNotPositive", "Sample size has to be greater than 0."},
		{"evaluationNoTargetNode", "There must be at least one target node selected."},
		{"evaluationNoEvidenceNode", "There must be at least one evidence node selected."},
		{"evaluationValidationErrorTitle", "Validation Error"},
		{"evaluationErrorTitle", "Evaluation Error"},
		{"evaluationNotProbabilisticNetwork", "Evaluation can only be done in probabilistic networks."},
		{"evaluationNoDecisionNodes", "Evaluation works on Bayesian networks only; this network has decision or utility nodes."},
		
		// non-fatal problems found when opening a file (issue #116)
		{"loadWarningsTitle", "Opened with warnings: {0}"},
		{"loadWarningsMessage", "{0} was opened, but {1,choice,1#1 problem was|1<{1} problems were} found. Please check the network:"},
		{"loadWarningsStatus", "Opened with {0,choice,1#1 warning|1<{0} warnings}"},
		{"loadWarningsClose", "Close"},
		{"loadWarningsCopy", "Copy"},
		{"loadWarningsCopyToolTip", "Copy the warnings to the clipboard"},
	};
}