package unbbayes.prs.bn.numeric;

/** The comparisons of the language. */
public enum Comparison {
	LESS("<"), AT_MOST("<="), MORE(">"), AT_LEAST(">="), EQUAL("="), NOT_EQUAL("!=");

	private final String text;

	Comparison(String text) {
		this.text = text;
	}

	/** @return whether it is true for these two numbers */
	public boolean test(double left, double right) {
		switch (this) {
		case LESS:
			return left < right;
		case AT_MOST:
			return left <= right;
		case MORE:
			return left > right;
		case AT_LEAST:
			return left >= right;
		case EQUAL:
			return left == right;
		default:
			return left != right;
		}
	}

	/** @return the comparison that says the same with the two sides swapped: a < b is b > a */
	Comparison swapped() {
		switch (this) {
		case LESS:
			return MORE;
		case AT_MOST:
			return AT_LEAST;
		case MORE:
			return LESS;
		case AT_LEAST:
			return AT_MOST;
		default:
			return this;
		}
	}

	/** @return the comparison as it is written */
	@Override
	public String toString() {
		return text;
	}
}
