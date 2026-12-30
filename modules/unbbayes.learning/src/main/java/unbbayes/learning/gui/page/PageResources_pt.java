package unbbayes.learning.gui.page;

import java.util.ListResourceBundle;

/** The words of the Learning page, in Portuguese. */
public class PageResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
				{ "title", "Aprendizagem" },
				{ "titleFile", "Aprendizagem: {0}" },
				{ "startQuestion", "O que voc\u00ea quer aprender?" },
				{ "learnNetworkTitle", "Aprender uma rede" },
				{ "learnNetworkText", "A partir de uma tabela com um caso por linha. O UnBBayes descobre quais colunas dependem de quais, e suas probabilidades." },
				{ "chooseData", "Escolher um arquivo de dados\u2026" },
				{ "startPage", "P\u00e1gina inicial" },
				{ "backTo", "Voltar para {0}" },
				{ "back", "Voltar" },
				{ "continueTo", "Continuar para {0}" },
				{ "help", "Ajuda" },
				{ "ready", "Pronto." },
				{ "saveOff", "Abra a rede primeiro e depois salve." },
				{ "helpAddress", "https://unbbayes.org/unbbayes/pt/aprendizagem/" },
				// step 1, Data (#3134)
				{ "dataStep", "Dados" },
				{ "howRead", "Como foi lido" },
				{ "separatorLabel", "Os valores s\u00e3o separados por" },
				{ "comma", "V\u00edrgula" },
				{ "semicolon", "Ponto e v\u00edrgula" },
				{ "tab", "Tabula\u00e7\u00e3o" },
				{ "blanks", "Espa\u00e7os" },
				{ "firstRowHasNames", "A primeira linha tem os nomes" },
				{ "missingLabel", "Tamb\u00e9m significam ausente (al\u00e9m de ? e vazio)" },
				{ "countsRows", "Uma coluna conta linhas repetidas" },
				{ "gaps", "Valores ausentes" },
				{ "gapsColumn", "{0}: {1}" },
				{ "gapsNote", "O m\u00e9todo recomendado ainda usa todas as linhas. N\u00e3o d\u00e1 para verificar quantas vezes cada arco volta, porque isso exige linhas completas." },
				{ "missingCell", "ausente" },
				{ "dataLine", "{0} {0,choice,1#linha|1<linhas}, {1} {1,choice,1#coluna|1<colunas}" },
				{ "notRead", "N\u00e3o lido" },
				{ "cannotRead", "N\u00e3o foi poss\u00edvel ler {0} ({1})." },
				{ "error.EMPTY", "O arquivo n\u00e3o tem linhas." },
				{ "error.WRONG_NUMBER_OF_VALUES", "A linha {0} tem {1} {1,choice,1#valor|1<valores}, mas h\u00e1 {2} {2,choice,1#coluna|1<colunas}." },
				{ "error.QUOTE_NOT_CLOSED", "A linha {0} abre aspas que n\u00e3o fecham." },
				{ "error.COLUMN_WITHOUT_NAME", "Linha {0}: a coluna {1} n\u00e3o tem nome." },
				{ "error.REPEATED_NAME", "Duas colunas se chamam {3}." },
				{ "error.NO_SUCH_COUNT_COLUMN", "N\u00e3o h\u00e1 coluna chamada {3}." },
				{ "error.NOT_A_COUNT", "Linha {0}: {3} n\u00e3o \u00e9 uma contagem de linhas." },
				{ "chooseFilter", "Arquivos de dados (txt, csv)" },
				{ "stepFailed", "N\u00e3o funcionou, e nenhum motivo foi dado." },
				{ "leaveTask", "Suas escolhas para {0} n\u00e3o s\u00e3o mantidas. Continuar?" },
				{ "leaveTaskTitle", "Aprendizagem" },
		};
	}
}
