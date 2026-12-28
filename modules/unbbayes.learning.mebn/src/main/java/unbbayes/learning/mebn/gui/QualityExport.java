package unbbayes.learning.mebn.gui;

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

	private QualityExport() {
	}

	/** @param source the name of what was learned from */
	static PageExport.Content of(final QualityWords say, final String source) {
		return new PageExport.Content() {
			public String title() {
				return say.headline();
			}

			public void write(PageExport.Format out) {
				QualityExport.write(say, source, out);
			}
		};
	}

	static String markdown(QualityWords say, String source) {
		return PageExport.markdown(of(say, source));
	}

	static String html(QualityWords say, String source, Locale locale) {
		return PageExport.html(of(say, source), locale);
	}

	private static void write(QualityWords say, String source, PageExport.Format out) {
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

	private static void card(PageExport.Format out, Card card) {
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
