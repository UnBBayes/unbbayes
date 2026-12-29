package unbbayes.gui.plugins;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.plugins.PluginPageWords.Copy;
import unbbayes.gui.plugins.PluginPageWords.Fact;
import unbbayes.gui.plugins.PluginWords.Action;
import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginScreenshot;
import unbbayes.util.extension.install.PluginShelf;
import unbbayes.util.extension.install.PluginShelf.Picture;

/**
 * The page of one plug-in, which stands in the place of the list (#4071): the head with the main button, the facts, what somebody has to
 * know now, the screenshots and the texts. {@link PluginPageWords} says what is in it. The parts with a button stay the same components
 * while the page is open, so that the focus stays where it is.
 */
final class PluginPagePanel extends JPanel implements Scrollable {

	private static final long serialVersionUID = 1L;

	/** The width and the height of a screenshot's place. It is the same for all, so nothing moves when one arrives. */
	private static final double SHOT_WIDTH = 292;
	private static final double SHOT_HEIGHT = 189;
	private static final int MOST_SHOTS = 3;
	private static final double LARGER = 2.4;

	/** One screenshot in its place, or the words that stand there while it is loaded. */
	private static final class Shot extends JComponent {

		private static final long serialVersionUID = 1L;

		private final FlowText loading = new FlowText();
		private transient BufferedImage image;
		/** the image for the size on the screen, because one large step would leave out lines */
		private transient BufferedImage scaled;

		private Shot() {
			add(loading);
		}

		private void show(BufferedImage next, String words) {
			if (image != next) {
				image = next;
				scaled = null;
			}
			loading.clear();
			loading.add(next == null ? words : null, 12, false, CanvasPalette::mutedText, 0);
			repaint();
		}

		@Override
		public void doLayout() {
			Dimension size = loading.getPreferredSize();
			loading.setBounds((getWidth() - size.width) / 2, (getHeight() - size.height) / 2, size.width, size.height);
		}

