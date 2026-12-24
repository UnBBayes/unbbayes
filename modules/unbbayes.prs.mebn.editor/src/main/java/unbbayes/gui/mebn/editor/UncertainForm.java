package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;

/** The part of the form for an observation that asks for uncertain evidence (#3319): what the numbers say, and a number for each value. */
class UncertainForm extends JPanel {

	private static final long serialVersionUID = 1L;

	/** How far from 100% a sum may be: typed decimals don't always add up exactly in binary. */
	private static final double ROUNDING = 5e-7;

	private final Words words;
	private final transient Runnable changed;
	private final JTextArea question = Look.wrapped("");
	private final JRadioButton likelihood;
	private final JTextArea likelihoodText = Look.wrapped("");
	private final JTextArea ratio = Look.wrapped("");
	private final JRadioButton probability;
	private final JTextArea probabilityText = Look.wrapped("");
	private final JTextArea sum = Look.wrapped("");
	private final JPanel rows = new JPanel();
	/** The field of each value, by identity: two entities can't be mixed up. */
	private final transient Map<Entity, JTextField> fields = new IdentityHashMap<Entity, JTextField>();
	private final transient List<Entity> values = new ArrayList<Entity>();

	/** @param changed runs after a number or the choice has changed */
	UncertainForm(Words words, Runnable changed) {
		this.words = words;
		this.changed = changed;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setName("uncertainForm");
		question.setText(words.get("uncertainQuestion"));
		likelihood = choice("uncertainLikelihood", likelihoodText);
		probability = choice("uncertainProbability", probabilityText);
		ButtonGroup group = new ButtonGroup();
		group.add(likelihood);
		group.add(probability);
		likelihood.setSelected(true);
		ratio.setName("uncertainRatio");
		sum.setName("uncertainSum");
		line(ratio, likelihood);
		line(sum, probability);
		rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
		rows.setOpaque(false);
		add(0, question);
		add(6, row(likelihood, likelihoodText));
		add(1, ratio);
		add(6, row(probability, probabilityText));
		add(1, sum);
		add(10, rows);
		applyTheme();
		check();
	}

	/** A button's own text can't wrap, and the inspector is narrow, so the text is an area next to it. */
	private JRadioButton choice(String key, JTextArea text) {
		JRadioButton button = new JRadioButton();
		text.setText(words.get(key));
		clickable(text, button);
		button.getAccessibleContext().setAccessibleName(text.getText());
		button.setName(key);
		button.setOpaque(false);
		button.addActionListener(e -> check());
		return button;
	}

