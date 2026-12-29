package unbbayes.learning.mebn.gui;

/**
 * One step of a {@link LearningPath}, as the list on the left of the window shows it (#3017). Its words are the resource keys
 * {@code step.<id>} and {@code step.<id>.line}.
 */
public final class Step {

	private final String id;

	Step(String id) {
		this.id = id;
	}

	/** @return the step's name in the resource keys, for example {@code own.data} */
	public String getId() {
		return id;
	}

	/** @return the resource key of the step's name */
	public String titleKey() {
		return "step." + id;
	}

	/** @return the resource key of the line under the name, used until a page has something better to say */
	public String lineKey() {
		return "step." + id + ".line";
	}

	@Override
	public String toString() {
		return id;
	}
}
