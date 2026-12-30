package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/** A row of plain numbers that adds up to more than 1 is a problem of the table (#4852). It needs no display. */
public class TableRowSumTest {

	private final Words words = new Words(Locale.ENGLISH);

	private static List<ResidentNode> nodes(String file) throws Exception {
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(new File(file));
		return model.getDomainMFragList().stream().flatMap(mfrag -> mfrag.getResidentNodeList().stream()).collect(Collectors.toList());
	}

	/** The example of the issue: line 3 of the table of SRClass(sr, t). */
	@Test
	public void aRowOverOneIsRefusedWithItsLineAndSum() throws Exception {
		ResidentNode node = nodes("examples/mebn/StarTrek/StarTrek.ubf").stream()
				.filter(one -> one.getName().equals("SRClass")).findFirst().get();
		String script = node.getTableFunction();
		assertFalse(TableCheck.isRefused(node, words));
		assertTrue(script.contains("Nothing = 1"));
		int at = script.indexOf("Nothing = 1");
		int line = 1 + (int) script.substring(0, at).chars().filter(c -> c == '\n').count();
		TableCheck check = TableCheck.of(node, script.replaceFirst("Nothing = 1", "Nothing = 3"), words);
		assertTrue(check.isRefused());
		assertEquals(1, check.getFindings().size());
		String found = check.getFindings().get(0).message;
		assertTrue(found, found.matches("Line \\d+: the probabilities add up to 3, not to 1\\."));
		assertEquals("the line of the row that was changed", line, check.getFindings().get(0).line);
		TableCheck below = TableCheck.of(node, "\n\n" + script.replaceFirst("Nothing = 1", "Nothing = 3"), words);
		assertEquals("empty lines at the start count", line + 2, below.getFindings().get(0).line);
		assertTrue("beforeApplying refuses it too",
				TableCheck.beforeApplying(node, script.replaceFirst("Nothing = 1", "Nothing = 3"), words).isRefused());
	}

	/** Rounded numbers stay allowed, up to 0.0005 for each state of the node. */
	@Test
	public void roundingStaysAllowed() throws Exception {
		ResidentNode node = nodes("examples/mebn/StarTrek/StarTrek.ubf").stream()
				.filter(one -> one.getName().equals("SRClass")).findFirst().get();
		String states = node.getPossibleValueList().stream().map(state -> state.getName()).limit(3).collect(Collectors.joining(","));
		String[] name = states.split(",");
		String row = "[ " + name[0] + " = .3334, " + name[1] + " = .3334, " + name[2] + " = .3334 ]";
		assertFalse(TableCheck.of(node, row, words).isRefused());
		assertFalse(TableCheck.of(node, "[ " + name[0] + " = .6497, " + name[1] + " = .3504, " + name[2] + " = 0 ]", words).isRefused());
		assertTrue(TableCheck.of(node, "[ " + name[0] + " = .1, " + name[1] + " = .99, " + name[2] + " = 0 ]", words).isRefused());
	}

	/** The one example with such a typing mistake opens, shows the problem, and keeps the numbers as typed. */
	@Test
	public void theExampleWithSuchARowShowsIt() throws Exception {
		List<ResidentNode> refused = nodes("../../examples/mebn/LahoreBombing/LahoreBombing32.ubf").stream()
				.filter(node -> TableCheck.isRefused(node, words)).collect(Collectors.toList());
		assertFalse(refused.isEmpty());
		assertTrue(refused.stream().anyMatch(node -> node.getTableFunction().contains(".99")));
		ResidentNode bad = refused.stream().filter(node -> node.getTableFunction().contains(".99")).findFirst().get();
		File saved = File.createTempFile("rowsum", ".ubf");
		new UbfIO().saveMebn(saved, bad.getMFrag().getMultiEntityBayesianNetwork());
		assertTrue("saved with the numbers as typed", nodes(saved.getPath()).stream()
				.anyMatch(node -> node.getName().equals(bad.getName()) && node.getTableFunction().equals(bad.getTableFunction())));
	}
}
