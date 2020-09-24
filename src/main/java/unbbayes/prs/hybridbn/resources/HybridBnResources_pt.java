package unbbayes.prs.hybridbn.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.prs.hybridbn. Localization = portuguese.</p>
 * <p>Company: UnB</p>
 * @author Rommel Novaes Carvalho (rommel.carvalho@gmail.com)
 * @deprecated Continuous node is no longer supported in UnBBayes core. It has 
 * now been replaced by the CPS plugin available at http://sourceforge.net/projects/prognos/.
 * 
 */

public class HybridBnResources_pt extends ListResourceBundle {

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
	 * Os recursos
	 */
	static final Object[][] contents =
	{			
		/* Continuous Node */
		{"continuousNodeInvalidParentException","Um nó contínuo apenas permite:\nPai:\n-Nó contínuo;\n-Nó probabilístico discreto.\nFilho:\n-Nó contínuo."},
		{"meanName","Média"},
		{"varianceName","Variância"}
	};
}