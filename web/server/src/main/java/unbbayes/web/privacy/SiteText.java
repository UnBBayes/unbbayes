package unbbayes.web.privacy;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;

/**
 * The words of a page of the project's public copy, one HTML page per language: its privacy notice (issue #3830) or its
 * terms of use (#3863). They are read from a folder on the class path:
 * <ul>
 * <li>{@code en.html} and {@code pt.html}: the text, as the HTML inside the page's {@code main}. In the notice
 * both have a section with the id {@code guests}, which the editor links.</li>
 * <li>{@code notice.properties}: {@code applies-from}, the day from which the text applies, as 2030-01-31. Empty while the
 * text is a placeholder. Whoever changes the words changes the date.</li>
 * </ul>
 * In the text, {@value #UNTIL_GRACE_END} stands for how long networks from before accounts open by their link: until the
 * server's own date, which is only set when sign-in goes on, or before that, for how long at least.
 * The text is in the page itself, readable without JavaScript: the deploy script looks for it there.
 */
public final class SiteText {

	/** Which text it is, and its title. */
	public enum Kind {
		PRIVACY("Privacy notice", "Aviso de privacidade"),
		TERMS("Terms of use", "Termos de uso");

		private final String english;
		private final String portuguese;

		Kind(String english, String portuguese) {
			this.english = english;
			this.portuguese = portuguese;
		}

		String title(Language language) {
			return language == Language.EN ? english : portuguese;
		}
	}

	/** The page's languages, the same two as the editor's. */
	public enum Language {
		EN("en", "Applies from ", "d MMMM uuuu", Locale.UK,
				"until ", "until at least 90 days after people can make accounts here,"),
		PT("pt", "Vale a partir de ", "d 'de' MMMM 'de' uuuu", Locale.forLanguageTag("pt-BR"),
				"até ", "até pelo menos 90 dias depois que for possível criar contas aqui,");

		private final String code;
		private final String appliesFrom;
		private final DateTimeFormatter dates;
		private final String until;
		private final String untilUnknown;

		Language(String code, String appliesFrom, String dates, Locale locale, String until, String untilUnknown) {
			this.code = code;
			this.appliesFrom = appliesFrom;
			this.dates = DateTimeFormatter.ofPattern(dates, locale);
			this.until = until;
			this.untilUnknown = untilUnknown;
		}

		public String code() {
			return code;
		}

		/** A day in words. In Portuguese the first of a month is written 1º. */
		private String format(LocalDate day) {
			String words = dates.format(day);
			return this == PT && day.getDayOfMonth() == 1 ? words.replaceFirst("^1 ", "1º ") : words;
		}

		/**
		 * The language to answer in: the one asked for in the address, else the browser's first one, as in the editor.
		 *
		 * @param asked the address's {@code lang}, or null
		 * @param accepted the {@code Accept-Language} header, or null
		 */
		static Language of(String asked, String accepted) {
			for (Language language : values()) {
				if (language.code.equalsIgnoreCase(asked)) {
					return language;
				}
			}
			return accepted != null && accepted.strip().toLowerCase(Locale.ROOT).startsWith(PT.code) ? PT : EN;
		}
	}

