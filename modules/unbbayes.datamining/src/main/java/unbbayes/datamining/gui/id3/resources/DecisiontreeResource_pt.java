package unbbayes.datamining.gui.id3.resources;

import java.util.ListResourceBundle;

import javax.swing.KeyStroke;

public class DecisiontreeResource_pt extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}
	static final Object[][] contents = {
		// Window titles and status texts that used to be hard-coded (#517)
		{"modelWindowTitle","Árvore de decisão Id3 - Modelo "},

	// Decision Tree Main
	{"open","Abrir ..."},
	{"build","Construir Árvore de Decisão"},
	{"preferences","Preferências"},	
	{"file","Arquivo"},
	{"help","Ajuda"},
	{"about","Sobre ..."},
	{"openTooltip","Abre um arquivo"},
	{"buildTooltip","Constrói uma Árvore de decisão"},
	{"exit","Sair"},
	{"nullPointerException","Arquivo inválido: "},
	{"fileNotFoundException","Arquivo não encontrado: "},
	{"ioException1","Problema lendo "},
	{"ioException2"," como um arquivo arff."},
	{"result1","Processando arquivo:\t"},
	{"result2","Número de instâncias:\t"},
	{"result3","Número de atributos:\t"},
	{"result4","Atributos:\t"},
	{"result5","Classe:\t\t"},
	{"fileMnemonic",Character.valueOf('A')},
	{"openMnemonic",Character.valueOf('A')},
	{"helpMnemonic",Character.valueOf('U')},
	{"aboutMnemonic",Character.valueOf('B')},
	{"exitMnemonic",Character.valueOf('R')},
	{"buildMnemonic",Character.valueOf('C')},
	{"helpTopicsMnemonic",Character.valueOf('T')},
	{"learnMnemonic",Character.valueOf('P')},
	{"saveModelMnemonic",Character.valueOf('S')},
	{"openModelMnemonic",Character.valueOf('M')},
        {"openAccelerator", KeyStroke.getKeyStroke(65, java.awt.event.KeyEvent.CTRL_MASK, false)},
	{"buildAccelerator", KeyStroke.getKeyStroke(67, java.awt.event.KeyEvent.CTRL_MASK, false)},
	{"helpTopics","Tópicos de ajuda"},
	{"numericAttributesException","Este programa não manipula atributos numéricos - Discretização necessária"},
	{"saveModel","Salvar Modelo ..."},
	{"learn","Aprendizagem"},
	{"openModel","Abrir Modelo ..."},
	{"callHelpFile","Chama arquivo de ajuda"},
	{"openAModel","Abre um modelo"},
	{"saveAModel","Salva um modelo"},
	{"inference","Inferência"},
        {"attributes","Atributos"},
	{"error1","Erro= "},
	{"openFile","Abrir arquivo"},
	{"fileExtensionNotKnown"," Extensão de arquivo não conhecida."},
	{"fileOpenedSuccessfully","Arquivo aberto com sucesso"},
	{"windowTitle","Classificador Id3"},
	{"treeWindowTitle","Árvore de decisão Id3 - "},
	{"operationCancelled","Operação cancelada"},
	{"exception","Exceção "},
	{"id3Learn","Aprendizagem ID3 feita com sucesso"},
	{"welcome","Bem Vindo"},
	{"openModel2","Abrir Modelo"},
	{"modelOpenedSuccessfully","Modelo aberto com sucesso"},
	{"errorWritingFile","Erro na escrita do arquivo "},
	//Induction Panel
	{"messages","Mensagens"},
	{"selectedNode","Nó selecionado: "},
	{"leaf","\tFolha alcançada: "},
	{"back","Voltar"},
	{"backMnemonic",Character.valueOf('V')},
	{"return","\nUsuário retorna um nível na árvore\núltima opção foi "},
	//Decision Tree Options
	{"cancel","Cancelar"},
	{"gainRatio","Usar taxa de ganho no aprendizado"},
	};
}
