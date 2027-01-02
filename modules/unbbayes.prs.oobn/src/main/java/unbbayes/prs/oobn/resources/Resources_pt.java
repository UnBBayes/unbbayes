/**
 * 
 */
package unbbayes.prs.oobn.resources;

import java.util.ListResourceBundle;

/**
 * @author Shou Matsumoto
 *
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
	{	{"OOBNExceptionMessage","Exceção geral de OOBN"},
		//{"compileToolTip","Compila a OOBN usando a classe atual"},
		
		{"DuplicateOOBNClassExceptionMessage","Foi encontrado uma classe duplicada"},
		

		{"InputNodeHasNoParents", "Nós de Input não devem possuir pais"},
		{"InstanceOutputNodeHasNoParents", "Nós de Output em instâncias não devem possuir pais"},
		{"InstanceInputNodeHasNoMultipleParents", "Nós de Input em instâncias não devem possuir múltiplos pais"},
		{"instancesInCircle", "Não compilada: instâncias compartilham os nós em círculo, e isso não pode ser calculado.\nO nó {0} está em {1} e em {2},\nmas não é usado no caminho entre elas, em: {3}.\nColoque os nós dessas instâncias em uma só classe."},
		{"partsNotConnected", "Não compilada: nem todas as partes da classe estão ligadas.\nO nó \"{2}\" ({3}) não tem ligação com o nó \"{0}\" ({1}).\nLigue as partes deles ou coloque-as em classes separadas."},
		{"sameFullName", "Não compilada: dois nós teriam o mesmo nome, {0},\nporque um nó de uma instância recebe o nome dela na frente.\nSão {1} e {2}.\nDê outro nome a um deles ou à sua instância."},
		{"sameNodeInTwoInputs", "Não compilada: na instância {0}, as entradas \"{1}\" e \"{2}\" estão ligadas ao mesmo nó, \"{3}\".\nUm nó só pode ser ligado a uma entrada de cada instância. Ligue uma das duas entradas a outro nó."},
		{"NoNodeIsParentOf2InstanceInput","Um nó não deve ser pai de duas ou mais instâncias de Input"},
		{"PleaseAddParentToInstanceInputNodes","Insira um arco a um nó de Input"},
		{"PleaseAddChildToInstanceOutputNodes", "Insira um arco a um nó de Output"},
		{"InstanceInputTypeCompatibilityFailed", "Os tipos dos nós estão incompatíveis. Cheque o número e o nome dos estados"},
		{"ClassCycleFound", "Ciclo encontrado: a classe contém ela mesma"},
	};
}
