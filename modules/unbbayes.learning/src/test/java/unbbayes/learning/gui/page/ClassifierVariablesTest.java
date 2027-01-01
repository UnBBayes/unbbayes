package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.geom.Line2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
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
		ShapePicture picture = (ShapePicture) find(step.component(), "shapePicture");
		assertEquals(Arrays.asList("C", "A", "B"), picture.names());
		((JTable) find(step.component(), "variableRows")).getModel().setValueAt(false, 0, 0);
		assertEquals(Arrays.asList("C", "B"), picture.names());
	}

	@Test
	public void noArcOfTheShapePassesThroughAnotherClue() throws Exception {
		for (int clues = 1; clues <= 12; clues++) {
			StringBuilder names = new StringBuilder("target"), one = new StringBuilder("x"), other = new StringBuilder("y");
			for (int i = 0; i < clues; i++) {
				names.append(",a_rather_long_name_of_a_clue_").append(i);
				one.append(",p");
				other.append(",q");
			}
			VariablesStep step = step(file(names.toString(), one.toString(), other.toString()));
			((javax.swing.JComboBox<?>) find(step.component(), "predict")).setSelectedItem("target");
			ShapePicture picture = (ShapePicture) find(step.component(), "shapePicture");
			List<Rectangle> boxes = picture.boxes();
			assertEquals(Math.min(clues, ShapePicture.MOST_CLUES) + 1, boxes.size());
			for (int to = 1; to < boxes.size(); to++) {
				Line2D arc = new Line2D.Double(boxes.get(0).getCenterX(), boxes.get(0).getCenterY(),
						boxes.get(to).getCenterX(), boxes.get(to).getCenterY());
				for (int box = 1; box < boxes.size(); box++) {
					assertTrue(clues + " clues: arc " + to + " and box " + box, box == to || !arc.intersects(boxes.get(box)));
					assertTrue("boxes apart", box == to || !boxes.get(to).intersects(boxes.get(box)));
				}
			}
			if (clues > ShapePicture.MOST_CLUES) {
				assertEquals("and " + (clues - 3) + " more", picture.names().get(4));
			}
		}
	}

	@Test
	public void paintingTheCardsOfTheCluesChangesNoFont() throws Exception {
		VariablesStep step = step(file("A,B,C", "x,0a,p", "y,0b,q", "x,0a,q"));
		javax.swing.JRadioButton tree = (javax.swing.JRadioButton) find(step.component(), "tree");
		java.awt.Font font = tree.getFont();
		javax.swing.JComponent card = (javax.swing.JComponent) tree.getParent();
		card.setSize(card.getPreferredSize());
		card.paint(new java.awt.image.BufferedImage(card.getWidth(), card.getHeight(),
				java.awt.image.BufferedImage.TYPE_INT_ARGB).getGraphics());
		// a new font asks for another painting, which would never end
		assertSame(font, tree.getFont());
	}

	@Test
	public void theSentenceUnderTheTableFollowsWhatIsPredicted() throws Exception {
		String[] lines = new String[31];
		lines[0] = "Disease,Cough,Fever";
		for (int i = 1; i < lines.length; i++) {
			lines[i] = (i % 2 == 0 ? "flu" : "cold") + "," + (i % 10) / 10.0 + "," + i / 100.0;
		}
		VariablesStep step = step(file(lines));
		javax.swing.JComboBox<?> predict = (javax.swing.JComboBox<?>) find(step.component(), "predict");
		predict.setSelectedItem("Disease");
		((JTable) find(step.component(), "variableRows")).setRowSelectionInterval(2, 2);
		String asScores = texts(step.component());
		predict.setSelectedItem("Cough");
		String asStates = texts(step.component());
		assertTrue(asStates, asStates.contains("30"));
		predict.setSelectedItem("Disease");
		assertEquals(asScores, texts(step.component()));
	}

	/** @return the texts of the page that are shown */
	private static String texts(Component component) {
		if (!component.isVisible()) {
			return "";
		}
		StringBuilder all = new StringBuilder();
		if (component instanceof javax.swing.text.JTextComponent) {
			all.append(((javax.swing.text.JTextComponent) component).getText()).append('\n');
		}
		if (component instanceof javax.swing.JButton) {
			all.append(((javax.swing.JButton) component).getText()).append('\n');
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				all.append(texts(child));
			}
		}
		return all.toString();
	}

	@Test
	public void cellsThatAreNotScoresAreNamedBeforeLearning() throws Exception {
		String[] lines = new String[31];
		lines[0] = "Disease,Cough,Fever";
		for (int i = 1; i < lines.length; i++) {
			lines[i] = (i % 2 == 0 ? "flu" : "cold") + "," + (i == 3 ? "high" : (i % 10) / 10.0) + ","
					+ (i == 7 ? "?" : i / 100.0);
		}
		VariablesStep step = step(file(lines));
		((javax.swing.JComboBox<?>) find(step.component(), "predict")).setSelectedItem("Disease");
		assertTrue(find(step.component(), "badCells").isVisible());
		assertTrue(texts(step.component()), step.badCellLines().contains("3, Cough: high"));
		assertTrue(step.badCellLines(), step.badCellLines().contains("7, Fever: missing"));
		javax.swing.JOptionPane window = step.badCellsWindow();
		assertTrue(texts(window), texts(window).contains("below the column names"));
		assertTrue(texts(window), texts(window).contains("Close"));
		assertEquals(2, step.clueScores().getBadCellCount());
		// a column that is not a clue any more has no cell to name
		((JTable) find(step.component(), "variableRows")).getModel().setValueAt(false, 1, 0);
		assertTrue(step.badCellLines(), !step.badCellLines().contains("Cough"));
		// and is not trained with
		assertEquals(1, step.clueScores().getBadCellCount());
		assertEquals(2, step.clueScores().train().getNetwork().getNodeCount());
	}

	@Test
	public void aScoreColumnShowsItsRange() throws Exception {
		VariablesStep step = step(file("Disease,Cough", "flu,0.4", "cold,0.15", "flu,0.9", "cold,?"));
		JTable table = (JTable) find(step.component(), "variableRows");
		Component cell = table.prepareRenderer(table.getCellRenderer(1, 2), 1, 2);
		char decimal = java.text.DecimalFormatSymbols.getInstance().getDecimalSeparator();
		assertEquals("from 0.15 to 0.9".replace('.', decimal), ((javax.swing.JLabel) cell).getText());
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
