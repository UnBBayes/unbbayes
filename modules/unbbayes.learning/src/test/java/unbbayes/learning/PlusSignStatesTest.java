package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * A data value that starts with a plus sign, such as {@code +1}, is read as one whole value (issue
 * #1539). #891 made digits, {@code .} and {@code -} word characters in both data readers, but not
 * {@code +}: the {@code StreamTokenizer} still returned {@code +} as an ordinary character, so every
 * {@code +1} became a state named {@code 0.0} and the {@code 1} after it shifted the row.
 */
public class PlusSignStatesTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** A signed change next to a plain column: -1, 0 and +1, as in the review kit's digit-values file. */
	private File signedChanges() throws IOException {
		File data = tmp.newFile("signed-changes.txt");
		String text = "Dose Change\n" //
				+ "2-4 -1\n" //
				+ "5-9 0\n" //
				+ "10plus +1\n" //
				+ "2-4 +1\n" //
				+ "5-9 -1\n";
		Files.write(data.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return data;
	}

	/** @return the state names of {@code node}, in order */
	private static String[] states(Node node) {
		String[] ret = new String[node.getStatesSize()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = node.getStateAt(i);
		}
		return ret;
	}

	/** The text-mode reader (the one learning uses) keeps {@code +1} whole and every row in place. */
	@Test
	public void textModeReaderKeepsPlusSignedValues() throws IOException {
		TextModeConstructionController controller = new TextModeConstructionController(signedChanges(), null);
		List<LearningNode> variables = controller.getVariablesList();

		assertEquals(2, variables.size());
		assertArrayEquals(new String[] { "2-4", "5-9", "10plus" }, states(variables.get(0)));
		assertArrayEquals(new String[] { "-1", "0", "+1" }, states(variables.get(1)));
		assertEquals(5, controller.getCaseNumber());
		// rows 3 and 4 hold +1, the third state of Change
		assertEquals(2, controller.getMatrix()[2][1]);
		assertEquals(2, controller.getMatrix()[3][1]);
	}

	/** The GUI reader (Tools &gt; Learning's variable dialog) reads the same states. */
	@Test
	public void guiReaderKeepsPlusSignedValues() throws IOException {
		ConstructionController controller = new ConstructionController(signedChanges());
		assertTrue(controller.isLoaded());
		assertEquals(2, controller.getVariables().size());
		assertArrayEquals(new String[] { "-1", "0", "+1" }, states(controller.getVariables().get(1)));
		assertEquals(5, controller.getCaseNumber());
	}
}
