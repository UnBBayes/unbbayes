package unbbayes.prs.mln.resources;

import java.util.ListResourceBundle;

/**
 * Texts of the MLN plug-in, in Portuguese. The keys are those of {@link Resources}.
 */
public class Resources_pt extends ListResourceBundle {

	/** @return the key and text pairs */
	@Override
	protected Object[][] getContents() {
		return CONTENTS;
	}

	/** The key and text pairs. */
	static final Object[][] CONTENTS = {
		{ "dbSettingsErrorTitle", "MLN: configurações do banco de dados" },
		{ "dbSettingsError", "Inferir executa o Tuffy, que precisa de um servidor de banco de dados PostgreSQL, mas"
				+ " não foi possível ler as configurações dele:\n{0}\n\n"
				+ "Coloque o endereço do servidor (jdbc), o usuário e a senha em\n{1}" },
		{ "dbConnectionErrorTitle", "MLN: sem banco de dados" },
		{ "inferErrorTitle", "MLN: a inferência parou" },
		{ "inferError", "O Tuffy encontrou um erro, então não há resposta:\n\n{0}\n\n"
				+ "Corrija-o e clique em Inferir de novo." },
		{ "inferPartFailed", "Uma parte da inferência falhou: {0}" },
		{ "dbConnectionError", "Inferir executa o Tuffy, que precisa de um servidor de banco de dados PostgreSQL.\n"
				+ "Não foi possível conectar a {0} como usuário {1}:\n{2}\n\n"
				+ "Inicie um servidor PostgreSQL ou altere as configurações em\n{3}" },
		{ "dbUserFileHint", "Dica: coloque suas configurações em {0}. Esse arquivo é lido primeiro e mantém sua"
				+ " senha fora da pasta do plug-in." },
		// a janela MLN (#512)
		{ "mlnFile", "Arquivo MLN: " },
		{ "evidenceFile", "Arquivo de evidências: " },
		{ "queryFile", "Arquivo de consultas: " },
		{ "query", "Consulta: " },
		{ "search", "Busca: " },
		{ "parameter", "Parâmetro" },
		{ "value", "Valor" },
		{ "inferenceType", "Tipo de inferência: " },
		{ "operationError", "Erro na operação" },
		{ "parameterNotNumber", "Na aba Parâmetros, estes precisam de um número: {0}" },
		{ "parametersMissing", "Não foi possível ler o arquivo dos parâmetros, então a aba Parâmetros está vazia:\n{0}" },
		{ "apply", "Aplicar" },
		{ "save", "Salvar" },
		{ "load", "Abrir" },
		{ "infer", "Inferir" },
		{ "send", "Enviar" },
		{ "addPredicate", "Adicionar predicado" },
		{ "removePredicate", "Remover predicado" },
		{ "addFormula", "Adicionar fórmula" },
		{ "removeFormula", "Remover fórmula" },
		{ "addEvidence", "Adicionar evidência" },
		{ "removeEvidence", "Remover evidência" },
		{ "textTab", "Texto" },
		{ "textTabTip", "O modelo como texto" },
		{ "modelTab", "Modelo" },
		{ "modelTabTip", "Os predicados, as fórmulas e as evidências do modelo" },
		{ "inferenceTab", "Inferência" },
		{ "estimateNote", "Estes números são estimativas e podem estar longe do correto." },
		{ "parametersTab", "Parâmetros" },
		{ "predicates", "Predicados" },
		{ "formulas", "Fórmulas" },
		{ "evidence", "Evidências" },
		{ "inputPredicates", "Digite os novos predicados:" },
		{ "inputFormulas", "Digite as novas fórmulas:" },
		{ "inputEvidence", "Digite as novas evidências:" },
		{ "choosePredicate", "Escolha o predicado a remover:" },
		{ "chooseFormula", "Escolha a fórmula a remover:" },
		{ "chooseEvidence", "Escolha a evidência a remover:" },
		{ "confirmRemovePredicate", "Remover o predicado \"{0}\"?\nIsso não pode ser desfeito." },
		{ "confirmRemoveFormula", "Remover a fórmula \"{0}\"?\nIsso não pode ser desfeito." },
		{ "confirmRemoveEvidence", "Remover a evidência \"{0}\"?\nIsso não pode ser desfeito." },
		{ "predicateAdded", "Predicado adicionado." },
		{ "predicateRemoved", "Predicado removido." },
		{ "formulaAdded", "Fórmula adicionada." },
		{ "formulaRemoved", "Fórmula removida." },
		{ "evidenceAdded", "Evidência adicionada." },
		{ "evidenceRemoved", "Evidência removida." },
		{ "dual", "Dual" },
		{ "marginal", "Marginal" },
		{ "map", "Inferência MAP" },
		{ "param-ActivateAll", "Marca todos os átomos desconhecidos como ativos na instanciação." },
		{ "param-cw", "Predicados de mundo fechado, separados por vírgula." },
		{ "paramQualquer", "Predicados de mundo fechado, separados por vírgula." },
		{ "param-maxTries", "Número máximo de tentativas no WalkSAT." },
		{ "param-maxFlips", "Número máximo de inversões por tentativa." },
		{ "param-learnwt", "Executa o Tuffy no modo de aprendizagem discriminativa de pesos." },
		{ "param-mcsatSamples", "Número de amostras usadas pelo MC-SAT." },
		{ "param-dMaxIter", "Número máximo de iterações na aprendizagem." },
	};
}
