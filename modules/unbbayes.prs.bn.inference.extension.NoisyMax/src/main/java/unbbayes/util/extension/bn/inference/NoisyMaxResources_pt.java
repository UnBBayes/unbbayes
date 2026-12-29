package unbbayes.util.extension.bn.inference;

import java.util.ListResourceBundle;

/**
 * Portuguese texts of the Noisy-MAX plug-in (issue #554). The source file is UTF-8 (the module compiles with UTF-8), so the accented characters are written as they are.
 */
public class NoisyMaxResources_pt extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{ "plugin.simpleICI.name", "Noisy Min/Max/XOR/Add" },
		{ "plugin.simpleICI.description", "Painel para distribuição noisy-min/max/xor/soma simples" },
		{ "plugin.average.name", "Noisy Média" },
		{ "plugin.average.description", "Painel para distribuição noisy-média (média ponderada)" },
		{ "plugin.orPlusMinus.name", "Noisy OR+/OR-" },
		{ "plugin.orPlusMinus.description", "Painel para distribuição Noisy OR+/OR- (noisy OR com suporte a influência negativa)" },
		{ "iciRequirement", "Esta versão exige pelo menos 2 pais e 2 estados para a distribuição ICI." },
		{ "iciPanelBorder", "Escolha uma distribuição e informe seus parâmetros. Ao pressionar \"Confirmar\", a tabela de probabilidade condicional original será sobrescrita." },
		{ "iciPanelToolTip", "Os estados nulos dos pais são assumidos como seus primeiros estados, e o último estado do nó será definido automaticamente como 1 menos os valores anteriores." },
		{ "distributionLabel", "Distribuição: " },
		{ "distributionToolTip", "Escolha o tipo de distribuição" },
		{ "distribution.NOISY_MAX", "Noisy-MAX" },
		{ "distribution.NOISY_MIN", "Noisy-MIN" },
		{ "distribution.NOISY_XOR", "Noisy-XOR" },
		{ "distribution.NOISY_ADD", "Noisy-ADD" },
		{ "cellKeeps", "O valor continua" },
		{ "weightLabel", "Peso dos nós com influência positiva: " },
		{ "weightToolTip", "O peso dos nós com influência positiva em comparação com os de influência negativa." },
		{ "negativeInfluenceButton", "Especificar nós com influência negativa " },
		{ "negativeInfluenceToolTip", "Abre um formulário para selecionar os pais com influência negativa." },
		{ "iciJunctionTreeName", "Árvore de Junção com ICI" },
		{ "iciJunctionTreeDescription", "Algoritmo de árvore de junção otimizado para nós ICI." },
		{ "errorMarginLabel", "Maior diferença do Noisy-MAX (ε): " },
		{ "errorMarginToolTip", "<html>Uma tabela conta como Noisy-MAX se nenhum número dela difere do Noisy-MAX mais do que isto.<br>"
			+ "Com um valor maior, mais tabelas contam, mas as probabilidades podem ficar erradas, sobretudo as de eventos raros.</html>" },
	};
}
