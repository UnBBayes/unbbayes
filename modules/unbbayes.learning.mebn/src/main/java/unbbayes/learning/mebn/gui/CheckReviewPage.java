package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import unbbayes.learning.mebn.gui.CheckReview.Drawn;
import unbbayes.learning.mebn.gui.CheckReviewWords.Part;
import unbbayes.learning.mebn.gui.CompareResults.Result;
import unbbayes.learning.mebn.gui.ModelPicture.Look;

/**
 * The learned model of a check, marked with what differs from the original (#3024; picture 14 of docs/design/mebn-learning-0.3.md): as a picture or as a
 * list, and beside it what became of the arcs of the chosen attribute. All its words and numbers are {@link CheckReviewWords}'.
 */
final class CheckReviewPage extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int PANEL = 284;
	/** The width of its lines, also beside a scroll bar. */
	private static final int LINE = 215;

	/** What the user has open, kept when the page is built again. */
	static final class Open {
		/** The chosen attribute, or null before one was chosen. */
		String attribute;
		/** Whether the list is shown, or null when the user hasn't said. */
		Boolean list;
	}

	/** Leads from an attribute to the page <i>Ask</i>. */
	interface Asker {
		boolean canAskAbout(String attribute);

		void askAbout(String attribute);
	}

	private final CheckReviewWords say;
	private final Asker asker;
	private final CheckReview model;
	private final Open open;
	private final JPanel shown = Ui.panel(new BorderLayout()), panel = Ui.panel(new BorderLayout());
	private ModelPicture picture;

	/** @param asker null when nothing can be asked */
	CheckReviewPage(CheckReviewWords say, Open open, Asker asker) {
		super(new BorderLayout(0, 12));
		this.asker = asker;
		this.say = say;
		this.model = say.model;
		this.open = open;
		setOpaque(false);
		setName("checkReviewPage");
		Ui.pad(this, 16, 18, 14, 18);
		JLabel title = Ui.flowing(PageWords.html(say.title()), Font.BOLD, Ui.TITLE, Ui.palette().text());
		title.setName("checkReviewTitle");
		JLabel line = Ui.flowing(PageWords.html(say.line()), Font.PLAIN, Ui.BODY, Ui.palette().mutedText());
		line.setName("checkReviewLine");
		JPanel head = Ui.panel(new BorderLayout(12, 0));
		head.add(Ui.column(title, Ui.gap(3), line));
		add(head, BorderLayout.NORTH);
		if (model.attributes.isEmpty()) {
			return;
		}
		if (!model.attributes.contains(open.attribute)) {
			open.attribute = model.first();
		}
		head.add(ReviewPage.views(say.words, isList(), new ReviewPage.Shown() {
			public void as(boolean list) {
				CheckReviewPage.this.open.list = list;
				showModel();
			}
		}), BorderLayout.EAST);
		add(shown);
		add(panel, BorderLayout.EAST);
		showModel();
		showPanel();
	}

	private boolean isList() {
		return open.list == null ? model.attributes.size() > ReviewPage.PICTURE || model.arcs.size() > ReviewPage.PICTURE_ARCS : open.list;
	}

	private void showModel() {
		shown.removeAll();
		picture = null;
		shown.add(isList() ? asList() : asPicture());
		shown.revalidate();
		shown.repaint();
	}

	/** How an arc with this result is drawn, as the design's table says. */
	static Look look(Result r) {
		return r == null ? Look.NOT_LEARNABLE : r == Result.RECOVERED ? Look.PLAIN : r == Result.OTHER_PATH ? Look.OTHER_PATH : r == Result.MISSED ? Look.MISSED : Look.ADDED;
	}

	private static String mark(Result r) {
		return r == null ? "∅" : r.mark;
	}

	private JComponent asPicture() {
		List<ModelPicture.Arc> drawn = new ArrayList<ModelPicture.Arc>();
		for (Drawn a : model.arcs) {
			Result r = a.arc == null ? null : a.arc.result;
			drawn.add(new ModelPicture.Arc(a.from, a.to, mark(r), look(r)));
		}
		picture = new ModelPicture(model.attributes, drawn, new ModelPicture.Picked() {
			public void arc(int number) {
				choose(model.arcs.get(number).to);
			}
		});
		picture.onCard(new ModelPicture.CardPicked() {
			public void card(String attribute) {
				choose(attribute);
			}
		});
		picture.setName("checkReviewPicture");
		picture.getAccessibleContext().setAccessibleName(say.say("picture.spoken"));
		picture.selectCard(open.attribute);
		Map<Result, String> all = say.legend();
		JPanel legend = Ui.panel(new GridLayout(0, 3, 12, 2));
		legend.setName("checkReviewLegend");
		for (Map.Entry<Result, String> one : all.entrySet()) {
			legend.add(ModelPicture.sample(look(one.getKey()), mark(one.getKey()), one.getValue()));
		}
		return ReviewPage.framed(picture, all.isEmpty() ? null : legend);
	}

	private JComponent asList() {
		List<List<String>> cells = new ArrayList<List<String>>();
		for (String a : model.attributes) {
			cells.add(say.cells(a));
		}
		final ComparePage.Rows list = new ComparePage.Rows("checkReviewList", say.line(), Arrays.asList(say.compare.say("head.attribute"), say.compare.say("head.away"), say.say("list.arcs")), cells,
				null, null, say.compare.say("tip"), 1);
		int row = model.attributes.indexOf(open.attribute);
		list.setRowSelectionInterval(row, row);
		list.setFillsViewportHeight(true);
		list.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {
				if (!e.getValueIsAdjusting() && list.getSelectedRow() >= 0) {
					choose(model.attributes.get(list.getSelectedRow()));
				}
			}
		});
		JScrollPane scroll = new JScrollPane(list);
		scroll.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		scroll.getViewport().setBackground(Ui.palette().nodeFill());
		return scroll;
	}

	private void choose(String attribute) {
		if (attribute.equals(open.attribute)) {
			return;
		}
		open.attribute = attribute;
		if (picture != null) {
			picture.selectCard(attribute);
		}
		showPanel();
	}

	/** A text of the panel, whose lines can end inside an arc, and which breaks a name that is too long for one line before a capital letter or after an underscore. */
	private JLabel narrow(String text, int style, float size, java.awt.Color color) {
		java.awt.FontMetrics bold = getFontMetrics(Ui.font(Font.BOLD, size)); // a name in a note may be bold
		StringBuilder all = new StringBuilder();
		for (String word : text.replace('\u00A0', ' ').split(" ", -1)) {
			all.append(all.length() == 0 ? "" : " ");
			String line = "";
			for (String piece : bold.stringWidth(word) <= LINE ? new String[] { word } : word.split("(?<=[a-z0-9])(?=[A-Z])|(?<=_)")) {
				if (!line.isEmpty() && bold.stringWidth(line + piece) > LINE) {
					all.append('\n');
					line = "";
				}
				all.append(piece);
				line += piece;
			}
		}
		String lines = all.toString().replace(" " + PageWords.BOLD, "\n" + PageWords.BOLD); // each reason with its arcs in a line of its own
		return Ui.flowing(PageWords.html(lines).replace("\n", "<br>"), style, size, color);
	}

	private JLabel small(String text) {
		return narrow(text, Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
	}

	private void showPanel() {
		panel.removeAll();
		List<JComponent> parts = new ArrayList<JComponent>();
		JLabel title = narrow(CheckReview.name(open.attribute), Font.BOLD, Ui.SECTION, Ui.palette().text());
		title.setName("attributeTitle");
		parts.add(title);
		List<Part> all = say.parts(open.attribute);
		if (all.isEmpty()) {
			parts.add(Ui.gap(8));
			parts.add(ReviewPage.small(say.noArcs(open.attribute), true));
		}
		for (Part part : all) {
			boolean first = true;
			for (String[] line : part.lines) {
				JComponent name = narrow(line[0], Font.PLAIN, Ui.BODY, Ui.palette().text());
				if (first) {
					ReviewPage.section(parts, part.title, name);
				} else {
					parts.add(Ui.gap(4));
					parts.add(name);
				}
				first = false;
				if (!line[1].isEmpty()) {
					parts.add(Ui.gap(2));
					parts.add(small(line[1]));
				}
			}
		}
		JLabel away = ReviewPage.small(say.probabilities(open.attribute), true);
		away.setToolTipText(say.compare.say("tip"));
		ReviewPage.section(parts, say.compare.say("probabilities"), away);
		final String shownNow = CheckReview.name(open.attribute);
		if (asker != null && asker.canAskAbout(shownNow)) {
			parts.add(Ui.gap(10));
			parts.add(AskPage.button(Ui.button(say.say("ask")), "askAboutIt", new Runnable() {
				public void run() {
					asker.askAbout(shownNow);
				}
			}));
		}
		boolean first = true;
		for (String note : say.notes()) {
			JLabel text = small(note);
			if (first) {
				parts.add(Ui.gap(8));
				ReviewPage.section(parts, say.say("cannot"), text);
			} else {
				parts.add(Ui.gap(6));
				parts.add(text);
			}
			first = false;
		}
		ReviewPage.beside(panel, parts, "attributePanel", PANEL);
	}
}
