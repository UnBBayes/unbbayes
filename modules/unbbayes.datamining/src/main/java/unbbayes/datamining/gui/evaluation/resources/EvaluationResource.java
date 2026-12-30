package unbbayes.datamining.gui.evaluation.resources;

import java.util.ListResourceBundle;

public class EvaluationResource extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		// Window titles and status texts that used to be hard-coded (#517)
		{"operationCancelled","Operation cancelled"},
		{"modelBayesianNetwork","Model - Bayesian Network"},
		{"modelDecisionTree","Model - Decision Tree"},
		{"modelCnm","Model - Combinatorial Neural Model"},
		{"modelNeuralNetwork","Model - Backpropagation Neural Network"},

		// EvaluationMain
		{"title","Evaluation"},
		{"selectProgram","Select Program"},
		{"file","File"},
		{"help","Help"},
		{"helpTopics","Help Topics"},
		{"status","Status"},
		{"welcome","Welcome"},
		{"exit","Exit"},
		{"openModel","Open a model"},
		{"openModelDialog","Open Model ..."},
		{"error2","Error= "},
		{"errorDB","Error in data base: "},
		{"error","Error "},
		{"fileNotFound","File not found: "},
		{"errorOpen","Error opening file: "},
		{"modelOpened","Model opened successfully"},
		{"model","Model "},
		{"fileExtensionNotKnown","File extension not known"},
		{"numericAttributesException","Can't handle numeric attributes - Discretization needed"},
		{"fileMnemonic",Character.valueOf('F')},
		{"helpMnemonic",Character.valueOf('H')},
		{"helpTopicsMnemonic",Character.valueOf('E')},
		{"fileExitMnemonic",Character.valueOf('X')},
		{"openModelMnemonic",Character.valueOf('M')},
	};
}