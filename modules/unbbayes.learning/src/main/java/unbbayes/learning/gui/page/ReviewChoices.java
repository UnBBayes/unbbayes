package unbbayes.learning.gui.page;

import java.awt.Component;
import java.awt.Font;
import java.text.MessageFormat;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JRadioButton;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.api.LearnedArc;
import unbbayes.learning.api.LearningResult;
import unbbayes.learning.api.ReviewModel;

import com.formdev.flatlaf.util.UIScale;

/**
 * What <i>Review</i>'s panel asks about directions: which way a dashed arc should point
 * (docs/design/learning-2.md).
 */
class ReviewChoices {

	private final ResourceBundle words;
	private final LearnStep.Text title = new LearnStep.Text();
	private final JRadioButton forward = new JRadioButton();
	private final JRadioButton backward = new JRadioButton();
	private final ButtonGroup ways = new ButtonGroup();
	private final LearnStep.Text said = new LearnStep.Text();
	private final LearnStep.Text openTitle = new LearnStep.Text();
	private final LearnStep.Text openList = new LearnStep.Text();
	private final LearnStep.Text leave = new LearnStep.Text();
	private ReviewModel model;
	private LearningResult result;
	/** The two ends of the arc asked about, as they were learned */
	private String from, to;
	/**
	 * @param direct  to run with the direction the person chose
	 * @param changed to run when the panel has to say something else
	 */
	ReviewChoices(ResourceBundle words, BiConsumer<String, String> direct) {
		this.words = words;
		title.setName("reviewChoicesTitle");
		said.setName("reviewChoicesSaid");
		openList.setName("reviewOpenList");
		forward.setName("reviewForward");
		backward.setName("reviewBackward");
		ways.add(forward);
		ways.add(backward);
		forward.setOpaque(false);
		backward.setOpaque(false);
		forward.addActionListener(e -> direct.accept(from, to));
		backward.addActionListener(e -> direct.accept(to, from));
		openTitle.setText(words.getString("reviewOpenTitle"));
		leave.setText(words.getString("reviewLeave"));
		// a little air above each part
		for (JComponent each : new JComponent[] { title, openTitle, leave }) {
			each.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createEmptyBorder(UIScale.scale(8), 0, 0, 0), each.getBorder()));
		}
		for (Component each : parts()) {
			each.setVisible(false);
		}
	}

	/** @return the parts of the question, in the panel's order, each hidden until it says something */
	Component[] parts() {
		return new Component[] { title, forward, backward, said, openTitle, openList, leave };
	}

	/** Forgets what was said about another result. */
	void show(ReviewModel model, LearningResult result) {
		this.model = model;
		this.result = result;
	}

	/**
	 * @param selected the selected arc, or null
	 */
	void describe(LearnedArc selected) {
		Font plain = LearnStep.font(Font.PLAIN, 0f), bold = LearnStep.font(Font.BOLD, 0f);
		title.setFont(bold);
		openTitle.setFont(bold);
		CanvasPalette palette = CanvasPalette.current();
		leave.setForeground(palette.mutedText());
		said.setFont(plain);
		boolean asked = selected != null && ask(selected);
		boolean open = asked && openList.getText().length() > 0;
		// only what changes: a part that is hidden loses the focus, although it shows again at once
		for (Component each : parts()) {
			boolean wanted = each == openTitle || each == openList || each == leave ? open : asked;
			if (each.isVisible() != wanted) {
				each.setVisible(wanted);
			}
		}
	}

	/** @return whether there is a question about that arc: its direction was open when it was learned */
	private boolean ask(LearnedArc selected) {
		LearnedArc learned = ReviewStep.between(result.getArcs(), selected.getFrom(), selected.getTo());
		if (learned == null || !learned.isOpen()) {
			return false;
		}
		from = learned.getFrom();
		to = learned.getTo();
		title.setText(words.getString("reviewWhich"));
		forward.setText(arrow(from, to));
		backward.setText(arrow(to, from));
		ways.clearSelection();
		if (model.isChosen(selected)) {
			(selected.getFrom().equals(from) ? forward : backward).setSelected(true);
		}
		int chosen = 0;
		for (LearnedArc arc : model.getArcs()) {
			chosen += model.isChosen(arc) ? 1 : 0;
		}
		// an arc that followed a choice no longer fits both ways
		said.setText(words.getString(selected.isOpen() || model.isChosen(selected) ? "reviewBoth"
				: chosen > 1 ? "reviewOnlyThese" : "reviewOnlyThis"));
		StringBuilder open = new StringBuilder();
		for (LearnedArc arc : model.getArcs()) {
			if (arc.isOpen()) {
				open.append(open.length() == 0 ? "" : "\n")
						.append(MessageFormat.format(words.getString("reviewEitherWay"),
								KnownPicture.shortened(arc.getFrom()), KnownPicture.shortened(arc.getTo())));
			}
		}
		openList.setText(open.toString());
		return true;
	}

	private static String arrow(String from, String to) {
		return KnownPicture.shortened(from) + " \u2192 " + KnownPicture.shortened(to);
	}
}
