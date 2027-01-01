package unbbayes.prs.mebn;

import unbbayes.prs.mebn.kb.KnowledgeBase;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;

/**
 * The observations that the user removed or changed in a model, for a knowledge base that keeps observations of its own, such as
 * an ontology. Only what the user does is recorded, so a way of emptying the lists that isn't recorded loses nothing (#4947).
 * <p>
 * The record stays with the model, so it outlives a change of knowledge base. It isn't saved.
 */
public final class RemovedObservations {

	/** A removed observation: the live one, a copy with the names it had, and the arguments that its node had. */
	private static final class Removed {
		private final RandomVariableFinding finding, asRemoved;
		private final List<Object> arguments;
		/** Taken by <i>Clear</i>: it doesn't count, and it isn't to be taken out of a file that stated it (#5126). */
		private boolean cleared;

		private Removed(RandomVariableFinding finding, RandomVariableFinding asRemoved) {
			this.finding = finding;
			this.asRemoved = asRemoved;
			this.arguments = argumentTypes(finding.getNode());
		}
	}

	private final MultiEntityBayesianNetwork model;
	/** The knowledge base in use, asked at each save because its options can change. */
	private transient KnowledgeBase inUse;

	public void setKnowledgeBaseInUse(KnowledgeBase knowledgeBase) {
		this.inUse = knowledgeBase;
	}

	/** @return whether saving the model writes its observations into its ontology; false while no knowledge base does (#5022) */
	public boolean isFactsInModel() {
		return inUse != null && inUse.keepsFactsInModel();
	}
	/** By node, then by the names of the entities and the value. Nodes by identity, because a node is equal to one of its name. */
	/** Not followed by <i>Undo</i>'s copies of the model, which would forget what was removed since (#4820). */
	private final transient Map<ResidentNode, Map<List<String>, Removed>> removed = new IdentityHashMap<ResidentNode, Map<List<String>, Removed>>();

	/** What a knowledge base did with removals in one ontology, which the record doesn't keep alive. */
	private static final class InOntology {
		private final WeakReference<Object> ontology;
		/** The removals that are taken out of it. */
		private final Set<RandomVariableFinding> takenOut = Collections.newSetFromMap(new IdentityHashMap<RandomVariableFinding, Boolean>());
		/** The removals that are known not to hold there any more, or that the user was told of. */
		private final Set<RandomVariableFinding> settled = Collections.newSetFromMap(new IdentityHashMap<RandomVariableFinding, Boolean>());
		/** What came out of it for cleared observations, to be put back before it is written. */
		private final Map<RandomVariableFinding, Set<Object>> aside = new IdentityHashMap<RandomVariableFinding, Set<Object>>();

		private InOntology(Object ontology) {
			this.ontology = new WeakReference<Object>(ontology);
		}
	}

	/** The individuals that the user deleted, by identity, so that one that Undo brings back can be told from them (#5018). */
	private final transient Set<ObjectEntityInstance> removedIndividuals = Collections
			.newSetFromMap(new IdentityHashMap<ObjectEntityInstance, Boolean>());

	/** The individuals that <i>Clear</i> took, in the order it took them. */
	private final transient List<ObjectEntityInstance> clearedIndividuals = new ArrayList<ObjectEntityInstance>();

	/** Records an individual that <i>Clear</i> takes out of the model. */
	public void clear(ObjectEntityInstance individual) {
		clearedIndividuals.add(individual);
	}

	/** Puts back into the model the individuals that <i>Clear</i> took, but those whose name is in use now. */
	public void takeBackIndividuals() {
		for (ObjectEntityInstance instance : clearedIndividuals) {
			if (model.getObjectEntityContainer().getListEntity().contains(instance.getInstanceOf()) // the type wasn't deleted
					&& model.getObjectEntityContainer().getEntityInstanceByName(instance.getName()) == null
					&& !model.getNamesUsed().contains(instance.getName())) {
				try {
					instance.getInstanceOf().putBack(instance);
					model.getObjectEntityContainer().addEntityInstance(instance);
					model.getNamesUsed().add(instance.getName());
				} catch (EntityInstanceAlreadyExistsException e) {
					throw new IllegalStateException(e); // the name was just found free
				}
			}
		}
	}

