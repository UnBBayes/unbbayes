package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the comparison report's Markdown (report.md, written by python/mebn-learning's compare.py) into the HTML a
 * Swing JEditorPane shows (#2582). Only what report.md uses: headings, paragraphs, bullet lists, pipe tables,
 * `code` and **bold**. Everything is escaped first, so the report's text can't add markup.
 */
public final class MarkdownHtml {

	private MarkdownHtml() {
	}

	/**
	 * @param markdown the report's text
	 * @return an HTML document
	 */
	public static String toHtml(String markdown) {
		StringBuilder out = new StringBuilder("<html><body>");
		String[] lines = markdown.replace("\r\n", "\n").split("\n", -1);
		List<String> paragraph = new ArrayList<String>();
		boolean inList = false;
		int i = 0;
		while (i < lines.length) {
			String line = lines[i];
			String trimmed = line.trim();
			if (trimmed.startsWith("|")) {
				flushParagraph(out, paragraph);
				inList = closeList(out, inList);
				List<String> rows = new ArrayList<String>();
				while (i < lines.length && lines[i].trim().startsWith("|")) {
					rows.add(lines[i].trim());
					i++;
				}
				table(out, rows);
				continue;
			}
			if (trimmed.isEmpty()) {
				flushParagraph(out, paragraph);
				inList = closeList(out, inList);
			} else if (trimmed.startsWith("#")) {
				flushParagraph(out, paragraph);
				inList = closeList(out, inList);
				int level = 0;
				while (level < trimmed.length() && trimmed.charAt(level) == '#') {
					level++;
				}
				level = Math.min(level, 6);
				out.append("<h").append(level).append('>').append(inline(trimmed.substring(level).trim()))
						.append("</h").append(level).append('>');
			} else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
				flushParagraph(out, paragraph);
				if (!inList) {
					out.append("<ul>");
					inList = true;
				}
				out.append("<li>").append(inline(trimmed.substring(2).trim())).append("</li>");
			} else {
				inList = closeList(out, inList);
				paragraph.add(trimmed);
			}
			i++;
		}
		flushParagraph(out, paragraph);
		closeList(out, inList);
		return out.append("</body></html>").toString();
	}

	private static void flushParagraph(StringBuilder out, List<String> paragraph) {
		if (paragraph.isEmpty()) {
			return;
		}
		StringBuilder text = new StringBuilder();
		for (String s : paragraph) {
			if (text.length() > 0) {
				text.append(' ');
			}
			text.append(s);
		}
		out.append("<p>").append(inline(text.toString())).append("</p>");
		paragraph.clear();
	}

	private static boolean closeList(StringBuilder out, boolean inList) {
		if (inList) {
			out.append("</ul>");
		}
		return false;
	}

	private static void table(StringBuilder out, List<String> rows) {
		out.append("<table border=\"1\" cellspacing=\"0\" cellpadding=\"3\">");
		boolean header = rows.size() > 1 && isSeparator(rows.get(1));
		for (int r = 0; r < rows.size(); r++) {
			if (header && r == 1) {
				continue;
			}
			String tag = header && r == 0 ? "th" : "td";
			out.append("<tr>");
			for (String cell : cells(rows.get(r))) {
				out.append('<').append(tag).append('>').append(inline(cell)).append("</").append(tag).append('>');
			}
			out.append("</tr>");
		}
		out.append("</table>");
	}

	private static boolean isSeparator(String row) {
		for (String cell : cells(row)) {
			if (!cell.matches(":?-+:?")) {
				return false;
			}
		}
		return true;
	}

	private static List<String> cells(String row) {
		String s = row;
		if (s.startsWith("|")) {
			s = s.substring(1);
		}
		if (s.endsWith("|")) {
			s = s.substring(0, s.length() - 1);
		}
		List<String> cells = new ArrayList<String>();
		for (String cell : s.split("\\|", -1)) {
			cells.add(cell.trim());
		}
		return cells;
	}

	/** Escapes, then marks `code` and **bold**. */
	static String inline(String text) {
		String s = escape(text);
		s = s.replaceAll("`([^`]+)`", "<code>$1</code>");
		s = s.replaceAll("\\*\\*([^*]+)\\*\\*", "<b>$1</b>");
		return s;
	}

	static String escape(String text) {
		StringBuilder b = new StringBuilder(text.length());
		for (char c : text.toCharArray()) {
			switch (c) {
			case '&':
				b.append("&amp;");
				break;
			case '<':
				b.append("&lt;");
				break;
			case '>':
				b.append("&gt;");
				break;
			case '"':
				b.append("&quot;");
				break;
			default:
				b.append(c);
			}
		}
		return b.toString();
	}
}
