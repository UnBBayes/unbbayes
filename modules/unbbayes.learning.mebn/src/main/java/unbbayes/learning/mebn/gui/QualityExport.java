package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import unbbayes.learning.mebn.gui.HeldOutResults.Column;
import unbbayes.learning.mebn.gui.QualityWords.Card;

/**
 * Writes the Quality page to one file, as a web page or as Markdown (#3021). Its sentences and numbers are the page's own; it also has what the page
 * leaves to a click: every untested column, and every value to pick by.
 */
final class QualityExport {

	/** How a kind of file writes a heading, a paragraph and a table. */
	private interface Format {
		void heading(int level, String text);

		void paragraph(String text);

		void table(List<String> head, List<List<String>> rows);
	}

	private QualityExport() {
	}

	/** @return whether the file's name says that it is Markdown; any other one gets a web page */
	static boolean isMarkdown(File file) {
		String name = file.getName().toLowerCase(Locale.ROOT);
		return name.endsWith(".md") || name.endsWith(".markdown");
	}

	/** @param source the name of what was learned from */
	static void write(QualityWords say, String source, Locale locale, File file) throws IOException {
		String text = isMarkdown(file) ? markdown(say, source) : html(say, source, locale);
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	static String markdown(QualityWords say, String source) {
		final StringBuilder out = new StringBuilder();
		write(say, source, new Format() {
			public void heading(int level, String text) {
				out.append(level == 1 ? "# " : "## ").append(QualityWords.markdown(text)).append("\n\n");
			}

			public void paragraph(String text) {
				out.append(QualityWords.markdown(text)).append("\n\n");
			}

			public void table(List<String> head, List<List<String>> rows) {
				line(head);
				out.append('|');
				for (int i = 0; i < head.size(); i++) {
					out.append("---|");
				}
				out.append('\n');
				for (List<String> row : rows) {
					line(row);
				}
				out.append('\n');
			}

			private void line(List<String> cells) {
				out.append('|');
				for (String cell : cells) {
					out.append(' ').append(QualityWords.markdown(cell)).append(" |");
				}
				out.append('\n');
			}
		});
		return out.toString().trim() + "\n";
	}

	static String html(QualityWords say, String source, Locale locale) {
		final StringBuilder out = new StringBuilder("<!DOCTYPE html>\n<html lang=\"" + locale.getLanguage() + "\">\n<head>\n<meta charset=\"utf-8\">\n<title>"
				+ QualityWords.html(QualityWords.plain(say.headline())) + "</title>\n<style>\nbody { font: 16px/1.5 sans-serif; max-width: 60em; margin: 2em auto; padding: 0 1em; }\n"
				+ "table { border-collapse: collapse; }\nth, td { border: 1px solid #999; padding: .3em .7em; text-align: left; }\n</style>\n</head>\n<body>\n");
		write(say, source, new Format() {
			public void heading(int level, String text) {
				out.append("<h").append(level).append('>').append(QualityWords.html(text)).append("</h").append(level).append(">\n");
			}

			public void paragraph(String text) {
				out.append("<p>").append(QualityWords.html(text)).append("</p>\n");
			}

			public void table(List<String> head, List<List<String>> rows) {
				out.append("<table>\n");
				line("th", head);
				for (List<String> row : rows) {
					line("td", row);
				}
				out.append("</table>\n");
			}

			private void line(String tag, List<String> cells) {
				out.append("<tr>");
				for (String cell : cells) {
					out.append('<').append(tag).append('>').append(QualityWords.html(cell)).append("</").append(tag).append('>');
				}
				out.append("</tr>\n");
			}
		});
		return out.append("</body>\n</html>\n").toString();
	}

	private static void write(QualityWords say, String source, Format out) {
		HeldOutResults results = say.results;
		out.heading(1, say.headline());
		out.paragraph(say.say("export.from", source));
		out.paragraph(say.line());
		card(out, say.waiting(true));
		for (Card part : say.strip()) {
			out.paragraph(QualityWords.BOLD + part.title + QualityWords.PLAIN + ": " + part.text.get(0));
		}
		List<Column> columns = new ArrayList<Column>(results.tested());
		columns.addAll(results.untested());
		if (!columns.isEmpty()) {
			List<String> head = new ArrayList<String>(Arrays.asList(say.head("column"), say.head("prediction"), say.gainHead(), say.head("testedOn")));
			boolean random = !results.randomDays.isEmpty();
			if (random) {
				head.add(say.head("random"));
			}
			List<List<String>> rows = new ArrayList<List<String>>();
			for (Column c : columns) {
				List<String> row = new ArrayList<String>(Arrays.asList(say.name(c.name), say.label(c), say.gain(c), say.testedOn(c)));
				if (random) {
					row.add(say.random(c));
				}
				rows.add(row);
			}
			out.table(head, rows);
		}
		card(out, say.message());
		List<List<String>> picks = new ArrayList<List<String>>();
		boolean groups = false;
		for (Column c : say.pickColumns()) {
			groups |= QualityWords.hasGroups(c);
			for (int i = 0; i < c.picks.size(); i++) {
				picks.add(say.pickCells(c, i));
			}
		}
		if (!picks.isEmpty()) {
			out.heading(2, say.say("pick.title"));
			out.table(Arrays.asList(say.head("column"), say.say("pick.value.head"), say.say("pick.rows"), say.say("pick.found"), say.say("pick.random")), picks);
			if (groups) {
				out.paragraph(say.say("pick.limit"));
			}
		}
		for (List<Card> row : say.cards(true)) {
			for (Card card : row) {
				card(out, card);
			}
		}
		if (results.testUses != null && results.testUses == 1 && !say.isUsedAgain() && results.isLater()) {
			out.paragraph(say.status());
		}
		for (String note : say.notes()) {
			out.paragraph(note);
		}
	}

	private static void card(Format out, Card card) {
		if (card == null) {
			return;
		}
		if (card.title != null) {
			out.heading(2, card.title);
		}
		for (String text : card.text) {
			out.paragraph(text);
		}
	}
}
