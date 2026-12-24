package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Font;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.gui.mebn.extension.ssbn.LaskeyAlgorithmOptionPanelBuilder;

/**
 * The default algorithm's settings (#2884): the check boxes and the field of its classic panel, with plainer words and
 * without the frames. That panel still reads them and puts them back.
 */
class DefaultAlgorithmSettings extends OptionStack {

	private static final long serialVersionUID = 1L;

	private final JLabel limitLabel;
	private final JTextArea uncertainLine;

	DefaultAlgorithmSettings(LaskeyAlgorithmOptionPanelBuilder classic, Words words) {
		limitLabel = new JLabel(words.get("settingLimit"));
		JTextField limit = classic.getRecursivityLimitTextField();
		limit.setName("settingLimit");
		limitLabel.setLabelFor(limit);
		JPanel row = new JPanel(new BorderLayout(UIScale.scale(10), 0));
		row.setOpaque(false);
		row.add(limitLabel, BorderLayout.WEST);
		JPanel narrow = new JPanel(new BorderLayout()); // the field is as wide as its columns, not as the window
		narrow.setOpaque(false);
		narrow.add(limit, BorderLayout.WEST);
		row.add(narrow, BorderLayout.CENTER);
		add(row, 0, 0);
		box(classic.getPruneCheckBox(), "settingPrune", words, 8, 0);
		box(classic.getBarrenNodePrunerCheckBox(), "settingBarren", words, 4, 23);
		box(classic.getDseparatedNodePrunerCheckBox(), "settingSeparated", words, 4, 23);
		box(classic.getSimpleContextUncertaintyCheckBox(), "settingUncertain", words, 8, 0);
		uncertainLine = Look.wrapped(words.get("settingUncertainLine"));
		uncertainLine.setName("settingUncertainLine");
		classic.getSimpleContextUncertaintyCheckBox().getAccessibleContext().setAccessibleDescription(uncertainLine.getText());
		add(uncertainLine, 1, 23);
		box(classic.getSanityCheckBox(), "settingSanity", words, 8, 0);
		applyTheme();
	}

	private void box(JCheckBox box, String key, Words words, int above, int left) {
		box.setText(words.get(key));
		box.setName(key);
		box.setOpaque(false);
		add(box, above, left);
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (uncertainLine != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		Look.theme(limitLabel, Font.PLAIN, 0, false);
		Look.theme(uncertainLine, Font.PLAIN, -0.5f, true);
	}
}
