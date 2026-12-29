package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.awt.Component;
import java.awt.Container;

import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.Test;

/** The window says beside an inference's answer that the numbers are estimates (#663). */
public class EstimateNoteTest {

	private static JScrollPane scrollPaneShowing(Container parent, String text) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JScrollPane && ((JScrollPane) child).getViewport().getView() instanceof JTextArea
					&& ((JTextArea) ((JScrollPane) child).getViewport().getView()).getText().equals(text)) {
				return (JScrollPane) child;
			}
			if (child instanceof Container) {
				JScrollPane found = scrollPaneShowing((Container) child, text);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	public void theNoteStandsAboveAnAnswerAndOnlyThen() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			Janela window = new Janela();
			window.showAnswer("0.62 Cancer(Anna)");
			JScrollPane answer = scrollPaneShowing(window, "0.62 Cancer(Anna)");
			assertEquals(Texts.get("estimateNote"), ((JLabel) answer.getColumnHeader().getView()).getText());
			window.showAnswer("");
			assertNull(answer.getColumnHeader().getView());
		});
	}
}
