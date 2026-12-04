package unbbayes.metaphor.afin.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Arquivo de recurso para o metaphor do AFIN. Localization = portugues.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 05/04/2002
 */

public class AFINMetaphorResources_pt extends ListResourceBundle {

    /**
	 *  Sobrescreve getContents e retorna um array, onde cada item no array é
	 *	um par de objetos. O primeiro elemento do par é uma String chave, e o
	 *	segundo é o valor associado a essa chave.
	 *
	 * @return O conteúdo dos recursos
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * Os recursos
	 */
	static final Object[][] contents =
	{	
		{"File","Arquivo"},
		{"Help","Ajuda"},
		{"OpenButton","Abre uma rede bayesiana"},
		{"Propagate","Obtém o resultado"},
		{"Status","Status"},
		{"StatusInitialized","Programa inicializado"},
		{"FindingEntry","Entrada"},
		{"Report","Resultado"},
		{"FileTypes","Networks (*.net) ou XML-BIF(*.xml)"},
		{"HighestProb", "Ocorrências com maiores probabilidades:"},
		{"LowestProb", "Ocorrências com menores probabilidades:"},
		{"Description" , "Descrição:"},
		{"WhyNot","Por que não?"},
		{"FileOpened","Arquivo aberto com sucesso"},
		{"Conditionant","Comentários sobre condicionantes."},
		{"OpenItem", "Abrir arquivo"},
		{"ExitItem", "Sair"},
		{"AboutItem", "Sobre"},
		{"UnBBayesMetaphor","Metáfora UnBBayes"},
		{"propagationError","Não foi possível propagar os achados: {0}"},
	};
}