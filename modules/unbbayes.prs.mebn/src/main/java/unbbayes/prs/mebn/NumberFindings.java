package unbbayes.prs.mebn;

import java.text.MessageFormat;
import java.util.ResourceBundle;

import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.util.ResourceController;

/** Which findings a node that stands for a number can have (#2595). */
public final class NumberFindings {

	private NumberFindings() {
	}

	/** @return whether the node stands for a number, also if only its .owl file was opened and nobody knows which one */
	public static boolean isNumber(ResidentNode node) {
		return node.getNumber() != null || node.isNumberWithoutType();
	}

	/** @return whether a node that stands for a number can have this value; every finite one if its type isn't known */
	public static boolean fits(ResidentNode node, double value) {
		return node.getNumber() == null ? !Double.isNaN(value) && !Double.isInfinite(value) : node.getNumber().getType().contains(value);
	}

	/** @return the type of a number with its unit, for a message: {@code Real[-50..150] °C}; "" if it isn't known */
	public static String typeOf(ResidentNode node) {
		if (node.getNumber() == null) {
			return "";
		}
		NumericType type = node.getNumber().getType();
		return type.getUnit() == null ? type.toString() : type + " " + type.getUnit();
	}

	/**
	 * @return why a node can't have this value, for the user; null if it can. For a node with states only a number is refused here: an
	 * entity can be new to it
	 */
	static String refusal(ResidentNode node, Entity value) {
		if (!isNumber(node)) {
			return value instanceof NumberEntity ? say("NumberForStates", node.getName(), value.getName()) : null;
		}
		if (value instanceof SoftEvidenceEntity) {
			return say("UncertainNumber", node.getName());
		}
		if (!(value instanceof NumberEntity)) {
			return say("NotANumber", node.getName(), value == null ? null : value.getName());
		}
		return fits(node, ((NumberEntity) value).getValue()) ? null : say("NumberNotInType", node.getName(), value.getName(), typeOf(node));
	}

	/** @throws IllegalArgumentException if the model has a number as a finding and the knowledge base can't store one; for the user */
	public static void check(MultiEntityBayesianNetwork mebn, KnowledgeBase base) {
		if (base.keepsNumbers()) {
			return;
		}
		for (ResidentNode node : mebn.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				if (finding.getState() instanceof NumberEntity) {
					throw new IllegalArgumentException(say("NumberNotKept", node.getName(), finding.getState().getName()));
				}
			}
		}
	}

	private static String say(String key, Object... words) {
		ResourceBundle bundle = ResourceController.newInstance().getBundle(unbbayes.prs.mebn.resources.Resources.class.getName());
		return MessageFormat.format(bundle.getString(key), words);
	}
}
