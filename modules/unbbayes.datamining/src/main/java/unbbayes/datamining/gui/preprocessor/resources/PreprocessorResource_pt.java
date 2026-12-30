package unbbayes.datamining.gui.preprocessor.resources;

import java.util.ListResourceBundle;

public class PreprocessorResource_pt extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}
	static final Object[][] contents = {
		// Discretize window, which used to be in Portuguese in every language (#517)
		{"discretizeWindowTitle","Discretizar"},
		{"chooseFile","Escolher arquivo"},
		{"discretizeButton","Discretizar"},
		{"saveNewFile","Salvar arquivo novo..."},
		{"discretizationType","Tipo de discretização"},
		{"dependentVariable","Variável dependente"},
		{"discretizationTypeTip","Escolha o tipo de discretização a ser aplicada"},
		{"considerWeight","Considerar peso"},
		{"overallWeight","Peso geral"},
		{"acceptLossUpTo","Aceitar perda de até"},
		{"discretizeIdle","Parado"},
		{"discretizeDone","Concluído"},
		{"multipleDiscretization","Múltipla"},

		// Window titles and status texts that used to be hard-coded (#517)
		{"windowTitle","Pré-processador de instâncias"},
		{"operationCancelled","Operação cancelada"},

	// PreprocessorMain
		{"selectProgram","Selecione Programa"},
		{"help","Ajuda"},
	{"file","Arquivo"},
		{"helpTopics","Tópicos de Ajuda"},
		{"openFile","Abrir arquivo"},
		{"saveFile","Salvar arquivo"},
		{"saveTrainingFile","Salvar Arquivo de Treinamento"},
		{"saveTestFile","Salvar Arquivo de Avaliação"},
		{"saveSample","Salvar Amostra"},
		{"status","Status"},
		{"welcome","Bem vindo"},
		{"open","Abrir ..."},
		{"save","Salvar ..."},
		{"fileTestTraining","Criar Arquivos de Treinamento e Avaliação..."},
		{"sample","Criar Amostra..."},
		{"exit","Sair"},
		{"preprocess","Pré processamento"},
	{"errorException","Erro= "},
	{"fileOpened","Arquivo aberto com sucesso"},
	{"fileTestTrainingCreated","Arquivos de treinamento e avaliação criados com sucesso"},
	{"sampleCreated","Amostra criada com sucesso"},
	{"preprocessorTitle","Pré-processador de instâncias - "},
	{"errorDB","Erro na base de dados: "},
	{"fileNotFound","Arquivo não encontrado: "},
	{"errorOpen","Erro ao abrir arquivo: "},
	{"error","Erro"},
	{"fileMnemonic",Character.valueOf('A')},
		{"helpMnemonic",Character.valueOf('U')},
		{"helpTopicsMnemonic",Character.valueOf('T')},
		{"openMnemonic",Character.valueOf('A')},
		{"saveMnemonic",Character.valueOf('S')},
		{"fileTestTrainingMnemonic",Character.valueOf('C')},
		{"sampleMnemonic",Character.valueOf('P')},
		{"fileExitMnemonic",Character.valueOf('R')},
		// PreprocessPanel
		{"continuousAttributes","Atributos contínuos"},
	{"attributeInfo","Informação sobre os atributos"},
	{"fileAttributes","Atributos no arquivo"},
	{"file","Arquivo"},
	{"attributes","Atributos: "},
	{"instances","Instancias: "},
	{"none","Nenhum"},
	{"relation","Relação: "},
	{"name","Nome: "},
	{"distinct","Distintos: "},
	{"missing","Valores faltantes: "},
	{"type","Tipo: "},
	{"discretizeAttribute","Discretizar atributo ..."},
	{"sampleAttribute","Gerar amostra do atributo..."},
	{"instancesEditor","Editor de instâncias para atributos selecionados"},
	{"selectedAttributes","Só os atributos selecionados serão utilizados pelo editor de instâncias"},
	{"label","Valor"},
	{"count","Contagem"},
	{"statistic","Estatística"},
	{"value","Valor"},
	{"minimum","Mínimo"},
	{"maximum","Máximo"},
	{"mean","Média"},
	{"stdDev","Desvio Padrão"},
	{"nominal","Nominal"},
	{"numeric","Numérico"},
	{"compactedFile","Usar formato compacto de contagem?"},
	{"noAttributeSelected","Nenhum atributo selecionado"},
		// AttributeSelectionPanel
		{"name2","Nome"},
	{"selectedAttributes","Só os atributos selecionados serão utilizados pelo editor de instâncias"},
		};
}