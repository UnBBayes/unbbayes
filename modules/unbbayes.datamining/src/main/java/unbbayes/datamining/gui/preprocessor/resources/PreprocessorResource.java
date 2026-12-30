package unbbayes.datamining.gui.preprocessor.resources;

import java.util.ListResourceBundle;

public class PreprocessorResource extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}
	static final Object[][] contents = {
		// Discretize window, which used to be in Portuguese in every language (#517)
		{"discretizeWindowTitle","Discretize"},
		{"chooseFile","Choose file"},
		{"discretizeButton","Discretize"},
		{"saveNewFile","Save new file..."},
		{"discretizationType","Discretization type"},
		{"dependentVariable","Dependent variable"},
		{"discretizationTypeTip","Choose the type of discretization to apply"},
		{"considerWeight","Consider weight"},
		{"overallWeight","Overall weight"},
		{"acceptLossUpTo","Accept loss up to"},
		{"discretizeIdle","Stopped"},
		{"discretizeDone","Done"},
		{"multipleDiscretization","Multiple"},

		// Window titles and status texts that used to be hard-coded (#517)
		{"windowTitle","Instances Preprocessor"},
		{"operationCancelled","Operation cancelled"},

	// PreprocessorMain
		{"selectProgram","Select Program"},
		{"help","Help"},
	{"file","File"},
		{"helpTopics","Help Topics"},
		{"openFile","Open File"},
		{"saveFile","Save File"},
		{"saveTrainingFile","Save Training File"},
		{"saveTestFile","Save Test File"},
		{"status","Status"},
		{"welcome","Welcome"},
		{"open","Open..."},
		{"save","Save..."},
		{"fileTestTraining","Create Test and Training Sets..."},
		{"sample","Create Sample..."},
		{"exit","Exit"},
		{"preprocess","Preprocess"},
	{"errorException","Error= "},
	{"fileOpened","File opened successfully"},
	{"fileTestTrainingCreated","Test and training set created successfully"},
	{"sampleCreated","Sample created successfully"},
	{"preprocessorTitle","Instances Preprocessor - "},
	{"errorDB","Error in data base: "},
	{"fileNotFound","File not found: "},
	{"errorOpen","Error opening file: "},
	{"error","Error"},
	{"fileMnemonic",Character.valueOf('F')},
		{"helpMnemonic",Character.valueOf('H')},
		{"helpTopicsMnemonic",Character.valueOf('E')},
		{"openMnemonic",Character.valueOf('O')},
		{"saveMnemonic",Character.valueOf('S')},
		{"fileTestTrainingMnemonic",Character.valueOf('C')},
		{"sampleMnemonic",Character.valueOf('P')},
		{"fileExitMnemonic",Character.valueOf('X')},
		// PreprocessPanel
		{"continuousAttributes","Continuous attributes"},
	{"attributeInfo","Attribute info for base relation"},
	{"fileAttributes","Attributes in file"},
	{"file","File"},
	{"attributes","Attributes: "},
	{"instances","Instances: "},
	{"none","None"},
	{"relation","Relation: "},
	{"name","Name: "},
	{"distinct","Distinct: "},
	{"missing","Missing: "},
	{"type","Type: "},
	{"discretizeAttribute","Discretize attribute ..."},
	{"sampleAttribute","Sample attribute ..."},
	{"instancesEditor","Instances Editor from Selected Attributes"},
	{"selectedAttributes","Only selected attributes will be used by Instances Editor"},
	{"label","Label"},
	{"count","Count"},
	{"statistic","Statistic"},
	{"value","Value"},
	{"minimum","Minimum"},
	{"maximum","Maximum"},
	{"mean","Mean"},
	{"stdDev","StdDev"},
	{"nominal","Nominal"},
	{"numeric","Numeric"},
	{"compactedFile","Use compact count format?"},
	{"noAttributeSelected","No attribute selected"},
		// AttributeSelectionPanel
		{"name2","Name"},
	{"selectedAttributes","Only selected attributes will be used by Instances Editor"},
		};
}