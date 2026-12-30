package unbbayes.gui.mebn.plugin.ontology;

import java.util.Objects;

/**
 * One fact that an ontology states with a property, to show how arguments would be read from it.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class ExampleFact {

	private final String subject;
	private final String value;

	/**
	 * @param subject the IRI of the individual that the fact is about
	 * @param value   the IRI of the individual or class that is its value, or a data value as it is written
	 */
	public ExampleFact(String subject, String value) {
		this.subject = Objects.requireNonNull(subject);
		this.value = Objects.requireNonNull(value);
	}

	public String getSubject() {
		return subject;
	}

	public String getValue() {
		return value;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof ExampleFact && ((ExampleFact) other).subject.equals(subject) && ((ExampleFact) other).value.equals(value);
	}

	@Override
	public int hashCode() {
		return Objects.hash(subject, value);
	}

	@Override
	public String toString() {
		return subject + " " + value;
	}
}
