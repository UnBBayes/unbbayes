package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.learning.api.LearnedArc;
import unbbayes.learning.api.LearningResult;

/** Step <i>Review</i>: what was learned, each arc with how often the resamples connected its two ends. */
public class ReviewStep implements LearningStep {

	private final ResourceBundle words;
	private final LearnStep learn;
	private final ReviewPicture picture = new ReviewPicture(this::describe);
	private final LearnStep.Text title = new LearnStep.Text();
	private final LearnStep.Text sentence = new LearnStep.Text();
	private final LearnStep.Text legend = new LearnStep.Text();
	private final LearnStep.Text arcTitle = new LearnStep.Text();
	private final LearnStep.Text arcSaid = new LearnStep.Text();
	private final JPanel root = new JPanel(new BorderLayout(UIScale.scale(16), UIScale.scale(8)));
	private LearningResult shown;

	/** @param learn the step before this one, which has the result and opens the network */
	public ReviewStep(ResourceBundle words, LearnStep learn) {
		this.words = words;
		this.learn = learn;
		root.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(16), UIScale.scale(20), UIScale.scale(12),
				UIScale.scale(20)));
		title.setText(words.getString("reviewTitle"));
		sentence.setText(words.getString("reviewSentence"));
		arcTitle.setName("reviewArc");
		arcSaid.setName("reviewSaid");
		legend.setName("reviewLegend");
		JPanel top = new JPanel(new BorderLayout());
		top.setOpaque(false);
		top.add(title, BorderLayout.NORTH);
		top.add(sentence, BorderLayout.SOUTH);
		LearnStep.Card panel = new LearnStep.Card();
		panel.add(arcTitle);
		panel.add(arcSaid);
		JPanel side = new JPanel(new BorderLayout());
		side.setOpaque(false);
		side.add(panel, BorderLayout.NORTH);
		side.setPreferredSize(new Dimension(UIScale.scale(260), 0));
		JScrollPane scroll = new JScrollPane(new DataStep.Fitted(picture));
		scroll.setBorder(BorderFactory.createEmptyBorder());
		root.add(top, BorderLayout.NORTH);
		root.add(scroll, BorderLayout.CENTER);
		root.add(side, BorderLayout.EAST);
		root.add(legend, BorderLayout.SOUTH);
		describe();
	}

	@Override
	public String name() {
		return words.getString("reviewStep");
	}

	@Override
	public JComponent component() {
		return root;
	}

	@Override
	public String line() {
		return null;
	}

	@Override
	public String status() {
		LearningResult result = learn.result();
		return result == null ? null
				: new MessageFormat(words.getString("reviewArcs"), words.getLocale())
						.format(new Object[] { result.getArcs().size() });
	}

	@Override
	public Action mainAction() {
		return learn.result() == null ? null : learn.mainAction();
	}

	@Override
	public void shown() {
		SwingUtilities.updateComponentTreeUI(root); // the theme may have changed while the page was away
		title.setFont(LearnStep.font(Font.BOLD, 6f));
		LearningResult result = learn.result();
		if (result == shown) {
			return;
		}
		shown = result;
		List<String[]> pairs = new ArrayList<String[]>();
		List<String> labels = new ArrayList<String>();
		List<String> said = new ArrayList<String>();
		List<Boolean> open = new ArrayList<Boolean>();
		if (result != null) {
			for (LearnedArc arc : result.getArcs()) {
				pairs.add(new String[] { arc.getFrom(), arc.getTo() });
				labels.add(label(arc));
				said.add(said(arc, result.getResamplesUsed()));
				open.add(arc.isOpen());
			}
		}
		picture.show(result == null ? new ArrayList<String>() : result.getRequest().getVariables(), pairs, labels, open, said);
		picture.getAccessibleContext().setAccessibleName(words.getString("reviewPicture"));
		describe();
	}

	/** What is written on an arc: its share, <i>required</i>, or nothing. */
	private String label(LearnedArc arc) {
		if (arc.isRequired()) {
			return words.getString("arc.MUST");
		}
		return arc.getStrength().isPresent() ? share(arc.getStrength().getAsDouble()) : "";
	}

	/** What a screen reader says for an arc; a very long name is cut, as in the picture. */
	private String said(LearnedArc arc, int resamples) {
		boolean counted = !arc.isRequired() && arc.getStrength().isPresent();
		String text = ReviewPicture.described(words, KnownPicture.shortened(arc.getFrom()),
				KnownPicture.shortened(arc.getTo()), counted ? share(arc.getStrength().getAsDouble()) : null, resamples,
				arc.isOpen());
		return arc.isRequired() ? text + "; " + words.getString("reviewRequired") : text;
	}

	/** A share that isn't all of them never reads 100%, and one that isn't none never reads 0%. */
	static String share(double share) {
		if (share > 0.99 && share < 1) {
			return ">99%";
		}
		return share > 0 && share < 0.01 ? "<1%" : Math.round(share * 100) + "%";
	}

	/** Says what the panel and the legend show for the selected arc. */
	private void describe() {
		LearningResult result = shown;
		String heading = "", text = words.getString(result == null ? "reviewNothing"
				: result.getArcs().isEmpty() ? "reviewNoArcs" : "reviewChoose");
		if (result != null && picture.selected >= 0) {
			LearnedArc arc = result.getArcs().get(picture.selected);
			heading = arc.getFrom() + " \u2192 " + arc.getTo();
			text = arc.isRequired() ? words.getString("reviewRequired")
					: arc.getStrength().isPresent()
							? MessageFormat.format(words.getString("reviewConnected"),
									share(arc.getStrength().getAsDouble()), result.getResamplesUsed())
							: "";
			if (arc.isOpen()) {
				text = (text + " " + words.getString("reviewDashed")).trim();
			}
		}
		arcTitle.setText(heading);
		arcTitle.setVisible(!heading.isEmpty());
		arcSaid.setText(text);
		String below = "";
		if (result != null && !result.getArcs().isEmpty()) {
			below = result.getNoShares().isPresent()
					? words.getString("reviewNoShares." + result.getNoShares().get().name())
					: MessageFormat.format(words.getString("reviewLegend"), result.getResamplesUsed());
		}
		legend.setText(below);
		picture.getAccessibleContext().setAccessibleDescription((heading + ". " + text).trim());
	}
}
