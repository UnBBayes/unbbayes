package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Something that a person should know about a request before the run, or about a change in a
 * {@link ReviewModel}. A window writes its own sentence from the parts;
 * {@link #toString()} is English, for programs.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningProblem {

	/** What it is about. */
	public enum Kind {
		/** There are no rows, or the count of every row is 0. */
		NO_ROWS(true, "There are no rows to learn from"),
		/** The counts of the rows add up to more than {@link Integer#MAX_VALUE}, about 2.1 billion cases. */
		TOO_MANY_CASES(true, "The rows stand for more cases than can be counted, " + Integer.MAX_VALUE),
		/** No variable was chosen. */
		NO_VARIABLES(true, "There are no variables to learn"),
		/** A variable has no value in any row. */
		NO_VALUES(true, "This variable has no value in any row"),
		/** A variable has the same value in every row, so it can't be connected to anything. */
		ONE_STATE(false, "This variable has only one state"),
		/** The last column looks like the count of the rows, but it is learned as a variable. */
		COUNT_COLUMN(false, "This column looks like the count of the rows, but it is learned as a variable"),
		/** The method doesn't use a setting that was set: {@link LearningProblem#getSetting()}. */
		SETTING_NOT_USED(false, "This setting is not used"),
		/** The method can't obey facts, and there are some. */
		KNOWLEDGE_NOT_OBEYED(true, "This method can't obey what is already known"),
		/** An averaged method needs a value in every cell; these variables have gaps. */
		GAPS(true, "This method needs complete rows, but these variables have missing values"),
		/** An averaged method can't learn without resamples. */
		NO_RESAMPLES(true, "This method needs at least one resample"),
		/** A fact is about a variable that isn't learned. */
		UNKNOWN_VARIABLE(true, "What is already known is about a variable that is not learned"),
		/** An arc, from the first variable to the second, is required and also forbidden. */
		REQUIRED_AND_FORBIDDEN(true, "This arc is required but also forbidden, directly or by the order"),
		/** The required arcs make a circle through these variables. */
		CIRCLE(true, "The required arcs make a circle"),
		/** The required parents of this variable alone give it a table of more than {@link LearningRequest#MOST_CELLS}. */
		TABLE_TOO_LARGE(true, "The required arcs make the table of this variable too large to learn"),
		/**
		 * What must point to what, and what comes before what, make a circle through these variables. The required arcs alone
		 * don't. See {@link unbbayes.learning.StructureConstraints#comesBefore}.
		 */
		CIRCLE_WITH_ORDER(true, "What must point to what and what comes before what make a circle"),
		/** K2 needs an order, and nobody set one. The order of the columns is used. */
		ORDER_NOT_SET(false, "The order of the variables was not set, so the order of the columns is used"),
		/** The order for K2 leaves out these variables. */
		ORDER_INCOMPLETE(true, "The order leaves out these variables"),
		/** The order for K2 puts the second variable before the first, but the facts need the first one earlier. */
		ORDER_AGAINST_KNOWLEDGE(true, "The order goes against what is already known: the first must come before the second"),
		/** A change in the review, for example this arc, goes against a fact. The fact has to go first. */
		CHANGE_AGAINST_KNOWLEDGE(false, "This change goes against what is already known"),
		/** A change in the review would close a circle through these variables. */
		CHANGE_CLOSES_CIRCLE(false, "This change would close a circle");

		private final boolean stopsRun;
		private final String english;

		Kind(boolean stopsRun, String english) {
			this.stopsRun = stopsRun;
			this.english = english;
		}

		/** @return whether a request with this problem is refused */
		public boolean stopsRun() {
			return stopsRun;
		}
	}

	private final Kind kind;
	private final List<String> variables;
	private final LearningSetting setting;

	LearningProblem(Kind kind, Collection<String> variables, LearningSetting setting) {
		this.kind = kind;
		this.variables = Collections.unmodifiableList(new ArrayList<String>(variables));
		this.setting = setting;
	}

	/** @return what it is about */
	public Kind getKind() {
		return kind;
	}

	/** @return whether {@link LearningRun#learn()} refuses the request because of it */
	public boolean stopsRun() {
		return kind.stopsRun();
	}

	/** @return the variables it is about; empty if it is about none */
	public List<String> getVariables() {
		return variables;
	}

	/** @return the setting it is about, if any */
	public Optional<LearningSetting> getSetting() {
		return Optional.ofNullable(setting);
	}

	@Override
	public String toString() {
		return kind.english + (setting == null ? "" : ": " + setting)
				+ (variables.isEmpty() ? "" : ": " + String.join(", ", variables));
	}
}
