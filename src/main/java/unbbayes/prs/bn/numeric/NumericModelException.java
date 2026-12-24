package unbbayes.prs.bn.numeric;

/** Something in a numeric node's type, edges or distribution that cannot be used, with a message for its author. */
public class NumericModelException extends IllegalArgumentException {

	private static final long serialVersionUID = 1L;

	private final int position;

	public NumericModelException(String message) {
		this(message, -1);
	}

	/** @param position where in the text the problem is, from 0, or -1 if it is in no text */
	public NumericModelException(String message, int position) {
		super(message);
		this.position = position;
	}

	/** @return where in the text the problem is, from 0, or -1 */
	public int getPosition() {
		return position;
	}
}
