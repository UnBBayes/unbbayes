package unbbayes.prm.view.resources;

import java.util.ListResourceBundle;

/** Portuguese texts of the PRM - RU plug-in's windows (#560); the keys are {@link PrmRuResources}'s. */
public class PrmRuResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return CONTENTS;
	}

	static final Object[][] CONTENTS = {
		{ "newDataSourceTitle", "Nova fonte de dados" },
		{ "database", "Banco de dados" },
		{ "source", "Fonte:" },
		{ "url", "URL:" },
		{ "ok", "OK" },
		{ "cancel", "Cancelar" },
		{ "parentPathTitle", "Escolha um caminho até o pai" },
		{ "aggregateFunction", "Função de agregação:" },
		{ "parentPath", "Caminho até o pai:" },
		{ "windowTitle", "Plug-in PRM" },
		{ "dependencyStructure", "Estrutura de dependência" },
		{ "arrow", "Seta" },
		{ "accept", "Aceitar" },
		{ "loadModelTip", "Abrir modelo probabilístico" },
		{ "saveModelTip", "Salvar modelo probabilístico" },
		{ "selectDataFile", "Escolha o arquivo de dados" },
		{ "noPathMessage", "Não há caminho possível entre os atributos" },
		{ "noPathTitle", "Sem caminho" },
		{ "error", "Erro" },
		{ "errorPrefix", "Erro: " },
		{ "dbConnectionError", "Erro ao conectar ao banco de dados: " },
	};
}
