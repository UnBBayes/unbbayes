package unbbayes.datamining.gui.resources;

import java.util.ListResourceBundle;

public class GuiResource_pt extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}
	static final Object[][] contents = {
	// Invoker Main
	{"id3Classifier","Classificador ID3"},
	{"naiveBayesClassifier","Classificador Naive Bayes"},
	{"evaluation","Avaliação"},
	{"batchEvaluation","Avaliação em Lote"},
	{"cnmClassifier","Modelo Neural Combinatório"},
	{"c45Classifier","Classificador C4.5"},
	{"bayesianLearning","Aprendizado Bayesiano"},
	{"neuralNetwork","Rede Neural"},
	{"discretize","Discretizar"},
	{"language","Linguagem"},
	{"lookAndFeel","Look and Feel"},
	{"window","Janela"},
	{"view","Exibir"},
	{"toolsbar","Barras de Ferramentas"},	
	{"help","Ajuda"},
	{"helpTopics","Tópicos de ajuda"},
	{"cascade","Cascade"},
	{"tile","Tile"},
	{"english","Inglês"},
	{"portuguese","Português"},
	{"globalOptions","Opções globais"},
	{"preferences","Preferências..."},
	
	{"tbPreferences","Barra de Ferramentas de Opções Globais"},
	{"tbView","Barra de Ferramentas de Exibir"},
	{"tbWindow","Barra de Ferramentas de Janela"},
	{"tbHelp","Barra de Ferramentas de Ajuda"},	
	
	{"id3Mnemonic",Character.valueOf('I')},
	{"naiveBayesMnemonic",Character.valueOf('N')},
	{"evaluationMnemonic",Character.valueOf('A')},
	{"batchEvaluationMnemonic",Character.valueOf('o')},
	{"languageMnemonic",Character.valueOf('L')},
	{"lafMnemonic",Character.valueOf('F')},
	{"windowMnemonic",Character.valueOf('J')},
	{"helpMnemonic",Character.valueOf('A')},
	{"helpTopicsMnemonic",Character.valueOf('T')},
	{"preferencesMnemonic",Character.valueOf('P')},
	{"globalOptionsMnemonic",Character.valueOf('G')},
	{"portugueseMnemonic",Character.valueOf('P')},
	{"englishMnemonic",Character.valueOf('I')},
	{"selectMnemonic",Character.valueOf('S')},
	{"preprocessorMnemonic",Character.valueOf('P')},
	{"cascadeMnemonic",Character.valueOf('C')},
	{"tileMnemonic",Character.valueOf('T')},
	{"viewMnemonic",Character.valueOf('E')},
	{"tbMenuMnemonic",Character.valueOf('B')},
	
	{"tbPreferencesMnemonic",Character.valueOf('G')},
	{"tbViewMnemonic",Character.valueOf('E')},
	{"tbWindowMnemonic",Character.valueOf('J')},
	{"tbHelpMnemonic",Character.valueOf('A')},	
	
	{"selectProgram","Selecione Programa"},
	{"instancesPreprocessor","Pré-processador de instâncias"},
	{"unsupportedLookAndFeelException","Não suporta esse LookAndFeel: "},
	{"classNotFoundException","A classe do LookAndFeel não foi encontrada: "},
	{"instanciationException","Não foi possível carregar esse LookAndFeel: "},
	{"illegalAccessException","Esse LookAndFeel não pode ser usado: "},
	// Global Options
	{"defaultLanguage","Linguagem Default"},
	{"defaultLookAndFeel","Look and Feel Default"},
	{"maximumNumber","Número Máximo de estados permitidos"},
	{"cancel","Cancelar"},
	// Attribute Panel
	{"selectClass","Selecione Classe ="},
	{"class","Classe = "},
	{"attributes","Atributos = "},
	// AttributesTree
	{"clickToChange", "Clique aqui para entrar com um valor"},
	// Bayesian learning outside UnBBayes (issue #381)
	{"bayesianLearningNeedsUnBBayes", "O aprendizado bayesiano roda no UnBBayes: abra o UnBMiner pelo menu Ferramentas do UnBBayes para usá-lo."},
	};
}