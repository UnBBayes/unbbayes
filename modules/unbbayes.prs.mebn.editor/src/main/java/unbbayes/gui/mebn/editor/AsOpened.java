package unbbayes.gui.mebn.editor;

import java.util.stream.Collectors;
import java.util.Collection;
import java.util.Set;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;

/**
 * The entities and observations of a model at one moment, and how to put them back: a set of evidence of an example is a
 * situation of its own, so it is loaded into the example as it was opened (#4741). MFrags, nodes and tables aren't part of it.
 */
final class AsOpened {

	/** An entity: its name, its type and, in an ordered type, the one before it. */
	private static final class Instance {
		private final String name;
		private final ObjectEntity type;
		private final String previous;

		private Instance(ObjectEntityInstance instance) {
			name = instance.getName();
			type = (ObjectEntity) instance.getInstanceOf();
			ObjectEntityInstance before = instance instanceof ObjectEntityInstanceOrdereable
					? ((ObjectEntityInstanceOrdereable) instance).getPrev() : null;
			previous = before == null ? null : before.getName();
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Instance && name.equals(((Instance) other).name) && type == ((Instance) other).type
					&& Objects.equals(previous, ((Instance) other).previous);
		}

		@Override
		public int hashCode() {
			return name.hashCode();
		}
	}

	/** An observation: the node, the names of its arguments and the value; an entity as a value is its name. */
	private static final class Observation {
		private final ResidentNode node;
		private final List<String> arguments = new ArrayList<String>();
		private final Object value;
		private final RandomVariableFinding finding;

		private Observation(RandomVariableFinding finding) {
			this.finding = finding;
			node = finding.getNode();
			for (ObjectEntityInstance argument : finding.getArguments()) {
				arguments.add(argument.getName());
			}
			value = finding.getState() instanceof ObjectEntityInstance
					? ((ObjectEntityInstance) finding.getState()).getName() : finding.getState();
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Observation && node == ((Observation) other).node
					&& arguments.equals(((Observation) other).arguments) && value.equals(((Observation) other).value);
		}

		@Override
		public int hashCode() {
			return arguments.hashCode();
		}
	}

	private final List<Instance> instances = new ArrayList<Instance>();
	private final List<Observation> observations = new ArrayList<Observation>();

