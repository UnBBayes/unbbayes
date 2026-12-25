package unbbayes.prs.bn;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.prs.bn.resources.BnResources;
import unbbayes.util.ResourceController;

/**
 * There is no answer for the new probabilities (soft evidence by Jeffrey's rule) that were given, see {@link SoftEvidenceFit}
 * (#3494). The evidence stays entered as it was, so the user can change a number and propagate again.
 */
public class NewProbabilitiesException extends ImpossibleEvidenceException {

	private static final long serialVersionUID = 1L;

	/** With more numbers than this, the message names the first ones and says how many are left. */
	private static final int NAMED = 4;

	/** Why there is no answer. */
	public enum Reason {
		/** No probabilities of the network fit all of the numbers. */
		NO_FIT,
		/** A state was given a probability, but the other evidence makes it impossible. */
		IMPOSSIBLE_STATE,
		/** Numbers that depend on another node can't be combined with those of a second node. */
		DEPENDS_ON_OTHER
	}

	/** One of the numbers that were given. */
	public static final class Number implements java.io.Serializable {
		private static final long serialVersionUID = 1L;
		private final String node;
		private final String state;
		private final double probability;

		Number(String node, String state, double probability) {
			this.node = node;
			this.state = state;
			this.probability = probability;
		}

		/** @return the node's name */
		public String getNode() {
			return node;
		}

		/** @return the state's name */
		public String getState() {
			return state;
		}

		/** @return what was given, from 0 to 1 */
		public double getProbability() {
			return probability;
		}

		private String percent(Locale locale) {
			NumberFormat format = NumberFormat.getInstance(locale);
			format.setMaximumFractionDigits(probability < 0.01 || probability > 0.99 ? 5 : 2);
			return format.format(probability * 100) + "%";
		}
	}

	private final Reason reason;
	private final List<Number> numbers;
	private final boolean withOtherEvidence;
	/** For {@link Reason#DEPENDS_ON_OTHER}: the node whose numbers depend on others, those others, and the nodes it can't go with. */
	private final String node;
	private final List<String> dependsOn;
	private final List<String> others;

	private NewProbabilitiesException(Reason reason, List<Number> numbers, boolean withOtherEvidence, String node,
			List<String> dependsOn, List<String> others) {
		super(null, false);
		this.reason = reason;
		this.numbers = new ArrayList<Number>(numbers);
		this.withOtherEvidence = withOtherEvidence;
		this.node = node;
		this.dependsOn = new ArrayList<String>(dependsOn);
		this.others = new ArrayList<String>(others);
	}

	static NewProbabilitiesException noFit(List<Number> numbers, boolean withOtherEvidence) {
		return new NewProbabilitiesException(Reason.NO_FIT, numbers, withOtherEvidence, null, Collections.<String>emptyList(),
				Collections.<String>emptyList());
	}

	static NewProbabilitiesException impossibleState(Number number) {
		return new NewProbabilitiesException(Reason.IMPOSSIBLE_STATE, Collections.singletonList(number), true, null,
				Collections.<String>emptyList(), Collections.<String>emptyList());
	}

	static NewProbabilitiesException dependsOnOther(String node, List<String> dependsOn, List<String> others) {
		return new NewProbabilitiesException(Reason.DEPENDS_ON_OTHER, Collections.<Number>emptyList(), false, node, dependsOn, others);
	}

	/** @return why there is no answer */
	public Reason getReason() {
		return reason;
	}

	/** @return the numbers that don't fit together, one for each node; empty for {@link Reason#DEPENDS_ON_OTHER} */
	public List<Number> getNumbers() {
		return Collections.unmodifiableList(numbers);
	}

	/** The whole message in the user's language: what is wrong, and what to do. */
	@Override
	public String getMessage() {
		ResourceBundle words = ResourceController.newInstance().getBundle(BnResources.class.getName());
		return what(words) + " " + whatToDo(words);
	}

	/** @param words {@link BnResources} in a language @return the first sentence of the message: what is wrong */
	public String what(ResourceBundle words) {
		switch (reason) {
		case NO_FIT:
			return format(words, withOtherEvidence ? "noFitWithOthers" : "noFit", list(words));
		case IMPOSSIBLE_STATE:
			Number number = numbers.get(0);
			return format(words, "impossibleNewProbability", number.node, number.state, number.percent(locale(words)));
		default:
			return format(words, others.size() == 1 ? "dependsAndOther" : "dependsAndOthers", node, and(words, dependsOn),
					and(words, others));
		}
	}

	/** @param words {@link BnResources} in a language @return the rest of the message: what the user can do */
	public String whatToDo(ResourceBundle words) {
		switch (reason) {
		case NO_FIT:
			return words.getString(withOtherEvidence ? "noFitWithOthersHint" : "noFitHint");
		case IMPOSSIBLE_STATE:
			return words.getString("impossibleNewProbabilityHint");
		default:
			return format(words, others.size() == 1 ? "dependsAndOtherHint" : "dependsAndOthersHint", node, and(words, dependsOn),
					and(words, others));
		}
	}

	/** A = yes 60%, B = yes 30% and 2 more */
	private String list(ResourceBundle words) {
		StringBuilder list = new StringBuilder();
		for (int i = 0; i < Math.min(NAMED, numbers.size()); i++) {
			Number number = numbers.get(i);
			list.append(i == 0 ? "" : ", ").append(number.node).append(" = ").append(number.state).append(' ')
					.append(number.percent(locale(words)));
		}
		if (numbers.size() > NAMED) {
			list.append(' ').append(format(words, "andMore", String.valueOf(numbers.size() - NAMED)));
		}
		return list.toString();
	}

	/** A, B and C */
	private static String and(ResourceBundle words, List<String> names) {
		int last = names.size() - 1;
		return last == 0 ? names.get(0) : String.join(", ", names.subList(0, last)) + " " + words.getString("and") + " " + names.get(last);
	}

	/** Names can hold any character, so this puts them in as they are; MessageFormat would read quotes and braces. */
	private static String format(ResourceBundle words, String key, String... values) {
		String[] parts = words.getString(key).split("(?=\\{\\d\\})|(?<=\\{\\d\\})");
		StringBuilder text = new StringBuilder();
		for (String part : parts) {
			text.append(part.matches("\\{\\d\\}") ? values[part.charAt(1) - '0'] : part);
		}
		return text.toString();
	}

	/** The numbers are written in the language of the words, whatever the program's locale is. */
	private static Locale locale(ResourceBundle words) {
		Locale locale = words.getLocale(); // null or empty for the English words, which are the default ones
		return locale == null || locale.getLanguage().isEmpty() ? Locale.ENGLISH : locale;
	}
}
