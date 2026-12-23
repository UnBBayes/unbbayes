package unbbayes.learning.mebn.sample;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * A grounded world (#1911): the ground network and, for each of its nodes, the variable it stands for. The table writer and the conditionals
 * file need the resident node and the argument instances of every node, and those are taken from the SSBN, not parsed from the node's name.
 * Instances are immutable once built (the network itself is UnBBayes's and is not copied).
 */
public final class GroundWorld {

	/** One ground variable: a resident node and its argument instances, in the resident's argument order, as UnBBayes spells them. */
	public static final class Variable {
		private final String resident;
		private final List<String> args;

		/**
		 * @param resident the resident node's name
		 * @param args     the argument instances, in argument order
		 */
		public Variable(String resident, List<String> args) {
			this.resident = resident;
			this.args = Collections.unmodifiableList(new ArrayList<String>(args));
		}

		/** @return the resident node's name */
		public String getResident() {
			return resident;
		}

		/** @return the argument instances, in argument order; PowerLoom may have upper-cased them */
		public List<String> getArgs() {
			return args;
		}

		@Override
		public String toString() {
			return resident + args;
		}
	}

	private final ProbabilisticNetwork network;
	private final Map<String, Variable> variables;

	/**
	 * @param network   the ground network
	 * @param variables ground node name to its variable
	 */
	public GroundWorld(ProbabilisticNetwork network, Map<String, Variable> variables) {
		this.network = network;
		this.variables = Collections.unmodifiableMap(new HashMap<String, Variable>(variables));
	}

	/** @return the ground network */
	public ProbabilisticNetwork getNetwork() {
		return network;
	}

	/**
	 * @param node a ground node's name
	 * @return its variable, or {@code null} for a node the SSBN does not list
	 */
	public Variable variable(String node) {
		return variables.get(node);
	}
}
