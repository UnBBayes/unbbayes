package unbbayes.io;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import unbbayes.util.Debug;

/**
 * Notes in an XMLBIF file that its format has no place for. Each one is a comment in front of the header, which starts with the
 * note's name: versions up to 4.52.0 refuse a file with an attribute or an element they don't know, and skip a comment.
 */
final class XmlNotes {

	private static final Pattern ESCAPE = Pattern.compile("&#(\\d{1,5});");

	private XmlNotes() {
	}

	/** @return the XML with the note; the same XML if the note is null */
	static String with(String xml, String name, String note) {
		if (note == null) {
			return xml;
		}
		StringBuilder comment = new StringBuilder("\n  <!-- " + name + " ");
		for (int i = 0; i < note.length(); i++) {
			char c = note.charAt(i);
			// a comment can't have two hyphens in a row, and & starts these escapes
			boolean secondHyphen = c == '-' && i > 0 && note.charAt(i - 1) == '-';
			comment.append(c < ' ' || c > '~' || c == '&' || secondHyphen ? "&#" + (int) c + ";" : String.valueOf(c));
		}
		int root = xml.indexOf('>', xml.indexOf("<", xml.indexOf("?>"))) + 1;
		return xml.substring(0, root) + comment + " -->" + xml.substring(root);
	}

	/** @return the last note of this name, or null if there is none */
	static String read(File xml, String name) throws IOException {
		Pattern comment = Pattern.compile("\\s*" + Pattern.quote(name) + " ?(.*?) ?", Pattern.DOTALL);
		XMLInputFactory factory = XMLInputFactory.newInstance();
		// only the start of the file is read: no DTD, no external entities
		factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);
		factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
		String found = null;
		try (InputStream stream = new BufferedInputStream(new FileInputStream(xml))) {
			XMLStreamReader reader = factory.createXMLStreamReader(stream);
			try {
				int started = 0;
				while (reader.hasNext() && started < 2) { // the root, then its first element
					int event = reader.next();
					if (event == XMLStreamConstants.START_ELEMENT) {
						started++;
					} else if (event == XMLStreamConstants.COMMENT) {
						Matcher note = comment.matcher(reader.getText());
						if (note.matches()) {
							found = unescape(note.group(1));
						}
					}
				}
			} finally {
				reader.close();
			}
		} catch (XMLStreamException e) {
			Debug.println(XmlNotes.class, "Could not look for a note in " + xml, e);
		}
		return found;
	}

	private static String unescape(String text) {
		StringBuffer ret = new StringBuffer();
		Matcher escape = ESCAPE.matcher(text);
		while (escape.find()) {
			escape.appendReplacement(ret, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(escape.group(1)))));
		}
		return escape.appendTail(ret).toString();
	}
}
