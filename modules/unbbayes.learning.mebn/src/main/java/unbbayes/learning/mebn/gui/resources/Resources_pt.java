package unbbayes.learning.mebn.gui.resources;

import java.util.ListResourceBundle;

/** Textos em português do plug-in "Aprender MTheory a partir de dados..." (#2582). */
public class Resources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return CONTENTS;
	}

	static final Object[][] CONTENTS = {
			{ "menuItem", "Aprender MTheory a partir de dados... (prévia)" },
			{ "dialogTitle", "Aprender MTheory a partir de dados (prévia)" },
			{ "previewNote", "<html><b>Prévia.</b> MEBN Learning 0.2.0: amostra dados de uma MTheory, aprende uma MTheory de volta e compara as duas.</html>" },
			{ "mtheoryLabel", "MTheory original (.ubf):" },
			{ "populationLabel", "Arquivo de população (.json):" },
			{ "seedLabel", "Semente:" },
			{ "outDirLabel", "Pasta da execução:" },
			{ "programLabel", "Programa mebn-learning:" },
			{ "programFromPath", "(encontrado no PATH)" },
			{ "browse", "Procurar..." },
			{ "run", "Executar" },
			{ "cancel", "Cancelar" },
			{ "close", "Fechar" },
			{ "ubfFilter", "Arquivos de MTheory (*.ubf)" },
			{ "logTitle", "Saída" },
			{ "statusRunning", "Executando mebn-learning e2e..." },
			{ "statusCancelled", "Cancelado." },
			{ "statusFailed", "O mebn-learning parou com o código de saída {0}. A saída acima diz por quê." },
			{ "statusStartFailed", "Não foi possível iniciar {0}: {1}" },
			{ "statusDone", "Pronto. Abrindo a MTheory original, a aprendida e o relatório." },
			{ "statusMissing", "A execução terminou, mas faltam estes arquivos: {0}" },
			{ "problemNoMTheory", "Escolha o arquivo da MTheory original." },
			{ "problemNotUbf", "A MTheory original deve ser um arquivo .ubf." },
			{ "problemPopulation", "Escolha o arquivo de população (.json): quais indivíduos amostrar." },
			{ "problemOutDirNotEmpty", "A pasta da execução já contém arquivos; uma execução nunca sobrescreve outra. Escolha uma pasta vazia ou nova." },
			{ "jsonFilter", "Arquivos de população (*.json)" },
			{ "statusFailed2", "O mebn-learning parou: entrada inválida, ou falta o lado Java (código de saída 2). A saída acima diz qual." },
			{ "statusFailed3", "O mebn-learning não conseguiu escrever a pasta da execução (código de saída 3)." },
			{ "statusFailed4", "Uma etapa do mebn-learning falhou (código de saída 4). A saída acima nomeia a etapa e o seu log." },
			{ "problemDevicePath", "No Windows, escolha mebn-learning.exe pelo caminho normal (por exemplo C:\\Users\\voce\\.local\\bin\\mebn-learning.exe), não um caminho \\\\?\\ ou \\\\.\\: o UnBBayes os recusa por segurança." },
			{ "problemNotExe", "No Windows, escolha mebn-learning.exe: o UnBBayes executa só um programa .exe, pois um arquivo de lote (.bat, .cmd) não pode ser executado com segurança com caminhos de arquivo como argumentos." },
			{ "problemNoOutDir", "Escolha a pasta da execução." },
			{ "problemOutDirIsFile", "A pasta da execução é um arquivo." },
			{ "problemNumber", "A semente deve ser um número inteiro." },
			{ "notFoundTitle", "mebn-learning não encontrado" },
			{ "notFoundText", "<html>O UnBBayes executa o programa <code>mebn-learning</code>, e ele não está configurado aqui nem no PATH.<br><br>"
					+ "Instale-o com o <a href=\"https://docs.astral.sh/uv/\">uv</a>:<br>"
					+ "<code>uv tool install \"git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning\"</code><br>"
					+ "ou com o pipx:<br>"
					+ "<code>pipx install \"git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning\"</code><br><br>"
					+ "Depois reinicie o UnBBayes, ou escolha o programa com Procurar neste diálogo.<br>"
					+ "O primeiro passo do tutorial explica: {0}</html>" },
			{ "tutorialUrl", "https://unbbayes.org/unbbayes/pt/mebn-learning-na-janela/#o-que-voc%C3%AA-precisa" },
			{ "originalTitle", "Original: {0}" },
			{ "learnedTitle", "Aprendida: {0}" },
			{ "reportTitle", "Relatório de comparação: {0}" },
			{ "openFailed", "Não foi possível abrir {0}: {1}" }, };
}
