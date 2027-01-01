package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
import unbbayes.draw.UShapeLine;
import unbbayes.gui.ZoomBox;
import unbbayes.gui.util.Shortcuts;
import unbbayes.learning.api.LearnedArc;
import unbbayes.learning.api.LearningProblem;
import unbbayes.learning.api.LearningResult;
import unbbayes.learning.api.ReviewModel;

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
	/** The arc's panel. Over the canvas it needs the line of the zoom box, or its edge hardly shows. */
	private final LearnStep.Card panel = new LearnStep.Card() {
		private static final long serialVersionUID = 1L;

		@Override
		protected void paintComponent(Graphics g) {
			if (isNarrow()) {
				CanvasPalette p = CanvasPalette.current();
				LearnStep.paintBox(this, g, p.nodeFill(), p.outline());
			} else {
				super.paintComponent(g);
			}
		}
	};
	private final JButton close = new JButton("\u00d7");
	private LearningResult shown;
	/** The shown result with the person's changes; null without one */
	private ReviewModel model;
	private final ReviewChoices choices;
	private final LearnStep.Warning conflict = new LearnStep.Warning();
	private Runnable changed = () -> {
	};
	/** How many other arcs the last choice left with one direction */
	private int followed;
	/** What the status line says in place of the counts, after a choice that wasn't made */
	private String refused;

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
		choices = new ReviewChoices(words, this::direct, this::useDirectionsThatFit, this::describe);
		for (Component each : choices.parts()) {
			panel.add(each);
		}
		conflict.setName("reviewConflict");
		conflict.setVisible(false);
		learn.onReviewed(() -> model != null && model.canUndo() && learn.result() == shown ? model.createNetwork()
				: null);
		bind(Shortcuts.menuKey(KeyEvent.VK_Z), "reviewUndo", () -> step(false));
		bind(Shortcuts.menuKey(KeyEvent.VK_Z, InputEvent.SHIFT_DOWN_MASK), "reviewRedo", () -> step(true));
		bind(Shortcuts.menuKey(KeyEvent.VK_Y), "reviewRedo", () -> step(true));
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
		JPanel head = new JPanel(new BorderLayout(0, UIScale.scale(8)));
		head.setOpaque(false);
		head.add(top, BorderLayout.NORTH);
		head.add(conflict, BorderLayout.SOUTH);
		root.add(head, BorderLayout.NORTH);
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
				sayBelow(); // what stands below depends on the width
				boolean panelOpen = !narrow || picture.selected >= 0 || isEmpty(shown) || choices.isConflict();
				panel.setVisible(panelOpen);
				close.setVisible(narrow && picture.selected >= 0);
				int width = Math.min(getWidth(), UIScale.scale(260));
				int canvas = narrow ? getWidth() : Math.max(0, getWidth() - width - UIScale.scale(16));
				scroll.setBounds(0, 0, canvas, getHeight());
				int edge = narrow ? UIScale.scale(8) : 0;
				int right = narrow ? UIScale.scale(18) : 0; // clear of the scroll bar
				scroll.validate(); // so the arcs are where they show
				// twice: the text wraps to the width it has, and then says its height
				for (int i = 0; i < 2; i++) {
					panel.setBounds(getWidth() - width - right, edge, width,
							Math.min(getHeight() - edge, panel.getPreferredSize().height));
					panel.validate();
				}
				// the selected arc has the focus, which the panel may not hide: then the other corner
				if (narrow && covers(this, panel.getBounds())) {
					Rectangle left = new Rectangle(edge, edge, panel.getWidth(), panel.getHeight());
					if (!covers(this, left)) {
						panel.setBounds(left);
					}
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
		over.setOpaque(false); // the page's background
		over.add(panel);
		over.add(zoom);
		over.add(scroll);
		return over;
	}

	private void bind(KeyStroke key, String name, Runnable run) {
		root.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(key, name);
		root.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				run.run();
			}
		});
	}

	/** @return the arcs as they are now: what was learned, with the person's choices */
	private List<LearnedArc> arcs() {
		return model == null ? new ArrayList<LearnedArc>() : model.getArcs();
	}

	/** The person chose a direction in the panel, for the selected arc. */
	private void direct(String from, String to) {
		List<LearnedArc> before = arcs();
		Optional<LearningProblem> problem = model.direct(from, to);
		if (problem.isPresent()) {
			List<String> names = new ArrayList<String>(problem.get().getVariables());
			names.add(names.get(0));
			refused = MessageFormat.format(words.getString("reviewCircle"), String.join(" \u2192 ", names));
			describe();
			changed.run();
			return;
		}
		followed = 0;
		for (LearnedArc arc : arcs()) {
			LearnedArc was = between(before, arc.getFrom(), arc.getTo());
			if (was != null && was.isOpen() && !arc.isOpen() && !model.isChosen(arc)) {
				followed++;
			}
		}
		redraw(new String[] { from, to });
	}

	private void useDirectionsThatFit() {
		model.useDirectionsThatFit();
		followed = 0;
		redraw(selectedPair());
	}

	private void step(boolean again) {
		if (model != null && (again ? model.canRedo() : model.canUndo())) {
			String[] selected = selectedPair();
			if (again) {
				model.redo();
			} else {
				model.undo();
			}
			followed = 0;
			redraw(selected);
		}
	}

	private String[] selectedPair() {
		if (picture.selected < 0) {
			return null;
		}
		LearnedArc arc = drawn.get(picture.selected);
		return new String[] { arc.getFrom(), arc.getTo() };
	}

	/** The arcs as the picture has them, which its selection counts in */
	private List<LearnedArc> drawn = new ArrayList<LearnedArc>();

	private void redraw(String[] selected) {
		refused = null;
		drawn = arcs();
		int index = -1;
		for (int i = 0; selected != null && i < drawn.size(); i++) {
			LearnedArc arc = drawn.get(i);
			if (arc.getFrom().equals(selected[0]) && arc.getTo().equals(selected[1])
					|| arc.getFrom().equals(selected[1]) && arc.getTo().equals(selected[0])) {
				index = i;
			}
		}
		picture.redraw(pairs(), labels(), dashes(), said(), index);
		learn.lost(); // a network that was opened has not got this
		describe();
		changed.run();
	}

	private List<String[]> pairs() {
		List<String[]> pairs = new ArrayList<String[]>();
		for (LearnedArc arc : drawn) {
			pairs.add(new String[] { arc.getFrom(), arc.getTo() });
		}
		return pairs;
	}

	private List<String> labels() {
		List<String> labels = new ArrayList<String>();
		for (LearnedArc arc : drawn) {
			String label = label(arc);
			if (model.isChosen(arc)) {
				label = label.isEmpty() ? words.getString("reviewYou") : label + " \u00b7 " + words.getString("reviewYou");
			}
			labels.add(label);
		}
		return labels;
	}

	private List<Boolean> dashes() {
		List<Boolean> dashes = new ArrayList<Boolean>();
		for (LearnedArc arc : drawn) {
			dashes.add(arc.isOpen());
		}
		return dashes;
	}

	private List<String> said() {
		List<String> said = new ArrayList<String>();
		for (LearnedArc arc : drawn) {
			String text = said(arc, shown.getResamplesUsed());
			said.add(model.isChosen(arc) ? text + "; " + words.getString("reviewYou") : text);
		}
		return said;
	}

	@Override
	public void onChange(Runnable changed) {
		this.changed = changed;
	}

	/** Whether that part of {@code over} would hide some of the selected arc or of what is written on it. */
	private boolean covers(Component over, Rectangle part) {
		UShapeLine arc = picture.selectedArc();
		if (arc == null) {
			return false;
		}
		Rectangle near = new Rectangle(part);
		near.grow(UIScale.scale(20), UIScale.scale(10)); // what is written stands out from the line
		Rectangle both = near.intersection(SwingUtilities.convertRectangle(arc.getParent(), arc.getBounds(), over));
		for (int y = both.y; y < both.y + both.height; y += 3) {
			for (int x = both.x; x < both.x + both.width; x += 3) {
				Point at = SwingUtilities.convertPoint(over, x, y, arc);
				if (arc.contains(at.x, at.y)) {
					return true;
				}
			}
		}
		return false;
	}

	/** Why there are no percentages, or null: without shares there is nothing to choose an arc for. */
	private String noShares(LearningResult result) {
		return result == null || result.getArcs().isEmpty() || !result.getNoShares().isPresent() ? null
				: words.getString("reviewNoShares." + result.getNoShares().get().name());
	}

	/** The line below the canvas: the share in words, or, where no panel shows, why there is none. */
	private void sayBelow() {
		String said = legendOf(shown);
		String why = noShares(shown);
		// a narrow window shows no panel until an arc is pressed, so the reason stands below
		said = said.isEmpty() && why != null && picture.selected < 0 && isNarrow() ? why : said;
		if (!said.equals(legend.getText()) || legend.isVisible() == said.isEmpty()) {
			legend.setText(said);
			legend.setVisible(!said.isEmpty()); // or its place stays empty
			root.revalidate();
		}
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
		if (result == null) {
			return null;
		}
		if (refused != null) {
			return refused;
		}
		int open = 0, chosen = 0;
		for (LearnedArc arc : result == shown ? drawn : result.getArcs()) {
			open += arc.isOpen() ? 1 : 0;
			chosen += result == shown && model.isChosen(arc) ? 1 : 0;
		}
		if (followed > 0) {
			return count("reviewFollowed", followed);
		}
		if (chosen > 0) {
			return count("reviewChanged", chosen);
		}
		return open > 0 ? count("reviewOpen", open) : count("reviewArcs", result.getArcs().size());
	}

	private String count(String key, int count) {
		return new MessageFormat(words.getString(key), words.getLocale()).format(new Object[] { count });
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
		// no taller than a line, so the title and the button stand on one
		close.setPreferredSize(new Dimension(UIScale.scale(24),
				arcTitle.getFontMetrics(arcTitle.getFont()).getHeight()));
		LearningResult result = learn.result();
		if (result == shown) {
			return;
		}
		shown = result;
		model = result == null ? null : new ReviewModel(result);
		drawn = arcs();
		followed = 0;
		refused = null;
		choices.show(model, result);
		picture.show(result == null ? new ArrayList<String>() : result.getRequest().getVariables(), pairs(), labels(),
				dashes(), said());
		picture.getAccessibleContext().setAccessibleName(words.getString("reviewPicture"));
		describe();
		SwingUtilities.invokeLater(() -> picture.zoomToOpen(() -> null)); // once the page has its size
	}

	/** @return the arc of {@code arcs} between the same two variables, or null */
	static LearnedArc between(List<LearnedArc> arcs, String one, String other) {
		for (LearnedArc each : arcs) {
			if (each.getFrom().equals(one) && each.getTo().equals(other)
					|| each.getFrom().equals(other) && each.getTo().equals(one)) {
				return each;
			}
		}
		return null;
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
		LearnedArc arc = quoted(drawn, picture.selected);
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
		String why = noShares(result);
		if (why != null) {
			text = why;
		}
		if (result != null && picture.selected >= 0) {
			LearnedArc arc = drawn.get(picture.selected);
			// no arrow where the direction is open
			heading = arc.isOpen() ? MessageFormat.format(words.getString("reviewTwo"), arc.getFrom(), arc.getTo())
					: arc.getFrom() + " \u2192 " + arc.getTo();
			text = arc.isRequired() ? words.getString("reviewRequired")
					: arc.getStrength().isPresent()
							? connected(arc.getStrength().getAsDouble(), result.getResamplesUsed())
							: why == null ? "" : why;
		}
		arcTitle.setText(heading);
		arcTitle.setVisible(!heading.isEmpty());
		arcSaid.setText(text);
		sayBelow();
		boolean dashed = false;
		for (LearnedArc each : drawn) {
			dashed |= each.isOpen();
		}
		LearnedArc selected = result != null && picture.selected >= 0 ? drawn.get(picture.selected) : null;
		boolean clash = choices.describe(selected, conflict);
		arcTitle.setVisible(!heading.isEmpty() && !clash);
		arcSaid.setVisible(!clash);
		dashedLegend.setVisible(dashed);
		picture.getAccessibleContext().setAccessibleDescription(heading.isEmpty() ? text : heading + ". " + text);
		panel.getParent().revalidate(); // in a narrow window the panel comes and goes with the selection
		panel.getParent().repaint();
	}
}
