package unbbayes.controller.mebn.resources;

import java.util.ArrayList;

import unbbayes.controller.resources.ControllerResources_pt;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o pacote unbbayes.controller. Localization = portuguese.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/13/2010
 */
public class Resources_pt extends ControllerResources_pt {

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
		
		/* The engine's lock (#2959): {0} is one of the holders below, or a plug-in's name */
		{"engineBusy", "O motor MEBN est\u00e1 ocupado com {0}. Tente de novo quando terminar."},
		/* {0} is the model's name */
		{"engineHolderQuery", "uma pergunta sobre {0}"},
		{"engineHolderKnowledgeBase", "a base de conhecimento de {0}"},
		{"engineHolderHeadless", "uma pergunta de um script ou plug-in"},

		/* No answer for the findings (#3185); the core's network window says the same */
		{"impossibleFindings", "Estas evid\u00eancias n\u00e3o podem ser todas verdadeiras: juntas, elas t\u00eam probabilidade 0 neste modelo. Remova ou mude uma delas."},
		{"tooImprobableFindings", "Estas evid\u00eancias s\u00e3o t\u00e3o improv\u00e1veis juntas que o UnBBayes n\u00e3o consegue calcular uma resposta. Remova ou mude algumas delas."},
		{"numbersWithoutFindings", "At\u00e9 l\u00e1, os outros n\u00f3s mostram suas probabilidades sem nenhuma evid\u00eancia."},
		{"statusWithoutFindings", "Sem resposta para estas evid\u00eancias. Os n\u00fameros mostrados n\u00e3o as incluem."},

		/* A second finding for the same entities (#3873); the new editor says the same */
		{"findingAlready", "{0} j\u00e1 tem o valor {1}. Remova-o antes."},
		{"findingAlreadyAlone", "J\u00e1 tem o valor {0}. Remova-o antes."},
		{"findingUncertain", "{0} j\u00e1 tem uma evid\u00eancia incerta. Remova-a antes."},
		{"findingUncertainAlone", "J\u00e1 tem uma evid\u00eancia incerta. Remova-a antes."},
		{"findingUncertainValue", "evid\u00eancia incerta"},
		/* {0} is a node with its entities, {1} the value that counts, {2} the other one */
		{"findingLeftOut", "{0} tem mais de um valor. Este vale: {1}. Este ficou de fora: {2}."},
		{"findingsLeftOutMore", "... e mais {0}."},
		{"findingsTwoValuesNotLoaded", "{0}: o arquivo tem dois valores para ela, ent\u00e3o n\u00e3o foi carregada."},
		{"findingsLineNotLoaded", "Linha {0}: {1} n\u00e3o foi carregada."},
		{"findingsStopMakingSense", "N\u00e3o foi poss\u00edvel ler {0}: o texto deixa de fazer sentido na linha {1}. Nada foi carregado."},
		{"loadedButLeftOut", "O arquivo foi carregado, mas nem todas as suas evid\u00eancias."},
		{"nameCantBeAsked", "{0}: carregado, mas uma consulta que chega a ele falha. D\u00ea outro nome a ele."},
		{"nameNotLoaded", "{0}: a base de conhecimento n\u00e3o aceita este nome, ent\u00e3o ele e as evid\u00eancias dele n\u00e3o foram carregados."},
		{"sharedEntityName", "{0} \u00e9 o nome de uma entidade de {1} e de uma de {2}. Dois tipos n\u00e3o podem ter inst\u00e2ncias com o mesmo nome: mude um deles."},
		{"variableNotLoaded", "Linha {0}, {1}: um nome que come\u00e7a com ? \u00e9 uma vari\u00e1vel, ent\u00e3o a linha n\u00e3o foi carregada."},

		/* Exceptions MEBN */
		{"withoutMFrag", "Nenhuma MFrag encontrada"}, 
		
	};

}
