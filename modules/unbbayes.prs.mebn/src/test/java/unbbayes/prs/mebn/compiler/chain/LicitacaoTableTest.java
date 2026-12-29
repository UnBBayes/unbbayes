package unbbayes.prs.mebn.compiler.chain;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;

/**
 * The table of {@code SocioLaranja} in {@code versao 2/Licitacao05} (#3149). Its golden case cannot show it, because the model has no person,
 * and the script compiled without a warning while none of its conditions could apply (#3181).
 */
public class LicitacaoTableTest {

	/** Both models have the same 36 rows, so they give the same table; 18 different answers show that the conditions apply. */
	@Test
	public void socioLaranjaHasTheTableOfLicitacao() throws Exception {
		Map<String, String> expected = columns("Licitacao.ubf");
		assertEquals("columns", 135, expected.size());
		assertEquals("different answers", 18, new TreeSet<String>(expected.values()).size());
		assertEquals(expected, columns("versao 2/Licitacao05.ubf"));
	}

	/** @return for one instance, the parents' states of each column to the probabilities of the column */
	private static Map<String, String> columns(String model) throws Exception {
		GroundNode node = new GroundNode(
				UbfIO.getInstance().loadMebn(new File("../../examples/mebn/CGU", model)).getDomainResidentNode("SocioLaranja"), 1);
		double[] cells = node.compile();
		int size = node.input.states.size();
		Map<String, String> columns = new TreeMap<String, String>();
		for (int column = 0; column < cells.length / size; column++) {
			TreeSet<String> states = new TreeSet<String>(); // the parents may be in another order
			int rest = column;
			for (ChainInput.Parent parent : node.input.parents) {
				states.add(parent.name + "=" + parent.states.get(rest % parent.states.size()));
				rest /= parent.states.size();
			}
			columns.put(states.toString(), node.input.states + " " + Arrays.toString(Arrays.copyOfRange(cells, column * size, (column + 1) * size)));
		}
		return columns;
	}
}
