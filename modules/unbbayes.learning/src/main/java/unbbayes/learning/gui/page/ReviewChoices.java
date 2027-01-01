package unbbayes.learning.gui.page;

import java.awt.Component;
import java.awt.Font;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JRadioButton;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.api.DirectionCheck;
import unbbayes.learning.api.LearnedArc;
import unbbayes.learning.api.LearningResult;
import unbbayes.learning.api.ReviewModel;

import com.formdev.flatlaf.util.UIScale;

/**
 * What <i>Review</i>'s panel asks about directions: which way a dashed arc should point, or, when the choices together
 * no longer fit the data equally well, what to do about it (docs/design/learning-2.md).
 */
class ReviewChoices {

	private final ResourceBundle words;
	private final Runnable changed;
	private final LearnStep.Text title = new LearnStep.Text();
	private final JRadioButton forward = new JRadioButton();
	private final JRadioButton backward = new JRadioButton();
	private final ButtonGroup ways = new ButtonGroup();
	private final LearnStep.Text said = new LearnStep.Text();
	private final LearnStep.Text openTitle = new LearnStep.Text();
	private final LearnStep.Text openList = new LearnStep.Text();
	private final LearnStep.Text leave = new LearnStep.Text();
	private final JButton use = new JButton();
	private final JButton keep = new JButton();
	private ReviewModel model;
	private LearningResult result;
	/** The two ends of the arc asked about, as they were learned */
	private String from, to;
	/** The directions the person decided to keep although they don't fit, or null */
	private String kept;
	private boolean clash;

	/**
	 * @param direct  to run with the direction the person chose
	 * @param fit     to run for the directions that fit
	 * @param changed to run when the panel has to say something else
	 */
	ReviewChoices(ResourceBundle words, BiConsumer<String, String> direct, Runnable fit, Runnable changed) {
		this.words = words;
		this.changed = changed;
		title.setName("reviewChoicesTitle");
		said.setName("reviewChoicesSaid");
		openList.setName("reviewOpenList");
		forward.setName("reviewForward");
		backward.setName("reviewBackward");
		use.setName("reviewUseFitting");
		keep.setName("reviewKeep");
		ways.add(forward);
		ways.add(backward);
		forward.setOpaque(false);
		backward.setOpaque(false);
		forward.addActionListener(e -> direct.accept(from, to));
		backward.addActionListener(e -> direct.accept(to, from));
		use.addActionListener(e -> fit.run());
		keep.setText(words.getString("reviewKeep"));
		keep.addActionListener(e -> {
			kept = directions();
			this.changed.run();
		});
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

	/** @return the parts of the question and of the warning, in the panel's order, each hidden until it says something */
	Component[] parts() {
		return new Component[] { title, forward, backward, said, use, keep, openTitle, openList, leave };
	}

	/** Forgets what was said about another result. */
	void show(ReviewModel model, LearningResult result) {
		this.model = model;
		this.result = result;
		kept = null;
		clash = false;
	}

	/** Whether the panel is about choices that don't fit, selected arc or not. */
	boolean isConflict() {
		return clash;
	}

	private String directions() {
		StringBuilder all = new StringBuilder();
		for (LearnedArc arc : model.getArcs()) {
			all.append(arc.getFrom()).append('\t').append(arc.getTo()).append('\n');
		}
		return all.toString();
	}

	/**
	 * @param selected the selected arc, or null
	 * @param warning  the box above the canvas
	 * @return whether the panel is about choices that don't fit
	 */
	boolean describe(LearnedArc selected, LearnStep.Warning warning) {
		DirectionCheck check = model == null ? null : model.checkDirections();
		clash = check != null && !check.isFitting() && !directions().equals(kept);
		warning.setVisible(clash);
		for (Component each : parts()) {
			each.setVisible(false);
		}
		Font plain = LearnStep.font(Font.PLAIN, 0f), bold = LearnStep.font(Font.BOLD, 0f);
		title.setFont(bold);
		openTitle.setFont(bold);
		CanvasPalette palette = CanvasPalette.current();
		leave.setForeground(palette.mutedText());
		said.setFont(plain);
		if (clash) {
			conflict(check, warning);
		} else if (selected != null) {
			ask(selected);
		}
		return clash;
	}

	private void ask(LearnedArc selected) {
		LearnedArc learned = ReviewStep.between(result.getArcs(), selected.getFrom(), selected.getTo());
		if (learned == null || !learned.isOpen()) {
			return;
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
		said.setText(words.getString("reviewBoth"));
		StringBuilder open = new StringBuilder();
		for (LearnedArc arc : model.getArcs()) {
			if (arc.isOpen()) {
				open.append(open.length() == 0 ? "" : "\n")
						.append(MessageFormat.format(words.getString("reviewEitherWay"),
								KnownPicture.shortened(arc.getFrom()), KnownPicture.shortened(arc.getTo())));
			}
		}
		openList.setText(open.toString());
		for (Component each : new Component[] { title, forward, backward, said }) {
			each.setVisible(true);
		}
		for (Component each : new Component[] { openTitle, openList, leave }) {
			each.setVisible(open.length() > 0);
		}
	}

	private void conflict(DirectionCheck check, LearnStep.Warning warning) {
		List<LearnedArc> now = model.getArcs();
		List<LearnedArc> turned = new ArrayList<LearnedArc>(); // as they would be
		for (LearnedArc arc : check.getDirections()) {
			LearnedArc was = ReviewStep.between(now, arc.getFrom(), arc.getTo());
			if (!was.getFrom().equals(arc.getFrom())) {
				turned.add(arc);
			}
		}
		// the design's own words, for two arcs into one node from two that no arc connects
		boolean two = turned.size() == 2 && turned.get(0).getFrom().equals(turned.get(1).getFrom())
				&& ReviewStep.between(now, turned.get(0).getTo(), turned.get(1).getTo()) == null;
		String node = two ? KnownPicture.shortened(turned.get(0).getFrom()) : null;
		warning.title.setText(words.getString(two ? "reviewUnfitTwo" : "reviewUnfit"));
		warning.text.setText(two ? MessageFormat.format(words.getString("reviewUnfitWhy"), node,
				KnownPicture.shortened(turned.get(0).getTo()), KnownPicture.shortened(turned.get(1).getTo())) : "");
		warning.text.setVisible(two);
		StringBuilder choices = new StringBuilder();
		for (LearnedArc arc : now) {
			if (model.isChosen(arc)) {
				choices.append(arrow(arc.getFrom(), arc.getTo())).append('\n');
			}
		}
		title.setText(words.getString("reviewYourChoices"));
		title.setVisible(true);
		List<String> fitting = new ArrayList<String>();
		for (LearnedArc arc : turned) {
			fitting.add(arrow(arc.getFrom(), arc.getTo()));
		}
		if (!fitting.isEmpty()) {
			choices.append('\n').append(
					MessageFormat.format(words.getString("reviewExample"), String.join(", ", fitting)));
			String label = two ? MessageFormat.format(words.getString("reviewPointAway"), node)
					: words.getString("reviewUseFitting");
			use.getAccessibleContext().setAccessibleName(label);
			// on two lines where the panel is narrower than the words
			use.setText("<html><div style='width:" + UIScale.scale(130) + "px;text-align:center'>"
					+ label.replace("&", "&amp;").replace("<", "&lt;") + "</div></html>");
			use.setVisible(true);
		}
		said.setText(choices.toString().trim());
		said.setVisible(true);
		keep.setVisible(true);
	}

	private static String arrow(String from, String to) {
		return KnownPicture.shortened(from) + " \u2192 " + KnownPicture.shortened(to);
	}
}
