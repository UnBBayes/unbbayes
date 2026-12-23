package unbbayes.gui;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.hybridbn.CNNormalDistribution;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.util.ArrayMap;
import unbbayes.prs.NodeHierarchy;

/**
 * What a network holds that a file can keep, at one moment (#2908). Two of these tell whether the user would lose something:
 * the one taken when the network was opened, created or saved, and the one taken when its window closes.
 * <p>
 * It has every field that the NET and XML-BIF writers write, read from the network in memory, so it is quick and the same
 * for every format. Evidence and compiled results are not in it: they are not saved. The colours of the program's options,
 * which the NET format writes too, are not in it either: they belong to the program, not to the network.
 */
final class NetworkContent {

	/** Name of a part (such as "node/Asia/table") to its value, which has a value-based equals. */
	private final Map<String, Object> parts = new LinkedHashMap<String, Object>();

	private NetworkContent() {
	}

	/**
	 * @param net the network
	 * @param helpers nodes that are not the user's: the virtual nodes of likelihood evidence, which leave with it
	 */
	static NetworkContent of(SingleEntityNetwork net, Collection<? extends INode> helpers) {
		NetworkContent content = new NetworkContent();
		Map<String, Object> parts = content.parts;
		Set<INode> left = new HashSet<INode>(helpers);
		parts.put("net/name", String.valueOf(net.getName()));
		parts.put("net/node size", net.getNodeSizeWidth() + " " + net.getRadius());
		if (net.getNodeHierarchy() != null) {
			parts.put("net/hierarchy", entry(net.getNodeHierarchy().getRoot()));
		}
		List<String> names = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			if (!left.contains(node)) {
				names.add(node.getName());
				addNode(parts, net, node);
			}
		}
		parts.put("net/nodes", names);
		return content;
	}

	private static List<Object> entry(NodeHierarchy.Entry entry) {
		List<Object> ret = new ArrayList<Object>();
		if (entry != null) {
			ret.add(String.valueOf(entry.getLabel()));
			for (int i = 0; i < entry.getChildCount(); i++) {
				ret.add(entry(entry.getChildAt(i)));
			}
		}
		return ret;
	}

	private static void addNode(Map<String, Object> parts, SingleEntityNetwork net, Node node) {
		String key = "node/" + node.getName() + "/";
		parts.put(key + "type", node.getClass().getName());
		parts.put(key + "description", String.valueOf(node.getDescription()));
		if (node.getPosition() != null) { // the formats keep whole pixels
			parts.put(key + "position", (int) node.getPosition().getX() + " " + (int) node.getPosition().getY());
		}
		parts.put(key + "size", node.getWidth() + " " + node.getHeight());
		parts.put(key + "colour", node.getColor() == null ? "" : String.valueOf(node.getColor().getRGB()));
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		parts.put(key + "states", states);
		parts.put(key + "numbers", Arrays.toString(node.getMean()) + Arrays.toString(node.getStandardDeviation()));
		if (node.getInformationType() == Node.EXPLANATION_TYPE) {
			parts.put(key + "explanation", explanation(node));
		}
		Set<String> parents = new TreeSet<String>(); // their order counts only in the table, which has it
		for (INode parent : node.getParentNodes()) {
			parents.add(parent.getName());
		}
		parts.put(key + "parents", parents);
		if (node instanceof ContinuousNode) {
			parts.put(key + "table", normal(((ContinuousNode) node).getCnNormalDistribution()));
		} else if (node instanceof IRandomVariable
				&& ((IRandomVariable) node).getProbabilityFunction() instanceof PotentialTable) {
			addTable(parts, key + "table", (PotentialTable) ((IRandomVariable) node).getProbabilityFunction());
		}
		Object counts = net.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName());
		if (counts instanceof PotentialTable) {
			addTable(parts, key + "counts", (PotentialTable) counts);
		}
	}

	private static List<Object> explanation(Node node) {
		List<Object> ret = new ArrayList<Object>();
		ret.add(String.valueOf(node.getExplanationDescription()));
		ArrayMap<String, ExplanationPhrase> phrases = node.getPhrasesMap();
		for (Object name : phrases.getKeys()) {
			ExplanationPhrase phrase = phrases.get((String) name);
			ret.add(Arrays.asList(phrase.getNode(), phrase.getEvidenceType(), phrase.getPhrase()));
		}
		return ret;
	}

	private static void addTable(Map<String, Object> parts, String key, PotentialTable table) {
		List<String> variables = new ArrayList<String>();
		for (int i = 0; i < table.getVariablesSize(); i++) {
			variables.add(table.getVariableAt(i).getName());
		}
		float[] values = new float[table.tableSize()];
		for (int i = 0; i < values.length; i++) {
			values[i] = table.getValue(i);
		}
		parts.put(key, Arrays.<Object>asList(variables, FloatBuffer.wrap(values)));
	}

	private static List<Object> normal(CNNormalDistribution normal) {
		List<Object> ret = new ArrayList<Object>();
		for (Node parent : normal.getDiscreteParentList()) {
			ret.add(parent.getName());
		}
		for (Node parent : normal.getContinuousParentList()) {
			ret.add(parent.getName());
		}
		for (int i = 0; i < normal.functionSize(); i++) {
			ret.add(normal.getMean(i));
			ret.add(normal.getVariance(i));
			for (int j = 0; j < normal.getConstantListSize(); j++) {
				ret.add(normal.getConstantAt(j, i));
			}
		}
		return ret;
	}

	/** @return the names of the parts that are not the same here and there, also those that only one of them has */
	Set<String> differences(NetworkContent other) {
		Set<String> ret = new TreeSet<String>();
		Set<String> names = new HashSet<String>(parts.keySet());
		names.addAll(other.parts.keySet());
		for (String name : names) {
			if (!Objects.equals(parts.get(name), other.parts.get(name))) {
				ret.add(name);
			}
		}
		return ret;
	}

	/**
	 * What a file did not keep of the user's changes. A file that is opened again can differ in parts the user never touched
	 * (the NET reader makes a hierarchy, for example); those are not a loss.
	 * @param before the network before the user's changes
	 * @param reopened the network as read from the file that was just saved
	 */
	Set<String> lost(NetworkContent before, NetworkContent reopened) {
		Set<String> ret = differences(before);
		ret.retainAll(differences(reopened));
		return ret;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof NetworkContent && parts.equals(((NetworkContent) other).parts);
	}

	@Override
	public int hashCode() {
		return parts.keySet().hashCode();
	}

	@Override
	public String toString() {
		return Collections.unmodifiableMap(parts).toString();
	}
}
