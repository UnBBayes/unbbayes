package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

/** Writes a page of results to one file, as a web page or as Markdown (#3021, #3024). Its texts can have the bold parts of {@link PageWords}. */
final class PageExport {

	/** How a kind of file writes a heading, a paragraph and a table. */
	interface Format {
		void heading(int level, String text);

		void paragraph(String text);

		void table(List<String> head, List<List<String>> rows);
	}

	/** What is written: the same for every kind of file. */
	interface Content {
		String title();

		void write(Format out);
	}

	private PageExport() {
	}

	/** @return whether the file's name says that it is Markdown; any other one gets a web page */
	static boolean isMarkdown(File file) {
		String name = file.getName().toLowerCase(Locale.ROOT);
		return name.endsWith(".md") || name.endsWith(".markdown");
	}

	static void write(Content content, Locale locale, File file) throws IOException {
		String text = isMarkdown(file) ? markdown(content) : html(content, locale);
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	static String markdown(Content content) {
		final StringBuilder out = new StringBuilder();
		content.write(new Format() {
			public void heading(int level, String text) {
				out.append(level == 1 ? "# " : "## ").append(PageWords.markdown(text)).append("\n\n");
			}

			public void paragraph(String text) {
				out.append(PageWords.markdown(text)).append("\n\n");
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
					out.append(' ').append(PageWords.markdown(cell)).append(" |");
				}
				out.append('\n');
			}
		});
		return out.toString().trim() + "\n";
	}

	static String html(Content content, Locale locale) {
		final StringBuilder out = new StringBuilder("<!DOCTYPE html>\n<html lang=\"" + locale.getLanguage() + "\">\n<head>\n<meta charset=\"utf-8\">\n<title>"
				+ PageWords.html(PageWords.plain(content.title())) + "</title>\n<style>\nbody { font: 16px/1.5 sans-serif; max-width: 60em; margin: 2em auto; padding: 0 1em; }\n"
				+ "table { border-collapse: collapse; }\nth, td { border: 1px solid #999; padding: .3em .7em; text-align: left; }\n</style>\n</head>\n<body>\n");
		content.write(new Format() {
			public void heading(int level, String text) {
				out.append("<h").append(level).append('>').append(PageWords.html(text)).append("</h").append(level).append(">\n");
			}

			public void paragraph(String text) {
				out.append("<p>").append(PageWords.html(text)).append("</p>\n");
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
					out.append('<').append(tag).append('>').append(PageWords.html(cell)).append("</").append(tag).append('>');
				}
				out.append("</tr>\n");
			}
		});
		return out.append("</body>\n</html>\n").toString();
	}
}
