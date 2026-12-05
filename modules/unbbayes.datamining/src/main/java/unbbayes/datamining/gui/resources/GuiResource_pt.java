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
	
	{"id3Mnemonic",new Character('I')},
	{"naiveBayesMnemonic",new Character('N')},
	{"evaluationMnemonic",new Character('A')},
	{"batchEvaluationMnemonic",new Character('o')},
	{"languageMnemonic",new Character('L')},
	{"lafMnemonic",new Character('F')},
	{"windowMnemonic",new Character('J')},
	{"helpMnemonic",new Character('A')},
	{"helpTopicsMnemonic",new Character('T')},
	{"preferencesMnemonic",new Character('P')},
	{"globalOptionsMnemonic",new Character('G')},
	{"portugueseMnemonic",new Character('P')},
	{"englishMnemonic",new Character('I')},
	{"selectMnemonic",new Character('S')},
	{"preprocessorMnemonic",new Character('P')},
	{"cascadeMnemonic",new Character('C')},
	{"tileMnemonic",new Character('T')},
	{"viewMnemonic",new Character('E')},
	{"tbMenuMnemonic",new Character('B')},
	
	{"tbPreferencesMnemonic",new Character('G')},
	{"tbViewMnemonic",new Character('E')},
	{"tbWindowMnemonic",new Character('J')},
	{"tbHelpMnemonic",new Character('A')},	
	
	{"selectProgram","Selecione Programa"},
	{"instancesPreprocessor","Pré-processador de instâncias"},
{"c45Classifier","Classificador C4.5"},
	{"bayesianLearning","Aprendizado Bayesiano"},
	{"combinatorialNeuralModel","Modelo Neural Combinatório"},
	{"neuralNetwork","Rede Neural"},
	{"discretize","Discretizar"},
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