package unbbayes.gui.mebn.editor;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.mebn.MFrag;

/** Which arcs an MFrag can have. The engine takes one twice, and a circle, and neither has a meaning (#2878). */
final class Arcs {

	private Arcs() {
	}

	/** @return why there can't be an arc between two nodes of an MFrag, in words; null if there can */
	static String problem(Node from, Node to, MFrag mfrag, Words words) {
		if (!(from instanceof IPluginNode) && !(to instanceof IPluginNode)) { // a plug-in's node decides for itself
			Part parent = Part.of(from);
			if (Part.of(to) != Part.RESIDENT || parent != Part.RESIDENT && parent != Part.INPUT) {
				return words.get("arcEnds");
			}
		}
		for (Edge arc : mfrag.getEdges()) {
			if (arc.getOriginNode() == from && arc.getDestinationNode() == to) {
				return words.get("arcThere", Part.label(from, words), Part.label(to, words));
			}
		}
		return leadsTo(to, from) ? words.get("arcCircle", Part.label(from, words), Part.label(to, words)) : null;
	}

	/** @return whether the arcs lead from one node to another, or both are the same */
	private static boolean leadsTo(Node start, Node end) {
		Set<INode> seen = Collections.newSetFromMap(new IdentityHashMap<>()); // equal nodes can be others
		Deque<INode> open = new ArrayDeque<>();
		open.add(start);
		while (!open.isEmpty()) {
			INode node = open.remove();
			if (node == end) {
				return true;
			}
			if (seen.add(node)) {
				open.addAll(node.getChildNodes());
			}
		}
		return false;
	}
}
