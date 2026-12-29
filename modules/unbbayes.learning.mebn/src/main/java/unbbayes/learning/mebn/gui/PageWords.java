package unbbayes.learning.mebn.gui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

/**
 * What the pages with sentences share ({@link QualityWords}, {@link AskWords}): their texts, and how names, numbers and groups of numbers are written in
 * the user's language.
 * <p>
 * Text can have parts in bold, between {@link #BOLD} and {@link #PLAIN}: {@link #html}, {@link #markdown} and {@link #plain} turn it into what is shown.
 */
abstract class PageWords {

	/** Marks in a text. Control characters, so that no name in the user's tables can be taken for one. */
	static final char BOLD = '\u0002', PLAIN = '\u0003';

	/** How many names a list has are named before <i>and 9 more</i>. */
	static final int NAMED = 6;
	/** A limit with so many digits at most is written in full. */
	private static final int FULL_DIGITS = 12;

	final ResourceBundle words;
	final Locale locale;
	private final String prefix;
	/** The columns whose names are in more than one table: these are shown with the table. */
	private final Set<String> ambiguous = new HashSet<String>();

	/** @param prefix what the keys of the page's texts begin with */
	PageWords(ResourceBundle words, Locale locale, String prefix) {
		this.words = words;
		this.locale = locale;
		this.prefix = prefix;
	}

	// ---- names

	/** @param columns every column that the page can name, each once, as {@code Table.Column} */
	final void tellApart(Collection<String> columns) {
		Set<String> seen = new HashSet<String>();
		for (String c : columns) {
			if (!seen.add(alone(c))) {
				ambiguous.add(alone(c));
			}
		}
	}

	/** @return the column's name as the page shows it: with its table only when another table has a column of that name */
	final String name(String column) {
		return ambiguous.contains(alone(column)) ? column : alone(column);
	}

	private static String alone(String column) {
		return column.substring(column.indexOf('.') + 1);
	}

	/** @return for example <i>A, B and C</i> */
	final String names(Collection<String> names) {
		List<String> all = new ArrayList<String>(names);
		int last = all.size() - 1;
		return last < 1 ? String.join("", all) : shared("and", String.join(", ", all.subList(0, last)), all.get(last));
	}

	/** @return the names, or the first {@link #NAMED} and how many more there are */
	final String some(Collection<String> names, boolean all) {
		List<String> first = new ArrayList<String>(names);
		return all || first.size() <= NAMED ? names(first) : shared("andMore", String.join(", ", first.subList(0, NAMED)), number(first.size() - NAMED));
	}

	// ---- numbers

	/** @return what the groups of numbers are called that these limits make, from the lowest one */
	final List<String> groupNames(List<Double> limits, boolean years) {
		List<String> edges = edges(limits, years);
		List<String> said = new ArrayList<String>();
		for (int i = 0; i <= edges.size(); i++) {
			said.add(edges.isEmpty() ? shared("anyNumber") : i == 0 ? shared("upTo", edges.get(0)) : i == edges.size() ? shared("over", edges.get(i - 1))
					: shared("between", edges.get(i - 1), edges.get(i)));
		}
		return said;
	}

	/** @return the same groups in a few signs, for the head of a narrow table: <i>≤71.6</i> is above the limit before it */
	final List<String> shortGroups(List<Double> limits, boolean years) {
		List<String> edges = edges(limits, years, 4), said = new ArrayList<String>();
		for (String edge : edges) {
			said.add("≤" + edge);
		}
		said.add(edges.isEmpty() ? shared("anyNumber") : ">" + edges.get(edges.size() - 1));
		return said;
	}

	private List<String> edges(List<Double> limits, boolean years) {
		return edges(limits, years, digits(limits));
	}

	/** @return how many digits the limits need, as in owndata.py: six, or more when a rounded one has more, but not for a long quantile */
	static int digits(List<Double> limits) {
		int most = 6;
		for (Double x : limits) {
			int own = x == null ? 0 : new BigDecimal(x.toString()).stripTrailingZeros().precision();
			most = own > most && own <= FULL_DIGITS ? own : most;
		}
		return most;
	}

	/** The limits with this many digits, or as many as it takes to tell two of them apart (owndata.py's {@code group_names}). */
	private List<String> edges(List<Double> limits, boolean years, int least) {
		List<String> edges = new ArrayList<String>();
		for (int digits = least; digits < 18; digits++) {
			edges.clear();
			for (Double x : limits) {
				edges.add(x == null ? shared("infinity") : limit(x, years, digits));
			}
			if (new HashSet<String>(edges).size() == edges.size()) {
				break;
			}
		}
		return edges;
	}

