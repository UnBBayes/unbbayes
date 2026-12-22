package unbbayes.gui.umpst;

import unbbayes.gui.umpst.resources.UmpstTexts;

/**
 * The kind of element a UMP-ST traceability row points at: entity, attribute, relationship, rule, goal,
 * subgoal, hypothesis or group.
 *
 * <p>The traceability tables used to store the English words ("Entity", "Atribute", ...) in their type
 * column and pick the action of a double click with {@code toString().equals("Entity")}. Translating those
 * words would have broken the comparisons, so the Portuguese interface kept them in English (#2327). The
 * tables now store a {@code TraceType}: the code compares the constant, and the cell shows
 * {@link #toString()}, the name in the interface's language.</p>
 */
public enum TraceType {

	/** An entity ({@code EntityModel}). */
	ENTITY("ttEntity", "Entity"),
	/** An attribute of an entity ({@code AttributeModel}). */
	ATTRIBUTE("ttAtribute", "Attribute"),
	/** A relationship between entities ({@code RelationshipModel}). */
	RELATIONSHIP("ttRelationship", "Relationship"),
	/** A rule ({@code RuleModel}). */
	RULE("ttRule", "Rule"),
	/** A goal ({@code GoalModel}). */
	GOAL("ttGoal", "Goal"),
	/** A subgoal of the goal being edited (also a {@code GoalModel}, so no model type of its own). */
	SUBGOAL("ttSubGoal", null),
	/** A hypothesis ({@code HypothesisModel}). */
	HYPOTHESIS("TtHypothesis", "Hypothesis"),
	/** A group ({@code GroupModel}). */
	GROUP("ttGroup", "Group");

	/** The key of the display name in {@code Resources}. */
	private final String resourceKey;
	/** The type the model class gives itself with {@code ObjectModel.setType}, or null. */
	private final String modelType;

	TraceType(String resourceKey, String modelType) {
		this.resourceKey = resourceKey;
		this.modelType = modelType;
	}

	/** @return the key of this type's display name in {@code Resources} */
	public String getResourceKey() {
		return resourceKey;
	}

	/** @return the name shown in the table, in the interface's current language */
	public String displayName() {
		return UmpstTexts.get(resourceKey);
	}

	/**
	 * The name a table cell shows: a {@code JTable} renders a cell's value with {@code toString()}.
	 *
	 * @return {@link #displayName()}
	 */
	@Override
	public String toString() {
		return displayName();
	}

	/**
	 * Finds the type of a model's own type string, as {@code ObjectModel.getType()} returns it
	 * ("Entity", "Attribute", "Relationship", "Rule", "Goal", "Hypothesis" or "Group").
	 *
	 * @param modelType the model's type string; may be null
	 * @return the matching type, or null if none matches
	 */
	public static TraceType fromModelType(String modelType) {
		for (TraceType type : values()) {
			if (type.modelType != null && type.modelType.equals(modelType)) {
				return type;
			}
		}
		return null;
	}

	/**
	 * The name to show for a model's type string: translated when it is one of the known types, the string
	 * itself otherwise.
	 *
	 * @param modelType the model's type string, from {@code ObjectModel.getType()}; may be null
	 * @return the display name, or {@code modelType} unchanged when it is unknown
	 */
	public static String displayNameOfModelType(String modelType) {
		TraceType type = fromModelType(modelType);
		return type == null ? modelType : type.displayName();
	}
}
