package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JComboBox;
import javax.swing.JTable;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningRequest;

/** Step 2 of <i>Learn a classifier</i> asks what to predict and how the clues may depend on each other (#3138). */
public class ClassifierVariablesTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private static VariablesStep step(File file) throws Exception {
		LearningData data = LearningData.read(file);
		VariablesStep step = new VariablesStep(WORDS, () -> data, () -> LearningRequest.of(data), true);
		step.component();
		return step;
	}

	private File file(String... lines) throws Exception {
		File file = folder.newFile();
		Files.write(file.toPath(), Arrays.asList(lines), StandardCharsets.UTF_8);
		return file;
	}

	private static Component find(Component in, String name) {
		if (name.equals(in.getName())) {
			return in;
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				Component found = find(child, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	public void theVariableToPredictIsAlwaysIn() throws Exception {
		VariablesStep step = step(file("A,B,C", "x,0a,p", "y,0b,q", "x,0a,q"));
		JTable table = (JTable) find(step.component(), "variableRows");
		assertEquals("the last column at first", "C", step.predicted());
		assertEquals(VariablesStep.Clues.TREE, step.clues());
		assertEquals("2 clues, 1 variable to predict.", step.status());
		assertFalse(step.hasChanges());
		assertFalse("its box is off", table.isCellEditable(2, 0));
		assertEquals("To predict", table.getValueAt(2, 3));
		assertEquals("Clue", table.getValueAt(0, 3));

		((javax.swing.JButton) find(step.component(), "selectNone")).doClick(0);
		assertEquals(Arrays.asList("C"), step.getVariables());
		assertEquals("Tick at least one clue.", step.problem());
		assertNull(step.request());
		((javax.swing.JButton) find(step.component(), "selectAll")).doClick(0);

		@SuppressWarnings("unchecked")
		JComboBox<String> predict = (JComboBox<String>) find(step.component(), "predict");
		table.getModel().setValueAt(false, 1, 0);
		predict.setSelectedItem("A");
		assertEquals("A", step.predicted());
		assertEquals("leaving a column out never changes what is predicted", Arrays.asList("A", "C"), step.getVariables());
		table.getModel().setValueAt(false, 2, 0);
		assertEquals("A", step.predicted());
		assertTrue(step.hasChanges());
		step.kept();
		assertFalse("what is in an opened network is no longer work to lose", step.hasChanges());
		predict.setSelectedItem("B");
		assertTrue(step.hasChanges());
	}

	@Test
	public void scoresAreSaidAndEveryColumnOfThemIsIn() throws Exception {
		String[] lines = new String[31];
		lines[0] = "Disease,Cough,Fever";
		for (int i = 1; i < lines.length; i++) {
			lines[i] = (i % 2 == 0 ? "flu" : "cold") + ",0." + (100 + i) + ",0." + (200 + i);
		}
		VariablesStep step = step(file(lines));
		assertEquals("scores are not what is predicted", "Disease", step.predicted());
		assertEquals(VariablesStep.Clues.SCORES, step.clues());
		assertTrue(find(step.component(), "scoresSaid").isVisible());
		assertEquals("numbers that are all different are left in", 3, step.getVariables().size());
		assertFalse(find(step.component(), "tree").getParent().getParent().isVisible());
	}

	@Test
	public void aScoreColumnOfFewValuesIsNotPredictedAtFirst() throws Exception {
		VariablesStep step = step(file("Disease,Cough,Fever", "flu,0.1,0.2", "cold,0.3,0.4", "flu,0.3,0.2", "cold,0.1,0.4"));
		assertEquals("Disease", step.predicted());
		assertEquals(VariablesStep.Clues.SCORES, step.clues());
	}

	@Test
	public void aFileWithNothingToPredictSaysSo() throws Exception {
		VariablesStep step = step(file("A,B", "x,p", "x,p"));
		((javax.swing.JButton) find(step.component(), "selectAll")).doClick(0);
		assertNull(step.predicted());
		assertEquals(WORDS.getString("nonePredictable"), step.problem());
		assertEquals(step.problem(), step.status());
		assertNull(step.request());
	}

	@Test
	public void aColumnNameIsNeverDrawnAsHtml() throws Exception {
		VariablesStep step = step(file("A,B", "x,p", "y,q"));
		@SuppressWarnings("unchecked")
		JComboBox<String> predict = (JComboBox<String>) find(step.component(), "predict");
		javax.swing.JComponent drawn = (javax.swing.JComponent) predict.getRenderer()
				.getListCellRendererComponent(new javax.swing.JList<String>(), "<html><b>x", 0, false, false);
		assertEquals(Boolean.TRUE, drawn.getClientProperty("html.disable"));
	}

	@Test
	public void theShapeHasAnArcToEachClue() throws Exception {
		VariablesStep step = step(file("A,B,C", "x,0a,p", "y,0b,q", "x,0a,q"));
		ReviewPicture picture = (ReviewPicture) find(step.component(), "shapePicture");
		assertEquals(2, arcs(picture));
		((JTable) find(step.component(), "variableRows")).getModel().setValueAt(false, 0, 0);
		assertEquals(1, arcs(picture));
	}

	@Test
	public void aScoreColumnShowsItsRange() throws Exception {
		VariablesStep step = step(file("Disease,Cough", "flu,0.4", "cold,0.15", "flu,0.9", "cold,?"));
		JTable table = (JTable) find(step.component(), "variableRows");
		Component cell = table.prepareRenderer(table.getCellRenderer(1, 2), 1, 2);
		char decimal = java.text.DecimalFormatSymbols.getInstance().getDecimalSeparator();
		assertEquals("from 0.15 to 0.9".replace('.', decimal), ((javax.swing.JLabel) cell).getText());
	}

	private static int arcs(ReviewPicture picture) {
		int arcs = 0;
		for (Component each : picture.getComponents()) {
			arcs += each instanceof unbbayes.draw.UShapeLine ? 1 : 0;
		}
		return arcs;
	}

	@Test
	public void aChoiceIsForgottenWithAFileThatHasNoSuchColumn() throws Exception {
		LearningData[] data = { LearningData.read(file("A,B", "x,p", "y,q")) };
		VariablesStep step = new VariablesStep(WORDS, () -> data[0], () -> LearningRequest.of(data[0]), true);
		step.component();
		@SuppressWarnings("unchecked")
		JComboBox<String> predict = (JComboBox<String>) find(step.component(), "predict");
		predict.setSelectedItem("A");
		assertTrue(step.hasChanges());
		data[0] = LearningData.read(file("C,D", "x,p", "y,q"));
		assertEquals("D", step.predicted());
		assertFalse(step.hasChanges());
	}
}
