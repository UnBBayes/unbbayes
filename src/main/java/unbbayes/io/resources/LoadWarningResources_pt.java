package unbbayes.io.resources;

import java.util.ListResourceBundle;

/**
 * Mensagens dos problemas não fatais encontrados ao carregar um arquivo
 * ({@link unbbayes.io.LoadWarning}, issues #116 e #120), em português. Mesmas chaves e argumentos
 * de {@link LoadWarningResources}.
 * <br/><br/>
 * Sem Swing: parte do núcleo.
 */
public class LoadWarningResources_pt extends ListResourceBundle {

	/*
	 * (non-Javadoc)
	 * @see java.util.ListResourceBundle#getContents()
	 */
	protected Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{"line", "Linha {0}: "},

		// .dne
		{"dne.stateTitles.mismatch", "O nó {0} tem {1} estados e {2} títulos de estados: os títulos foram"
				+ " ignorados e os estados mantêm seus identificadores."},
		{"dne.stateTitles.duplicate", "Os títulos dos estados do nó {0} não são únicos ({1}): os títulos"
				+ " foram ignorados e os estados mantêm seus identificadores."},
		{"dne.block.ignored", "O UnBBayes não lê os {3,choice,0#blocos \"{0}\"|1#campos definidos pelo usuário"
				+ " (blocos \"user\")} dos nós, que foram ignorados em {1,choice,1#1 nó|1<{1} nós}: {2}."
				+ " Salvar o arquivo não os grava."},
		{"dne.decisionPolicy.ignored", "A política do nó de decisão {0} (seu \"{1}\", de uma rede resolvida"
				+ " pelo Netica) foi ignorada: o UnBBayes calcula a política ao compilar a rede."},
		{"dne.kind.readAsChance", "O nó {0} tem kind = {1}, que o UnBBayes não conhece (versões antigas do"
				+ " Netica gravam ASSUME): foi carregado como nó de probabilidade, e salvar o arquivo o grava"
				+ " assim (kind = NATURE)."},
		{"dne.probs.missing", "O arquivo não tem tabela de probabilidades para {0,choice,1#o nó {1}|1<{0} nós: {1}}. Como no"
				+ " Netica, todos os estados de um nó assim são igualmente prováveis."},
		{"dne.probs.undefined", "{0,choice,1#A tabela do nó {1} tem|1<As tabelas de {0} nós têm} casos sem probabilidades (@undef){0,choice,1#|1<: {1}}."
				+ " O UnBBayes tornou todos os estados igualmente prováveis neles. Preencha esses casos."},
		{"dne.equation.only", "{0,choice,1#O nó {1} tem uma equação e não tem tabela|1<{0} nós têm uma equação e não têm tabela: {1}}."
				+ " O UnBBayes não lê equações e deu a todos os estados a mesma probabilidade, que não é o que o Netica calcula."
				+ " Preencha {0,choice,1#a tabela dele|1<as tabelas deles} antes de usar as respostas."},
		{"dne.ranges.leftOut", "{0,choice,1#O nó {1} tem nomes para os estados e também faixas de números.|1<{0} nós têm nomes para"
				+ " os estados e também faixas de números: {1}.} O UnBBayes usa os nomes e deixa as faixas de fora. Salvar o arquivo"
				+ " não as grava.{2,choice,0#|0< O número de nomes e o número de faixas são diferentes em: {3}.}"},
		{"dne.evidence.leftOut", "O arquivo tem evidência para {0,choice,1#o nó {1}|1<{0} nós: {1}}. Abrir o arquivo não a insere,"
				+ " então as respostas não a levam em conta. Salvar o arquivo não a grava."},
		{"dne.evidence.entered", "O arquivo tem evidência para {0,choice,1#o nó {1}|1<{0} nós: {1}}. O UnBBayes a insere quando a rede é"
				+ " compilada pela primeira vez, então as respostas a levam em conta. Salvar o arquivo não a grava."},
		{"dne.evidence.notUsed", "O UnBBayes não pode usar esta evidência do arquivo: {1}. Ela não é um estado do nó, o número de um estado"
				+ " (contado a partir de 0), um valor medido em uma das suas faixas nem uma verossimilhança para cada estado, então as respostas"
				+ " não a levam em conta. Salvar o arquivo não a grava."},

		// .net
		{"net.hierarchyLabels.repaired", "A hierarquia de nós foi gravada por uma versão antiga sem escapes:"
				+ " {0,choice,1#1 rótulo foi lido como pasta e corrigido|1<{0} rótulos foram lidos como pastas"
				+ " e corrigidos} ({1}). Salvar o arquivo os grava com escapes."},
		{"net.unescapedQuote", "{1,choice,0#A descrição de explanação|1#A frase de explanação para {2}} do nó"
				+ " {0} tem aspas sem escape (arquivo gravado por uma versão antiga): só \"{3}\" foi lido, e o"
				+ " resto da linha foi ignorado: {4}"},
		{"net.huginDeclarations.ignored", "Declarações específicas do HUGIN ({2}) de {0,choice,1#1 nó|1<{0} nós}"
				+ " foram ignoradas: {1}. Salvar o arquivo não as grava."},
		{"net.potential.empty", "O potencial do nó {0} está vazio: sua tabela ficou vazia, preencha-a antes de"
				+ " compilar a rede."},

		// números, em .net e XMLBIF
		{"numeric.leftOut", "Não foi possível ler a distribuição do nó {0}: {1} O nó foi aberto com os estados"
				+ " e a tabela que estão no arquivo. Salvar o arquivo não grava a distribuição."},
		{"numeric.calculatedAgain", "A tabela do nó {0} não era a que a distribuição dele dá, por isso foi"
				+ " calculada de novo."},
		{"numeric.notCalculated", "Não foi possível calcular as tabelas a partir das distribuições. A rede foi aberta"
				+ " com as tabelas que estão no arquivo. O motivo: {0}"},

		// XMLBIF
		{"numeric.notRead", "Não foi possível ler as distribuições do arquivo. A rede foi aberta com os estados e"
				+ " as tabelas que estão no arquivo. Salvar o arquivo não grava as distribuições."},
		{"numeric.noNode", "O arquivo tem uma distribuição para o nó {0}, mas nenhum nó com esse nome, por isso a"
				+ " distribuição não foi aberta. Salvar o arquivo não a grava."},
		{"xmlbif.version.fallback", "O arquivo declara a versão {0} do XMLBIF, mas foi lido como XMLBIF {1}"
				+ " (a versão cujo formato ele tem): verifique a rede. Salvar o arquivo grava XMLBIF 0.6."},
	};
}
