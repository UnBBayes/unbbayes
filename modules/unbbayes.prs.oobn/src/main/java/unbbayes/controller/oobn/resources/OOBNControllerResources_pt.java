package unbbayes.controller.oobn.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.controller. Localization = portuguese.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 16/11/2008
 */

public class OOBNControllerResources_pt extends ListResourceBundle {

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
		{"printLogToolTip","Imprimir o log de compilação"},
		{"previewLogToolTip","Visualizar a impressão"},
		{"okButtonLabel"," Ok "},
		{"closeButtonLabel","Fechar"},
		{"statusTotalTime","Tempo Total: "},
		{"statusSeconds"," segundos"},
		{"stateProbabilisticName","Estado "},
		{"stateDecisionName","Ação "},
		{"stateUtilityName","Utilidade "},
		{"firstStateProbabilisticName","Estado 0"},
		{"firstStateDecisionName","Ação 0"},
		{"nodeName","Nó: "},
		
		//Barra de status
		{"statusLoadingKB","Carregando base de conhecimento..."},
		{"statusSavingKB","Salvando base de conhecimento..."},
		{"statusGeneratingSSBN","Gerando SSBN..."},
		{"statusReady","Pronto"},
		{"statusEdittingClass","Editando a classe: "},
				
		
		//MainController
		{"NewPNName","Nova BN"},
		{"NewMSBNName","Nova MSBN"},
		{"NewOOBNName","NovaOOBN"},
		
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
		{"of"," de "},
		{"numberFormatError","O valor deve ser um número real."},
		
		
		
		{"JAXBExceptionFound", "Erro de sintaxe..."},

		/* Numeric attribute node */
		{"mean", "Média"},
		{"stdDev", "Desv. Padrão"}, 
		
		/* Java helper */
		{"helperDialogTitle", "Ajuda"},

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
		{"likelihoodWeightingNotApplicableError", "O algoritmo de Likelihood Weighting só pode ser usado com uma rede bayesiana. Favor escolher outro algoritmo."},

		// OOBN controller's error messages
		
		{"OOBNClassCycle", "Uma classe OOBN não pode conter a si mesmo"},
	};
}
