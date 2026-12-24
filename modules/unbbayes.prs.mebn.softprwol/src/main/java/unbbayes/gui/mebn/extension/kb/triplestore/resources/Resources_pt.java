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
		{"NotConnected" , "Conecte-se primeiro a uma triplestore: em Opções para MEBN, aba Base de Conhecimento, escolha Triplestore Reasoner, informe a URL do banco de dados e o nome do repositório e clique em Conectar."},
		
	};
}
