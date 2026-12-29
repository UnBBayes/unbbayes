package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;

import java.util.Locale;

import javax.swing.JOptionPane;
import javax.swing.JTable;

import org.junit.After;
import org.junit.Test;

import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

/** The likelihoods typed in the dialog are the ones used, in every language (issue #4426). */
public class LikelihoodNumbersTest {

	private final Locale before = Locale.getDefault();

	@After
	public void restoreLanguage() {
		Locale.setDefault(before);
	}

	private static float[] entered(Locale locale, String first, String second) {
		Locale.setDefault(locale);
		float[][] used = new float[1][];
		ProbabilisticNode node = new ProbabilisticNode() {
			@Override
			public void addLikeliHood(float[] likelihood) {
				used[0] = likelihood.clone();
			}
		};
		node.setName("Test");
		node.appendState("positive");
		node.appendState("negative");
		LikelihoodEvidenceDialogBuilder builder = new LikelihoodEvidenceDialogBuilder();
		IGUIPotentialTable cells = builder.buildMainTable(null, node);
		JTable table = cells.getTable();
		table.setValueAt(first, 0, 1);
		table.setValueAt(second, 1, 1);
		JOptionPane pane = new JOptionPane();
		pane.setValue(JOptionPane.OK_OPTION);
		builder.buildLikelihoodEvidenceDialogComponentListener(null, node, cells, pane).componentHidden(null);
		return used[0];
	}

	/** 0,25 was read as 25, so that 0,25 and 1 became 0.96 and 0.04. */
	@Test
	public void aCommaIsADecimalSign() {
		Locale pt = new Locale("pt", "BR");
		assertArrayEquals(new float[] { 0.2f, 0.8f }, entered(pt, "0,25", "1"), 1e-6f);
		assertArrayEquals(new float[] { 0.2f, 0.8f }, entered(pt, "0.25", "1"), 1e-6f);
		assertArrayEquals(new float[] { 0.2f, 0.8f }, entered(Locale.US, "0,25", "1"), 1e-6f);
	}

	/** Four decimals are shown, all of them count. */
	@Test
	public void smallLikelihoodsKeepTheirDigits() {
		assertArrayEquals(new float[] { 0.1f, 0.9f }, entered(Locale.US, "0.00001", "0.00009"), 1e-6f);
	}
}
