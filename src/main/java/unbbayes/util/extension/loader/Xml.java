package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.List;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Small helpers over the DOM of a {@code plugin.xml}. */
final class Xml {

	private Xml() {
	}

	/** @return the child elements with this name, in the file's order */
	static List<Element> children(Element parent, String name) {
		List<Element> found = new ArrayList<Element>();
		if (parent != null) {
			for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
				if (node instanceof Element && name.equals(node.getNodeName())) {
					found.add((Element) node);
				}
			}
		}
		return found;
	}

	/** @return the first child element with this name, or null */
	static Element child(Element parent, String name) {
		List<Element> found = children(parent, name);
		return found.isEmpty() ? null : found.get(0);
	}

	/** @return the attribute, or the DTD's default for it, or null if it has neither */
	static String attribute(Element element, String name) {
		return element.hasAttribute(name) ? element.getAttribute(name) : null;
	}

	/** @return whether the text is null or has only white space */
	static boolean isBlank(String text) {
		return text == null || text.trim().isEmpty();
	}
}
