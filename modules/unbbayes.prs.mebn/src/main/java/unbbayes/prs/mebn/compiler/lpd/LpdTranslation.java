package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.NodeTable;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;

/**
 * Translates the scripts of a model to LPD 2 and compares the tables that the old and the new scripts give (#3164). A script whose
 * table would change stays as it is, and {@link Item#getReason()} says so. The model isn't changed: whoever wants the translation puts
 * {@link Item#getScript()} in the nodes.
 */
public final class LpdTranslation {

	/** how far apart two probabilities may be; the tables are float, so a stricter limit would only measure rounding */
	private static final float TOLERANCE = 1e-6f;

	/** What happened to the script of one node. */
	public static final class Item {
		private final ResidentNode node;
		private final String oldScript;
		private String script;
		private String reason;
		private final List<LpdDiagnostic> warnings;
		private int tables;

		private Item(ResidentNode node) {
			this.node = node;
			this.oldScript = node.getTableFunction();
			Lpd2Translator.Result result = Lpd2Translator.translate(oldScript, node);
			this.script = result.getScript();
			this.reason = result.getReason() == null ? null : result.getReason().getMessage();
			this.warnings = result.getWarnings();
		}

		/** @return the node that has the script */
		public ResidentNode getNode() {
			return node;
		}

		/** @return the script in LPD 2, or null if the old one stays */
		public String getScript() {
			return script;
		}

		/** @return why the old script stays, in the user's language; null if it is translated */
		public String getReason() {
			return reason;
		}

		/** @return what the user should look at, with its place in the old script */
		public List<LpdDiagnostic> getWarnings() {
			return warnings;
		}

		/** @return how many tables of the node were compared; with 0, no question needed the script and nothing is known */
		public int getTables() {
			return tables;
		}

		private void keep(String pattern, String argument) {
			script = null;
			reason = MessageFormat.format(LpdDiagnostic.text(pattern), argument);
		}
	}

	private LpdTranslation() {
	}

	/**
	 * @param model     the model; it has its own scripts again afterwards
	 * @param entities  entities of the questions, by type; may be null
	 * @param findings  findings of the questions; may be null
	 * @param questions what to ask with the old and the new scripts
	 * @param options   the limits of each call; null for the defaults
	 * @return an item for each script of the old language, in the model's order
	 * @throws HeadlessMebnException if the questions can't be answered with the old scripts
	 */
	public static List<Item> translate(Model model, Map<String, List<String>> entities, List<Finding> findings, List<Question> questions,
			Options options) throws HeadlessMebnException {
		List<Item> items = new ArrayList<Item>();
		Options withTables = (options == null ? new Options() : options).nodeTables(true);
		Map<String, NodeTable> old;
		try { // the scripts can name entities that only the call or the knowledge base file has
			old = HeadlessMebn.query(model, entities, findings, questions, withTables.whenReady(() -> translate(model, items))).getNodeTables();
		} finally {
			withTables.whenReady(null);
		}
		List<Item> translated = new ArrayList<Item>(items);
		translated.removeIf(item -> item.script == null);
		Map<Item, List<NodeTable>> tables = new LinkedHashMap<Item, List<NodeTable>>();
		for (Item item : translated) {
			tables.put(item, new ArrayList<NodeTable>());
		}
		for (NodeTable table : old.values()) {
			Item owner = table.isHelper() ? null : owner(table, translated);
			if (owner != null) {
				tables.get(owner).add(table);
				owner.tables++;
			}
		}
		translated.removeIf(item -> item.tables == 0);
		if (translated.isEmpty()) {
			return items;
		}
		try {
			Map<String, NodeTable> all = tables(model, entities, findings, questions, withTables, translated);
			for (Item item : translated) {
				compare(item, tables.get(item), all);
			}
		} catch (HeadlessMebnException e) {
			for (Item item : translated) { // one of them stops the questions: find out which
				try {
					compare(item, tables.get(item), tables(model, entities, findings, questions, withTables, Collections.singletonList(item)));
				} catch (HeadlessMebnException own) {
					item.keep("TranslateNoTable", own.getMessage() + "\n\n" + item.getScript()); // its line is one of this script
				}
			}
		}
		return items;
	}

	private static void translate(Model model, List<Item> items) {
		for (MFrag mfrag : model.getMebn().getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				String script = node.getTableFunction();
				if (script != null && !script.trim().isEmpty() && !Lpd2Parser.isLpd2(script)) {
					items.add(new Item(node));
				}
			}
		}
	}

	/** @return the item whose node has the table; a table has the name of its node, two underscores and the entities */
	private static Item owner(NodeTable table, List<Item> items) {
		Item found = null;
		for (Item item : items) {
			String name = item.node.getName();
			if ((table.getNode() + "__").startsWith(name + "__") && (found == null || found.node.getName().length() < name.length())) {
				found = item;
			}
		}
		return found;
	}

	private static Map<String, NodeTable> tables(Model model, Map<String, List<String>> entities, List<Finding> findings,
			List<Question> questions, Options options, List<Item> items) throws HeadlessMebnException {
		try {
			for (Item item : items) {
				item.node.setTableFunction(item.script);
			}
			return HeadlessMebn.query(model, entities, findings, questions, options).getNodeTables();
		} finally {
			for (Item item : items) {
				item.node.setTableFunction(item.oldScript);
			}
		}
	}

	private static void compare(Item item, List<NodeTable> old, Map<String, NodeTable> now) {
		for (NodeTable table : old) {
			if (!isEqual(table, now.get(table.getNode()))) {
				item.keep("TranslateOtherTable", table.getNode());
				return;
			}
		}
	}

	private static boolean isEqual(NodeTable a, NodeTable b) {
		if (b == null || !a.getVariables().equals(b.getVariables())) {
			return false;
		}
		float[] x = a.getCells();
		float[] y = b.getCells();
		for (int i = 0; i < x.length; i++) {
			if (!(Math.abs(x[i] - y[i]) <= TOLERANCE)) {
				return false;
			}
		}
		return x.length == y.length;
	}
}