	static AsOpened of(MultiEntityBayesianNetwork model) {
		AsOpened state = new AsOpened();
		for (ObjectEntityInstance instance : model.getObjectEntityContainer().getListEntityInstances()) {
			state.instances.add(new Instance(instance));
		}
		for (ResidentNode node : model.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				state.observations.add(new Observation(finding));
			}
		}
		return state;
	}

	/** @return this with these observations too, as a file has them now */
	AsOpened plus(Collection<RandomVariableFinding> findings) {
		AsOpened all = new AsOpened();
		all.instances.addAll(instances);
		all.observations.addAll(observations);
		for (RandomVariableFinding finding : findings) {
			Observation now = new Observation(finding);
			// it takes the place of another value of the same observation, such as one that a file of evidence brought
			all.observations.removeIf(one -> one.node == now.node && one.arguments.equals(now.arguments));
			all.observations.add(now);
		}
		return all;
	}

	/** @return the observations of this that the other one doesn't have */
	List<RandomVariableFinding> findingsNotIn(AsOpened other) {
		return observations.stream().filter(one -> !other.observations.contains(one)).map(one -> one.finding)
				.collect(Collectors.toList());
	}

	/** @return this without these observations, as a file doesn't have them any more */
	AsOpened without(Collection<RandomVariableFinding> findings) {
		AsOpened all = new AsOpened();
		all.instances.addAll(instances);
		all.observations.addAll(observations);
		findings.stream().map(Observation::new).forEach(all.observations::remove);
		return all;
	}

	/** @return the observations, as {@link #items()} has them, that this has and the other one doesn't */
	Set<Object> observationItemsNotIn(AsOpened other) {
		Set<Object> items = new HashSet<Object>(observations);
		items.removeAll(other.observations);
		return items;
	}

	/** @return how many observations this has that the other one doesn't */
	int observationsNotIn(AsOpened other) {
		return (int) observations.stream().filter(observation -> !other.observations.contains(observation)).count();
	}

	/** @return whether the other one has the same observations */
	boolean hasObservationsOf(AsOpened other) {
		return observationsNotIn(other) == 0 && other.observationsNotIn(this) == 0;
	}

	/** @return this with what a file brought: what {@code after} has and {@code before} hadn't, which is in that file */
	AsOpened with(AsOpened before, AsOpened after) {
		AsOpened all = new AsOpened();
		all.instances.addAll(instances);
		all.observations.addAll(observations);
		all.observations.removeIf(one -> before.observations.contains(one) && !after.observations.contains(one));
		after.observations.stream().filter(one -> !before.observations.contains(one)).forEach(all.observations::add);
		return all;
	}

	/** @return each entity, by its name and type, and each observation: what can be looked for later */
	Set<Object> items() {
		Set<Object> items = new HashSet<Object>(observations);
		for (Instance instance : instances) {
			items.add(Arrays.asList(instance.name, instance.type));
		}
		return items;
	}

	/**
	 * Takes what the model and its knowledge base hold now away, and puts this back. An entity whose type, or an
	 * observation whose node, is no longer in the model is left out. The names aren't checked again: the model held them.
	 */
	void restore(ModelController commands) throws Exception {
		MultiEntityBayesianNetwork model = commands.getModel();
		commands.emptyFindings();
		List<ObjectEntity> types = model.getObjectEntityContainer().getListEntity();
		Map<String, ObjectEntityInstance> made = new HashMap<String, ObjectEntityInstance>();
		for (Instance instance : instances) {
			if (!types.contains(instance.type)) {
				continue;
			}
			ObjectEntityInstance one = instance.type.addInstance(instance.name);
			model.getObjectEntityContainer().addEntityInstance(one);
			model.getNamesUsed().add(instance.name);
			made.put(instance.name, one);
		}
		for (Instance instance : instances) { // the order, once every entity is there
			Object one = made.get(instance.name);
			Object before = instance.previous == null ? null : made.get(instance.previous);
			if (one instanceof ObjectEntityInstanceOrdereable && before instanceof ObjectEntityInstanceOrdereable) {
				((ObjectEntityInstanceOrdereable) one).setPrev((ObjectEntityInstanceOrdereable) before);
				((ObjectEntityInstanceOrdereable) before).setProc((ObjectEntityInstanceOrdereable) one);
			}
		}
		List<ResidentNode> nodes = model.getDomainResidentNodes();
		for (Observation observation : observations) {
			ObjectEntityInstance[] arguments = new ObjectEntityInstance[observation.arguments.size()];
			for (int i = 0; i < arguments.length; i++) {
				arguments[i] = made.get(observation.arguments.get(i));
			}
			Object value = observation.value instanceof String ? made.get(observation.value) : observation.value;
			if (nodes.contains(observation.node) && !Arrays.asList(arguments).contains(null) && value != null) {
				commands.addFinding(observation.node, arguments, (Entity) value);
			}
		}
	}

	/**
	 * Keeps the entities and observations themselves, not only what they say.
	 *
	 * @return what puts the same objects back, so that nothing that holds them, as an Undo step does, sees a change
	 */
	static Runnable keep(ModelController commands) {
		MultiEntityBayesianNetwork model = commands.getModel();
		List<ObjectEntityInstance> instances = new ArrayList<ObjectEntityInstance>(
				model.getObjectEntityContainer().getListEntityInstances());
		Map<ResidentNode, List<RandomVariableFinding>> findings = new LinkedHashMap<ResidentNode, List<RandomVariableFinding>>();
		for (ResidentNode node : model.getDomainResidentNodes()) {
			findings.put(node, new ArrayList<RandomVariableFinding>(node.getRandomVariableFindingList()));
		}
		boolean unsaved = model.hasUnsavedChanges();
		return () -> {
			commands.emptyFindings();
			for (ObjectEntityInstance instance : instances) {
				((ObjectEntity) instance.getInstanceOf()).getInstanceList().add(instance);
				model.getObjectEntityContainer().getListEntityInstances().add(instance);
				model.getNamesUsed().add(instance.getName());
			}
			for (Map.Entry<ResidentNode, List<RandomVariableFinding>> one : findings.entrySet()) {
				one.getKey().getRandomVariableFindingList().addAll(one.getValue());
			}
			if (!unsaved) {
				model.markSaved();
			}
		};
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof AsOpened && instances.size() == ((AsOpened) other).instances.size()
				&& observations.size() == ((AsOpened) other).observations.size()
				&& instances.containsAll(((AsOpened) other).instances)
				&& observations.containsAll(((AsOpened) other).observations);
	}

	@Override
	public int hashCode() {
		return 31 * instances.size() + observations.size();
	}
}
