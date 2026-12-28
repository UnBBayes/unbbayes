package unbbayes.gui.mebn.cpt;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JFrame;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import javax.swing.text.StyledDocument;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdRename;

/**
 * The windows, or the text, in which tables are being edited, while a resident node or a variable gets another name (#3253, #3472). Without this, a window that is open
 * would write the old name back when the user saves it. Made before it gets its name; {@link #apply()} comes after.
 */
public final class OpenTables {

	private final List<Runnable> edits = new ArrayList<Runnable>();
	private final List<ResidentNode> left = new ArrayList<ResidentNode>();

	/**
	 * @param windows the open windows, by the node whose table they have
	 * @param renamed the resident node or variable, which still has its old name
	 * @param newName the name it is about to get
	 */
	public OpenTables(Map<ResidentNode, JFrame> windows, Node renamed, String newName) {
		for (Map.Entry<ResidentNode, JFrame> window : windows.entrySet()) {
			JTextComponent text = textIn(window.getValue().getContentPane());
			if (text != null) { // else a plug-in's window, without a text
				add(text, window.getKey(), renamed, newName);
			}
		}
	}

	/**
	 * For an editor that shows one table in its own window (#2883).
	 *
	 * @param text    what the user types in
	 * @param node    the node whose table it is
	 * @param renamed the resident node or variable, which still has its old name
	 * @param newName the name it is about to get
	 */
	public OpenTables(JTextComponent text, ResidentNode node, Node renamed, String newName) {
		add(text, node, renamed, newName);
	}

	private void add(JTextComponent text, ResidentNode node, Node renamed, String newName) {
		List<Integer> places = LpdRename.places(textOf(text), node, renamed, newName);
		if (places == null) {
			left.add(node);
		} else if (!places.isEmpty()) {
			int length = LpdRename.inTables(renamed.getName()).length();
			String name = LpdRename.inTables(newName);
			edits.add(() -> replace(text.getDocument(), places, length, name));
		}
	}

	/** Puts the new name in the windows. The rest of what the user typed stays. */
	public void apply() {
		edits.forEach(Runnable::run);
	}

	/** @return the nodes whose windows keep the old name, because it can't be changed there */
	public List<ResidentNode> getLeft() {
		return left;
	}

	private static void replace(Document document, List<Integer> places, int length, String name) {
		try {
			for (int i = places.size() - 1; i >= 0; i--) {
				int at = places.get(i);
				AttributeSet color = document instanceof StyledDocument
						? ((StyledDocument) document).getCharacterElement(at).getAttributes().copyAttributes() : null;
				document.insertString(at + length, name, color); // first in, then out, so that the caret stays near
				document.remove(at, length);
			}
		} catch (BadLocationException e) {
			throw new IllegalStateException(e); // the places are in this document
		}
	}

	/** @return the text that the user types in; the editor has two kinds of table window, and a plug-in can bring its own. May be null */
	public static JTextComponent textIn(Container parent) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JTextComponent && ((JTextComponent) child).isEditable()) {
				return (JTextComponent) child;
			}
			JTextComponent inside = child instanceof Container ? textIn((Container) child) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	/** From the document: a styled text's own method writes the line ends of the operating system. */
	public static String textOf(JTextComponent text) {
		try {
			return text.getDocument().getText(0, text.getDocument().getLength());
		} catch (BadLocationException e) {
			throw new IllegalStateException(e); // the whole document is always there
		}
	}
}
