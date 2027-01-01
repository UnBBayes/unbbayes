package unbbayes.gui.mebn.extension.kb.triplestore.resources;

import java.util.ArrayList;

public class Resources_pt extends unbbayes.gui.mebn.resources.Resources {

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
		{"Message" , "Mensagem"},
		{"Error" , "Erro"},
		
		{"ConnectionError" , "Não foi possível conectar à triplestore. Confira a URL e o nome do repositório."},
		{"ConnectionErrorDetails" , "O sistema informa: {0}"},
		{"ConnectionSuccessfull" , "Conexão feita com sucesso."},
		// the options (#2217)
		{"DatabaseURL" , "URL do banco de dados"},
		{"RepositoryName" , "Nome do repositório"},
		{"Connect" , "Conectar"},
		// #2879: the Knowledge base button of the MEBN 2.0 editor
		{"TriplestoreConnected" , "Triplestore: conectada"},
		{"TriplestoreNotConnected" , "Triplestore: não conectada"},
		// #606: a query before Connect
		{"NotConnectedHeadline" , "O UnBBayes n\u00e3o est\u00e1 conectado a um triplestore."},
		{"NotConnectedFacts" , "Os fatos deste modelo est\u00e3o l\u00e1."},
		{"ConnectLink" , "Conectar\u2026"},
		{"UncheckableHeadline" , "O triplestore n\u00e3o consegue verificar uma condi\u00e7\u00e3o de {0}."},
		{"NoWayToAsk" , "Ele n\u00e3o tem como perguntar esta condi\u00e7\u00e3o."},
		{"NoWayToAskFor" , "Ele n\u00e3o tem como perguntar por {0}."},
		{"OperatorImplies" , "\u2192 (implica)"},
		{"OperatorIff" , "\u2194 (se e somente se)"},
		{"OperatorForAll" , "\u2200 (para todo)"},
		{"OperatorExists" , "\u2203 (existe)"},
		{"OperatorNot" , "\u00ac antes de mais que um n\u00f3 ou uma compara\u00e7\u00e3o"},
		{"ImpliesHelp" , "Se os dois lados devem ser verdadeiros, escreva-os como duas condi\u00e7\u00f5es, sem \u2192."},
		{"TriplestoreCanCheck" , "Um triplestore consegue verificar um n\u00f3 de sim ou n\u00e3o, ou = entre duas coisas, com ou sem \u00ac na frente. \u2227 e \u2228 podem junt\u00e1-los."},
		{"NotConnected" , "Conecte-se primeiro a uma triplestore: em Opções para MEBN, aba Base de Conhecimento, escolha Triplestore Reasoner, informe a URL do banco de dados e o nome do repositório e clique em Conectar."},
		
	};
}
