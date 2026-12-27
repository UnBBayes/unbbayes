package unbbayes.prs.bn;

import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import unbbayes.prs.Node;
import unbbayes.prs.bn.TableCheck.Column;
import unbbayes.prs.bn.TableCheck.Kind;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.util.ResourceController;

/**
 * Compiling refused a network because a column of a table doesn't add up to 1, has only zeros, or has a cell that isn't a
 * probability (#4250). The network keeps the numbers as they were typed. The message is for the user, in their language.
 */
public class TablesRefusedException extends IllegalStateException {

	private static final long serialVersionUID = 1L;

	private final transient List<Column> columns;
	private final transient Column named;

	/** @param columns what is refused, in the order of the network; at least one */
	TablesRefusedException(List<Column> columns) {
		super(titleOf(columns) + ". " + sentenceOf(namedOf(columns), "", ""));
		this.columns = Collections.unmodifiableList(new ArrayList<Column>(columns));
		this.named = namedOf(columns);
	}

	/** @return all refused columns, in the order of the network */
	public List<Column> getColumns() {
		return columns;
	}

	/** @return the column that the message names: the first that only the user can correct, or else the first */
	public Column getNamed() {
		return named;
	}

	/** @return the nodes whose tables have the refused columns, each once */
	public Set<Node> getNodes() {
		Set<Node> ret = Collections.newSetFromMap(new java.util.IdentityHashMap<Node, Boolean>());
		Set<Node> ordered = new LinkedHashSet<Node>();
		for (Column column : columns) {
			if (ret.add(column.getNode())) {
				ordered.add(column.getNode());
			}
		}
		return ordered;
	}

	/** @return whether dividing the columns by their sums makes distributions of them all */
	public boolean canBeScaled() {
		return named.getKind().canBeScaled();
	}

	/** @return what happened, in a line without a full stop */
	public String getTitle() {
		return titleOf(columns);
	}

	/**
	 * @param before put before each name of a node or a state, for example to make it bold
	 * @param after put after it
	 * @return which column it is, and what is wrong with it
	 */
	public String getSentence(String before, String after) {
		return sentenceOf(named, before, after);
	}

	private static Column namedOf(List<Column> columns) {
		for (Column column : columns) {
			if (!column.getKind().canBeScaled()) {
				return column;
			}
		}
		return columns.get(0);
	}

	private static String titleOf(List<Column> columns) {
		return !namedOf(columns).getKind().canBeScaled() ? text("tablesRefusedCorrect")
				: columns.size() == 1 ? text("tablesRefusedOne") : text("tablesRefusedMany", columns.size());
	}

	private static String sentenceOf(Column column, String before, String after) {
		String states = column.getParentStates();
		NumberFormat format = NumberFormat.getInstance();
		format.setMaximumFractionDigits(4); // enough: a refused sum is more than 0.0005 away from 1
		Kind kind = column.getKind();
		String key = kind == Kind.SUM ? "Sum" : kind == Kind.ZEROS ? "Zeros" : kind == Kind.NEGATIVE ? "Negative" : "NotANumber";
		return text((states.isEmpty() ? "tableRefused" : "columnRefused") + key, before + TableCheck.nameOf(column.getNode()) + after,
				before + states + after, format.format(column.getSum()));
	}

	private static String text(String key, Object... arguments) {
		return new MessageFormat(ResourceController.newInstance().getBundle(BnResources.class.getName()).getString(key))
				.format(arguments);
	}
}
