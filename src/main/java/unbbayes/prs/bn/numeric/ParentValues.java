package unbbayes.prs.bn.numeric;

/** The values of the parents, for one row of a table or one question. */
public interface ParentValues {

	/** @return the value of a numeric parent */
	double number(ParentReference parent);

	/** @return the state of a discrete parent */
	String state(ParentReference parent);
}
