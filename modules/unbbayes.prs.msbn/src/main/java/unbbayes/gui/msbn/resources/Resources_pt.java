package unbbayes.gui.msbn.resources;

import java.util.ArrayList;

import unbbayes.gui.resources.GuiResources_pt;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.gui.msbn package. Localization = portuguese.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/14/2010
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
	 * The resources
	 */
	static final Object[][] contents =
	{	
		{"newMsbnToolTip", "Nova MSBN"}, 
        {"newMSBN","Nova MSBN"},
        {"newMSBNMn","M"},
		{"MSBNModuleName" , "Redes Bayesianas Múltiplas-Seccionadas"},
		// MSBNController: the question before moving to another section, and the compile error title (#514)
		{"shiftAttentionQuestion", "Mudar a atenção para esta seção?"},
		{"compilationErrorTitle", "Erro de compilação"},
		{"decisionInSection", "O nó {0} da seção {1} é uma decisão ou uma utilidade. Uma MSBN só pode ter nós de probabilidade."},
		{"sectionsInCircle", "Não compilada: as seções compartilham os nós em círculo.\nO nó {0} está nas seções {1} e {2},\nmas falta no caminho entre elas, em: {3}.\nAdicione {0} ali ou junte seções."},
		{"sectionsNotConnected", "Não compilada: nem todas as seções estão ligadas.\nA seção {1} não compartilha nenhum nó com a seção {0},\nnem por meio de outras seções.\nCompartilhe um nó entre elas ou faça MSBNs separadas."},
		{"findingsErrorTitle", "Sem resposta para as evidências"},
		{"numberInSection", "Não é possível observar um número em uma MSBN, porque as outras seções não ficariam sabendo. Em vez disso, escolha um dos passos dele."},
		{"impossibleFindings", "As evidências de todas as seções juntas não podem ser todas verdadeiras, ou são tão improváveis que o UnBBayes não consegue calcular uma resposta. Remova ou mude uma delas."},

	};
	
}
