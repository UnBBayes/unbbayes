package unbbayes.actions.resources;

import java.util.ListResourceBundle;

/**
 * Names of the undo steps that actions record, as the Edit menu shows them ("Undo Add Node")
 * (issue #486); Portuguese.
 */
public class ActionResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return contents;
	}

	private static final Object[][] contents = {
		{"addNodeEdit", "Adicionar N\u00f3"},
		{"removeNodeEdit", "Excluir N\u00f3"},
		{"renameNodeEdit", "Renomear N\u00f3"},
		{"setStatesEdit", "Editar Estados"},
		{"addEdgeEdit", "Adicionar Arco"},
		{"removeEdgeEdit", "Excluir Arco"},
		{"moveNodeEdit", "Mover N\u00f3"},
		{"layoutNetworkEdit", "Organizar Rede"},
		{"explanationEdit", "Explica\u00e7\u00e3o do N\u00f3"},
		{"hierarchyEdit", "Hierarquia"},
		{"nodeColorEdit", "Cor do N\u00f3"},
		{"networkNameEdit", "Nome da Rede"},
		{"setTableEdit", "Editar Tabela"},
		{"batchEdit", "Assistente"},
		{"createNetworkEdit", "Criar Rede"},
	};
}