	private String limit(double x, boolean year, int digits) {
		BigDecimal exact = new BigDecimal(x);
		boolean whole = x == Math.rint(x);
		if (x != 0 && (Math.abs(x) < 1e-6 || Math.abs(x) >= 1e15)) {
			return exact.round(new MathContext(digits, RoundingMode.HALF_EVEN)).stripTrailingZeros().toString().replace('.', separator());
		}
		int room = Math.max(digits, exact.precision() - exact.scale());
		NumberFormat f = NumberFormat.getNumberInstance(locale);
		f.setGroupingUsed(!year);
		f.setMaximumFractionDigits(30);
		return f.format(whole ? exact : exact.round(new MathContext(room, RoundingMode.HALF_EVEN)));
	}

	/** @return a number of the user's tables with all its digits, in this language; a year has no separator of thousands */
	static String exact(double x, boolean year, Locale locale) {
		BigDecimal all = new BigDecimal(Double.toString(x)).stripTrailingZeros();
		if (all.scale() > 20 || all.precision() - all.scale() > 15) {
			return all.toString().replace('.', new DecimalFormatSymbols(locale).getDecimalSeparator());
		}
		NumberFormat f = NumberFormat.getNumberInstance(locale);
		f.setGroupingUsed(!year);
		f.setMaximumFractionDigits(Math.max(0, all.scale()));
		return f.format(all);
	}

	private char separator() {
		return new DecimalFormatSymbols(locale).getDecimalSeparator();
	}

	final String count(String key, long n) {
		return n == 1 ? say(key + ".one") : say(key, number(n));
	}

	static String one(String key, int n) {
		return n == 1 ? key + ".one" : key;
	}

	final String number(long n) {
		return NumberFormat.getIntegerInstance(locale).format(n);
	}

	/** Rounded as Python rounds, from the exact value, so that the page has the numbers of report.md. No minus before a zero; else a real minus sign. */
	final String decimal(double x, int digits, boolean strip) {
		BigDecimal rounded = new BigDecimal(x).setScale(digits, RoundingMode.HALF_EVEN);
		NumberFormat f = NumberFormat.getNumberInstance(locale);
		f.setMinimumFractionDigits(strip ? 0 : digits);
		f.setMaximumFractionDigits(digits);
		return (rounded.signum() < 0 ? "−" : "") + f.format(rounded.abs());
	}

	/** @return a share of a check (#3024) as a percentage. A small one isn't shown as none */
	final String percent(double share, int digits) {
		String said = decimal(share * 100, digits, false), least = decimal(Math.pow(10, -digits), digits, false);
		return share > 0 && said.equals(decimal(0, digits, false)) ? format(words, locale, "compare.under", least) : format(words, locale, "compare.percent", said);
	}

	// ---- texts

	static String join(String... sentences) {
		StringBuilder all = new StringBuilder();
		for (String s : sentences) {
			all.append(all.length() == 0 || s.isEmpty() ? "" : " ").append(s);
		}
		return all.toString();
	}

	final String say(String key, Object... values) {
		return format(words, locale, prefix + key, values);
	}

	/** Texts that are the same on every page. */
	final String shared(String key, Object... values) {
		return format(words, locale, "quality." + key, values);
	}

	static String format(ResourceBundle words, Locale locale, String key, Object... values) {
		String pattern = words.getString(key).replace("<b>", String.valueOf(BOLD)).replace("</b>", String.valueOf(PLAIN));
		return new MessageFormat(pattern, locale).format(values);
	}

	// ---- the text with its bold parts

	static String html(String text) {
		return MarkdownHtml.escape(text).replace(String.valueOf(BOLD), "<b>").replace(String.valueOf(PLAIN), "</b>");
	}

	static String plain(String text) {
		return text.replace(String.valueOf(BOLD), "").replace(String.valueOf(PLAIN), "");
	}

	/** Every sign that Markdown could take for its own gets a backslash. */
	static String markdown(String text) {
		return text.replaceAll("([\\\\`*_\\[\\]<>|#~&])", "\\\\$1").replaceAll("[\\r\\n]+", " ").replace(String.valueOf(BOLD), "**").replace(String.valueOf(PLAIN), "**");
	}
}
