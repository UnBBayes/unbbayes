package unbbayes.prs.bn.numeric;

/** How a distribution uses each parent it names. A comparison with a constant is exact if the constant is an edge of the parent. */
interface ParentUses {

	/** The parent is compared with a constant: {@code X < 3.5}, or {@code 3.5 > X}, which is told as {@code X < 3.5}. */
	void threshold(ParentReference parent, Comparison comparison, double constant);

	/** The parent's value is used in any other way: in a formula, a link, or a comparison with another parent. */
	void value(ParentReference parent);

	/** @return the parent's value if it was observed, which makes {@code X < Y} a comparison with a constant; otherwise null */
	default Double observed(ParentReference parent) {
		return null;
	}

	/** The parent is compared with one of its states. */
	void state(ParentReference parent, String state);
}
