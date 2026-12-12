package unbbayes.learning.search;

/**
 * One arc change of a local structure search (issue #829): add, delete or reverse the arc
 * {@code from -> to}. Moves are values: two moves are equal when their type and ends are, which is
 * how {@link TabuSearch} recognizes a tabu move.
 */
public final class Move {

	/** What a move does to the arc {@code from -> to}. */
	public enum Type {
		/** Add {@code from -> to}. */
		ADD,
		/** Delete {@code from -> to}. */
		DELETE,
		/** Replace {@code from -> to} with {@code to -> from}. */
		REVERSE
	}

	private final Type type;
	private final int from;
	private final int to;

	/**
	 * @param type what the move does.
	 * @param from the arc's tail (the parent before the move).
	 * @param to the arc's head (the child before the move).
	 */
	public Move(Type type, int from, int to) {
		if (type == null || from == to) {
			throw new IllegalArgumentException("not a move: " + type + " " + from + " -> " + to);
		}
		this.type = type;
		this.from = from;
		this.to = to;
	}

	/** @return what the move does. */
	public Type getType() {
		return type;
	}

	/** @return the arc's tail before the move. */
	public int getFrom() {
		return from;
	}

	/** @return the arc's head before the move. */
	public int getTo() {
		return to;
	}

	/** @return the move that undoes this one. */
	public Move inverse() {
		switch (type) {
		case ADD:
			return new Move(Type.DELETE, from, to);
		case DELETE:
			return new Move(Type.ADD, from, to);
		default:
			return new Move(Type.REVERSE, to, from);
		}
	}

	/**
	 * Applies the move.
	 *
	 * @param dag the structure to change.
	 */
	public void applyTo(Dag dag) {
		switch (type) {
		case ADD:
			dag.addArc(from, to);
			break;
		case DELETE:
			dag.removeArc(from, to);
			break;
		default:
			dag.removeArc(from, to);
			dag.addArc(to, from);
		}
	}

	@Override
	public boolean equals(Object other) {
		if (!(other instanceof Move)) {
			return false;
		}
		Move move = (Move) other;
		return type == move.type && from == move.from && to == move.to;
	}

	@Override
	public int hashCode() {
		return (type.ordinal() * 31 + from) * 31 + to;
	}

	@Override
	public String toString() {
		return type + " " + from + " -> " + to;
	}
}
