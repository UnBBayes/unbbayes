package unbbayes.io.mebn.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.io.mebn Localization = portuguese.</p>
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @version 1.0
 * @since 11/10/2006
 */

public class IoMebnResources_pt extends ListResourceBundle {

    /**
	 *  Sobrescreve getContents e retorna um array, onde cada item no array �
	 *	um par de objetos. O primeiro elemento do par � uma String chave, e o
	 *	segundo � o valor associado a essa chave.
	 *
	 * @return O conte�do dos recursos
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * resources
	 */
	static final Object[][] contents =
	{	{"MTheoryNotExist", "Nao existe nenhuma MTheory definida no arquivo!"}, 
		{"ModelCreationError", "Nao foi possivel ler corretamente o arquivo Pr-Owl!"}, 
		{"DomainMFragNotExistsInMTheory", "MFrag nao existe na MTheory!"}, 
		{"ContextNodeNotExistsInMTheory", "Context Node nao existe na MTheory!"}, 
		{"GenerativeInputNodeNotExistsInMTheory", "Generative Input Node nao existe na MTheory!"}, 		
		{"BuiltInRVNotExistsInMTheory", "Built-In RV nao existe na MTheory"}, 		
		{"OVariableNotExistsInMTheory", "Ordinary Variable nao existe na MTheory"}, 		
		{"NodeNotFound", "Node nao encontrado!"}, 		
		{"ArgumentNotFound", "Argumento nao encontrado!"}, 		
		{"isOVariableInError", "Propriedade isOVariableIn nao confere!"}, 			
		{"isArgumentOfError", "Propriedade isArgumentOf nao confere!"}, 					
		{"ArgumentTermInError", "Conflito na propriedade Argument Term!"}, 			
		{"ContextNodeNotExistsInMFrag", "ContextNode nao existe na MFrag!"}, 
		{"DomainResidentNotExistsInMTheory", "Nodo de dominio residente nao existe na MTheory!"}, 
		{"DomainResidentNotExistsInDomainMFrag", "Nodo domain Resident não existe na DomainMFrag"}, 
		{"GenerativeInputNodeNotExistsInDomainMFrag", "Nodo generative Input nao existe na MTheory"}, 		
        {"CategoricalStateNotFoundException", "Estado não encontrado"}, 
		{"FileNotFoundException","Não foi possível abrir o arquivo!"},	  
		{"ErrorReadingFile", "Ocorreu erro ao tentar ler o arquivo"}, 
		{"BuiltInDontImplemented", "Built-In não é implementada no UnBBayes"},
		{"DeletedNodeInFormula", "O modelo não foi salvo, porque uma fórmula cita algo que foi excluído. MFrag: {0}. Nó de contexto: {1}. Excluído: {2}. Mude a fórmula ou exclua o nó de contexto, e salve de novo. Os arquivos salvos antes continuam como estavam."},
		{"VariableTypeNotWritten", "O modelo não foi salvo, porque a variável {0} da MFrag {1} tem o tipo Thing, que este formato não consegue guardar. Dê outro tipo à variável e salve de novo. Os arquivos salvos antes continuam como estavam."},
		{"EntityNotWritten", "O modelo não foi salvo, porque uma condição cita uma entidade cujo único tipo é Thing, que este formato não consegue guardar. MFrag: {0}. Nó de contexto: {1}. Entidade: {2}. Dê outro tipo à entidade ou exclua o nó de contexto, e salve de novo. Os arquivos salvos antes continuam como estavam."},
		{"ConditionNotWritten", "O modelo não foi salvo, porque uma parte de uma condição não pode ser gravada no arquivo. MFrag: {0}. Nó de contexto: {1}. Parte: {2}. Mude a condição ou exclua o nó de contexto e salve de novo. Os arquivos salvos antes continuam como estavam."},
		{"FileNotWritten", "O modelo não foi salvo: {0} não pôde ser gravado. O sistema informa: {1}. Resolva isso e salve de novo, ou salve em outro lugar. Os arquivos antigos continuam como estavam."},
		{"FileNotWrittenNoReason", "O modelo não foi salvo: {0} não pôde ser gravado. Libere espaço ou verifique o disco e salve de novo, ou salve em outro lugar. Os arquivos antigos continuam como estavam."},
		{"FileNotReplaced", "O modelo não foi salvo: {0} está em uso por outro programa ou não pode ser substituído. Feche-o no outro programa e salve de novo. Os arquivos antigos continuam como estavam."},
		{"OldFilesKept", "O modelo não foi salvo, e estes arquivos antigos não puderam ser recolocados no lugar: {0}. Eles estão a salvo na pasta {1}. Copie-os de lá."},
		{"InstancesSavedAsOne", "Uma versão anterior do UnBBayes salvou estas instâncias como uma só: {0}. Elas estão separadas de novo.\nConfira as descrições delas e os nós de contexto que citam uma delas: o arquivo não diz de qual se tratava."},
		{"InstancesOfTwoEntitiesSavedAsOne", "Uma versão anterior do UnBBayes salvou estas instâncias de entidades diferentes como uma só: {0}. O arquivo não diz a que entidade cada uma pertence, então o modelo tem só {1}.\nAdicione de novo a que falta e salve o modelo."},
		{"NoOVariableContextIdentifier", "Não foi encontrado um identificador de escopo da Variável Ordinária no seu nome"}	
		
	};
}
