package unbbayes.controller.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.controller. Localization = portuguese.</p>
 * @author Rommel Novaes Carvalho
 * @author Michael Onishi
 * @author Shou Matsumoto
 * @author Laecio
 * @version 1.0
 * @since 05/04/2002
 */

public class ControllerResources_pt extends ListResourceBundle {

    /**
	 *  Sobrescreve getContents e retorna um array, onde cada item no array eh
	 *	um par de objetos. O primeiro elemento do par eh uma String chave, e o
	 *	segundo eh o valor associado a essa chave.
	 *
	 * @return O conteudo dos recursos
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * Os recursos
	 */
	static final Object[][] contents =
	{	{"imageFileFilter","PNG (.png), JPEG (.jpg), GIF (.gif), BMP (.bmp)"},
		{"likelihoodName","Likelihood"},
		{"likelihoodException","Só tem zeros!"},
		{"statusEvidenceProbabilistic","Probabilidade da Evidência Total: "},
		{"statusEvidenceException","Evidências não consistentes ou underflow"},
		{"statusError","Erro!"},
		{"compileUnsupportedNodes","O algoritmo de inferência selecionado não consegue compilar esta rede. Ela provavelmente contém um tipo de nó que o algoritmo não suporta (por exemplo, um nó contínuo)."},
		// MessageFormat, {0} o nome da árvore de junção: o que fazer com uma rede que o algoritmo não consegue calcular (#3847)
		{"distributionRefusedCompile","Abra Opções Globais (a engrenagem na barra de ferramentas), escolha \"{0}\" em Algoritmo de Inferência e clique em Confirmar. Depois compile a rede de novo."},
		{"distributionRefusedPropagate","Retorne ao modo de edição e abra Opções Globais (a engrenagem na barra de ferramentas). Escolha \"{0}\" em Algoritmo de Inferência e clique em Confirmar. Depois compile a rede de novo."},
		{"distributionRefusedChoose","A opção \"{0}\" continua selecionada."},
		{"compileAlgorithm","Algoritmo selecionado:"},
		{"compileNodeTypes","Tipos de nó não suportados:"},
		{"printLogToolTip","Imprimir o log de compilação"},
		{"previewLogToolTip","Visualizar a impressão"},
		{"okButtonLabel"," Ok "},
		{"closeButtonLabel","Fechar"},
		{"statusTotalTime","Tempo Total: "},
		{"statusSeconds"," segundos"},
		{"stateProbabilisticName","Estado "},
		{"stateDecisionName","Ação "},
		{"stateUtilityName","Utilidade "},
		{"firstStateDecisionName","Ação 0"},
		{"firstStateProbabilisticName","false"},
		{"secondStateProbabilisticName","true"},
		{"newNodeName","No_"},
		{"newNodeFullName","Nó "},
		{"newNodeFirstState","sim"},
		{"newNodeSecondState","não"},
		{"nodeName","Nó: "},
		
		// Error message
		{"noNodeSelectedError","Um nó deve ser selecionado."},
		
		//Barra de status
		{"statusLoadingKB","Carregando base de conhecimento..."},
		{"statusSavingKB","Salvando base de conhecimento..."},
		{"statusGeneratingSSBN","Gerando SSBN..."},
		{"statusReady","Pronto"},		
		
		//MainController
		{"NewPNName","Nova BN"},
		{"newNetworkName","Nova rede"},
		{"NewMSBNName","Nova MSBN"},
		
		{"probabilisticNodeName","C"},
		{"decisionNodeName","D"},
		{"utilityNodeName","U"},
		{"contextNodeName","CX"},
		{"residentNodeName","RX"},
		{"inputNodeName","IX"},		
		{"ordinaryVariableName", "OX"}, 	
		{"entityName", "EX"}, 	
		
		{"domainMFragName","DMFrag"},	
		{"findingMFragName","FMFrag"},				
		
		{"copiedNodeName","Cópia do "},
		{"askTitle","Digite um rótulo para a rede"},
		{"informationText","Informação"},
		{"printException","Erro de Impressão: "},
		{"loadNetException","Erro ao Abrir a Rede"},
		{"cancelOption","Cancelar"},
		{"printerStatus","Status da Impressora"},
		{"initializingPrinter","Inicializando impressora..."},
		{"printingPage","Imprimindo página "},
		{"previewButtonLabel","Anterior"},
		{"nextButtonLabel","Próxima"},
		{"fitToPageButtonLabel","Ajustar para Página"},
		{"loading","Carregando "},
		{"cancel","Cancelar"},
		{"fitting","Ajustando a rede aos seus n\u00fameros\u2026 {0} s"},
		{"calculatingProbabilities","Calculando as probabilidades\u2026 {0} s"},
		{"evidenceTakenBackTitle","Evidência incerta retirada"},
		{"newProbabilitiesTakenBack","As novas probabilidades de {0} foram retiradas, porque o algoritmo escolhido agora entende esses números como verossimilhanças. As outras evidências continuam. Para usar evidência incerta de novo, insira verossimilhanças."},
		{"likelihoodsTakenBack","As verossimilhanças de {0} foram retiradas, porque o algoritmo escolhido agora entende esses números como novas probabilidades. As outras evidências continuam. Para usar evidência incerta de novo, insira novas probabilidades."},
		{"uncertainOfOldStatesTakenBack","A evidência incerta de {0} foi retirada, porque estados ou nós de que ela trata foram alterados. As outras evidências continuam."},
		{"uncertainBesideStateTakenBack","A evidência incerta de {0} foi retirada, porque o algoritmo escolhido agora não consegue usá-la junto com um estado do mesmo nó. Os estados e as outras evidências continuam."},
		{"fileEvidenceTitle","Evidência do arquivo"},
		{"fileEvidenceWaits","Estas cren\u00e7as ainda n\u00e3o contam com as suas evid\u00eancias."},
		{"copyUsualSettings","Esta c\u00f3pia usa {0} com as configura\u00e7\u00f5es usuais."},
		{"copyOtherAlgorithm","Esta c\u00f3pia usa {0}, e n\u00e3o {1}."},
		{"fileEvidenceEntered","{0,choice,1#1 evidência|1<{0} evidências} do arquivo inserida{0,choice,1#|1<s}."},
		{"fileEvidenceGone","A evidência do arquivo para {1} não foi inserida, porque {0,choice,1#este nó foi excluído ou recebeu|1<estes nós foram excluídos ou receberam} outros estados depois que o arquivo foi aberto."},
		{"fileEvidenceUnclear","As verossimilhanças do arquivo para {0} não foram inseridas. O algoritmo das opções não entende números como verossimilhanças. Para que contem, escolha lá {1} com evidência de verossimilhança e abra o arquivo de novo."},
		{"fileEvidenceImpossible","A evidência do arquivo é impossível nesta rede, então nada dela foi inserido. Os números mostrados não a incluem."},
		{"fileEvidenceFailed","A evidência do arquivo não foi inserida: {0}"},
		{"fitStopping","Parando\u2026"},
		{"fitCanceled","Cancelado. As suas evid\u00eancias est\u00e3o como antes."},
		{"of"," de "},
		{"numberFormatError","O valor deve ser um número real."},
		
		
		{"JAXBExceptionFound", "Erro de sintaxe..."},

		/* Numeric attribute node */
		{"mean", "Média"},
		{"stdDev", "Desv. Padrão"}, 
		
		/* Java helper */

		//Network Controller
		{"logDialogTitle", "Log"},
		
		//Result Dialog
		{"ResultDialog", "Resultado"}, 
		
		/* load/save */
		{"saveSucess", "Arquivo salvo com sucesso!"},
		{"bnDontExists", "Operao falhou: No há Rede Bayesiana ativa"},
		{"msbnDontExists", "Operao falhou: No há MSBN ativa"},
		{"windowDontExists", "Operao falhou: No há janela ativa"},
		{"sucess", "Sucesso"}, 
		{"error", "Erro"},
		{"loadHasError", "O arquivo foi carregado com alguns erros"},
		{"withoutPosfixe", "Tipo do arquivo não informado!"},
		
		/* Likelihood Weighting Inference */
		{"sampleSizeInputMessage", "Favor entrar com o tamanho da amostragem (número de casos)."},
		{"sampleSizeInputTitle", "Tamanho da amostragem"}, 
		{"sampleSizeInputError", "O tamanho da amostragem deve ser um número inteiro maior zero."},
		{"likelihoodWeightingNotApplicableError", 
			"O algoritmo de Likelihood Weighting só pode ser \n" +
			"usado com uma rede bayesiana. Favor escolher \n" +
			"outro algoritmo."},
		
		/* Continuous Inference */
		{"continuousInferenceNotApplicableError", 
			"O algoritmo de inferência para redes com nós \n" +
			"contínuos só pode ser usado com uma rede \n" +
			"bayesiana híbrida (com pelo menos um nó \n" +
			"contínuo). Favor escolher outro algoritmo."},
		
		/* Junction Tree Inference */
		{"junctionTreeNotApplicableError", 
			"O algoritmo de Árvore de junção só pode ser usado com uma \n" +
			"rede bayesiana ou diagrama de influência. Favor escolher \n" +
			"outro algoritmo."},

		// file managing	
		{"cannotHandleFileFormat", "Este módulo não pode tratar este tipo de arquivo."},
		{"cannotHandleFileFormatExpected", "Formato esperado"},
		
		// Saving graph as image
		{"useTransparencyTitle", "Transparência"},
		{"useTransparencyMessage", "Você deseja usar transparência?"},
		{"useShadowTitle", "Sombra"},
		{"useShadowMessage", "Você deseja usar sombra?"},
		{"shadowSizeInputMessage", "Favor entrar com tamanho da sombra.\n(Tem que ser um número inteiro)"},
		{"shadowSizeInputErrorTitle", "Erro com Tamanho da Sombra"},
		{"shadowSizeInputErrorMessage", "O valor tem que ser um número inteiro."},
		{"shadowOpacityInputMessage", "Favor entrar com opacidade.\n(Tem que ser um número entre 0 e 1)"},
		{"shadowOpacityInputErrorTitle", "Erro com Opacidade da Sombra"},
		{"shadowOpacityInputErrorMessage", "O valor tem que ser um número entre 0 e 1."},
		{"wrongImageFormat", "Formato inválido. Utilize jpg, png or bmp."},
		{"invalidImageName", "Nome do arquivo inválido."},
		{"saveImageError", "Erro ao tentar salvar imagem."},
		
		{"sizeOfLikelihoodException","O tamanho do vetor de likelihood deve ser suficiente para preencher o potencial de um dos estados no nó virtual. "},
		{"expectedSize","Tamanho esperado: "},
		{"noCliqueForNodes","Nenhum clique foi encontrado para os seguintes nós: "},
		

		// soft evidence
		{"softEvidenceState","EvidenciaVirtual"},
		{"dummyState","EstadoFicticio"},
		
		{"duplicateName","Nome duplicado"},
	};
}
