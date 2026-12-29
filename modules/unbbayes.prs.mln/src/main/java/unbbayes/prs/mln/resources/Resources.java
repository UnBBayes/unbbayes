package unbbayes.prs.mln.resources;

import java.util.ListResourceBundle;

/**
 * Texts of the MLN plug-in, in English (the default). Started with the messages about Tuffy's database (#511);
 * the MLN window's texts since #512, and the Parameters tab's tool tips by label ({@code param<label>}). Texts are {@link java.text.MessageFormat} patterns:
 * write an apostrophe as two ({@code ''}).
 */
public class Resources extends ListResourceBundle {

	/** @return the key and text pairs */
	@Override
	protected Object[][] getContents() {
		return CONTENTS;
	}

	/** The key and text pairs. */
	static final Object[][] CONTENTS = {
		{ "dbSettingsErrorTitle", "MLN: database settings" },
		// {0} what went wrong, {1} the per-user settings file
		{ "dbSettingsError", "Infer runs Tuffy, which needs a PostgreSQL database server, but its settings could not"
				+ " be read:\n{0}\n\nPut the server''s address (jdbc), user and password in\n{1}" },
		{ "dbConnectionErrorTitle", "MLN: no database" },
		{ "inferErrorTitle", "MLN: Infer stopped" },
		// {0} what Tuffy says
		{ "inferError", "Tuffy found an error, so there is no answer:\n\n{0}\n\n"
				+ "Correct it and click Infer again." },
		{ "inferPartFailed", "A part of the inference failed: {0}" },
		// {0} the jdbc address, {1} the user, {2} the driver's message, {3} the settings file that was read
		{ "dbConnectionError", "Infer runs Tuffy, which needs a PostgreSQL database server.\n"
				+ "Could not connect to {0} as user {1}:\n{2}\n\n"
				+ "Start a PostgreSQL server, or change the settings in\n{3}" },
		// {0} the per-user settings file
		{ "dbUserFileHint", "Tip: put your settings in {0} instead. It is read first, and it keeps your password"
				+ " out of the plug-in folder." },
		// the MLN window (#512); confirm*: {0} the item to remove
		{ "mlnFile", "MLN file: " },
		{ "evidenceFile", "Evidence file: " },
		{ "queryFile", "Query file: " },
		{ "query", "Query: " },
		{ "search", "Search: " },
		{ "parameter", "Parameter" },
		{ "value", "Value" },
		{ "inferenceType", "Inference type: " },
		{ "operationError", "Operation error" },
		// {0} what went wrong
		{ "parameterNotNumber", "In the Parameters tab, these need a number: {0}" },
		{ "parametersMissing", "The file with the parameters could not be read, so the Parameters tab is empty:\n{0}" },
		{ "apply", "Apply" },
		{ "save", "Save" },
		{ "load", "Load" },
		{ "infer", "Infer" },
		{ "send", "Send" },
		{ "addPredicate", "Add predicate" },
		{ "removePredicate", "Remove predicate" },
		{ "addFormula", "Add formula" },
		{ "removeFormula", "Remove formula" },
		{ "addEvidence", "Add evidence" },
		{ "removeEvidence", "Remove evidence" },
		{ "textTab", "Text" },
		{ "textTabTip", "The model as text" },
		{ "modelTab", "Model" },
		{ "modelTabTip", "The model''s predicates, formulas and evidence" },
		{ "inferenceTab", "Inference" },
		{ "estimateNote", "These numbers are estimates and can be far off." },
		{ "parametersTab", "Parameters" },
		{ "predicates", "Predicates" },
		{ "formulas", "Formulas" },
		{ "evidence", "Evidence" },
		{ "inputPredicates", "Type the new predicates:" },
		{ "inputFormulas", "Type the new formulas:" },
		{ "inputEvidence", "Type the new evidence:" },
		{ "choosePredicate", "Choose the predicate to remove:" },
		{ "chooseFormula", "Choose the formula to remove:" },
		{ "chooseEvidence", "Choose the evidence to remove:" },
		{ "confirmRemovePredicate", "Remove the predicate \"{0}\"?\nThis cannot be undone." },
		{ "confirmRemoveFormula", "Remove the formula \"{0}\"?\nThis cannot be undone." },
		{ "confirmRemoveEvidence", "Remove the evidence \"{0}\"?\nThis cannot be undone." },
		{ "predicateAdded", "Predicate added." },
		{ "predicateRemoved", "Predicate removed." },
		{ "formulaAdded", "Formula added." },
		{ "formulaRemoved", "Formula removed." },
		{ "evidenceAdded", "Evidence added." },
		{ "evidenceRemoved", "Evidence removed." },
		{ "dual", "Dual" },
		{ "marginal", "Marginal" },
		{ "map", "MAP inference" },
		{ "param-ActivateAll", "Mark all unknown atoms as active during grounding." },
		{ "param-cw", "Closed-world predicates, separated by commas." },
		{ "paramQualquer", "Closed-world predicates, separated by commas." },
		{ "param-maxTries", "Maximum number of tries in WalkSAT." },
		{ "param-maxFlips", "Maximum number of flips per try." },
		{ "param-learnwt", "Run Tuffy in discriminative weight learning mode." },
		{ "param-mcsatSamples", "Number of samples used by MC-SAT." },
		{ "param-dMaxIter", "Maximum number of iterations for learning." },
	};
}
