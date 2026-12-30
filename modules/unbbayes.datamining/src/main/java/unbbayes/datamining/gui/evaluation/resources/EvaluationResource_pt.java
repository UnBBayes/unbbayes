package unbbayes.datamining.gui.evaluation.resources;

import java.util.ListResourceBundle;

public class EvaluationResource_pt extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		// Window titles and status texts that used to be hard-coded (#517)
		{"operationCancelled","Operação cancelada"},
		{"modelBayesianNetwork","Modelo - Rede Bayesiana"},
		{"modelDecisionTree","Modelo - Árvore de decisão"},
		{"modelCnm","Modelo - Modelo Neural Combinatório"},
		{"modelNeuralNetwork","Modelo - Rede Neural Backpropagation"},

		// EvaluationMain
		{"title","Avaliação"},
		{"selectProgram","Selecione Programa"},
		{"file","Arquivo"},
		{"help","Ajuda"},
		{"helpTopics","Tópicos de ajuda"},
		{"status","Status"},
		{"welcome","Bem vindo"},
		{"exit","Sair"},
		{"openModel","Abrir um modelo"},
		{"openModelDialog","Abrir Modelo ..."},
		{"error2","Erro= "},
		{"errorDB","Erro na base de dados: "},
		{"error","Erro "},
		{"fileNotFound","Arquivo não encontrado: "},
		{"errorOpen","Erro ao abrir arquivo: "},
		{"modelOpened","Modelo aberto com sucesso"},
		{"model","Modelo "},
		{"fileExtensionNotKnown","Extensão de arquivo não conhecida"},
		{"numericAttributesException","Este programa não manipula atributos numéricos - Discretização necessária"},
		{"fileMnemonic",Character.valueOf('A')},
		{"helpMnemonic",Character.valueOf('U')},
		{"helpTopicsMnemonic",Character.valueOf('T')},
		{"fileExitMnemonic",Character.valueOf('R')},
		{"openModelMnemonic",Character.valueOf('M')},
	};
}