package unbbayes.prs.bn.cpt.impl.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.prs.bn.cpt.impl. Localization = portuguese.</p>
 * @author Rommel Novaes Carvalho
 */

public class Resources_pt extends ListResourceBundle {

    /**
	 *  Sobrescreve getContents e retorna um array, onde cada item no array é
	 *	um par de objetos. O primeiro elemento do par é uma String chave, e o
	 *	segundo é o valor associado a essa chave.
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
	{	{"normalizeFunction","Normalizar tabela"},
		{"uniformFunction","Criar distribuição uniforme"},
		{"fillUniformFunction","Completar células de valor zero usando distribuição uniforme"}
	};
}