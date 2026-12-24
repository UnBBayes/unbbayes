package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.text.MessageFormat;
import java.util.Locale;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.kb.KnowledgeBaseQueryException;
import unbbayes.util.ResourceController;

/**
 * The knowledge base can't say whether a context node's condition holds. That isn't the same as "it doesn't hold" or "nothing was
 * found", so the question stops, and the message names the MFrag and the condition (#3583). It extends MEBN's own exception for a
 * failed query, which SSBN generation lets through also in MEBN 1.23.
 */
public class ConditionNotAnsweredException extends KnowledgeBaseQueryException {

	private static final long serialVersionUID = 1L;

	/** Why there is no answer. The names are keys of {@link ConditionResources}. */
	public enum Reason {
		/** the knowledge base has no way to ask this kind of condition */
		NOT_SUPPORTED,
		/** a variable that has to be searched is of a type without an entity */
		NO_ENTITY,
		/** the condition needs two values to be different, and the ontology doesn't say whether they are */
		NOT_KNOWN_DIFFERENT,
		/** the question to the reasoner ended with an error */
		QUERY_FAILED
	}

	private final Reason reason;

	private final String message;

	/**
	 * @param reason  why there is no answer
	 * @param context the context node with the condition
	 * @param detail  the two values, the variable, or the error, or null
	 * @param cause   the error, or null
	 */
	public ConditionNotAnsweredException(Reason reason, ContextNode context, String detail, Throwable cause) {
		super(String.valueOf(context), cause);
		this.reason = reason;
		String condition = context.getFormulaTree() == null ? "" : context.getFormulaTree().getFormulaViewText();
		String pattern = ResourceController.newInstance().getBundle(ConditionResources.class.getName(), Locale.getDefault(),
				ConditionNotAnsweredException.class.getClassLoader()).getString(reason.name());
		this.message = MessageFormat.format(pattern, context.getName(),
				context.getMFrag() == null ? "" : context.getMFrag().getName(), condition, detail == null ? "" : detail);
	}

	/** @return why there is no answer */
	public Reason getReason() {
		return reason;
	}

	/** @return a sentence for the user, in the language of the program */
	@Override
	public String getMessage() {
		return message;
	}
}
