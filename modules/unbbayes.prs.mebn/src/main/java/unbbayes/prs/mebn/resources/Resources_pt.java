package unbbayes.prs.mebn.resources;

import java.util.ListResourceBundle;


/**
 * @author Laecio Lima dos Santos
 * @version 1.0
 * @since 12/04/2006
 */

public class Resources_pt extends ListResourceBundle {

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
	{	{"InvalidEdgeException","Arco Invalido!"}, 
		{"CycleFoundException","Ciclo encontrado! Não pode haver ciclos no grafo. "},
		{"SingleArgumentAllowed","Somente 1 argumento permitido."},
		{"IdentityNode","Identity node"},
		{"IdentityNodeInputInstanceError","Por favor, inclua um novo nó de indentidade ao invés de usar nós de input como referência."},
		{"CouldNotExtractTypeEntity","Não foi possível extrair a entidade associada ao tipo desta variável ordinária."},
		{"NumberForStates","{0} tem estados, por isso n\u00e3o pode ter o n\u00famero {1}."},
		{"UncertainNumber","{0} \u00e9 um n\u00famero, por isso n\u00e3o pode ter uma evid\u00eancia incerta. Em vez disso, crie um n\u00f3 para a leitura, como Leitura com normal(mean: {0}, sd: 1)."},
		{"NotANumber","{0} \u00e9 um n\u00famero, por isso n\u00e3o pode ser {1}."},
		{"NumberNotKept","Esta base de conhecimento n\u00e3o guarda n\u00fameros, e {0} tem a evid\u00eancia {1}. O PowerLoom guarda."},
		{"NumberNotInType","{0} n\u00e3o pode ser {1}: seu tipo \u00e9 {2}."},
	};
}