	private static JPanel row(JRadioButton button, JTextArea text) {
		JPanel row = new Row(4);
		JPanel top = new JPanel(new BorderLayout()); // the button stays at the first line
		top.setOpaque(false);
		top.add(button, BorderLayout.NORTH);
		text.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(2), 0, 0, 0));
		row.add(top, BorderLayout.WEST);
		row.add(text, BorderLayout.CENTER);
		return row;
	}

	/** Puts a line under its button's text. */
	private static void line(JTextArea line, JRadioButton button) {
		line.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(23), 0, 0));
		clickable(line, button);
	}

	/** A click on a text is one on its button, as with a label. */
	private static void clickable(JTextArea text, JRadioButton button) {
		text.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				button.doClick(0);
			}
		});
	}

	private void add(int above, JComponent part) {
		add(Box.createVerticalStrut(UIScale.scale(above)));
		part.setAlignmentX(LEFT_ALIGNMENT);
		add(part);
	}

	/** Shows a field for each value. One that was there already keeps its number. */
	void setValues(List<Entity> now) {
		boolean same = now.size() == values.size();
		for (int i = 0; same && i < now.size(); i++) {
			same = now.get(i) == values.get(i);
		}
		if (same) {
			return; // the caret stays where it is
		}
		values.clear();
		values.addAll(now);
		fields.keySet().removeIf(one -> now.stream().noneMatch(value -> value == one));
		showRows();
		check();
	}

	private void showRows() {
		rows.removeAll();
		for (Entity value : values) {
			JTextField field = fields.computeIfAbsent(value, one -> field());
			JLabel name = Look.plain(value.getName());
			Look.theme(name, Font.PLAIN, 0, false);
			name.setToolTipText(value.getName()); // a long one is cut
			name.setLabelFor(field);
			JLabel percent = Look.plain("%");
			Look.theme(percent, Font.PLAIN, 0, true);
			JPanel right = new JPanel(new BorderLayout(UIScale.scale(4), 0));
			right.setOpaque(false);
			right.add(field, BorderLayout.CENTER);
			right.add(percent, BorderLayout.EAST);
			JPanel row = new Row(8);
			row.setBorder(BorderFactory.createEmptyBorder(0, 0, UIScale.scale(4), 0));
			row.add(name, BorderLayout.CENTER);
			row.add(right, BorderLayout.EAST);
			rows.add(row);
		}
	}

	private JTextField field() {
		JTextField field = new JTextField(6);
		field.setName("percent");
		field.setHorizontalAlignment(JTextField.TRAILING);
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				check();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				check();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only for text with styles
			}
		});
		return field;
	}

	/** @return the number typed, with a decimal point or a comma; null if it isn't one, or is negative */
	private static Double number(JTextField field) {
		String text = field.getText().trim().replace(',', '.');
		// Double.parseDouble would also take NaN, 1e999 and 5f
		return text.matches("\\d{1,15}(\\.\\d*)?|\\.\\d+") ? Double.valueOf(text) : null;
	}

	private double total() {
		double total = 0;
		for (JTextField field : fields.values()) {
			Double typed = number(field);
			total += typed == null ? 0 : typed;
		}
		return total;
	}

	private boolean isFilled() {
		return fields.values().stream().allMatch(field -> number(field) != null);
	}

	private boolean isWhole() {
		return Math.abs(total() - 100) <= ROUNDING;
	}

	/** @return why the numbers can't be used yet, in words; null if they can */
	private String missing() {
		if (!isFilled()) {
			return words.get("uncertainMissing");
		}
		if (likelihood.isSelected()) {
			return total() > 0 ? null : words.get("uncertainAllZero");
		}
		return isWhole() ? null : words.get("uncertainSum", words.percent(total()));
	}

	/** @return whether the numbers can be used: each field has one, not all are 0, and probabilities add up to 100% */
	boolean isReady() {
		return !fields.isEmpty() && missing() == null;
	}

	/** @return the observation's value, with the numbers as they are now */
	UncertainEvidence getEvidence(ResidentNode node) {
		Map<Entity, Double> percents = new LinkedHashMap<Entity, Double>();
		for (Entity value : values) {
			percents.put(value, number(fields.get(value)));
		}
		return new UncertainEvidence(words.get("uncertain"), node, percents, likelihood.isSelected());
	}

	private void check() {
		String missing = missing();
		ratio.setText(likelihood.isSelected() && missing != null ? missing : words.get("uncertainRatio"));
		likelihood.getAccessibleContext().setAccessibleDescription(ratio.getText());
		sum.setText(missing);
		sum.setVisible(probability.isSelected() && missing != null);
		probability.getAccessibleContext().setAccessibleDescription(sum.isVisible() ? missing : null);
		revalidate();
		changed.run();
	}

	final void applyTheme() {
		Look.theme(question, Font.PLAIN, 0, false);
		Look.theme(likelihoodText, Font.PLAIN, 0, false);
		Look.theme(ratio, Font.PLAIN, -1, true);
		Look.theme(probabilityText, Font.PLAIN, 0, false);
		Look.theme(sum, Font.PLAIN, -1, true);
		showRows(); // the names have the theme's colours
	}

	/** As wide as the form, and only as high as its parts. */
	private static class Row extends JPanel {

		private static final long serialVersionUID = 1L;

		Row(int gap) {
			super(new BorderLayout(UIScale.scale(gap), 0));
			setOpaque(false);
			setAlignmentX(LEFT_ALIGNMENT);
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}
}