		/** @return the image in this size, made in steps that at most halve it */
		private BufferedImage getScaled(int width, int height) {
			if (scaled == null || scaled.getWidth() != width || scaled.getHeight() != height) {
				BufferedImage from = image;
				do {
					BufferedImage to = new BufferedImage(Math.max(width, from.getWidth() / 2), Math.max(height, from.getHeight() / 2), BufferedImage.TYPE_INT_ARGB);
					Graphics2D g = to.createGraphics();
					g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
					g.drawImage(from, 0, 0, to.getWidth(), to.getHeight(), null);
					g.dispose();
					from = to;
				} while (from.getWidth() > width || from.getHeight() > height);
				scaled = from;
			}
			return scaled;
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette palette = CanvasPalette.current();
			PluginLook.box(g, this, palette.canvas(), null, 8);
			if (image != null) {
				double fit = Math.min((double) getWidth() / image.getWidth(), (double) getHeight() / image.getHeight());
				double width = image.getWidth() * fit;
				double height = image.getHeight() * fit;
				double x = (getWidth() - width) / 2;
				double y = (getHeight() - height) / 2;
				Graphics2D g2 = (Graphics2D) g.create();
				double screen = g2.getTransform().getScaleX();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g2.setPaint(new TexturePaint(getScaled(Math.max(1, (int) Math.round(width * screen)), Math.max(1, (int) Math.round(height * screen))),
						new Rectangle.Double(x, y, width, height)));
				g2.clip(new Rectangle.Double(x, y, width, height)); // a texture goes on beside itself
				double arc = 2 * PluginSizes.px(8);
				g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), arc, arc));
				g2.dispose();
			}
			PluginLook.box(g, this, null, palette.nodeBorder(), 8);
		}
	}

	/** Shows a folder in the file manager. */
	private final transient Consumer<File> openFolder;

	/** Some text with one button. */
	private final class Part {

		private final FlowText text = new FlowText();
		private final JButton button;
		private transient Runnable work;

		private Part(String name, boolean isLink) {
			text.setName(name);
			button = isLink ? link(name + ".button") : PluginLook.button("");
			button.setName(name + ".button");
			button.addActionListener(e -> work.run());
			follow(button);
		}
	}

	private final transient PluginShelf shelf;
	private final transient PluginWords words;
	private final transient BiConsumer<Action, PluginEntry> press;
	private final boolean large = PluginListPanel.isLarge();

	private transient PluginEntry entry;
	private transient PluginPageWords content;
	private transient PluginPicture picture;

	private final FlowText title = new FlowText();
	private final FlowText does = new FlowText();
	private final FlowText about = new FlowText();
	private final FlowText status = new FlowText();
	private final FlowText below = new FlowText();
	private final JProgressBar bar = new JProgressBar(0, 1000);
	private final JButton main = PluginLook.button("");
	private final JButton other = link("pageOther");
	private final JButton tutorial = link("tutorial");
	private final JButton allChanges = link("allChanges");
	private final FlowText needInternet = new FlowText();
	private final JButton again;
	private transient Action mainAction;
	private transient Action otherAction;

	private final List<Part> facts = new ArrayList<Part>();
	private final List<Part> copies = new ArrayList<Part>();
	private final List<PluginNotice> boxes = new ArrayList<PluginNotice>();
	private final List<Shot> shots = new ArrayList<Shot>();
	private final List<FlowText> captions = new ArrayList<FlowText>();
	private int shownFacts;
	private int shownCopies;
	private int shownBoxes;
	private int shownShots;
	/** the texts below, by column. A bullet stands before those in {@link #bullets} */
	private final transient List<FlowText> left = new ArrayList<FlowText>();
	private final transient List<FlowText> right = new ArrayList<FlowText>();
	private final transient List<FlowText> bullets = new ArrayList<FlowText>();
	private transient FlowText newIn;
	/** where the lines go across, and those between the facts */
	private final transient List<Rectangle> lines = new ArrayList<Rectangle>();
	/** whether the main button had the focus when it went away, so that the next one gets it */
	private boolean wasOnMain;
	/** whether the title was asked to take the focus and doesn't have it yet. Until then the focus can be anywhere, and nobody put it there */
	private boolean isTitleNext;

	PluginPagePanel(PluginShelf shelf, PluginWords words, BiConsumer<Action, PluginEntry> press, Consumer<File> openFolder) {
		super(null);
		this.openFolder = openFolder;
		this.shelf = shelf;
		this.words = words;
		this.press = press;
		setName("pluginPage");
		title.setName("pageTitle");
		title.setFocusable(true);
		title.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				isTitleNext = false;
			}
		});
		does.setName("pageDoes");
		about.setName("pageAbout");
		status.setName("pageStatus");
		below.setName("pageBelow");
		needInternet.setName("picturesNeed");
		main.setName("pageMain");
		main.addActionListener(e -> press.accept(mainAction, entry));
		other.addActionListener(e -> press.accept(otherAction, entry));
		tutorial.addActionListener(e -> press.accept(Action.TUTORIAL, entry));
		allChanges.addActionListener(e -> press.accept(Action.ALL_CHANGES, entry));
		again = PluginLook.button(words.get("tryAgain"));
		again.setName("picturesAgain");
		again.setToolTipText(words.get("checkAgain"));
		again.addActionListener(e -> press.accept(Action.CHECK_AGAIN, null));
		bar.putClientProperty("JProgressBar.largeHeight", false);
		bar.setFocusable(false);
		for (JButton each : new JButton[] { main, other, tutorial, allChanges, again }) {
			follow(each);
		}
	}

	private static JButton link(String name) {
		JButton link = PluginLook.link("");
		link.setName(name);
		return link;
	}

	/** Scrolls to a button when the Tab key comes to it. */
	private void follow(JButton button) {
		button.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				scrollRectToVisible(button.getBounds());
			}
		});
	}

	/** Shows another plug-in, from its top. */
	void open(PluginEntry next) {
		entry = next;
		picture = new PluginPicture(next.getId(), LARGER);
		wasOnMain = false;
		isTitleNext = false;
		removeAll();
	}

	/** A screen reader reads the title first. */
	void focusTitle() {
		title.requestFocusInWindow();
	}

	/** Shows what is so now. */
	void update() {
		content = new PluginPageWords(words, entry, shelf);
		Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		List<Component> next = new ArrayList<Component>(Arrays.asList(title, does, about));
		set(title, content.name, 22, true, CanvasPalette::text);
		does.clear();
		does.add(content.sentence, 14, false, CanvasPalette::text, 0);
		set(about, content.about, 12, false, CanvasPalette::mutedText);
		showHead(next);
		showFacts(next);
		showCopies(next);
		List<Component> pictures = new ArrayList<Component>();
		showPictures(pictures);
		if (shownShots == 0) { // then it is only a line about them
			next.addAll(pictures);
		}
		showBoxes(next);
		if (shownShots > 0) {
			next.addAll(pictures);
		}
		showTexts(next);
		replace(next);
		keepFocus(focused);
		revalidate();
		repaint();
	}

	private static void set(FlowText text, String words, float size, boolean bold, Function<CanvasPalette, Color> color) {
		text.clear();
		text.add(words, size, bold, color, 0);
	}

	/** Shows what a button says. @return whether it is there */
	private static boolean set(JButton button, PluginWords.Button next) {
		if (next != null) {
			button.setText(next.text);
			button.getAccessibleContext().setAccessibleName(next.spoken);
			button.setEnabled(next.off == null);
			button.setToolTipText(next.off);
		}
		return next != null;
	}

	private void showHead(List<Component> next) {
		mainAction = content.main == null ? null : content.main.action;
		otherAction = content.other == null ? null : content.other.action;
		if (set(main, content.main)) {
			next.add(main);
			PluginLook.asLink(main, mainAction == Action.DOWNLOAD_PAGE);
			if (mainAction == Action.INSTALL || mainAction == Action.UPDATE || mainAction == Action.REPLACE || mainAction == Action.TRY_AGAIN) {
				PluginLook.main(main);
			} else if (mainAction != Action.DOWNLOAD_PAGE) {
				PluginLook.plain(main);
			}
		}
		if (set(other, content.other)) {
			next.add(other);
		}
		set(status, content.status, 12, false, CanvasPalette::mutedText);
		set(below, content.below, 12, false, CanvasPalette::text);
		bar.setBackground(CanvasPalette.current().nodeBorder());
		bar.setValue(entry.getSize() <= 0 ? 0 : (int) (1000 * entry.getDone() / entry.getSize()));
		if (!status.isEmpty()) {
			next.add(status);
		}
		if (entry.getState() == State.DOWNLOADING) {
			next.add(bar);
		}
		if (!below.isEmpty()) {
			next.add(below);
		}
	}

	private void showFacts(List<Component> next) {
		shownFacts = content.facts.size();
		for (int i = 0; i < shownFacts; i++) {
			if (facts.size() == i) {
				facts.add(new Part("fact" + i, true));
			}
			Fact fact = content.facts.get(i);
			Part part = facts.get(i);
			set(part.text, fact.label, 12, false, CanvasPalette::mutedText);
			part.text.newLine();
			part.text.add(fact.value, 13, true, CanvasPalette::text, 0);
			part.text.newLine();
			part.text.add(fact.more, 12, false, CanvasPalette::mutedText, 0);
			next.add(part.text);
			if (set(part.button, fact.link)) {
				part.work = () -> press.accept(fact.link.action, entry);
				next.add(part.button);
			}
		}
	}

	private void showCopies(List<Component> next) {
		shownCopies = content.copies.size();
		for (int i = 0; i < shownCopies; i++) {
			if (copies.size() == i) {
				copies.add(new Part("copy" + i, false));
			}
			Copy copy = content.copies.get(i);
			Part part = copies.get(i);
			set(part.text, copy.text, 13, false, CanvasPalette::mutedText);
			next.add(part.text);
			if (set(part.button, copy.button)) {
				part.work = () -> {
					if (copy.button.action == Action.UNDO) {
						shelf.undo(copy.copy);
					} else if (copy.button.action == Action.SHOW_FOLDER) {
						openFolder.accept(copy.copy.getFolder());
					} else {
						shelf.remove(copy.copy);
					}
				};
				next.add(part.button);
			}
		}
	}

	private void showBoxes(List<Component> next) {
		shownBoxes = content.boxes.size();
		for (int i = 0; i < shownBoxes; i++) {
			if (boxes.size() == i) {
				boxes.add(new PluginNotice(large, action -> press.accept(action, entry)));
			}
			boxes.get(i).show(content.boxes.get(i));
			next.add(boxes.get(i));
		}
	}

	/** Only here somebody asks for the screenshots, so none is loaded before a page is open. */
	private void showPictures(List<Component> next) {
		List<PluginScreenshot> all = entry.getPage() == null ? new ArrayList<PluginScreenshot>() : entry.getPage().getScreenshots(words.getLanguage());
		shownShots = 0;
		boolean isMissing = false;
		for (PluginScreenshot each : all) {
			Picture now = shelf.getPicture(each);
			isMissing |= now.getKind() == Picture.Kind.NEEDS_INTERNET;
			if (now.getKind() != Picture.Kind.READY && now.getKind() != Picture.Kind.LOADING) {
				continue;
			}
			if (shots.size() == shownShots) {
				Shot shot = new Shot();
				shot.setName("shot" + shownShots);
				shots.add(shot);
				captions.add(new FlowText());
				captions.get(shownShots).setName("caption" + shownShots);
			}
			shots.get(shownShots).show((BufferedImage) now.getImage(), words.get("loadingPicture"));
			set(captions.get(shownShots), each.getCaption(), 12, false, CanvasPalette::mutedText);
			next.add(shots.get(shownShots));
			next.add(captions.get(shownShots));
			shownShots++;
		}
		if (isMissing) {
			set(needInternet, words.get(shownShots == 0 ? "picturesNeed" : "othersNeed"), 13, false, CanvasPalette::mutedText);
			next.add(needInternet);
			next.add(again);
		}
	}

	private void showTexts(List<Component> next) {
		left.clear();
		right.clear();
		bullets.clear();
		newIn = null;
		if (entry.getPage() != null && !content.goodFor.isEmpty()) {
			left.add(heading(words.get("goodFor")));
		}
		content.goodFor.forEach(each -> left.add(new FlowText().add(each, 13, false, CanvasPalette::text, 0)));
		next.addAll(left);
		if (set(tutorial, content.tutorial)) {
			next.add(tutorial);
		}
		if (!content.goodToKnow.isEmpty()) {
			right.add(heading(words.get("goodToKnow")));
			addBullets(content.goodToKnow);
		}
		if (content.newIn != null && (!content.whatsNew.isEmpty() || content.allChanges != null)) {
			newIn = heading(content.newIn);
			right.add(newIn);
			addBullets(content.whatsNew);
		}
		next.addAll(right);
		if (newIn != null && set(allChanges, content.allChanges)) {
			next.add(next.indexOf(newIn) + 1, allChanges);
		}
	}

	private static FlowText heading(String text) {
		return new FlowText().add(text, 14, true, CanvasPalette::text, 0);
	}

	private void addBullets(List<String> texts) {
		for (String each : texts) {
			FlowText text = new FlowText().add(each, 13, false, CanvasPalette::text, 0);
			bullets.add(text);
			right.add(text);
		}
	}

	/** Changes only what is different, so that the focus stays. */
	private void replace(List<Component> next) {
		for (Component each : getComponents()) {
			if (!next.contains(each)) {
				remove(each);
			}
		}
		for (int i = 0; i < next.size(); i++) {
			if (next.get(i).getParent() != this) {
				add(next.get(i), i);
			} else if (getComponent(i) != next.get(i)) {
				setComponentZOrder(next.get(i), i);
			}
		}
	}

	/** After a click, the focus is on what replaced the button, or on the title until there is something. */
	private void keepFocus(Component focused) {
		boolean canPress = main.getParent() == this && main.isEnabled();
		boolean wasHere = focused != null && (focused == main || focused == other || SwingUtilities.isDescendingFrom(focused, this));
		if (focused instanceof JButton && (focused.getParent() == null || wasHere && !focused.isEnabled())) {
			if (canPress) {
				main.requestFocusInWindow();
			} else {
				wasOnMain = true;
				isTitleNext = title.requestFocusInWindow();
			}
		} else if (wasOnMain && canPress) {
			wasOnMain = false;
			if (focused == null || focused == title || isTitleNext) { // after a quick update the title gets it only now, so the button asks after it
				main.requestFocusInWindow();
			}
		}
	}

	/** @return the height of everything; with <code>apply</code> it also puts everything in its place */
	private int place(int width, boolean apply) {
		int x = PluginSizes.px(22);
		int inner = width - 2 * x;
		if (apply) {
			lines.clear();
		}
		int y = placeHead(x, PluginSizes.px(20), inner, apply) + PluginSizes.px(18);
		if (shownFacts > 0) {
			line(x, y, inner, 1, apply);
			y = placeFacts(x, y + PluginSizes.px(11), inner, apply) + PluginSizes.px(11);
		}
		line(x, y, inner, 1, apply);
		y += PluginSizes.px(18);
		for (Part each : copies.subList(0, shownCopies)) {
			y = placeWithButton(each.text, each.button, x, y, inner, apply) + PluginSizes.px(14);
		}
		if (needInternet.getParent() == this && shownShots == 0) {
			y = placeWithButton(needInternet, again, x, y, inner, apply) + PluginSizes.px(14);
		}
		for (PluginNotice each : boxes.subList(0, shownBoxes)) {
			y = put(each, x, y, inner, apply) + PluginSizes.px(14);
		}
		if (shownShots > 0) {
			y = placePictures(x, y, inner, apply) + PluginSizes.px(18);
		}
		int gap = PluginSizes.px(30);
		int column = large ? inner : (inner - gap) / 2;
		int end = placeLeft(x, y, column, apply);
		int start = large ? end + (right.isEmpty() ? 0 : PluginSizes.px(18)) : y;
		return Math.max(end, placeRight(large ? x : x + column + gap, start, column, apply)) + PluginSizes.px(18);
	}

	private void line(int x, int y, int width, int height, boolean apply) {
		if (apply) {
			lines.add(new Rectangle(x, y, width, height));
		}
	}

	private boolean has(Component part) {
		return part.getParent() == this;
	}

	private int placeHead(int x, int y, int inner, boolean apply) {
		int textX = x + picture.getIconWidth() + PluginSizes.px(18);
		int gap = PluginSizes.px(12);
		// the first line has the buttons, and the second one what is said about them
		boolean isStacked = has(main) && has(status);
		List<JComponent> first = new ArrayList<JComponent>();
		for (JComponent each : new JComponent[] { other, status, main }) {
			if (has(each) && !(isStacked && each == main)) {
				first.add(each);
			}
		}
		JComponent second = isStacked ? main : has(bar) ? bar : has(below) ? below : null;
		int firstWidth = first.stream().mapToInt(each -> each.getPreferredSize().width + gap).sum() - gap;
		int firstHeight = first.stream().mapToInt(each -> each.getPreferredSize().height).max().orElse(0);
		int most = large ? inner - (textX - x) : PluginSizes.px(290);
		Dimension size = second == null ? new Dimension() : second == bar ? new Dimension(PluginSizes.px(150), PluginSizes.px(8)) : second.getPreferredSize();
		if (second == below) {
			size = new Dimension(Math.min(size.width, most), below.getHeightFor(Math.min(size.width, most)));
		}
		int between = second == null || first.isEmpty() ? 0 : PluginSizes.px(6);
		int all = firstHeight + between + size.height;
		int beside = large || all == 0 ? 0 : Math.max(firstWidth, size.width) + PluginSizes.px(24);
		int textWidth = inner - (textX - x) - beside;
		int titleHeight = title.getHeightFor(textWidth);
		int doesHeight = does.getHeightFor(textWidth);
		int aboutHeight = about.getHeightFor(textWidth);
		int aboutTop = titleHeight + (doesHeight == 0 ? 0 : PluginSizes.px(3) + doesHeight) + PluginSizes.px(5);
		int textHeight = aboutTop + aboutHeight;
		int height = Math.max(picture.getIconHeight(), textHeight);
		int top = large ? y : y + (height - textHeight) / 2;
		if (apply) {
			title.setBounds(textX, top, textWidth, titleHeight);
			does.setBounds(textX, top + titleHeight + PluginSizes.px(3), textWidth, doesHeight);
			about.setBounds(textX, top + aboutTop, textWidth, aboutHeight);
		}
		if (all == 0) {
			return y + height;
		}
		int from = large ? top + textHeight + PluginSizes.px(10) : y + (height - all) / 2;
		if (apply) {
			int at = large ? textX : x + inner - firstWidth;
			for (JComponent each : first) {
				Dimension own = each.getPreferredSize();
				each.setBounds(at, from + (firstHeight - own.height) / 2, own.width, own.height);
				at += own.width + gap;
			}
			if (second != null) {
				second.setBounds(large ? textX : x + inner - size.width, from + firstHeight + between, size.width, size.height);
			}
		}
		return large ? Math.max(y + height, from + all) : Math.max(y + height, y + all);
	}

	private int placeFacts(int x, int y, int inner, boolean apply) {
		int columns = Math.min(shownFacts, Math.max(1, inner / PluginSizes.px(large ? 170 : 130)));
		int pad = PluginSizes.px(14);
		int one = inner / columns;
		for (int i = 0; i < shownFacts; i += columns) {
			int most = 0;
			for (int j = i; j < Math.min(i + columns, shownFacts); j++) {
				Part part = facts.get(j);
				int before = j == i ? 0 : pad;
				int left = x + (j - i) * one + before;
				int width = one - before - pad;
				int height = put(part.text, left, y, width, apply) - y;
				if (has(part.button)) {
					height += putLink(part.button, left, y + height, width, apply);
				}
				most = Math.max(most, height);
			}
			for (int j = 1; j < Math.min(columns, shownFacts - i); j++) {
				line(x + j * one, y, 1, most, apply);
			}
			y += most + (i + columns < shownFacts ? PluginSizes.px(14) : 0);
		}
		return y;
	}

	/** A sentence on the left and its button on the right, or below it when the text is large. @return where it ends */
	private int placeWithButton(FlowText text, JButton button, int x, int y, int inner, boolean apply) {
		Dimension size = has(button) ? button.getPreferredSize() : new Dimension();
		int width = large || size.width == 0 ? inner : Math.min(PluginSizes.px(790), inner - size.width - PluginSizes.px(16));
		int textHeight = text.getHeightFor(width);
		int height = large ? textHeight + (size.height == 0 ? 0 : PluginSizes.px(6) + size.height) : Math.max(textHeight, size.height);
		if (apply) {
			text.setBounds(x, large ? y : y + (height - textHeight) / 2, width, textHeight);
			if (large) {
				button.setBounds(x, y + textHeight + PluginSizes.px(6), size.width, size.height);
			} else if (size.width > 0) {
				PluginLook.placeRight(button, x + inner, y + height / 2);
			}
		}
		return y + height;
	}

	private int placePictures(int x, int y, int inner, boolean apply) {
		int gap = PluginSizes.px(15);
		int columns = large ? 1 : MOST_SHOTS;
		int width = large ? Math.min(inner, PluginSizes.px(400)) : (inner - gap * (columns - 1)) / columns;
		int height = (int) Math.round(width * SHOT_HEIGHT / SHOT_WIDTH);
		int end = y;
		for (int i = 0; i < shownShots; i++) {
			int left = x + i % columns * (width + gap);
			int top = large && i > 0 ? end + gap : y;
			if (apply) {
				shots.get(i).setBounds(left, top, width, height);
			}
			end = Math.max(end, put(captions.get(i), left, top + height + PluginSizes.px(7), width, apply));
		}
		if (!has(needInternet)) {
			return end;
		}
		if (large) {
			return placeWithButton(needInternet, again, x, end + gap, inner, apply);
		}
		int left = x + shownShots * (width + gap); // in the middle of the places that are free
		int room = x + inner - left;
		Dimension button = again.getPreferredSize();
		int textWidth = Math.min(needInternet.getPreferredSize().width, room - button.width - PluginSizes.px(24));
		boolean isNarrow = textWidth < PluginSizes.px(100);
		textWidth = isNarrow ? Math.min(needInternet.getPreferredSize().width, room) : textWidth;
		int textHeight = needInternet.getHeightFor(textWidth);
		if (apply) {
			if (isNarrow) { // one place: the button goes below
				int top = y + (height - textHeight - PluginSizes.px(8) - button.height) / 2;
				needInternet.setBounds(left + (room - textWidth) / 2, top, textWidth, textHeight);
				again.setBounds(left + (room - button.width) / 2, top + textHeight + PluginSizes.px(8), button.width, button.height);
			} else {
				int start = left + (room - textWidth - PluginSizes.px(24) - button.width) / 2;
				needInternet.setBounds(start, y + (height - textHeight) / 2, textWidth, textHeight);
				again.setBounds(start + textWidth + PluginSizes.px(24), y + (height - button.height) / 2, button.width, button.height);
			}
		}
		return end;
	}

	private int placeLeft(int x, int y, int width, boolean apply) {
		for (FlowText each : left) {
			y = put(each, x, y, width - PluginSizes.px(20), apply) + PluginSizes.px(8);
		}
		return has(tutorial) ? y + putLink(tutorial, x, y - PluginSizes.px(2), width, apply) : y;
	}

	private int placeRight(int x, int y, int width, boolean apply) {
		int indent = PluginSizes.px(22);
		for (FlowText each : right) {
			if (bullets.contains(each)) {
				y = put(each, x + indent, y, width - indent - PluginSizes.px(20), apply) + PluginSizes.px(6);
				continue;
			}
			y += each == newIn && right.indexOf(each) > 0 ? PluginSizes.px(14) : 0;
			int height = put(each, x, y, width, apply) - y;
			if (each == newIn && has(allChanges) && apply) {
				Dimension size = allChanges.getPreferredSize();
				allChanges.setBounds(x + each.getPreferredSize().width + PluginSizes.px(14) - allChanges.getInsets().left, y + (height - size.height) / 2, size.width, size.height);
			}
			y += height + PluginSizes.px(8);
		}
		return y;
	}

	private static <T extends JComponent & PluginLook.Flowing> int put(T part, int x, int y, int width, boolean apply) {
		int height = part.getHeightFor(width);
		if (apply) {
			part.setBounds(x, y, width, height);
		}
		return y + height;
	}

	/** Puts a link so that its letters stand below those of the text. @return its height */
	private static int putLink(JButton link, int x, int y, int width, boolean apply) {
		Dimension size = link.getPreferredSize();
		int edge = link.getInsets().left;
		if (apply) {
			link.setBounds(x - edge, y, Math.min(size.width, width + edge), size.height);
		}
		return size.height;
	}

	@Override
	public void doLayout() {
		if (content != null) {
			place(getWidth(), true);
		}
	}

	@Override
	public Dimension getPreferredSize() {
		int width = getParent() instanceof JViewport && getParent().getWidth() > 0 ? getParent().getWidth() : PluginSizes.px(960);
		return new Dimension(width, content == null ? 0 : place(width, false));
	}

	@Override
	protected void paintComponent(Graphics g) {
		CanvasPalette palette = CanvasPalette.current();
		g.setColor(palette.nodeFill());
		g.fillRect(0, 0, getWidth(), getHeight());
		if (content == null) {
			return;
		}
		picture.paintIcon(this, g, PluginSizes.px(22), PluginSizes.px(20));
		g.setColor(palette.divider());
		lines.forEach(each -> g.fillRect(each.x, each.y, each.width, each.height));
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(palette.text());
		int size = PluginSizes.px(4);
		for (FlowText each : bullets) {
			int line = getFontMetrics(PluginSizes.font(13, java.awt.Font.PLAIN)).getHeight();
			g2.fillOval(each.getX() - PluginSizes.px(16), each.getY() + (line - size) / 2 + 1, size, size);
		}
		g2.dispose();
	}

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
		return PluginSizes.px(16);
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
		return orientation == SwingConstants.VERTICAL ? visible.height - PluginSizes.px(43) : visible.width;
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
	}
}
