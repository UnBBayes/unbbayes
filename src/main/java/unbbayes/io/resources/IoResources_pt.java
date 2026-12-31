package unbbayes.io.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.io. Localization = portuguese.</p>
 * @author Rommel Novaes Carvalho, Michael Onishi
 * @version 1.0
 * @since 02/05/2002
 */

public class IoResources_pt extends ListResourceBundle {

    /**
	 *  Sobrescreve getContents e retorna um array, onde cada item no array e
	 *	um par de objetos. O primeiro elemento do par e uma String chave, e o
	 *	segundo e o valor associado a essa chave.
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
	{	{"noFormatCanSave", "Nenhum formato consegue salvar esta rede em {0}."},
		{"logHeader","Essa descrição é feita no processo de compilação da rede.\n" +
                     "Ela dispõe de informações de como a árvore de junção subjacente foi\n" +
                     "criada baseada na técnica de árvore de junção com uso da heurística do\n" +
                     "peso mínimo.\n\n"},
		{"cliqueHeader","******************* Cliques ******************\n"},
		{"cliqueName","Clique "},
		{"cliqueLabel"," Clique: "},
		{"potentialTableName","\nTabela de Potencial\n"},
		{"utilityTableName","\nTabela de Utilidade\n"},
		{"separatorHeader","**************** Separators *****************\n"},
		{"separatorName","Separador "},
		{"betweenName","entre "},
		{"andName"," e "},
		{"nodeName","Nó(s): "},		
		{"potentialAssociatedHeader","************ Potenciais associados aos cliques **************\n"},
		{"errorNet","Esse arquivo não está de acordo com a especificação do NET."},
		{"errorDne","Esse arquivo não está de acordo com a especificação do DNE."},
		{"LoadException"," Falta 'net'"},
		{"netUnexpectedEof"," Fim de arquivo inesperado."},
		{"unknownNode",": nó desconhecido "},
		{"LoadException2",": Sentença inválida: "},
		{"LoadException3",": Falta '{'"},
		{"dneNoNetwork"," Falta a declaração 'bnet': este não é um arquivo de rede DNE."},
		{"dneNoTemplate","o nó {0} usa o modelo {1}, que não está definido antes dele."},
		{"dneNoStates","o nó {0} não tem estados. Um nó precisa de nomes de estados, ou de números em ''levels''. Se no Netica ele é um número sem faixas, crie as faixas lá e salve o arquivo de novo."},
		{"dneNotANumber","a tabela do nó {0} tem o valor {1}, que não é um número."},
		{"dneTooManyStates","o nó {0} tem numstates = {1}. O UnBBayes lê no máximo {2} estados sem nomes."},
		{"dneTableTooLarge","a tabela do nó {0} teria mais de {1} valores, e o UnBBayes não lê uma tabela assim. Dê menos pais ou estados ao nó."},
		{"dneTableSize","a tabela do nó {0} tem {1} valores, mas os seus estados e pais precisam de {2}."},
		{"dneNoSuchState","a tabela do nó {0} tem o valor {1}, que não é um dos seus estados."},
		{"dneUnexpectedEnd","o arquivo termina antes da hora."},
		{"dneEndInNode","o arquivo termina no meio do nó {0} (fim inesperado do arquivo)."},
		{"dneParam","param {0} é um nó de entrada desconectado de um fragmento de rede (não tem tabela). O UnBBayes não aceita nós desconectados."},
		{"dneOwnParent","o nó {0} é o seu próprio pai, por uma ligação com atraso no tempo (''delays'' de uma rede dinâmica). O UnBBayes não aceita redes dinâmicas."},
		{"dneParentNotBefore","o pai {0} do nó {1} não está declarado antes dele. O Netica só escreve assim uma ligação com atraso no tempo (''delays'' de uma rede dinâmica), que o UnBBayes não aceita."},
		{"dneDelays","o nó {0} tem uma ligação com atraso no tempo (''delays'' de uma rede dinâmica). O UnBBayes não aceita redes dinâmicas."},
		{"dneKind","o nó {0} tem kind = {1}, que o UnBBayes não aceita (só NATURE, DECISION, UTILITY, CONSTANT e ASSUME)."},
		{"dneDamaged","o arquivo está danificado aqui, ou tem uma forma que o UnBBayes não lê."},
		{"LoadException4",": Variável de decisão não pode ter tabela"},
		{"LoadException5",": Falta 'data'"},
		{"FileNotFoundException","Não foi possível abrir o arquivo!"},
		{"IsNotDirectoryException", "O caminho especificado tem que ser um diretório"}, 
		
		{"OpenFileError", "Erro ao abrir arquivo"}, 
		{"CreationFileError", "Erro ao tentar criar arquivo"}, 
		{"WriteReaderFileError", "Erro ao tentar ler ou escrever em arquivo"},
		{"UnsupportedError", "Esse formato não é suportado."},
		{"learnedFromFileNotSaved", "{0} foi salvo, mas sem a anotação de que os números vêm de um arquivo: {1} já existe e não pode ser lido. Mova esse arquivo para outro lugar e salve de novo."},
		
	};
}