	/** Colours of tokens.css, light and dark. The script only repeats the theme chosen in the editor (theme.ts). */
	private static final String PAGE = """
			<!doctype html>
			<html lang="%1$s">
			<head>
			<meta charset="UTF-8">
			<meta name="viewport" content="width=device-width, initial-scale=1.0">
			<link rel="icon" href="/favicon.svg" type="image/svg+xml">
			<title>%2$s · UnBBayes</title>
			<style>
			:root { color-scheme: light; --back: #ffffff; --text: #111827; --muted: #525b6a; --link: #2563eb; --line: #cdd3dc; }
			@media (prefers-color-scheme: dark) { :root:not([data-theme=light]) { color-scheme: dark; --back: #1e2129; --text: #e7e9ee; --muted: #a3abb8; --link: #60a5fa; --line: #343a46; } }
			:root[data-theme=dark] { color-scheme: dark; --back: #1e2129; --text: #e7e9ee; --muted: #a3abb8; --link: #60a5fa; --line: #343a46; }
			body { margin: 0; background: var(--back); color: var(--text); font: 16px/1.6 'Inter Variable', Inter, system-ui, -apple-system, 'Segoe UI', sans-serif; overflow-wrap: break-word; }
			header, main { max-width: 720px; margin: 0 auto; padding: 1rem 1.25rem; }
			header { display: flex; justify-content: space-between; align-items: baseline; gap: 1rem; border-bottom: 1px solid var(--line); }
			a { color: var(--link); }
			header a { padding: 0.25rem 0; }
			h1 { margin: 1rem 0 0.25rem; font-size: 1.75rem; line-height: 1.25; }
			h2 { margin: 2rem 0 0.5rem; font-size: 1.25rem; line-height: 1.3; }
			h3 { margin: 1.5rem 0 0.5rem; font-size: 1rem; }
			:target { scroll-margin-top: 1rem; }
			.applies { margin: 0 0 1.5rem; color: var(--muted); }
			.table { overflow-x: auto; }
			table { border-collapse: collapse; }
			th, td { padding: 0.4rem 0.75rem 0.4rem 0; border-bottom: 1px solid var(--line); text-align: left; vertical-align: top; }
			/* On a phone each row is a block, with the column's title before each cell but the first (#3921). The roles in the text keep it a
			   table for a screen reader, which hears the titles from there and not a second time from here. */
			@media (max-width: 599.98px) {
				table, tbody, tr, td { display: block; }
				thead { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%%); white-space: nowrap; }
				tr { padding: 0.5rem 0; border-bottom: 1px solid var(--line); }
				td { padding: 0.1rem 0; border: 0; overflow-wrap: anywhere; }
				td:first-child:not(:has(strong)) { font-weight: 600; }
				td:not(:first-child)::before { color: var(--muted); content: attr(data-title) ': '; content: attr(data-title) ': ' / ''; }
			}
			</style>
			<script>try { const theme = localStorage.getItem('unbbayes.theme'); if (theme === 'light' || theme === 'dark') document.documentElement.dataset.theme = theme; } catch { /* storage off: the system's theme */ }</script>
			</head>
			<body>
			<header><a href="/">UnBBayes</a><nav>%3$s</nav></header>
			<main>
			<h1>%2$s</h1>
			%4$s%5$s
			</main>
			</body>
			</html>
			""";

	/** Stands in the text for until when networks from before accounts open by their link. */
	static final String UNTIL_GRACE_END = "{{until-grace-end}}";

	private final Kind kind;
	private final Optional<LocalDate> appliesFrom;
	private final String[] pages = new String[Language.values().length];

	/** @param folder the folder on the class path, with neither a leading nor a trailing slash */
	public SiteText(Kind kind, String folder) {
		this(kind, folder, Optional.empty());
	}

	/**
	 * @param folder the folder on the class path, with neither a leading nor a trailing slash
	 * @param graceEnd when networks from before accounts stop opening by their link, if that is set
	 */
	public SiteText(Kind kind, String folder, Optional<Instant> graceEnd) {
		this.kind = kind;
		Properties properties = new Properties();
		try (InputStream in = open(folder + "/notice.properties")) {
			properties.load(in);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		String from = properties.getProperty("applies-from", "").strip();
		this.appliesFrom = from.isEmpty() ? Optional.empty() : Optional.of(LocalDate.parse(from));
		for (Language language : Language.values()) {
			// the day in UTC, as the setting is written; the deploy script sets midnight UTC
			String until = graceEnd.map(end -> language.until + language.format(LocalDate.ofInstant(end, ZoneOffset.UTC)))
					.orElse(language.untilUnknown);
			pages[language.ordinal()] = page(language, read(folder + "/" + language.code + ".html").replace(UNTIL_GRACE_END, until));
		}
	}

	private String page(Language language, String text) {
		Language other = language == Language.EN ? Language.PT : Language.EN;
		String link = "<a href=\"?lang=" + other.code + "\" lang=\"" + other.code + "\" hreflang=\"" + other.code + "\">"
				+ (other == Language.PT ? "Português" : "English") + "</a>";
		String since = appliesFrom.map(day -> "<p class=\"applies\">" + language.appliesFrom + "<time datetime=\"" + day + "\">"
				+ language.format(day) + "</time>.</p>\n").orElse("");
		return PAGE.formatted(language.code, kind.title(language), link, since, text.strip());
	}

	/** True once the approved words are in, with the day from which they apply; false while the text is a placeholder. */
	public boolean isPublished() {
		return appliesFrom.isPresent();
	}

	/** The whole page in one language. */
	public String page(Language language) {
		return pages[language.ordinal()];
	}

	private static String read(String name) {
		try (InputStream in = open(name)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static InputStream open(String name) {
		InputStream in = SiteText.class.getResourceAsStream("/" + name);
		if (in == null) {
			throw new IllegalStateException("the page's file " + name + " is missing");
		}
		return in;
	}
}
