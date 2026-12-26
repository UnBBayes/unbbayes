package unbbayes.prs.mebn.entity;

import java.util.regex.Pattern;

import unbbayes.prs.bn.numeric.NumericFinding;

/**
 * The value of a finding on a node that stands for a number, such as 28.4 (#2595). It isn't a state of the node, which has none.
 * @see unbbayes.prs.mebn.RandomVariableFinding#getState()
 * @see unbbayes.prs.mebn.ResidentNode#getNumber()
 */
public final class NumberEntity extends Entity {

	/** Stricter than {@link Double#parseDouble(String)}, which also reads 1d, 0x1p3 and NaN. */
	private static final Pattern NUMBER = Pattern.compile("[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?");

	private final double value;

	private NumberEntity(double value) {
		super(NumericFinding.value(value).toString(), TypeContainer.typeCategoryLabel);
		this.value = value;
	}

	/** @throws unbbayes.prs.bn.numeric.NumericModelException if the value is infinite or not a number */
	public static NumberEntity of(double value) {
		return new NumberEntity(value + 0.0); // -0.0 becomes 0.0
	}

	/** @return the number that a text says, always with a decimal point: 28.4, -3 or 1.0E-5; null if it isn't one, or is too large */
	public static NumberEntity read(String text) {
		if (text == null || !NUMBER.matcher(text.trim()).matches()) {
			return null;
		}
		double value = Double.parseDouble(text.trim());
		return Double.isInfinite(value) ? null : of(value);
	}

	/** @return the number itself. The name is its shortest text, such as 30 or 28.4, which reads back as the same number */
	public double getValue() {
		return value;
	}

	/** Two numbers are compared exactly. The names of other entities are compared as float, where 28.4 and 28.400000001 are the same. */
	@Override
	public int compareTo(Entity other) {
		return other instanceof NumberEntity ? Double.compare(value, ((NumberEntity) other).value) : super.compareTo(other);
	}

	/** Never equal to a state or an entity, even if that has a number as its name. */
	@Override
	public boolean equals(Object other) {
		return other instanceof NumberEntity && value == ((NumberEntity) other).value;
	}

	@Override
	public int hashCode() {
		return Double.hashCode(value);
	}
}