	/** The individuals that the user added, by identity. */
	private final transient Set<ObjectEntityInstance> addedIndividuals = Collections
			.newSetFromMap(new IdentityHashMap<ObjectEntityInstance, Boolean>());

	/** Records an individual that the user adds: a new one, even under the name of one that was deleted. */
	public void recordNew(ObjectEntityInstance individual) {
		addedIndividuals.add(individual);
	}

	/** @return whether the user added this very individual; false for one that <i>Undo</i> brings back */
	public boolean isNew(ObjectEntityInstance individual) {
		return addedIndividuals.contains(individual);
	}

	/** Records an individual that the user deletes, for a knowledge base that would read it again from its own file. */
	public void record(ObjectEntityInstance individual) {
		removedIndividuals.add(individual);
		// one that Clear took and that was added again under its name is deleted with it
		clearedIndividuals.stream().filter(one -> one.getName().equalsIgnoreCase(individual.getName()))
				.forEach(removedIndividuals::add);
		clearedIndividuals.removeIf(one -> one.getName().equalsIgnoreCase(individual.getName()));
		// the cleared facts that name it go with it: they aren't put back, or a later one of this name would get them
		removed.values().forEach(ofNode -> ofNode.forEach(
				(names, one) -> one.cleared &= names.stream().noneMatch(individual.getName()::equalsIgnoreCase)));
	}

	/** @return the individuals that the user deleted; one of them may be in the model again */
	public Set<ObjectEntityInstance> getIndividuals() {
		return Collections.unmodifiableSet(removedIndividuals);
	}

	/** Ontologies are told apart by identity, because one is equal to one of its name. */
	private final transient List<InOntology> ontologies = new ArrayList<InOntology>();

	private RemovedObservations(MultiEntityBayesianNetwork model) {
		this.model = model;
	}

	/** @return the record of the model; the first call starts it */
	public static synchronized RemovedObservations of(MultiEntityBayesianNetwork model) {
		if (model.removedObservations == null) {
			model.removedObservations = new RemovedObservations(model);
		}
		return model.removedObservations;
	}

	/** Records an observation that the user takes out of the model, with the names it has now. */
	public void record(RandomVariableFinding finding) {
		Map<List<String>, Removed> ofNode = removed.computeIfAbsent(finding.getNode(),
				node -> new LinkedHashMap<List<String>, Removed>());
		// a value that was cleared and then replaced by this one is removed with it
		List<String> arguments = arguments(names(finding));
		ofNode.forEach((names, one) -> one.cleared &= !arguments(names).equals(arguments));
		add(finding);
	}

	private Removed add(RandomVariableFinding finding) {
		Removed one = new Removed(finding, copy(finding));
		removed.computeIfAbsent(finding.getNode(), node -> new LinkedHashMap<List<String>, Removed>()).put(names(finding), one);
		return one;
	}

	/**
	 * Records an observation that <i>Clear</i> takes out of the model: like {@link #record(RandomVariableFinding)}, it doesn't
	 * count, but a file that stated it keeps it (#5126).
	 */
	public void clear(RandomVariableFinding finding) {
		Removed known = removed.getOrDefault(finding.getNode(), Collections.<List<String>, Removed>emptyMap()).get(names(finding));
		if (known != null && known.cleared) {
			return; // the first record is the one that knows what to take out
		}
		add(finding).cleared = true; // a second Clear leaves the first one's facts as they are
	}

	/**
	 * @param asRemoved one that {@link #get()} returned
	 * @return whether <i>Clear</i> took it, and the model has had no other value for it at a save or a load since
	 */
	public boolean isCleared(RandomVariableFinding asRemoved) {
		return removed.get(asRemoved.getNode()).get(names(asRemoved)).cleared;
	}

	/** @return whether <i>Clear</i> took something that may have to come back */
	public boolean hasCleared() {
		return !clearedIndividuals.isEmpty()
				|| removed.values().stream().anyMatch(ofNode -> ofNode.values().stream().anyMatch(one -> one.cleared));
	}

