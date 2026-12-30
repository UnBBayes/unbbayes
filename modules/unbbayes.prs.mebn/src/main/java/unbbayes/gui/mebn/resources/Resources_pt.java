package unbbayes.gui.mebn.resources;

import java.util.ArrayList;

import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.gui.mebn package. Localization = portuguese.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/13/2010
 * 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @version 1.0 06/18/2011 - (feature:3317031) Added turnToMTheoryViewModeToolTip
 * 
 * TODO gradually move mebn-specific resources from {@link GuiResources} to here.
 */

public class Resources_pt extends GuiResources_pt {
 
    /** 
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		ArrayList<Object[]> list = new ArrayList<Object[]>();
		for (Object[] objects : super.getContents()) {
			list.add(objects);
		}
		for (Object[] objects2 : this.contents) {
			list.add(objects2);
		}
		return list.toArray(new Object[0][0]);
	}
 
	/**
	 * The particular resources for this class
	 */
	static final Object[][] contents =
	{	


		{"nameStartsWithDigit", "Um nome não pode começar com um dígito: o modelo salvo não poderia ser aberto de novo. Comece com uma letra ou _."},
		{"defaultMEBNEditor" , "MTheory"},
		{"defaultMEBNEditorTip" , "Editor padrão de MTheory"},
		{"MEBNModuleName" , "Rede Bayesiana Multi-Entidade"},
		{"newMebnToolTip", "Nova MEBN"}, 
        {"newMEBN","Nova MEBN"},
        {"newMEBNMn","E"},

		/* Exceptions MEBN */
		{"withoutMFrag", "No existe nenhuma MFrag"},
		
		// Entity warnings
		{"warning","Aviso"},
		{"selectEntityFirst","Selecione uma entidade para a qual se deseja adicionar uma nova entidade"},
		{"removingEntityWarning","Remover esta entidade tamb�m remover� todos os seus descendentes. Deseja Continuar?"},
		{"removeRootWarning","Root node cannot be removed!"},
		
		// before something is deleted that a context node's formula names (#3245)
		{"deletedNodeInFormulas", "Estes n\u00f3s de contexto t\u00eam {0} em suas f\u00f3rmulas:"},
		{"formulaOfContextNode", "- {0} em {1}: {2}"},
		{"moreFormulas", "- e mais {0}"},
		{"tablesLeft", "{0} agora se chama {1}. Estas tabelas de probabilidade ainda dizem {0}, porque\nt\u00eam um erro ou porque o nome pode significar outra coisa nelas:"},
		{"tableOfNode", "- {0} em {1}"},
		{"tablesLeftRepair", "Corrija o nome nelas \u00e0 m\u00e3o."},
		{"deleteAndRepair", "Estas f\u00f3rmulas ficar\u00e3o incompletas, e talvez n\u00e3o seja poss\u00edvel salvar o modelo\nat\u00e9 que voc\u00ea as altere ou exclua. Excluir mesmo assim?"},
		{"deletedArgument", "{0} \u00e9 argumento de {1}.\nEstes n\u00f3s o usam e tamb\u00e9m v\u00e3o perder esse argumento:"},
		{"deleteAndShorten", "Ainda ser\u00e1 poss\u00edvel salvar o modelo, mas o significado destes n\u00f3s vai mudar.\nExcluir mesmo assim?"},
		{"deletedNodeOfInputs", "Estes n\u00f3s de entrada representam {0}\ne v\u00e3o ficar vazios:"},
		{"deleteAnyway", "Excluir mesmo assim"},
		{"cancelDeleting", "Cancelar"},
		
		//Menus MEBN
		{"menuDelete", "Delete"}, 
		{"menuAddContext", "Adic. Contexto"}, 
		{"menuAddInput", "Adic. Input"},
		{"menuAddResident", "Adic. Residente"}, 
		{"menuAddDomainMFrag", "Adic. MFrag"}, 
		
		// option dialog
		{"openMEBNOptions", "Abrir Opções para MEBN"}, 
		{"mebnOptionTitle", "Opções para MEBN"}, 
		{"kbTab", "Base de Conhecimento"}, 
		{"kbParameters", "Parâmetros para a base de conhecimento"}, 
		{"availableKB", "Bases de conhecimento disponíveis"},  
		{"defaultKB", "Padrão"},  
		{"availableSSBN", "Algoritmos de geração de SSBN"}, 
		{"ssbnParameters", "Parâmetros para geração de SSBN"}, 
		{"ssbnTab", "Algoritmos de SSBN"},
		{"defaultSSBN", "Algoritmo Padrão"},  
		
		// SSBN option panel
		{"initializationCheckBoxLabel" , " Executar fase de initialização "},
		{"buildCheckBoxLabel" , " Executar fase de geração "},
		{"pruneCheckBoxLabel" , " Executar fase de podagem "},
		{"sanityCheckBoxLabel" , " Executar fase de verificação de sanidade "},
		{"cptGenerationCheckBoxLabel" , " Executar fase de geração de CPT "},
		{"pruneConfigurationBorderTitle" , " Opções de podagem "},
		{"userInteractionCheckBoxLabel" , " Ativar modo interativo "},
		{"barrenNodePrunerCheckBoxLabel" , " Podar nós improdutivos "},
		{"dseparatedNodePrunerCheckBoxLabel" , " Podar nós d-separados do(s) nó(s) principal(is) "},
		{"mainPanelBorderTitle" , "Selecione as funcionalidades a habilitar"},
		{"recursiveLimitRefused", "\"{0}\" n\u00E3o \u00E9 um n\u00FAmero inteiro positivo. Use s\u00F3 algarismos, como 200000. O limite continua em {1}."},
		{"recursiveLimitBorderTitle" , "M\u00E1ximo de n\u00F3s por pergunta"},
		{"simpleContextUncertaintyLabel" , " Habilitar incerteza em nós de contexto com predicados booleanos "},
		
		/* PLM file manager */
		/* TODO transfer it to IO package? */
		{"FileSaveOK" , "Base de conhecimento armazenado com sucesso"},
		{"FileLoadOK" , "Base de conhecimento carregado com sucesso"},
		{"NoSSBN" , "Não há SSBN gerada anteriormente! Modo não disponivel."},
		{"KBClean" , "Base de conhecimento limpa com sucesso"},
		{"NotImplemented" , "Funcionalidade ainda não implementada"}, 
		{"loadedWithErrors" , "Arquivo carregado, mas pode haver falhas"},
		
		// MTheory view mode
		{"turnToMTheoryViewModeToolTip" , "Visualizar MTheory"},
		{"showTitleBorder" , "Mostrar Borda do Título"},
		{"showBodyBorder" , "Mostrar Borda do Principal"},
		{"showRoundBorder" , "Mostrar Borda Arredondada"},
		
		
		// miscellaneous messages
		{"selectOnlyOneEntry" , "Por favor, selecione somente um único elemento."},
		{"stepsWithoutOrder", "Estes ainda não têm ordem. Mova um para cima ou para baixo para definir a ordem que você vê."},
		
		{"useNewLPDEditor" , "Usar novo editor de LPD (em teste)."},
		
		// messages about simple soft evidence
		{"enableSoftEvidence" , "Habilitar evidência não exata (em teste)"},
		{"softEvidence" , "Evidência probabilística (regra de Jeffrey)"},
		{"likelihoodEvidence" , "Evidência por verossimilhança (likelihood evidence)"},
		{"csvSoftEvidence" , "Insira os valores da evidência (números reais separados por vírgula para probabilidades/verossimilhança)"},
		{"nonNegativeError" , "Somente números não negativos são permitidos"},
		

		{"isPolymorphismEnabled" , "Habilitar alias/polimorfismo (beta)"},
		{"openInClassicEditor" , "Abrir os modelos no editor cl\u00e1ssico"},
		{"openInClassicEditorToolTip" , "Vale para os modelos que voc\u00ea abrir ou criar daqui em diante."},
		
		{"btnEquivalentPolymorphicNodeTip" , "Editar nós equivalentes (polimorfismo)"},
		{"AliasTitle" , "Alias (polimorfismo)"},
		{"EquivalentNodesTitle" , "Nós Equivalentes"},
		{"SelectAliasBorderLabel" , "Selecione nó a considerar como equivalente (polimorfismo)"},

		{"AddAliasToolTip" , "Adiciona o nó selecionado ao alias"},
		{"RemoveAliasToolTip" , "Remove o nó selecionado da lista de alias"},
		

        {"addInstanceTip", "Adicionar constantes (valores categóricos ou instâncias de entidades)"}, 
        
        {"filter", "Filtro"}, 
		
		{"scriptErrors", "Erros no script: {0}"},
		{"scriptWarnings", "O script compila, com avisos: {0}"},
		{"numberTip", "Um número"},
		{"numberSteps", "Passos de cálculo"},
		{"numberMake", "Transformar em número"},
		{"numberChange", "Mudar"},
		{"numberStepsProblem", "Digite um número inteiro de 1 a {0}."},
		{"numberMakeTitle", "Transformar {0} em número?"},
		{"numberKeepStates", "Manter os estados"},
		{"numberStateGoes", "O estado é apagado: {1}."},
		{"numberStatesGo", "Os {0} estados são apagados: {1}."},
		{"numberFindingGoes", "{0} evidência é apagada: {1}."},
		{"numberFindingsGo", "{0} evidências são apagadas: {1}."},
		{"numberFindingGoesToo", "{0} evidência também é apagada: {1}."},
		{"numberFindingsGoToo", "{0} evidências também são apagadas: {1}."},
		{"numberTableStays", "A tabela fica como está e precisa ser reescrita para um número."},
		{"numberTableStaysForStates", "A tabela fica como está e precisa ser reescrita para estados."},
		{"numberTablesOfOthers", "Estas tabelas podem usar os estados e precisam ser conferidas: {0}."},
		{"numberTablesOfOthersForStates", "Estas tabelas podem usar o valor e precisam ser conferidas: {0}."},
		{"numberNoWayBack", "Não dá para desfazer."},
		{"numberChangeTitle", "Mudar {0}?"},
		{"numberChangeAndRemoveOne", "Mudar e apagar"},
		{"numberChangeAndRemove", "Mudar e apagar"},
		{"numberKeepAsItIs", "Manter como está"},
		{"numberStatesTitle", "Dar estados a {0}?"},
		{"numberGiveStates", "Dar estados"},
		{"numberKeep", "Manter o número"},
		{"numberAndMore", "{0} e mais {1}"},
		{"numberValue", "Valor:"},
		{"numberGoesFromTo", "{0} vai de {1} a {2}."},
		{"numberNoneBelow", "{0} não tem valor abaixo de {1}."},
		{"numberNoneAbove", "{0} não tem valor acima de {1}."},
	};
}