package unbbayes.prs.mebn.ontology.protege;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * Takes OntoGraf's views out of the view layouts that Protégé saved for the user (#4771).
 * The plug-in no longer ships OntoGraf (it can't draw on today's Java), and Protégé shows a
 * "Couldn't load view plugin" panel for every view that a layout names and no plug-in offers.
 */
final class SavedViewLayouts {

	/** How the ids of OntoGraf's views start */
	private static final String ONTOGRAF = "org.protege.ontograf.";

	private SavedViewLayouts() {
	}

	/**
	 * Takes OntoGraf's views out of one layout. A group of views ("CNode") that had nothing else goes too, with its share
	 * of the space ("splits") in the node that held it; a node left with one child is replaced by that child. All other
	 * views stay.
	 * @param layout : a layout as Protégé saved it
	 * @return the same text if it has no OntoGraf view (or can't be read as XML), the layout without it, or null if
	 * OntoGraf was all it had
	 */
	static String withoutOntoGraf(String layout) {
		if (!layout.contains(ONTOGRAF)) {
			return layout;
		}
		try {
			Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
					.parse(new InputSource(new StringReader(layout)));
			Element root = document.getDocumentElement();
			NodeList properties = document.getElementsByTagName("Property");
			List<Element> views = new ArrayList<Element>();
			for (int i = 0; i < properties.getLength(); i++) {
				Element property = (Element) properties.item(i);
				if (property.getAttribute("value").startsWith(ONTOGRAF)) {
					views.add((Element) property.getParentNode());
				}
			}
			for (Element view : views) {
				Element group = (Element) view.getParentNode();
				group.removeChild(view);
				if (children(group).isEmpty()) {
					remove(group);
				}
			}
			if (children(root).isEmpty()) {
				return null;
			}
			StringWriter text = new StringWriter();
			TransformerFactory.newInstance().newTransformer().transform(new DOMSource(document), new StreamResult(text));
			return text.toString();
		} catch (ParserConfigurationException | SAXException | IOException | TransformerException e) {
			e.printStackTrace();
			return layout;
		}
	}

	/** Removes an emptied node and fixes the node that held it. */
	private static void remove(Element node) {
		Element parent = (Element) node.getParentNode();
		int index = children(parent).indexOf(node);
		parent.removeChild(node);
		if (!parent.hasAttribute("splits")) {
			return; // the root, "layout"
		}
		List<Element> left = children(parent);
		if (left.isEmpty()) {
			remove(parent);
		} else if (left.size() == 1) {
			// its share in the node above stays where it is
			parent.getParentNode().replaceChild(left.get(0), parent);
		} else {
			List<String> splits = new ArrayList<String>(Arrays.asList(parent.getAttribute("splits").trim().split("\\s+")));
			if (index < splits.size()) {
				splits.remove(index);
			}
			double total = 0;
			for (String split : splits) {
				total += Double.parseDouble(split);
			}
			StringBuilder scaled = new StringBuilder();
			for (String split : splits) {
				scaled.append(scaled.length() == 0 ? "" : " ").append(Double.parseDouble(split) / total);
			}
			parent.setAttribute("splits", scaled.toString());
		}
	}

	/** @return the elements directly inside this one, without the text between them */
	private static List<Element> children(Element element) {
		List<Element> elements = new ArrayList<Element>();
		for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
			if (child instanceof Element) {
				elements.add((Element) child);
			}
		}
		return elements;
	}

	/**
	 * Rewrites (or removes) the saved layouts that name an OntoGraf view. The other ones are not touched.
	 * @param layouts : the preferences node where Protégé keeps one layout per key
	 * @throws BackingStoreException if the preferences can't be read
	 */
	static void removeOntoGraf(Preferences layouts) throws BackingStoreException {
		for (String key : layouts.keys()) {
			String saved = layouts.get(key, "");
			String cleaned = withoutOntoGraf(saved);
			if (cleaned == null) {
				layouts.remove(key);
			} else if (!cleaned.equals(saved)) {
				layouts.put(key, cleaned);
			}
		}
	}

	/** Cleans the layouts of the current user. A failure is only logged: it must not stop Protégé from starting. */
	static void removeOntoGrafFromUserLayouts() {
		try {
			// the node that Protégé 4.1 (JavaBackedPreferencesImpl) uses for "ViewLayoutPreferences"
			removeOntoGraf(Preferences.userRoot().node("PROTEGE_PREFERENCES").node("application_preferences").node("ViewLayoutPreferences"));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
}