	/** Keeps what a knowledge base took out of an ontology for a cleared observation. */
	public void setAside(Object ontology, RandomVariableFinding asRemoved, Set<?> statements) {
		if (!statements.isEmpty()) {
			in(ontology).aside.computeIfAbsent(asRemoved, one -> new HashSet<Object>()).addAll(statements);
		}
	}

	/**
	 * Called before an ontology is written or read for the user. A cleared observation of which the model has another value now is
	 * from then on a removed one: the new value wins.
	 *
	 * @return what {@link #setAside} kept of this ontology for the observations that are still cleared, to be put back into it; a
	 *         knowledge base takes them out again before the next question
	 */
	public Set<Object> takeBack(Object ontology) {
		for (ResidentNode node : model.getDomainResidentNodes()) {
			Map<List<String>, Removed> ofNode = removed.get(node);
			if (ofNode == null) {
				continue;
			}
			for (RandomVariableFinding now : node.getRandomVariableFindingList()) {
				List<String> here = names(now);
				ofNode.forEach((names, one) -> one.cleared &= names.equals(here) || !arguments(names).equals(arguments(here)));
			}
		}
		InOntology in = in(ontology);
		Set<Object> back = new HashSet<Object>();
		in.aside.forEach((asRemoved, statements) -> {
			Map<List<String>, Removed> ofNode = removed.get(asRemoved.getNode());
			Removed one = ofNode == null ? null : ofNode.get(names(asRemoved));
			if (one != null && one.cleared) {
				back.addAll(statements);
				in.takenOut.remove(asRemoved);
				in.settled.remove(asRemoved);
			}
		});
		in.aside.clear();
		return back;
	}

	/** @return the names of the entities, without the value */
	private static List<String> arguments(List<String> names) {
		return names.subList(0, names.size() - 1);
	}

	/**
	 * @param ontology where a knowledge base keeps the observations
	 * @return the ones of {@link #get()} that a save has taken out of it: they aren't taken out again, so what the user puts into it
	 *         later, in another way, stays. A question still has to ask whether they hold. A knowledge base adds to this set.
	 */
	public Set<RandomVariableFinding> takenOutOf(Object ontology) {
		return in(ontology).takenOut;
	}

	/**
	 * @param ontology where a knowledge base keeps the observations
	 * @return the ones of {@link #get()} that need nothing more there, from a question or a save: a reasoner was asked and they don't
	 *         hold, or the user was told. A knowledge base adds to this set.
	 */
	public Set<RandomVariableFinding> settledIn(Object ontology) {
		return in(ontology).settled;
	}

	private InOntology in(Object ontology) {
		ontologies.removeIf(one -> one.ontology.get() == null);
		for (InOntology one : ontologies) {
			if (one.ontology.get() == ontology) {
				return one;
			}
		}
		InOntology added = new InOntology(ontology);
		ontologies.add(added);
		return added;
	}

	/**
	 * @param asRemoved one that {@link #get()} returned
	 * @return the observation that the user removed, with the objects of the model that it had. A knowledge base may keep what it
	 *         knows about an entity by the object, which a copy doesn't have.
	 */
	public RandomVariableFinding original(RandomVariableFinding asRemoved) {
		return removed.get(asRemoved.getNode()).get(names(asRemoved)).finding;
	}

	/** Forgets what a load that the user asked for has read. */
	public void forget(Collection<RandomVariableFinding> read) {
		// the individuals that are back aren't cleared any more
		clearedIndividuals.removeIf(model.getObjectEntityContainer().getListEntityInstances()::contains);
		for (RandomVariableFinding finding : read) {
			Map<List<String>, Removed> ofNode = removed.get(finding.getNode());
			if (ofNode != null) {
				ofNode.remove(names(finding));
			}
		}
	}

