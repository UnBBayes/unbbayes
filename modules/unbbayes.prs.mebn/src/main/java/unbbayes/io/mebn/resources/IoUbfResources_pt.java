package unbbayes.io.mebn.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.io.mebn package. Localization = english.</p>
 * @author Shou Matsumoto (cardialfly@[yahoo|gmail].com)
 * @version 0.1
 * @since 01/05/2007
 * @see unbbayes.io.mebn.UbfIO.java
 */

public class IoUbfResources_pt extends ListResourceBundle {

    /**
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		return contents;
	}

	
	/**
	 * The resources
	 */
	static final Object[][] contents =
	{		
		{"UBFFileHeader", " Cabeçalho UBF"},
		{"UBFMTheory", " Declaração de MTheory - UBF"},
		{"UBFMFragsNodes", " Declaração de MFrags e nós UBF"},
		{"UBFMFrags", " MFrag"},
		{"UBFResidentNodes", " Nós Residentes"},
		{"UBFInputNodes", " nós Input"},
		{"UBFContextNodes", " Nós de Contexto"},
		{"UBFOrdinalVars", " Variáveis Ordinárias"},
		{"UBFObjectEntityInstances", " Instâncias de Entidades Objetos"},
		
		{"InvalidSyntax", "Sintaxe inválida para essa versão"},
		{"NoProwlFound", "Não foi encontrado um arquivo pr-owl"}, 	
		{"InvalidProwlScheme", "Arquivo contém declarações inválidas do pr-owl"}, 	
		{"InvalidUbfScheme", "Arquivo contém construção errônea. Alguns elementos serão ignorados"}, 
		{"IncompatibleVersion", "Versão incompatível de arquivo"},
		{"MTheoryConfigError", "Algumas MTheories não foram carregadas - usando default"},
		{"MFragConfigError", "Algumas MFrags/Nós não foram carregadas - usando default"},
		{"MFragTypeException", "O sistema executou uma tentativa de armazenamento de uma MFrag inválida"},
		{"UbfElementNotInOwl", "O arquivo .ubf posiciona \"{0}\", que não está no seu arquivo .owl. Sua posição e sua cor foram ignoradas."},
		{"UbfIncomplete", "{0} está incompleto: termina antes do fim. O resto do modelo vem de {1}.\nPodem faltar o lugar dos nós no desenho, as cores deles e a ordem de entidades como passos de tempo.\nSe você tem outra cópia de {0}, abra essa cópia. Se salvar este modelo por cima, o que falta fica perdido."},
		{"UbfOrderIncomplete", "Estas entidades de {0} não têm lugar na ordem: {1}.\nO arquivo está danificado, ou uma versão anterior do UnBBayes deixou essas entidades de fora. Elas estão no modelo, depois das outras.\nPonha todas as entidades de {0} na ordem certa e salve o modelo. Até lá, uma pergunta que precise da ordem não pode ser respondida."},
		{"UbfNamesMore", "{0} e mais {1}"},
		{"UbfStateOfNode", "{0} de {1}"},
		{"UbfMarksNotKept", "Este formato não guarda a marca \"Exclusivo globalmente\". No arquivo salvo ela falta em: {0}."},
		{"NumberNotRead", "{0} é um número, mas o arquivo .ubf não diz corretamente qual: {1} As perguntas não podem ser respondidas até você dar a ele um tipo ou estados."},
		{"NumberTypesMissing", "Estes nós são números, mas os tipos deles estão só no arquivo .ubf do modelo: {0}. Abra o arquivo .ubf. Sem ele, as perguntas não podem ser respondidas."},
		{"NumbersNotSaved", "O modelo não foi salvo. Este formato de arquivo ainda não guarda números, e estes nós são números: {0}. Salve o modelo como Arquivo UnBBayes (.ubf), que os guarda."},
		{"SaveSummaryWithoutOwl", "Abre sem este plug-in. As propriedades OWL e os fatos da ontologia se perdem."},
		{"SaveOverOwl", "Salvar no formato do próprio MEBN substitui a ontologia PR-OWL 2 deste modelo. As propriedades OWL e os fatos se perdem."},
		{"SaveSummaryOwl", "A ontologia contém o modelo."},
		{"UbfIncompleteTitle", "Arquivo incompleto"},
		{"UnknownPrOWLError", "N\u00e3o foi poss\u00edvel salvar o modelo como .ubf, porque parte dele n\u00e3o pode ser gravada nesse formato. Os arquivos salvos antes continuam como estavam."}
	};
}
