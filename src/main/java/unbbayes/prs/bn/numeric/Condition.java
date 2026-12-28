package unbbayes.prs.bn.numeric;

import java.util.function.Consumer;

/** A condition over the parents, as a tree. Immutable; its text reads back as the same tree. */
public abstract class Condition {

	private static final int OR = 1;
	private static final int AND = 2;
	private static final int NOT = 3;

	private Condition() {
	}

	/** @return whether the condition holds for these parents */
	public abstract boolean test(ParentValues parents);

	abstract int binding();

	abstract void eachParent(Consumer<ParentReference> action);

	/** Tells how the condition uses each parent. */
	abstract void eachUse(ParentUses uses);

	/** @return the same condition with the new names of a parent and its states */
	abstract Condition renamed(Renaming renaming);

	private static String part(Condition part, int needed) {
		return part.binding() >= needed ? part.toString() : "(" + part + ")";
	}

	@Override
	public final boolean equals(Object other) {
		return other instanceof Condition && toString().equals(other.toString());
	}

	@Override
	public final int hashCode() {
		return toString().hashCode();
	}

	static final class Constant extends Condition {
		final boolean value;

		Constant(boolean value) {
			this.value = value;
		}

		@Override
		public boolean test(ParentValues parents) {
			return value;
		}

		@Override
		int binding() {
			return NOT;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
		}

		@Override
		void eachUse(ParentUses uses) {
		}

		@Override
		Condition renamed(Renaming renaming) {
			return this;
		}

		@Override
		public String toString() {
			return String.valueOf(value);
		}
	}

	/** Two numbers compared. */
	static final class Compare extends Condition {
		final Expression left;
		final Comparison comparison;
		final Expression right;

		Compare(Expression left, Comparison comparison, Expression right) {
			this.left = left;
			this.comparison = comparison;
			this.right = right;
		}

		@Override
		public boolean test(ParentValues parents) {
			return comparison.test(left.evaluate(parents), right.evaluate(parents));
		}

		@Override
		int binding() {
			return NOT;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			left.eachParent(action);
			right.eachParent(action);
		}

		@Override
		void eachUse(ParentUses uses) {
			ParentValues observed = new ParentValues() {
				@Override
				public double number(ParentReference parent) {
					return uses.observed(parent);
				}

				@Override
				public String state(ParentReference parent) {
					throw new IllegalStateException(parent.toString()); // an expression has numbers only
				}
			};
			if (left instanceof Expression.Parent && isKnown(right, uses)) {
				uses.threshold(((Expression.Parent) left).parent, comparison, right.evaluate(observed));
			} else if (right instanceof Expression.Parent && isKnown(left, uses)) {
				uses.threshold(((Expression.Parent) right).parent, comparison.swapped(), left.evaluate(observed));
			} else {
				eachParent(uses::value);
			}
		}

		private static boolean isKnown(Expression expression, ParentUses uses) {
			boolean[] known = { true };
			expression.eachParent(parent -> known[0] &= uses.observed(parent) != null);
			return known[0];
		}

		@Override
		Condition renamed(Renaming renaming) {
			return new Compare(left.renamed(renaming), comparison, right.renamed(renaming));
		}

		@Override
		public String toString() {
			return left + " " + comparison + " " + right;
		}
	}

	/** Whether a discrete parent has a state, or doesn't. */
	static final class InState extends Condition {
		final ParentReference parent;
		final boolean equal;
		final String state;

		InState(ParentReference parent, boolean equal, String state) {
			this.parent = parent;
			this.equal = equal;
			this.state = state;
		}

		@Override
		public boolean test(ParentValues parents) {
			return state.equals(parents.state(parent)) == equal;
		}

		@Override
		int binding() {
			return NOT;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			action.accept(parent);
		}

		@Override
		void eachUse(ParentUses uses) {
			uses.state(parent, state);
		}

		@Override
		Condition renamed(Renaming renaming) {
			return new InState(renaming.parent(parent), equal, renaming.state(parent, state));
		}

		@Override
		public String toString() {
			return parent + (equal ? " = " : " != ") + Tokens.state(state);
		}
	}

	static final class Not extends Condition {
		final Condition inner;

		Not(Condition inner) {
			this.inner = inner;
		}

		@Override
		public boolean test(ParentValues parents) {
			return !inner.test(parents);
		}

		@Override
		int binding() {
			return NOT;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			inner.eachParent(action);
		}

		@Override
		void eachUse(ParentUses uses) {
			inner.eachUse(uses);
		}

		@Override
		Condition renamed(Renaming renaming) {
			return new Not(inner.renamed(renaming));
		}

		@Override
		public String toString() {
			return "not " + part(inner, NOT);
		}
	}

	/** And, or. The second part isn't looked at when the first one decides, so it may guard it: {@code X > 0 and 1 / X < 2}. */
	static final class Both extends Condition {
		final Condition left;
		final boolean and;
		final Condition right;

		Both(Condition left, boolean and, Condition right) {
			this.left = left;
			this.and = and;
			this.right = right;
		}

		@Override
		public boolean test(ParentValues parents) {
			return and ? left.test(parents) && right.test(parents) : left.test(parents) || right.test(parents);
		}

		@Override
		int binding() {
			return and ? AND : OR;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			left.eachParent(action);
			right.eachParent(action);
		}

		@Override
		void eachUse(ParentUses uses) {
			left.eachUse(uses);
			right.eachUse(uses);
		}

		@Override
		Condition renamed(Renaming renaming) {
			return new Both(left.renamed(renaming), and, right.renamed(renaming));
		}

		@Override
		public String toString() {
			return part(left, binding()) + (and ? " and " : " or ") + part(right, binding() + 1);
		}
	}
}
