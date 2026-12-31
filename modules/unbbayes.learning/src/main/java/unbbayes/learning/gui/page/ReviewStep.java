package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.ZoomBox;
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
	private final JLabel dashedLegend = new JLabel(new Dashes());
	private final LearnStep.Text arcTitle = new LearnStep.Text();
	private final LearnStep.Text arcSaid = new LearnStep.Text();
	private final JPanel root = new JPanel(new BorderLayout(UIScale.scale(16), UIScale.scale(16)));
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
		dashedLegend.setName("reviewDashedLegend");
		dashedLegend.setText(words.getString("reviewDashedLegend"));
		dashedLegend.setIconTextGap(UIScale.scale(8));
		dashedLegend.setHorizontalAlignment(JLabel.LEADING);
		root.setOpaque(false); // the page's background
		JPanel top = new JPanel(new BorderLayout(0, UIScale.scale(4)));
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
		JScrollPane scroll = new JScrollPane(picture);
		root.add(top, BorderLayout.NORTH);
		root.add(zoomed(scroll), BorderLayout.CENTER);
		root.add(side, BorderLayout.EAST);
		JPanel below = new JPanel(new BorderLayout(0, UIScale.scale(4)));
		below.setOpaque(false);
		below.add(legend, BorderLayout.NORTH);
		below.add(dashedLegend, BorderLayout.SOUTH);
		root.add(below, BorderLayout.SOUTH);
		describe();
	}

	/** The canvas with Core's zoom box (−, +, Fit) over its lower right corner. */
	private JComponent zoomed(JScrollPane scroll) {
		ZoomBox zoom = new ZoomBox(picture);
		JPanel over = new JPanel(null) {
			private static final long serialVersionUID = 1L;

			@Override
			public void doLayout() {
				scroll.setBounds(0, 0, getWidth(), getHeight());
				Dimension size = zoom.getPreferredSize();
				int room = UIScale.scale(18); // clear of the scroll bars
				zoom.setBounds(getWidth() - size.width - room, getHeight() - size.height - room, size.width,
						size.height);
			}

			@Override
			public boolean isOptimizedDrawingEnabled() {
				return false; // the box lies over the canvas
			}
		};
		over.add(zoom);
		over.add(scroll);
		return over;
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
		return words.getString("reviewLine");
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
		CanvasPalette palette = CanvasPalette.current();
		title.setFont(LearnStep.font(Font.BOLD, 6f));
		title.setForeground(palette.text());
		sentence.setForeground(palette.mutedText());
		legend.setForeground(palette.mutedText());
		dashedLegend.setForeground(palette.mutedText());
		arcTitle.setFont(LearnStep.font(Font.BOLD, 0f));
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
		SwingUtilities.invokeLater(() -> picture.zoomToOpen(() -> null)); // once the page has its size
	}

	/** What is written on an arc: its share, <i>required</i>, or nothing. */
	private String label(LearnedArc arc) {
		if (arc.isRequired()) {
			return words.getString("reviewRequiredArc");
		}
		return arc.getStrength().isPresent() ? share(arc.getStrength().getAsDouble()) : "";
	}

	/** @return the selected arc if it shows a share, else the first one that does, or null */
	static LearnedArc quoted(List<LearnedArc> arcs, int selected) {
		List<LearnedArc> first = new ArrayList<LearnedArc>(arcs);
		if (selected >= 0) {
			first.add(0, arcs.get(selected));
		}
		for (LearnedArc arc : first) {
			if (!arc.isRequired() && arc.getStrength().isPresent()) {
				return arc;
			}
		}
		return null;
	}

	/** The share of resamples in words, with how many of them failed. */
	static String legend(ResourceBundle words, double share, int used, int failed) {
		return MessageFormat.format(words.getString(failed > 0 ? "reviewLegendFailed" : "reviewLegend"), share(share),
				used, failed);
	}

	/** The share on the selected arc, or on another that shows one, in words. */
	private String legendOf(LearningResult result) {
		if (result == null || result.getArcs().isEmpty()) {
			return "";
		}
		LearnedArc arc = quoted(result.getArcs(), picture.selected);
		return arc == null ? "" : legend(words, arc.getStrength().getAsDouble(), result.getResamplesUsed(),
				result.getResamplesFailed());
	}

	/** A short dashed line, as on the canvas. */
	private static final class Dashes implements Icon {
		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setColor(c.getForeground());
			g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10,
					new float[] { UIScale.scale(6), UIScale.scale(4) }, 0));
			int middle = y + getIconHeight() / 2, tip = x + getIconWidth(), head = UIScale.scale(7);
			g2.drawLine(x, middle, tip - head, middle);
			g2.fillPolygon(new int[] { tip, tip - head, tip - head },
					new int[] { middle, y, y + getIconHeight() }, 3);
			g2.dispose();
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(28);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(8);
		}
	}

	/** What a screen reader says for an arc; a very long name is cut, as in the picture. */
	private String said(LearnedArc arc, int resamples) {
		boolean counted = !arc.isRequired() && arc.getStrength().isPresent();
		String text = ReviewPicture.described(words, KnownPicture.shortened(arc.getFrom()),
				KnownPicture.shortened(arc.getTo()), counted ? share(arc.getStrength().getAsDouble()) : null, resamples,
				arc.isOpen());
		return arc.isRequired() ? text + "; " + words.getString("reviewRequiredArc") : text;
	}

	/** How often the two ends were connected, in words. */
	private String connected(double share, int resamples) {
		String key = share == 1 ? "reviewConnectedAll" : share > 0.99 ? "reviewConnectedMost" : "reviewConnected";
		return MessageFormat.format(words.getString(key), share(share), resamples);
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
		// without shares there is nothing to choose an arc for: say why
		String why = result == null || result.getArcs().isEmpty() || !result.getNoShares().isPresent() ? null
				: words.getString("reviewNoShares." + result.getNoShares().get().name());
		if (why != null) {
			text = why;
		}
		if (result != null && picture.selected >= 0) {
			LearnedArc arc = result.getArcs().get(picture.selected);
			// no arrow where the direction is open
			heading = arc.isOpen() ? MessageFormat.format(words.getString("reviewTwo"), arc.getFrom(), arc.getTo())
					: arc.getFrom() + " \u2192 " + arc.getTo();
			text = arc.isRequired() ? words.getString("reviewRequired")
					: arc.getStrength().isPresent()
							? connected(arc.getStrength().getAsDouble(), result.getResamplesUsed())
							: why == null ? "" : why;
			if (arc.isOpen()) {
				text = (text + " " + words.getString("reviewDashed")).trim();
			}
		}
		arcTitle.setText(heading);
		arcTitle.setVisible(!heading.isEmpty());
		arcSaid.setText(text);
		legend.setText(legendOf(result));
		legend.setVisible(!legend.getText().isEmpty()); // or its place stays empty
		boolean dashed = false;
		for (LearnedArc each : result == null ? new ArrayList<LearnedArc>() : result.getArcs()) {
			dashed |= each.isOpen();
		}
		dashedLegend.setVisible(dashed);
		picture.getAccessibleContext().setAccessibleDescription(heading.isEmpty() ? text : heading + ". " + text);
	}
}