	/**
	 * @return the recorded observations that the model doesn't have now, with the names they had when they were removed. One that is
	 *         back keeps its record, so an Undo and a Redo need nothing else. One of a node that was deleted, or got other arguments
	 *         or states, is left out.
	 */
	public List<RandomVariableFinding> get() {
		List<RandomVariableFinding> gone = new ArrayList<RandomVariableFinding>();
		for (ResidentNode node : model.getDomainResidentNodes()) {
			Map<List<String>, Removed> ofNode = removed.get(node);
			if (ofNode == null || ofNode.isEmpty()) {
				continue;
			}
			Set<List<String>> here = new HashSet<List<String>>();
			Set<List<Object>> objects = new HashSet<List<Object>>();
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				here.add(names(finding));
				objects.add(objects(finding));
			}
			ofNode.forEach((names, one) -> {
				// the live objects too: one that was added again and renamed since is still in the model
				if (here.contains(names) || objects.contains(objects(one.finding))) {
					ontologies.forEach(in -> { // it may be removed again
						in.takenOut.remove(one.asRemoved);
						in.settled.remove(one.asRemoved);
					});
				} else if (!isRedefined(one)) {
					gone.add(one.asRemoved);
				}
			});
		}
		return gone;
	}

	/**
	 * @return what the model has now for a node and entities of which an observation was removed: added back, or with another value.
	 *         A knowledge base that writes its own file may have taken the old one out before.
	 */
	public List<RandomVariableFinding> inPlace() {
		List<RandomVariableFinding> here = new ArrayList<RandomVariableFinding>();
		for (ResidentNode node : model.getDomainResidentNodes()) {
			Map<List<String>, Removed> ofNode = removed.get(node);
			if (ofNode == null || ofNode.isEmpty()) {
				continue;
			}
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				List<String> arguments = names(finding).subList(0, finding.getArguments().length);
				if (ofNode.entrySet().stream().filter(one -> !isRedefined(one.getValue()))
						.anyMatch(one -> one.getKey().subList(0, arguments.size()).equals(arguments)
								|| Arrays.equals(one.getValue().finding.getArguments(), finding.getArguments()))) {
					here.add(finding);
				}
			}
		}
		return here;
	}

	private static List<String> names(RandomVariableFinding finding) {
		List<String> names = new ArrayList<String>();
		for (ObjectEntityInstance argument : finding.getArguments()) {
			names.add(argument.getName());
		}
		names.add(finding.getState().getName());
		return names;
	}

	private static List<Object> objects(RandomVariableFinding finding) {
		List<Object> objects = new ArrayList<Object>(Arrays.asList((Object[]) finding.getArguments()));
		objects.add(finding.getState());
		return objects;
	}

	/** An ordered entity is equal only to another ordered one, so its copy is one too. */
	private static ObjectEntityInstance copy(ObjectEntityInstance entity) {
		return entity instanceof ObjectEntityInstanceOrdereable
				? new ObjectEntityInstanceOrdereable(entity.getName(), entity.getInstanceOf()) { }
				: new ObjectEntityInstance(entity.getName(), entity.getInstanceOf());
	}

	/** The observation with entities of its own wherever a rename could change the name. */
	private RandomVariableFinding copy(RandomVariableFinding finding) {
		ObjectEntityInstance[] arguments = finding.getArguments().clone();
		for (int i = 0; i < arguments.length; i++) {
			arguments[i] = copy(arguments[i]);
		}
		Entity state = finding.getState();
		if (state instanceof ObjectEntityInstance) {
			state = copy((ObjectEntityInstance) state);
		} else if (state instanceof CategoricalStateEntity) {
			state = new CategoricalStateEntity(state.getName()) { };
		}
		return new RandomVariableFinding(finding.getNode(), arguments, state, model);
	}

	private boolean isRedefined(Removed one) {
		ResidentNode node = one.finding.getNode();
		Entity state = one.finding.getState();
		if (model.getDomainResidentNodes().stream().noneMatch(other -> other == node) || !argumentTypes(node).equals(one.arguments)
				|| NumberFindings.refusal(node, state) != null) { // a number for a node with states, or the other way round
			return true;
		}
		return !NumberFindings.isNumber(node) && !(state instanceof ObjectEntityInstance) && !(state instanceof SoftEvidenceEntity)
				&& !node.getPossibleValueListIncludingEntityInstances().contains(state);
	}

	private static List<Object> argumentTypes(ResidentNode node) {
		return node.getArgumentList().stream().map(argument -> (Object) argument.getOVariable().getValueType())
				.collect(Collectors.toList());
	}
}
