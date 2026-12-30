package unbbayes.prs.mebn.ssbn;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.util.ResourceController;

/** A way of building networks can't answer questions to a model with numbers (#2595). The message is for the user. */
public class NumberNotAnsweredException extends MEBNException {

	private static final long serialVersionUID = 1L;

	private final boolean otherAlgorithm;

	private NumberNotAnsweredException(String message, boolean otherAlgorithm) {
		super(message);
		this.otherAlgorithm = otherAlgorithm;
	}

	/** @return whether another algorithm, one that knows numbers, can answer. If not, the model has to change first */
	public boolean anotherAlgorithmCan() {
		return otherAlgorithm;
	}

	/** {@link #check(MultiEntityBayesianNetwork)} for the models of these questions. */
	public static void check(List<Query> queries) throws NumberNotAnsweredException {
		for (Query query : queries) {
			if (query.getMebn() != null) {
				check(query.getMebn());
			}
		}
	}

	/**
	 * Every way of building networks that doesn't know numbers calls this before it starts, whatever its options are.
	 * @throws NumberNotAnsweredException if a node of the model stands for a number; the message names all of them
	 */
	public static void check(MultiEntityBayesianNetwork mebn) throws NumberNotAnsweredException {
		check(mebn, "NumbersNotAnswered", true, node -> node.getNumber() != null || node.isNumberWithoutType());
	}

	/**
	 * For the way of building networks that knows numbers.
	 * @throws NumberNotAnsweredException if it isn't known what kind of number a node stands for; the message names all of them
	 */
	public static void checkTypes(MultiEntityBayesianNetwork mebn) throws NumberNotAnsweredException {
		check(mebn, "NumbersWithoutType", false, ResidentNode::isNumberWithoutType);
	}

	private static void check(MultiEntityBayesianNetwork mebn, String message, boolean otherAlgorithm, Predicate<ResidentNode> isRefused) throws NumberNotAnsweredException {
		List<String> names = new ArrayList<String>();
		boolean untyped = false;
		for (ResidentNode node : mebn.getDomainResidentNodes()) {
			if (isRefused.test(node)) {
				names.add(node.getName());
				untyped |= node.isNumberWithoutType(); // no algorithm can answer before it has a type
			}
		}
		if (!names.isEmpty()) {
			throw new NumberNotAnsweredException(MessageFormat.format(ResourceController.newInstance().getBundle(
					unbbayes.prs.mebn.ssbn.resources.Resources.class.getName()).getString(message), String.join(", ", names)), otherAlgorithm && !untyped);
		}
	}
}
