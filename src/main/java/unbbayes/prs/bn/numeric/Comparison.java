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

	/** @return the comparison as it is written */
	@Override
	public String toString() {
		return text;
	}
}
