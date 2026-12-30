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
		{ "schemaXml", "XML com o esquema do banco" },
		{ "source", "Fonte:" },
		{ "url", "URL:" },
		{ "ok", "OK" },
		{ "cancel", "Cancelar" },
		{ "parentPathTitle", "Escolha um caminho até o pai" },
		{ "aggregateFunction", "Função de agregação:" },
		{ "parentPath", "Caminho até o pai:" },
		{ "parentPathTip", "Caminho até o pai (no sentido do pai para o filho)" },
		{ "collapseExpand", "Recolher/expandir" },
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
		{ "impossibleObservations", "As observações do banco de dados não podem ser todas verdadeiras com estas tabelas de probabilidade, por isso não há números." },
		{ "tooImprobable", "As observações do banco de dados são improváveis demais para calcular, por isso não há números." },
		{ "observedColumns", "Colunas observadas: {0}" },
		{ "moreObservations", "e mais {0} observações" },
		{ "subtractManyParents", "A subtração (subtract) exige um só pai: com vários, a ordem deles, e portanto a diferença, não é definida. Escolha outra função de agregação." },
		{ "dbConnectionError", "Erro ao conectar ao banco de dados: " },
	};
}
