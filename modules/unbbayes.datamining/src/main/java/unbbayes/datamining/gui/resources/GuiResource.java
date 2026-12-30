package unbbayes.datamining.gui.resources;

import java.util.ListResourceBundle;

public class GuiResource extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}
	static final Object[][] contents = {
	// Invoker Main
	{"id3Classifier","ID3 Classifier"},
	{"naiveBayesClassifier","Naive Bayes Classifier"},
	{"evaluation","Evaluation"},
	{"batchEvaluation","Batch Evaluation"},
	{"cnmClassifier","Combinatorial Neural Model"},
	{"c45Classifier","C4.5 Classifier"},
	{"bayesianLearning","Bayesian Learning"},
	{"neuralNetwork","Neural Network"},
	{"discretize","Discretize"},
	{"lookAndFeel","Look and Feel"},
	{"window","Window"},
	{"view","View"},
	{"toolsbar","Tools Bar"},	
	{"help","Help"},
	{"helpTopics","Help Topics"},
	{"cascade","Cascade"},
	{"tile","Tile"},
	{"english","English"},
	{"portuguese","Portuguese"},
	{"globalOptions","Global Options"},
	{"preferences","Preferences..."},
	
	{"tbPreferences","Global Options Tools Bar"},
	{"tbView","View Tools Bar"},
	{"tbWindow","Window Tools Bar"},
	{"tbHelp","Help Tools Bar"},	

	
	{"id3Mnemonic",Character.valueOf('I')},
	{"naiveBayesMnemonic",Character.valueOf('N')},
	{"evaluationMnemonic",Character.valueOf('E')},
	{"batchEvaluationMnemonic",Character.valueOf('a')},
	{"languageMnemonic",Character.valueOf('L')},
	{"lafMnemonic",Character.valueOf('F')},
	{"windowMnemonic",Character.valueOf('W')},
	{"helpMnemonic",Character.valueOf('H')},
	{"helpTopicsMnemonic",Character.valueOf('T')},
	{"preferencesMnemonic",Character.valueOf('P')},
	{"globalOptionsMnemonic",Character.valueOf('G')},
	{"portugueseMnemonic",Character.valueOf('P')},
	{"englishMnemonic",Character.valueOf('E')},
	{"selectMnemonic",Character.valueOf('S')},
	{"preprocessorMnemonic",Character.valueOf('P')},
	{"cascadeMnemonic",Character.valueOf('C')},
	{"tileMnemonic",Character.valueOf('T')},
	{"viewMnemonic",Character.valueOf('V')},
	{"tbMenuMnemonic",Character.valueOf('B')},
	
	{"tbPreferencesMnemonic",Character.valueOf('G')},
	{"tbViewMnemonic",Character.valueOf('V')},
	{"tbWindowMnemonic",Character.valueOf('W')},
	{"tbHelpMnemonic",Character.valueOf('H')},
	
	{"selectProgram","Select Program"},
	{"instancesPreprocessor","Instances Preprocessor"},
	{"unsupportedLookAndFeelException","LookAndFeel not supported: "},
	{"classNotFoundException","LookAndFeel class not found: "},
	{"instanciationException","Can't load LookAndFeel: "},
	{"illegalAccessException","LookAndFeel can't be used: "},
	// Global Options
	{"globalOptions","Global Options"},
	{"defaultLanguage","Default Language"},
	{"defaultLookAndFeel","Default Look and Feel"},
	{"maximumNumber","Maximum number of states allowed"},
	{"cancel","Cancel"},
	// Attribute Panel
	{"selectClass","Select Class ="},
	{"class","Class = "},
	{"attributes","Attributes = "},
	// AttributesTree
	{"clickToChange", "Click here to enter a value"},
	// Bayesian learning outside UnBBayes (issue #381)
	{"bayesianLearningNeedsUnBBayes", "Bayesian learning runs in UnBBayes: open UnBMiner from the UnBBayes Tools menu to use it."},
	};
}