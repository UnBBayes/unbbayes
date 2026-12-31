package unbbayes.datamining.gui.c45.resources;

import java.util.ListResourceBundle;

import javax.swing.KeyStroke;

public class DecisiontreeResource extends ListResourceBundle 
{
	public Object[][] getContents() 
	{
		return contents;
	}
	
	static final Object[][] contents = 
	{
		// Window titles and status texts that used to be hard-coded (#517)
		{"windowTitle","C4.5 Classifier"},
		{"treeWindowTitle","C4.5 Decision Tree - "},
		{"modelWindowTitle","C4.5 Decision Tree - Model "},
		{"operationCancelled","Operation cancelled"},

		// Decision Tree Main
		{"open","Open ..."},
		{"build","Learn Decision Tree"},
		{"preferences","Preferences"},
		{"file","File"},
		{"help","Help"},
		{"about","About ..."},
		{"openTooltip","Open a file"},
		{"buildTooltip","Learn a decision tree"},
		{"exit","Exit"},
		{"nullPointerException","File invalid: "},
		{"fileNotFoundException","File not found: "},
		{"ioException1","Problem opening "},
		{"ioException2"," as a arff file."},
		{"result1","Processing file:\t"},
		{"result2","Instances number:\t"},
		{"result3","Attributes number:\t"},
		{"result4","Attributes:\t"},
		{"result5","Class:\t\t"},
		{"fileMnemonic",Character.valueOf('F')},
		{"openMnemonic",Character.valueOf('O')},
		{"helpMnemonic",Character.valueOf('H')},
		{"aboutMnemonic",Character.valueOf('A')},
		{"exitMnemonic",Character.valueOf('X')},
		{"buildMnemonic",Character.valueOf('D')},
		{"helpTopicsMnemonic",Character.valueOf('E')},
		{"learnMnemonic",Character.valueOf('L')},
		{"saveModelMnemonic",Character.valueOf('S')},
		{"openModelMnemonic",Character.valueOf('M')},
        {"openAccelerator", KeyStroke.getKeyStroke(79, java.awt.event.KeyEvent.CTRL_MASK, false)},
		{"buildAccelerator", KeyStroke.getKeyStroke(66, java.awt.event.KeyEvent.CTRL_MASK, false)},
		{"helpTopics","Help Topics"},
		{"numericAttributesException","Can't handle numeric attributes - Discretization needed"},
		{"saveModel","Save Model ..."},
		{"learn","Learning"},
		{"openModel","Open Model ..."},
		{"callHelpFile","Call help file"},
		{"openAModel","Open a model"},
		{"saveAModel","Save a model"},
		{"inference","Inference"},
        {"attributes","Attributes"},
		{"error1","Error= "},
		{"openFile","Open File"},
		{"fileExtensionNotKnown"," File extension not known."},
		{"fileOpenedSuccessfully","File opened successfully"},
		{"exception","Exception "},
		{"id3Learn","ID3 learning successful"},
		{"welcome","Welcome"},
		{"openModel2","Open Model"},
		{"modelOpenedSuccessfully","Model opened successfully"},
		{"errorWritingFile","Error writing file "},
		//Induction Panel
		{"messages","Messages"},
		{"selectedNode","Selected node: "},
		{"leaf","\tReached leaf: "},
		{"back","Back"},
		{"backMnemonic",Character.valueOf('B')},
		{"return","\nUser returns a level in the tree\nLast option was "},
		//Decision Tree Options
		{"cancel","Cancel"},
		{"gainRatio1","Gain Ratio"},
		{"gainRatio2","Use gain ratio in learning"},
		{"prunning1","Prunning"},
		{"prunning2","Prune the tree"},
		{"verbosity1","Verbosity"},
		{"verbosity2","Verbosity level:"},
		{"confidenceLevel","Confidence level:"},
	};
}
