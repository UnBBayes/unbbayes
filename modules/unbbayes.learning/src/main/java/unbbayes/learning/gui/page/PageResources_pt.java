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
				{ "resume", "Voltar \u00e0 tarefa" },
				{ "back", "Voltar" },
				{ "continueTo", "Continuar para {0}" },
				{ "help", "Ajuda" },
				{ "ready", "Pronto." },
				{ "saveOff", "Abra a rede primeiro, depois salve." },
				{ "helpAddress", "https://unbbayes.org/unbbayes/pt/aprendizagem/" },
		};
	}
}
