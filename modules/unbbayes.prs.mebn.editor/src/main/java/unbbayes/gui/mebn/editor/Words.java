package unbbayes.gui.mebn.editor;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.actions.CaseLines;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.util.ResourceController;

/** The editor's words in one language. Numbers are written as they are, without separators. */
class Words {

	private final ResourceBundle bundle;

	/** The program's language. */
	Words() {
		this(ResourceController.newInstance().getDefaultLocale());
	}

	/** @param locale a language; tests and pictures choose their own */
	Words(Locale locale) {
		// English is the base bundle, which has no name of its own: asking for "en" gives the system's language where it has one
		this(ResourceController.newInstance().getBundle(unbbayes.gui.mebn.editor.resources.Resources.class.getName(),
				"en".equals(locale.getLanguage()) ? Locale.ROOT : locale, Words.class.getClassLoader()));
	}

	private Words(ResourceBundle bundle) {
		this.bundle = bundle;
	}

	String get(String key) {
		return bundle.getString(key);
	}

	/** @return the words with {0}, {1}... filled in */
	String get(String key, Object... values) {
		Object[] shown = new Object[values.length];
		for (int i = 0; i < values.length; i++) {
			shown[i] = String.valueOf(values[i]);
		}
		// an apostrophe is a quote to MessageFormat
		return new MessageFormat(get(key).replace("'", "''")).format(shown);
	}

	/** @return a percentage as "12.5%", with the language's decimal sign */
	String percent(double percent) {
		return new DecimalFormat("0.######", DecimalFormatSymbols.getInstance(bundle.getLocale())).format(percent) + "%";
	}

	Locale getLocale() {
		return bundle.getLocale();
	}

	/** @return a number with all its digits, as "28.4" or "28,4"; empty for a limit that isn't there */
	String decimal(double number) {
		return CaseLines.write(number, bundle.getLocale());
	}

	/** @return a whole number as "4,100,625", with the language's sign between the thousands */
	String number(long number) {
		return new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(bundle.getLocale())).format(number);
	}

	/** @return "5 entities", or "4 entities, ordered" */
	String entities(ObjectEntity type) {
		int n = type.getInstanceList().size();
		return (n == 0 ? get("entitiesZero") : count("entities", n)) + (type.isOrdereable() ? ", " + get("orderedShort") : "");
	}

	/** @return "1 MFrag" or "8 MFrags", from the keys <code>key + "One"</code> and <code>key + "Many"</code> */
	String count(String key, int n) {
		return n == 1 ? get(key + "One") : get(key + "Many", n);
	}
}
