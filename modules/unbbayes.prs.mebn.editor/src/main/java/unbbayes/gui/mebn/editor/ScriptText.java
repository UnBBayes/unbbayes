package unbbayes.gui.mebn.editor;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.Element;
import javax.swing.text.ParagraphView;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyleContext;
import javax.swing.text.StyledDocument;
import javax.swing.text.StyledEditorKit;
import javax.swing.text.ViewFactory;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.util.Shortcuts;
import unbbayes.gui.mebn.cpt.OpenTables;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;

/**
 * The text of a table's script (#2883): keywords, parents, the node's states and functions have colours, and a long line goes on
 * below, further to the right, so that it can't be taken for another line. {@link #getLineNumbers} are for the left of its scroll pane.
 * <p>
 * Tab goes to the next control, as everywhere in the editor; Enter keeps the line's indent.
 */
class ScriptText extends JTextPane {

	private static final long serialVersionUID = 1L;

	/** A word of today's language, or a text in quotes. */
	private static final Pattern WORD = Pattern.compile("\"[^\"]*\"|[A-Za-z_][A-Za-z_0-9]*");
	/** The same in LPD 2: a comment, a name in back-quotes, or a word. */
	private static final Pattern WORD2 = Pattern.compile("//.*|`[^`\n]*`|[A-Za-z_][A-Za-z_0-9]*");
	/** Those of today's language; the parser of LPD 2 has its own. */
	private static final Set<String> KEYWORDS = Collections.unmodifiableSet(new HashSet<String>(
			java.util.Arrays.asList("if", "else", "any", "all", "have")));
	/** So many letters is the rest of a long line further to the right. */
	private static final int HANGING = 6;

	/** What a word is; a word that is none of these has the text's own colour. */
	enum Kind {
		KEYWORD, PARENT, STATE, FUNCTION
	}

	private final transient ScriptHistory history;
	private final LineNumbers lineNumbers = new LineNumbers();
	private transient Map<String, Kind> names = new HashMap<String, Kind>();
	/** Whether the names are those of a script in LPD 2. */
	private boolean isLpd2;
	private boolean willColour;

