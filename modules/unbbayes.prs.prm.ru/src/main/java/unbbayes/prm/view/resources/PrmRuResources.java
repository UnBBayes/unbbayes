package unbbayes.prm.view.resources;

import java.util.ListResourceBundle;

/**
 * Texts of the PRM - RU plug-in's windows, in English (#560). Before this bundle they were
 * hard-coded in English in every language. {@link PrmRuResources_pt} has the Portuguese ones.
 */
public class PrmRuResources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return CONTENTS;
	}

	static final Object[][] CONTENTS = {
		// New data source dialog
		{ "newDataSourceTitle", "New data source" },
		{ "database", "Database" },
		{ "schemaXml", "DB schema definition XML" },
		{ "source", "Source:" },
		{ "url", "URL:" },
		{ "ok", "OK" },
		{ "cancel", "Cancel" },
		// Parent path dialog
		{ "parentPathTitle", "Select a parent path" },
		{ "aggregateFunction", "Aggregate function:" },
		{ "parentPath", "Parent path:" },
		{ "parentPathTip", "Parent path (direction is parent to child)" },
		{ "collapseExpand", "Collapse/Expand" },
		// Schema editor
		{ "windowTitle", "PRM Plugin" },
		{ "dependencyStructure", "Dependency structure" },
		{ "arrow", "Arrow" },
		{ "accept", "Accept" },
		// Process panel
		{ "loadModelTip", "Load probabilistic model" },
		{ "saveModelTip", "Save probabilistic model" },
		{ "selectDataFile", "Select data file" },
		{ "noPathMessage", "There is no possible path between attributes" },
		{ "noPathTitle", "No path" },
		{ "error", "Error" },
		{ "errorPrefix", "Error: " },
		{ "impossibleObservations", "The observations in the database can't all be true with these probability tables, so there are no numbers." },
		{ "tooImprobable", "The observations in the database are too improbable to compute with, so there are no numbers." },
		{ "observedColumns", "Observed columns: {0}" },
		{ "moreObservations", "and {0} more observations" },
		{ "subtractManyParents", "Subtract needs one parent: with several, their order, and so the difference, is undefined. Choose another aggregate function." },
		{ "dbConnectionError", "Error connecting to DB: " },
	};
}
