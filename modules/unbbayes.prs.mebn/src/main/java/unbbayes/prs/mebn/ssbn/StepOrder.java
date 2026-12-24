package unbbayes.prs.mebn.ssbn;

import java.text.MessageFormat;
import java.util.List;
import java.util.stream.Collectors;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.util.ResourceController;

/**
 * Finds the steps of ordered types that have no order, because a program added them without
 * {@link ObjectEntityInstanceOrdereable#link(List)} (#3550).
 */
public final class StepOrder {

	private StepOrder() {
	}

	/** @return whether two or more steps of an ordered type have none before them, so that nobody can tell which one is the first */
	public static boolean isMissing(ObjectEntity type) {
		return type.isOrdereable() && ObjectEntityInstanceOrdereable.withoutPrevious(type).size() > 1;
	}

	/**
	 * Stops a question that needs the step before or after another, when the steps have no order. To be called before a step's
	 * neighbour is read: without an order every step looks like the first one, and the answer was wrong without a word.
	 *
	 * @param type the ordered type of the steps
	 * @throws ImplementationRestrictionException if two or more steps have none before them; its message names them
	 */
	public static void check(ObjectEntity type) throws ImplementationRestrictionException {
		List<ObjectEntityInstanceOrdereable> firsts = ObjectEntityInstanceOrdereable.withoutPrevious(type);
		if (firsts.size() > 1) {
			throw new ImplementationRestrictionException(text("StepsWithoutOrder", type.getName(), names(firsts)));
		}
	}

	/**
	 * What to tell the user after a model was saved. Files list the steps in an order, so steps without one get that of
	 * {@link ObjectEntityInstanceOrdereable#inOrder(ObjectEntity)} there.
	 *
	 * @return a line for each type whose steps have no order; null if there is none
	 */
	public static String savedWithoutOrder(MultiEntityBayesianNetwork mebn) {
		String lines = mebn.getObjectEntityContainer().getListEntity().stream().filter(StepOrder::isMissing)
				.map(type -> text("StepsSavedWithoutOrder", type.getName(), names(ObjectEntityInstanceOrdereable.inOrder(type))))
				.collect(Collectors.joining("\n"));
		return lines.isEmpty() ? null : lines;
	}

	private static String names(List<ObjectEntityInstanceOrdereable> steps) {
		return steps.stream().map(ObjectEntityInstanceOrdereable::getName).collect(Collectors.joining(", "));
	}

	private static String text(String key, Object... values) {
		return MessageFormat.format(ResourceController.newInstance()
				.getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName()).getString(key), values);
	}
}