	ScriptText() {
		setEditorKit(new Kit()); // first: it brings its own document
		setName("tableScript");
		history = new ScriptHistory((AbstractDocument) getDocument());
		setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
		setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
		int menu = Shortcuts.menuMask();
		on(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu), "undoTyping", () -> goTo(history.undo()));
		on(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu | InputEvent.SHIFT_DOWN_MASK), "redoTyping", () -> goTo(history.redo()));
		on(KeyStroke.getKeyStroke(KeyEvent.VK_Y, menu), "redoTyping", () -> goTo(history.redo()));
		getActionMap().put(DefaultEditorKit.insertBreakAction, action(this::newLine));
		getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				colourLater();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				colourLater();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only a colour
			}
		});
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				lineNumbers.revalidate(); // the lines break at other places
				lineNumbers.repaint();
			}
		});
		applyTheme();
	}

	private void on(KeyStroke key, String name, Runnable run) {
		getInputMap().put(key, name);
		getActionMap().put(name, action(run));
	}

	private AbstractAction action(Runnable run) {
		return new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (isEditable()) {
					run.run();
				}
			}
		};
	}

	private void goTo(int place) {
		if (place >= 0) {
			setCaretPosition(place);
		}
	}

	/** Begins the next line under this one's first word, or further to the right after an opening bracket. */
	private void newLine() {
		String text = getScript();
		int at = getSelectionStart(), line = text.lastIndexOf('\n', at - 1) + 1, word = line;
		while (word < at && text.charAt(word) == ' ') {
			word++;
		}
		replaceSelection("\n" + text.substring(line, word) + (text.substring(word, at).trim().endsWith("[") ? "  " : ""));
	}

	/** @return the text with one character for the end of a line, on every system */
	String getScript() {
		return OpenTables.textOf(this);
	}

	/** Shows another text. It can't be undone. */
	void setScript(String script) {
		setText(script);
		history.clear();
		setCaretPosition(0);
		colour();
	}

	/** Forgets what could be undone, because something else changed the text too, such as a new name of a parent. */
	void forgetHistory() {
		history.clear();
	}

	/** Says what the names of the script are, for their colours. @param lpd2 whether the script is in LPD 2, where case always matters */
	void setNames(boolean lpd2, Collection<String> parents, Collection<String> states, Collection<String> functions) {
		isLpd2 = lpd2;
		names = new HashMap<String, Kind>();
		functions.forEach(name -> names.put(lpd2 ? name : name.toLowerCase(Locale.ROOT), Kind.FUNCTION));
		parents.forEach(name -> names.put(name, Kind.PARENT));
		states.forEach(name -> names.put(name, Kind.STATE));
		colourLater();
	}

	/** @return what a word is, or null */
	Kind kindOf(String word) {
		if (isLpd2) {
			if (word.startsWith("`")) { // never a keyword or a function
				Kind quoted = names.get(word.substring(1, word.length() - 1));
				return quoted == Kind.FUNCTION ? null : quoted;
			}
			boolean truth = word.equals("true") || word.equals("false"); // a state needs no back-quotes for these two
			return truth && names.containsKey(word) ? names.get(word)
					: word.equals(Lpd2Parser.MARKER) || Lpd2Parser.getKeywords().contains(word) ? Kind.KEYWORD : names.get(word);
		}
		String lower = word.toLowerCase(Locale.ROOT);
		if (KEYWORDS.contains(lower)) {
			return Kind.KEYWORD;
		}
		Kind kind = names.get(word);
		return kind != null ? kind : names.get(lower) == Kind.FUNCTION ? Kind.FUNCTION : null; // case matters only in names
	}

	/** After the change that is being made now: a document can't be changed by its listeners. */
	private void colourLater() {
		lineNumbers.revalidate();
		lineNumbers.repaint();
		if (!willColour) {
			willColour = true;
			SwingUtilities.invokeLater(this::colour);
		}
	}

	private void colour() {
		willColour = false;
		StyledDocument document = getStyledDocument();
		String text = getScript();
		Matcher words = (isLpd2 ? WORD2 : WORD).matcher(text);
		int at = 0;
		while (words.find()) {
			colour(document, at, words.start(), null);
			colour(document, words.start(), words.end(), kindOf(words.group()));
			at = words.end();
		}
		colour(document, at, text.length(), null);
		setCharacterAttributes(SimpleAttributeSet.EMPTY, true); // what is typed next has none until it is a word
	}

	/** Changes only what has another colour now. */
	private void colour(StyledDocument document, int from, int to, Kind kind) {
		SimpleAttributeSet look = new SimpleAttributeSet();
		if (kind != null) {
			StyleConstants.setForeground(look, colourOf(kind));
			StyleConstants.setBold(look, kind == Kind.KEYWORD);
		}
		while (from < to) {
			Element part = document.getCharacterElement(from);
			int end = Math.min(to, part.getEndOffset());
			AttributeSet now = part.getAttributes();
			boolean typing = now.isDefined(StyleConstants.ComposedTextAttribute); // an accent waits for its letter
			boolean same = kind == null ? !now.isDefined(StyleConstants.Foreground)
					: now.isDefined(StyleConstants.Foreground) && colourOf(kind).equals(StyleConstants.getForeground(now));
			if (!same && !typing) {
				document.setCharacterAttributes(from, end - from, look, true);
			}
			from = end;
		}
	}

	private static Color colourOf(Kind kind) {
		CanvasPalette palette = CanvasPalette.current();
		switch (kind) {
		case KEYWORD:
			return palette.line(CanvasPalette.MFragNode.DECISION);
		case PARENT:
			return palette.line(CanvasPalette.MFragNode.VARIABLE);
		case STATE:
			return palette.line(CanvasPalette.MFragNode.RESIDENT);
		default:
			return palette.accent();
		}
	}

	/** Marks the places of what was found, and their line numbers. */
	void mark(List<TableCheck.Finding> findings) {
		getHighlighter().removeAllHighlights();
		lineNumbers.marked.clear();
		int length = getDocument().getLength();
		for (TableCheck.Finding one : findings) {
			int start = Math.min(one.start, length), end = Math.min(one.end, length);
			if (one.line > 0) {
				lineNumbers.marked.add(one.line);
			}
			if (start == end) { // where the script ends too soon there is no letter: the one before it
				start = Math.max(0, start - 1);
			}
			try {
				getHighlighter().addHighlight(start, end, new ProblemPainter(CanvasPalette.current()));
			} catch (BadLocationException e) {
				throw new IllegalStateException(e); // the places were brought into the text
			}
		}
		lineNumbers.repaint();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (lineNumbers != null) { // null while JTextPane's constructor calls this
			applyTheme();
			colour();
		}
	}

	private static void smooth(Graphics2D g) {
		Object hint = UIManager.get(RenderingHints.KEY_TEXT_ANTIALIASING);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, hint != null ? hint : RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		Font label = UIManager.getFont("Label.font"), mono = UIManager.getFont("monospaced.font");
		Font font = new Font(mono == null ? Font.MONOSPACED : mono.getFamily(), Font.PLAIN, label == null ? 13 : label.getSize());
		setFont(font);
		setForeground(palette.text());
		setBackground(palette.canvas());
		setCaretColor(palette.text());
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(4), UIScale.scale(8), UIScale.scale(8)));
		Style style = getStyledDocument().getStyle(StyleContext.DEFAULT_STYLE);
		StyleConstants.setFontFamily(style, font.getFamily());
		StyleConstants.setFontSize(style, font.getSize());
		StyleConstants.setForeground(style, palette.text());
		float hanging = getFontMetrics(font).charWidth('m') * HANGING;
		StyleConstants.setLeftIndent(style, hanging);
		StyleConstants.setFirstLineIndent(style, -hanging);
		lineNumbers.setBackground(palette.canvas());
	}

	/** @return the numbers of the lines, for the left of the scroll pane */
	JComponent getLineNumbers() {
		return lineNumbers;
	}

	/** With lines whose first row is painted once. */
	private static class Kit extends StyledEditorKit {

		private static final long serialVersionUID = 1L;

		@Override
		public ViewFactory getViewFactory() {
			ViewFactory usual = super.getViewFactory();
			return element -> AbstractDocument.ParagraphElementName.equals(element.getName()) ? new Line(element) : usual.create(element);
		}
	}

	/**
	 * A line whose first row begins further to the left than the others. Java paints such a row a second time, for when it was left out
	 * the first time, and letters that are painted twice look bold.
	 */
	private static class Line extends ParagraphView {

		private boolean painted;

		Line(Element element) {
			super(element);
		}

		@Override
		public void paint(Graphics g, Shape a) {
			painted = false;
			super.paint(g, a);
		}

		@Override
		protected void paintChild(Graphics g, Rectangle place, int index) {
			if (index != 0 || !painted) {
				painted |= index == 0;
				super.paintChild(g, place, index);
			}
		}
	}

	/** The rest of a long line has no number of its own. */
	private class LineNumbers extends JComponent {

		private static final long serialVersionUID = 1L;

		private final Set<Integer> marked = new HashSet<Integer>();

		LineNumbers() {
			setName("tableLines");
			setOpaque(true);
		}

		private int lines() {
			return ScriptText.this.getDocument().getDefaultRootElement().getElementCount();
		}

		@Override
		public Dimension getPreferredSize() {
			int digits = Math.max(2, String.valueOf(lines()).length());
			FontMetrics metrics = ScriptText.this.getFontMetrics(ScriptText.this.getFont());
			return new Dimension(digits * metrics.charWidth('0') + UIScale.scale(24), ScriptText.this.getHeight());
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = (Graphics2D) g0.create();
			smooth(g);
			g.setColor(getBackground());
			g.fillRect(0, 0, getWidth(), getHeight());
			CanvasPalette palette = CanvasPalette.current();
			Font font = ScriptText.this.getFont();
			FontMetrics metrics = g.getFontMetrics(font);
			Rectangle clip = g.getClipBounds();
			Element lines = ScriptText.this.getDocument().getDefaultRootElement();
			int first = lines.getElementIndex(viewToModel(new java.awt.Point(0, clip.y)));
			try {
				for (int i = first; i < lines.getElementCount(); i++) {
					Rectangle place = modelToView(lines.getElement(i).getStartOffset());
					if (place == null || place.y > clip.y + clip.height) {
						break;
					}
					boolean wrong = marked.contains(i + 1);
					g.setFont(wrong ? font.deriveFont(Font.BOLD) : font);
					g.setColor(wrong ? palette.warning() : palette.mutedText());
					String number = String.valueOf(i + 1);
					g.drawString(number, getWidth() - UIScale.scale(12) - metrics.stringWidth(number), place.y + metrics.getAscent());
				}
			} catch (BadLocationException e) {
				throw new IllegalStateException(e); // the lines were read just now
			}
			g.dispose();
		}
	}
}
