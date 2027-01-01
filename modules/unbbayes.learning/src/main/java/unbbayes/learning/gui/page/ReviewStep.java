package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.ZoomBox;
import unbbayes.learning.api.LearnedArc;
import unbbayes.learning.api.LearningResult;

/** Step <i>Review</i>: what was learned, each arc with how often the resamples connected its two ends. */
public class ReviewStep implements LearningStep {

	/** The narrowest page with the panel beside the canvas (docs/design/learning-2.md). */
	private static final int NARROWEST_BESIDE = 1000;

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
	private final LearnStep.Card panel = new LearnStep.Card();
	private final JButton close = new JButton("\u00d7");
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
		close.setName("reviewClose");
		close.putClientProperty("JButton.buttonType", "toolBarButton");
		close.setToolTipText(words.getString("reviewClose"));
		close.getAccessibleContext().setAccessibleName(words.getString("reviewClose"));
		close.addActionListener(e -> picture.unselect());
		JPanel heading = new JPanel(new BorderLayout()); // the arc's name, with the button that closes the panel
		heading.setOpaque(false);
		JPanel corner = new JPanel(new BorderLayout()); // keeps the button at the top when a name takes two lines
		corner.setOpaque(false);
		corner.add(close, BorderLayout.NORTH);
		heading.add(arcTitle, BorderLayout.CENTER);
		heading.add(corner, BorderLayout.EAST);
		panel.setName("reviewPanel");
		panel.add(heading);
		panel.add(arcSaid);
		root.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "reviewClose");
		root.getActionMap().put("reviewClose", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isEnabled() {
				return panel.isVisible() && close.isVisible(); // else Esc is someone else's
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				picture.unselect();
			}
		});
		JScrollPane scroll = new JScrollPane(picture);
		root.add(top, BorderLayout.NORTH);
		root.add(zoomed(scroll), BorderLayout.CENTER);
		JPanel below = new JPanel(new BorderLayout(0, UIScale.scale(4)));
		below.setOpaque(false);
		below.add(legend, BorderLayout.NORTH);
		below.add(dashedLegend, BorderLayout.SOUTH);
		root.add(below, BorderLayout.SOUTH);
		describe();
	}

	/**
	 * The canvas with its arc's panel and Core's zoom box (−, +, Fit). The panel stands beside the canvas; in a window
	 * under {@link #NARROWEST_BESIDE} it opens over the canvas's right side while an arc is selected.
	 */
	private JComponent zoomed(JScrollPane scroll) {
		ZoomBox zoom = new ZoomBox(picture);
		JPanel over = new JPanel(null) {
			private static final long serialVersionUID = 1L;

			@Override
			public void doLayout() {
				boolean narrow = isNarrow();
				boolean panelOpen = !narrow || picture.selected >= 0 || isEmpty(shown);
				panel.setVisible(panelOpen);
				close.setVisible(narrow && picture.selected >= 0);
				int width = Math.min(getWidth(), UIScale.scale(260));
				int canvas = narrow ? getWidth() : Math.max(0, getWidth() - width - UIScale.scale(16));
				scroll.setBounds(0, 0, canvas, getHeight());
				int edge = narrow ? UIScale.scale(8) : 0;
				// twice: the text wraps to the width it has, and then says its height
				for (int i = 0; i < 2; i++) {
					panel.setBounds(getWidth() - width - edge, edge, width,
							Math.min(getHeight() - edge, panel.getPreferredSize().height));
					panel.validate();
				}
				Dimension size = zoom.getPreferredSize();
				int room = UIScale.scale(18); // clear of the scroll bars
				zoom.setBounds(canvas - size.width - room, getHeight() - size.height - room, size.width,
						size.height);
			}

			@Override
			public boolean isOptimizedDrawingEnabled() {
				return false; // the panel and the box lie over the canvas
			}
		};
		over.add(panel);
		over.add(zoom);
		over.add(scroll);
		return over;
	}

	/** Whether the page, or the step where it stands alone, is too narrow for the panel beside the canvas. */
	private boolean isNarrow() {
		Container page = SwingUtilities.getAncestorOfClass(LearningPage.class, root);
		int width = (page == null ? root : page).getWidth();
		return width < UIScale.scale(NARROWEST_BESIDE);
	}

	/** Whether there is no arc to press, so the panel has to say why. */
	private static boolean isEmpty(LearningResult result) {
		return result == null || result.getArcs().isEmpty();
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
		String said = legendOf(result);
		// a narrow window shows no panel until an arc is pressed, so the reason for no percentages stands below
		legend.setText(said.isEmpty() && why != null && picture.selected < 0 && isNarrow() ? why : said);
		legend.setVisible(!legend.getText().isEmpty()); // or its place stays empty
		boolean dashed = false;
		for (LearnedArc each : result == null ? new ArrayList<LearnedArc>() : result.getArcs()) {
			dashed |= each.isOpen();
		}
		dashedLegend.setVisible(dashed);
		picture.getAccessibleContext().setAccessibleDescription(heading.isEmpty() ? text : heading + ". " + text);
		panel.getParent().revalidate(); // in a narrow window the panel comes and goes with the selection
		panel.getParent().repaint();
	}
}
