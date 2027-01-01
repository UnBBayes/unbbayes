package unbbayes.controller.mebn;

import java.util.TreeSet;
import java.util.Collection;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.HashSet;
import java.util.ResourceBundle;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

import unbbayes.controller.INetworkMediator;
import unbbayes.controller.exception.InvalidOperationException;
import unbbayes.io.exception.UBIOException;
import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IMultiEntityNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdRename;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.entity.exception.CategoricalStateDoesNotExistException;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.MEBNConstructionException;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.ReservedWordException;
import unbbayes.prs.mebn.exception.SecondFindingException;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;
import unbbayes.prs.mebn.kb.FindingsFile;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.CancellableSSBNGenerator;
import unbbayes.prs.mebn.ssbn.EngineBusyException;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.IMediatorAwareSSBNGenerator;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNodeUtils;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * The part of {@link MEBNController} that needs no window (#2959): a model with the commands that edit it, its
 * findings, its knowledge base and the algorithm that answers questions. {@link MEBNController} uses it for the classic editor; the MEBN 2.0 editor
 * uses it directly.
 * <p>
 * Whatever uses the engine holds {@link EngineLock} while the engine works. It never waits for it: when something
 * else has the engine, the method does nothing and throws {@link unbbayes.prs.mebn.ssbn.EngineBusyException}, which
 * names the holder.
 */
public class ModelController {

	/** The names that {@link #isFileName} takes. The classic editor's own rule is made from it. */
	public static final Pattern FILE_NAME = Pattern.compile("[a-zA-Z_][a-zA-Z_0-9]*");

	private static final ResourceBundle RESOURCE = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.controller.mebn.resources.Resources.class.getName());

	private MultiEntityBayesianNetwork model;
	/** how many of the findings that were left out a message names; more would make it taller than the screen */
	private static final int MOST_LINES = 10;
	private final Set<String> leftOut = new LinkedHashSet<String>();
	private final List<String> unusableNames = new ArrayList<String>();
	private final List<String> notRead = new ArrayList<String>();
	/** Words the file format or the knowledge base keeps for itself. */
	private final List<String> reservedWords = new MEBNFactoryImpl().getReservedWords();
	private KnowledgeBase knowledgeBase;
	private ISSBNGenerator ssbnGenerator;
	private boolean polymorphismEnabled = false;
	private boolean useSimpleSoftEvidenceInKB = false;

	/** @param model the model; its findings and entities are the ones this controller changes */
	public ModelController(MultiEntityBayesianNetwork model) {
		this.model = model;
	}

	/** @return the model */
	public MultiEntityBayesianNetwork getModel() {
		return model;
	}

	/** @param model the model to use from now on; the knowledge base is not filled until it is needed */
	public void setModel(MultiEntityBayesianNetwork model) {
		this.model = model;
	}

	/** @return the knowledge base; a new PowerLoom one the first time, if none was set */
	public KnowledgeBase getKnowledgeBase() {
		if (knowledgeBase == null) {
			try (EngineLock.Hold hold = holdForKnowledgeBase()) {
				knowledgeBase = PowerLoomKB.getNewInstanceKB();
			}
		}
		return knowledgeBase;
	}

	/** @return the knowledge base, or null if none was set or needed yet; it never makes one, unlike {@link #getKnowledgeBase()} */
	public KnowledgeBase getKnowledgeBaseInUse() {
		return knowledgeBase;
	}

	/**
	 * Uses another knowledge base, without filling it.
	 *
	 * @param knowledgeBase the knowledge base; null for a new PowerLoom one when it is needed
	 * @see #resetKnowledgeBase()
	 */
	public void setKnowledgeBase(KnowledgeBase knowledgeBase) {
		this.knowledgeBase = knowledgeBase;
		if (model != null) {
			RemovedObservations.of(model).setFactsInModel(knowledgeBase != null && knowledgeBase.keepsFactsInModel());
		}
	}

	/** Empties the knowledge base, then puts in the model, its entities and its findings. */
	public void resetKnowledgeBase() {
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			newQueryService().fillKnowledgeBase(model, getKnowledgeBase());
		}
	}

	/** Empties the knowledge base. The model keeps its findings. */
	public void clearKnowledgeBase() {
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			getKnowledgeBase().clearKnowledgeBase();
		}
	}

	/** Removes an observation that the user takes out, and records it for the knowledge base (#4947). */
	public void removeFinding(RandomVariableFinding finding) {
		RemovedObservations.of(model).record(finding);
		finding.getNode().getRandomVariableFindingList().removeIf(one -> one == finding);
	}

	/** Has the knowledge base take out what the user removed: called right before a question and before saving (#4947). */
	public void takeOutRemovedFindings() {
		List<RandomVariableFinding> removed = RemovedObservations.of(model).get();
		if (!removed.isEmpty()) {
			try (EngineLock.Hold hold = holdForKnowledgeBase()) {
				getKnowledgeBase().takeOutRemovedFindings(model, removed);
			}
		}
	}

	/** The user's Clear: removes every finding and every entity, records the findings, and empties the knowledge base. */
	public void clearFindings() {
		removeAll(true);
	}

	/** Like {@link #clearFindings()}, to put other observations in their place: nothing is recorded as removed. */
	public void emptyFindings() {
		removeAll(false);
	}

	private void removeAll(boolean record) {
		// held from the start: when the engine is busy, the model keeps its findings too
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			for (MFrag mfrag : model.getDomainMFragList()) {
				for (IResidentNode residentNode : mfrag.getResidentNodeList()) {
					if (record && residentNode instanceof ResidentNode) {
						((ResidentNode) residentNode).getRandomVariableFindingList().forEach(RemovedObservations.of(model)::clear);
					}
					residentNode.cleanRandomVariableFindingList();
				}
			}
			// the model keeps track of the names in use, so each entity's name goes with it
			for (ObjectEntityInstance instance : new ArrayList<ObjectEntityInstance>(
					model.getObjectEntityContainer().getListEntityInstances())) {
				model.getObjectEntityContainer().removeEntityInstance(instance);
				model.getNamesUsed().remove(instance.getName());
				if (record) {
					RemovedObservations.of(model).clear(instance);
				}
				Debug.println(getClass(), "Removed entity instance: " + instance);
			}
			clearKnowledgeBase();
		}
	}

	/** Writes the model, without its findings, in the knowledge base's own format. */
	public void saveGenerativeMTheory(File file) {
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			getKnowledgeBase().saveGenerativeMTheory(model, file);
		}
	}

	/** Fills the knowledge base from the model, then writes the findings. */
	public void saveFindings(File file) {
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			takeOutRemovedFindings();
			resetKnowledgeBase();
			getKnowledgeBase().takeBackCleared(model);
			getKnowledgeBase().saveFindings(model, file);
		}
	}

	/**
	 * Fills the knowledge base from the model, loads a file of findings into it, and copies what it finds to the
	 * model's resident nodes. A node whose findings can't be read doesn't stop the others.
	 * <p>
	 * The entities that the file names become part of the model. They are in that file, so a model without unsaved changes
	 * still has none after it (#3068).
	 * <p>
	 * If the model has another value for the same entities, that one stays. {@link #getLeftOut()} says so, also of two values in the file (#3873). {@link #getNotRead()}
	 * says which other lines of the file aren't in the model (#4948).
	 *
	 * @param file the file, or null for a knowledge base that isn't in a file
	 * @return true if the findings of every node were read
	 */
	public boolean loadFindings(File file) throws UBIOException, MEBNException {
		boolean changed = model.hasUnsavedChanges();
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			leftOut.clear();
			notRead.clear();
			getKnowledgeBase().takeBackClearedToLoad(model, file);
			FindingsLoad reading = readingOf(file); // before the load: it resets the knowledge base
			resetKnowledgeBase();

			long initialTime = System.currentTimeMillis();
			try {
				getKnowledgeBase().loadModule(file, true);
			} catch (RuntimeException e) {
				if (reading == null) {
					throw e;
				}
				Debug.println(getClass(), "The file is loaded without the lines that can't be read", e);
				resetKnowledgeBase();
				reading.loadWhatCanBeRead(getKnowledgeBase());
			}
			System.out.println("Load time = " + (System.currentTimeMillis() - initialTime)
					+ "ms (without time to load on GUI)");

			boolean allRead = true;
			for (ResidentNode resident : model.getDomainResidentNodes()) {
				try {
					getKnowledgeBase().fillFindings(resident);
				} catch (Exception e) {
					e.printStackTrace();
					allRead = false;
				}
			}
			List<RandomVariableFinding> read = new ArrayList<RandomVariableFinding>(); // before some are left out
			model.getDomainResidentNodes().forEach(resident -> read.addAll(resident.getRandomVariableFindingList()));
			FindingsFile lines = linesOf(file);
			keepFirstFindings(lines);
			unusableNames.clear();
			if (lines != null) {
				for (FindingsLoad.Problem problem : FindingsLoad.unusableNames(model, getKnowledgeBase(), lines)) {
					if (problem.getReason() == FindingsLoad.Reason.VARIABLE) {
						unusableNames.add(say("variableNotLoaded", problem.getDetails().get(0), problem.getObservation()));
						continue;
					}
					String name = problem.getDetails().isEmpty() ? problem.getObservation() : problem.getDetails().get(0);
					unusableNames.add(say(problem.getReason() == FindingsLoad.Reason.CANT_BE_ASKED ? "nameCantBeAsked" : "nameNotLoaded", name));
				}
			}
			if (reading != null) {
				reportNotRead(reading.getProblems(), read);
			}
			RemovedObservations.of(model).forget(read); // once nothing can fail
			System.out.println("Load time = " + (System.currentTimeMillis() - initialTime)
					+ "ms (with time to load on GUI)");
			return allRead;
		} finally {
			if (!changed) {
				model.markSaved();
			}
		}
	}

	/**
	 * @return the file as {@link #readFindings(File)} reads it, to tell what {@link #loadFindings(File)} can't; null if it can't be read
	 *         that way
	 * @throws MEBNException with a sentence for the user if the file stops making sense: nothing is loaded from it
	 */
	private FindingsLoad readingOf(File file) throws MEBNException {
		if (file == null) {
			return null;
		}
		try {
			return FindingsLoad.read(model, getKnowledgeBase(), file);
		} catch (FindingsFile.UnreadableException e) {
			throw new MEBNException(say("findingsStopMakingSense", file.getName(), String.valueOf(e.getLine())));
		} catch (UBIOException | RuntimeException e) {
			Debug.println(getClass(), "Can't tell which lines of the file can't be read", e);
		}
		return null;
	}

	/** Notes the observations of the file that the model doesn't have; other messages say the ones kept at their first value, and the names. */
	private void reportNotRead(List<FindingsLoad.Problem> problems, List<RandomVariableFinding> read) {
		Set<String> loaded = new HashSet<String>();
		Set<String> observed = new HashSet<String>(); // the same, without the values
		for (RandomVariableFinding finding : read) {
			List<String> arguments = new ArrayList<String>();
			for (ObjectEntityInstance argument : finding.getArguments()) {
				arguments.add(argument.getName());
			}
			loaded.add(new FindingsFile.Statement(0, finding.getNode().getName(), arguments, finding.getState().getName()).toString()
					.toLowerCase(Locale.ROOT));
			observed.add((finding.getNode().getName() + "(" + String.join(", ", arguments) + ")").toLowerCase(Locale.ROOT));
		}
		for (FindingsLoad.Problem problem : problems) {
			if (problem.getReason() == FindingsLoad.Reason.TWO_VALUES) {
				// kept at one of its values, getLeftOut() says so; without any, it is said here
				if (!observed.contains(problem.getObservation().toLowerCase(Locale.ROOT))) {
					notRead.add(say("findingsTwoValuesNotLoaded", problem.getObservation()));
				}
				continue;
			}
			boolean aName = !problem.getDetails().isEmpty() && problem.getDetails().get(0).equals(problem.getObservation());
			if (problem.isLeftOut() && !aName && problem.getReason() != FindingsLoad.Reason.VARIABLE && !loaded.contains(problem.getObservation().toLowerCase(Locale.ROOT))) {
				notRead.add(say("findingsLineNotLoaded", String.valueOf(problem.getLines().get(0)), problem.getObservation()));
			}
		}
	}

	/**
	 * @return sentences for the user about the lines of the file of the last {@link #loadFindings(File)} that aren't in the model (#4948);
	 *         empty if all are
	 */
	public List<String> getNotRead() {
		return Collections.unmodifiableList(new ArrayList<String>(notRead));
	}

	/**
	 * @param header the sentence that says that the file was loaded, but not all of it
	 * @return what the last {@link #loadFindings(File)} has to tell the user, one sentence per line; empty if nothing
	 */
	public String describeLoadProblems(String header) {
		List<String> lines = new ArrayList<String>();
		if (!leftOut.isEmpty() || !notRead.isEmpty()) {
			lines.add(header);
		}
		for (String part : new String[] { describeLeftOut(), describeNotRead(), describeUnusableNames() }) {
			if (!part.isEmpty()) {
				lines.add(part);
			}
		}
		return String.join("\n", lines);
	}

	/** @return what {@link #getNotRead()} says, for a message: at most ten lines, and how many more there are; empty if nothing */
	public String describeNotRead() {
		return atMostTen(notRead);
	}

	private static String atMostTen(List<String> all) {
		List<String> lines = new ArrayList<String>(all.subList(0, Math.min(MOST_LINES, all.size())));
		if (all.size() > MOST_LINES) {
			lines.add(say("findingsLeftOutMore", all.size() - MOST_LINES));
		}
		return String.join("\n", lines);
	}

	/**
	 * Reads a file of findings and compares it with the model, which stays as it was (#3388). Unlike {@link #loadFindings(File)}, it
	 * says which lines can't be used and which observations have another value here.
	 *
	 * @param file the file, or null for a knowledge base that isn't in a file
	 * @return what was read; {@link #loadFindings(FindingsLoad, FindingsLoad.Choice)} puts it into the model
	 */
	public FindingsLoad readFindings(File file) throws UBIOException {
		boolean changed = model.hasUnsavedChanges();
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			return FindingsLoad.read(model, getKnowledgeBase(), file);
		} finally {
			keepSaved(changed);
		}
	}

	/**
	 * Puts findings that were read into the model. The model must be as it was when they were read.
	 *
	 * @param load   what {@link #readFindings(File)} gave
	 * @param choice which values win where the model has another one; null only if there are none
	 */
	public void loadFindings(FindingsLoad load, FindingsLoad.Choice choice) {
		boolean changed = model.hasUnsavedChanges();
		// the engine first: when it is busy, nothing changes
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			load.apply(choice);
			if (!load.getDifferences().isEmpty()) {
				resetKnowledgeBase(); // it has the values that were read, and some may have lost
			} else if (load.hadFindings()) {
				load.complete(getKnowledgeBase()); // it has only what was read
			}
			RemovedObservations.of(model).forget(load.getRead(choice)); // after what can fail
			load.getReplaced(choice).forEach(RemovedObservations.of(model)::record);
		} finally {
			keepSaved(changed);
		}
	}

	/**
	 * Whether the knowledge base can't store a finding with a value, because it keeps the word for itself (#3388).
	 *
	 * @param value the name of a state or an entity
	 * @return true if it would refuse it; false if it stores it, or if the engine is busy and can't be asked
	 */
	public boolean refuses(String value) {
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			return getKnowledgeBase().refuses(value);
		} catch (EngineBusyException e) {
			return false;
		}
	}

	/** The entities that findings bring are in their file, so a model without unsaved changes still has none (#3068). */
	private void keepSaved(boolean changed) {
		if (!changed) {
			model.markSaved();
		}
	}

	/** @return the algorithm; Laskey's with its default settings if none was set */
	public ISSBNGenerator getSSBNGenerator() {
		if (ssbnGenerator == null) {
			LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
			parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
			parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
			parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
			parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
			ssbnGenerator = new LaskeySSBNGenerator(parameters);
		}
		return ssbnGenerator;
	}

	/** @param ssbnGenerator the algorithm; null for the default one */
	public void setSSBNGenerator(ISSBNGenerator ssbnGenerator) {
		this.ssbnGenerator = ssbnGenerator;
	}

	/**
	 * Answers a query from start to end: fills the knowledge base from the model, then generates the network. Nothing
	 * is shown, and the algorithm gets no mediator, so one that opens its own window only returns the network.
	 *
	 * @param queries what is asked
	 * @return the answer (null if the algorithm returns null)
	 * @throws MEBNException if the network can't be generated; the cause says why
	 */
	public SSBN query(List<Query> queries) throws MEBNException {
		return query(queries, null);
	}

	/**
	 * Like {@link #query(List)}, for a query that can be stopped (#2960). Filling the knowledge base has no check, so a
	 * stop asked for meanwhile takes effect right after it.
	 *
	 * @param queries   what is asked
	 * @param cancelled says whether to stop; null for never. Without effect unless {@link #isQueryCancellable()}
	 * @return the answer (null if the algorithm returns null)
	 * @throws QueryCancelledException if it stopped; the same query can be asked again
	 * @throws MEBNException if the network can't be generated; the cause says why
	 */
	public SSBN query(List<Query> queries, BooleanSupplier cancelled) throws MEBNException {
		try (EngineLock.Hold hold = holdForQuery()) {
			try {
				takeOutRemovedFindings();
				resetKnowledgeBase();
				return generateSSBN(queries, null, cancelled);
			} finally {
				// So that a model can be freed when its window is closed. The nodes are one map for the whole program, so only while the
				// engine is still held: after it, or when it was refused, they are another question's.
				SimpleSSBNNodeUtils.forgetNodes();
			}
		}
	}

	/** @return whether a query with the algorithm chosen now can be stopped (#2960) */
	public boolean isQueryCancellable() {
		ISSBNGenerator generator = getSSBNGenerator();
		return generator instanceof CancellableSSBNGenerator && ((CancellableSSBNGenerator) generator).isCancellable();
	}

	/**
	 * Generates the network from the knowledge base as it is now, without showing it.
	 *
	 * @param queries  what is asked
	 * @param mediator what an {@link IMediatorAwareSSBNGenerator} gets, or null when there is no window
	 * @return the answer (null if the algorithm returns null)
	 * @throws MEBNException if the network can't be generated; the cause says why
	 */
	public SSBN generateSSBN(List<Query> queries, INetworkMediator mediator) throws MEBNException {
		return generateSSBN(queries, mediator, null);
	}

	private SSBN generateSSBN(List<Query> queries, INetworkMediator mediator, BooleanSupplier cancelled)
			throws MEBNException {
		try (EngineLock.Hold hold = holdForQuery()) {
			ISSBNGenerator generator = getSSBNGenerator();
			if (generator instanceof IMediatorAwareSSBNGenerator) {
				((IMediatorAwareSSBNGenerator) generator).setMediator(mediator);
			}
			try {
				MEBNQueryService service = newQueryService();
				SSBN answer = service.generateSSBN(queries, getKnowledgeBase(), generator, cancelled);
				service.checkFindingsTogether(answer, getKnowledgeBase(), generator, cancelled);
				return answer;
			} catch (QueryCancelledException e) {
				throw e; // a stop, not a failure
			} catch (unbbayes.prs.mebn.ssbn.NumberNotAnsweredException e) {
				throw e; // its message is for the user
			} catch (Exception e) {
				throw new MEBNException(sentenceOf(e), e);
			}
		}
	}

	/** @return the text that somebody wrote: an exception that only wraps another one has that one's class name and text as its own */
	private static String sentenceOf(Throwable e) {
		Throwable cause = e.getCause();
		boolean onlyWraps = cause != null && (e.getMessage() == null || e.getMessage().equals(cause.toString()));
		return onlyWraps ? sentenceOf(cause) : e.getMessage() == null ? e.toString() : e.getMessage();
	}

	/** @return a service with this controller's polymorphism and soft evidence settings */
	protected MEBNQueryService newQueryService() {
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(isPolymorphismEnabled());
		service.setUseSimpleSoftEvidenceInKB(isUseSimpleSoftEvidenceInKB());
		return service;
	}

	/** @return whether nodes with the same name are treated as aliases of one another */
	public boolean isPolymorphismEnabled() {
		return polymorphismEnabled;
	}

	/** @param polymorphismEnabled see {@link #isPolymorphismEnabled()} */
	public void setPolymorphismEnabled(boolean polymorphismEnabled) {
		this.polymorphismEnabled = polymorphismEnabled;
	}

	/** @return whether soft evidence goes into the knowledge base */
	public boolean isUseSimpleSoftEvidenceInKB() {
		return useSimpleSoftEvidenceInKB;
	}

	/** @param useSimpleSoftEvidenceInKB see {@link #isUseSimpleSoftEvidenceInKB()} */
	public void setUseSimpleSoftEvidenceInKB(boolean useSimpleSoftEvidenceInKB) {
		this.useSimpleSoftEvidenceInKB = useSimpleSoftEvidenceInKB;
	}

	/**
	 * Takes the engine for a query on this model.
	 *
	 * @throws unbbayes.prs.mebn.ssbn.EngineBusyException if something else has it
	 */
	public EngineLock.Hold holdForQuery() {
		return hold("engineHolderQuery");
	}

	/**
	 * Takes the engine for work on this model's knowledge base.
	 *
	 * @throws unbbayes.prs.mebn.ssbn.EngineBusyException if something else has it
	 */
	public EngineLock.Hold holdForKnowledgeBase() {
		return hold("engineHolderKnowledgeBase");
	}

	private EngineLock.Hold hold(String key) {
		String name = model == null ? "" : model.getName();
		return EngineLock.getInstance().acquireNow(MessageFormat.format(RESOURCE.getString(key), name));
	}

	// ---- editing commands: they change the model and nothing else ----

	/**
	 * Renames the model.
	 *
	 * @throws DuplicatedNameException if something in the model has the name
	 * @throws ReservedWordException   if the file format or the knowledge base uses the word
	 */
	public void renameMTheory(String name) throws DuplicatedNameException, ReservedWordException {
		checkName(name);
		model.getNamesUsed().remove(model.getName());
		model.setName(name);
		model.getNamesUsed().add(name);
	}

	/** @return a new, empty MFrag, which becomes the current one */
	public MFrag insertMFrag() {
		// an MFrag's name is unique in the whole model
		String name = freeName("domainMFragName", model::getDomainMFragNum,
				() -> model.setDomainMFragNum(model.getDomainMFragNum() + 1), model.getNamesUsed()::contains);
		MFrag mfrag = new MFrag(name, model);
		model.getNamesUsed().add(name);
		model.addDomainMFrag(mfrag);
		return mfrag;
	}

	/**
	 * Removes an MFrag, and frees its name and those of its nodes. If it was the current one, the first of the others is,
	 * or none when it was the last.
	 */
	public void removeMFrag(MFrag mfrag) {
		MFrag current = model.getCurrentMFrag();
		Set<String> names = namesOf(mfrag); // while it still has its nodes
		model.removeDomainMFrag(mfrag); // which leaves the model with no current MFrag
		free(names);
		if (current == mfrag) {
			current = model.getDomainMFragList().isEmpty() ? null : model.getDomainMFragList().get(0);
		}
		model.setCurrentMFrag(current);
	}

	/** @return the names in use that an MFrag has: its own and its nodes', but not its variables', which only it knows */
	private static Set<String> namesOf(MFrag mfrag) {
		Set<String> names = new HashSet<String>();
		names.add(mfrag.getName());
		for (Node node : mfrag.getNodes()) {
			if (!(node instanceof OrdinaryVariable)) {
				names.add(node.getName());
			}
		}
		return names;
	}

	/** Frees the names of something that was removed, except those that something else in the model has. */
	private void free(Set<String> names) {
		Set<String> free = new HashSet<String>(names);
		free.remove(model.getName());
		for (MFrag mfrag : model.getDomainMFragList()) {
			free.removeAll(namesOf(mfrag));
		}
		for (ObjectEntity entity : model.getObjectEntityContainer().getListEntity()) {
			free.remove(entity.getName());
		}
		for (ObjectEntityInstance instance : model.getObjectEntityContainer().getListEntityInstances()) {
			free.remove(instance.getName());
		}
		for (CategoricalStateEntity state : model.getCategoricalStatesEntityContainer().getListEntity()) {
			free.remove(state.getName());
		}
		model.getNamesUsed().removeAll(free);
	}

	/** Renames an MFrag; throws as {@link #renameMTheory(String)} does. */
	public void renameMFrag(MFrag mfrag, String name) throws DuplicatedNameException, ReservedWordException {
		checkName(name);
		model.getNamesUsed().remove(mfrag.getName());
		mfrag.setName(name);
		model.getNamesUsed().add(name);
	}

	/**
	 * Adds an edge to the current MFrag.
	 *
	 * @return true
	 * @throws MEBNConstructionException if the edge isn't allowed, for example because of a cycle; the cause says why
	 */
	public boolean insertEdge(Edge edge) throws MEBNConstructionException {
		try {
			model.getCurrentMFrag().addEdge(edge);
		} catch (Exception e) {
			throw new MEBNConstructionException(e);
		}
		return true;
	}

	/**
	 * Puts a new Boolean resident node in the current MFrag.
	 *
	 * @throws MFragDoesNotExistException if there is no current MFrag
	 */
	public ResidentNode insertResidentNode(double x, double y) throws MFragDoesNotExistException {
		MFrag mfrag = currentMFrag();
		String name = freeName("residentNodeName", model::getDomainResidentNodeNum, model::plusDomainResidentNodeNum,
				model.getNamesUsed()::contains);
		ResidentNode node = new ResidentNode(name, mfrag);
		place(node, x, y);
		mfrag.addResidentNode(node);
		addBooleanAsPossibleValue(node);
		node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
		return node;
	}

	/**
	 * Puts a new input node, which is an instance of no resident node yet, in the current MFrag.
	 *
	 * @throws MFragDoesNotExistException if there is no current MFrag
	 */
	public InputNode insertInputNode(double x, double y) throws MFragDoesNotExistException {
		MFrag mfrag = currentMFrag();
		String name = freeName("inputNodeName", model::getGenerativeInputNodeNum, model::plusGenerativeInputNodeNum,
				model.getNamesUsed()::contains);
		InputNode node = new InputNode(name, mfrag);
		place(node, x, y);
		mfrag.addInputNode(node);
		return node;
	}

	/**
	 * Puts a new context node, without a formula, in the current MFrag.
	 *
	 * @throws MFragDoesNotExistException if there is no current MFrag
	 */
	public ContextNode insertContextNode(double x, double y) throws MFragDoesNotExistException {
		MFrag mfrag = currentMFrag();
		String name = freeName("contextNodeName", model::getContextNodeNum, model::plusContextNodeNul,
				model.getNamesUsed()::contains);
		ContextNode node = new ContextNode(name, mfrag);
		place(node, x, y);
		mfrag.addContextNode(node);
		return node;
	}

	/**
	 * Puts a new ordinary variable of the {@linkplain #getInitialType() initial type} in the current MFrag.
	 *
	 * @throws MFragDoesNotExistException if there is no current MFrag
	 */
	public OrdinaryVariable insertOrdinaryVariable(double x, double y) throws MFragDoesNotExistException {
		OrdinaryVariable variable = newOrdinaryVariable(currentMFrag());
		variable.setPosition(x, y);
		variable.setDescription(variable.getName());
		variable.getMFrag().addOrdinaryVariable(variable);
		return variable;
	}

	/**
	 * Whether a model with this name in it can be saved and opened again. Other names are saved without an error, and then
	 * the file can't be read (#3243).
	 *
	 * @return whether it has only letters without accents, digits and _, and doesn't start with a digit
	 */
	public static boolean isFileName(String name) {
		return name != null && FILE_NAME.matcher(name).matches();
	}

	private static void checkFileName(Node node) {
		if (!isFileName(node.getName())) {
			throw new IllegalArgumentException("A file can't have a node with this name: " + node.getName());
		}
	}

	/** Puts a plug-in's node in the MFrag, or leaves nothing of it behind if the node refuses. */
	private void addPluginNode(IMEBNPluginNode plugin, Node node, MFrag mfrag, double x, double y)
			throws MFragDoesNotExistException {
		Set<String> names = new HashSet<String>(model.getNamesUsed());
		boolean added = false;
		try {
			node.setPosition(x, y);
			mfrag.addNode(node);
			plugin.onAddToMFrag(mfrag);
			checkFileName(node); // only now, because it may have taken another name
			added = true;
		} finally {
			if (!added) {
				mfrag.takeOut(node);
				model.getNamesUsed().retainAll(names);
			}
		}
	}

	/**
	 * Puts a node that was made elsewhere, such as in a plug-in, in the current MFrag. A resident node keeps its name,
	 * which must be free. A plug-in's node is told of its MFrag, and may take another name then. If anything is thrown, the
	 * model is as it was.
	 *
	 * @param node a node that is in no MFrag yet. MEBN's own nodes must be made for the current MFrag
	 * @throws IllegalArgumentException   if it was made for another one, or {@link #isFileName} refuses its name
	 * @throws MFragDoesNotExistException if there is no current MFrag
	 * @throws DuplicatedNameException    if something in the model, or for a variable in the MFrag, has the name
	 * @throws ReservedWordException      if the file format or the knowledge base uses the word
	 */
	public void addNode(Node node, double x, double y)
			throws MFragDoesNotExistException, DuplicatedNameException, ReservedWordException {
		MFrag mfrag = currentMFrag();
		if (node instanceof IMEBNPluginNode) {
			addPluginNode((IMEBNPluginNode) node, node, mfrag, x, y);
			return;
		}
		if (node instanceof IMultiEntityNode && ((IMultiEntityNode) node).getMFrag() != mfrag
				|| node instanceof OrdinaryVariable && ((OrdinaryVariable) node).getMFrag() != mfrag) {
			throw new IllegalArgumentException(node + " was made for another MFrag than " + mfrag);
		}
		checkFileName(node);
		if (node instanceof OrdinaryVariable) {
			if (mfrag.getOrdinaryVariableByName(node.getName()) != null) {
				throw new DuplicatedNameException(node.getName());
			}
			checkReservedWord(node.getName());
			node.setPosition(x, y);
			mfrag.addOrdinaryVariable((OrdinaryVariable) node);
			return;
		}
		checkName(node.getName());
		String description = node.getDescription();
		place(node, x, y);
		if (description != null && !description.isEmpty()) {
			node.setDescription(description); // it came with its own
		}
		if (node instanceof ResidentNode) {
			mfrag.addResidentNode((ResidentNode) node);
		} else if (node instanceof InputNode) {
			mfrag.addInputNode((InputNode) node);
		} else if (node instanceof ContextNode) {
			mfrag.addContextNode((ContextNode) node);
		} else {
			mfrag.addNode(node);
		}
	}

	/** Adds an ordinary variable to the current MFrag, with no position or description of its own. */
	public OrdinaryVariable addOrdinaryVariable() {
		OrdinaryVariable variable = newOrdinaryVariable(model.getCurrentMFrag());
		variable.getMFrag().addOrdinaryVariable(variable);
		return variable;
	}

	/** A variable's name is unique in its MFrag only, so it isn't one of the model's names in use. */
	private OrdinaryVariable newOrdinaryVariable(MFrag mfrag) {
		String name = freeName("ordinaryVariableName", mfrag::getOrdinaryVariableNum, mfrag::plusOrdinaryVariableNum,
				used -> mfrag.getOrdinaryVariableByName(used) != null);
		return new OrdinaryVariable(name, getInitialType(), mfrag);
	}

	/**
	 * Removes a node or an edge from the model, and frees the node's name if nothing else has it. Something that isn't one of MEBN's own
	 * nodes, such as a plug-in's, is removed from the current MFrag. Anything else is ignored.
	 */
	public void delete(Object selected) {
		if (selected instanceof ContextNode) {
			((ContextNode) selected).delete();
		} else if (selected instanceof IResidentNode) {
			((IResidentNode) selected).delete();
		} else if (selected instanceof InputNode) {
			((InputNode) selected).delete();
		} else if (selected instanceof OrdinaryVariable) {
			((OrdinaryVariable) selected).delete();
			return; // its name was never one of the model's
		} else {
			if (selected instanceof Edge) {
				model.getCurrentMFrag().removeEdge((Edge) selected);
			} else if (selected instanceof Node) {
				model.getCurrentMFrag().removeNode((Node) selected);
			}
			return;
		}
		free(Collections.singleton(((Node) selected).getName()));
	}

	/**
	 * Does the same as {@link #renameResidentNodeAndTables}, for callers that have no user to tell about tables that keep the old name.
	 *
	 * @throws DuplicatedNameException if something in the model has the name
	 * @throws ReservedWordException   if the file format or the knowledge base uses the word
	 */
	public void renameResidentNode(ResidentNode resident, String name) throws DuplicatedNameException, ReservedWordException {
		renameResidentNodeAndTables(resident, name);
	}

	/**
	 * Renames a resident node. With {@linkplain #isPolymorphismEnabled() polymorphism}, a name another resident node
	 * has is allowed: the node gets its MFrag's name in front of it, and becomes an alias of the other one.
	 * <p>
	 * The tables, formulas and input nodes that name the node get the new name too (#3253).
	 *
	 * @return the tables that changed, and those that keep the old name because it can't be changed there safely: tell the user
	 * @throws DuplicatedNameException if something in the model has the name
	 * @throws ReservedWordException   if the file format or the knowledge base uses the word
	 */
	public LpdRename renameResidentNodeAndTables(ResidentNode resident, String name)
			throws DuplicatedNameException, ReservedWordException {
		ResidentNode existing = isPolymorphismEnabled() ? model.getDomainResidentNode(name) : null;
		if (existing != null) {
			name = resident.getMFrag().getName() + SaverPrOwlIO.SCOPE_SEPARATOR + name;
			checkName(name);
			existing.addEquivalentNode(resident);
		} else if (!isPolymorphismEnabled()) {
			checkName(name);
		}
		LpdRename tables = new LpdRename(resident, name); // all of it is known before anything changes
		model.getNamesUsed().remove(resident.getName());
		resident.setName(name);
		model.getNamesUsed().add(name);
		tables.apply();
		showNewName(resident);
		return tables;
	}

	/** Shows a node's or variable's new name in the formulas and input nodes. */
	private void showNewName(Node renamed) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				if (context.getFormulaTree() != null) {
					context.getFormulaTree().updateName(renamed);
					context.updateLabel(); // a variable can be an argument in the formula too
				}
			}
			for (InputNode input : mfrag.getInputNodeList()) {
				input.updateLabel();
			}
		}
	}

	/**
	 * Does the same as {@link #renameOrdinaryVariableAndTables}, for callers that have no user to tell about tables that keep the old
	 * name.
	 *
	 * @throws DuplicatedNameException if the MFrag has a variable with the name, or both the name and
	 *                                 <code>MFrag.name</code> are in use in the model
	 * @throws ReservedWordException   if the file format or the knowledge base uses the word
	 */
	public void renameOrdinaryVariable(OrdinaryVariable variable, String name)
			throws DuplicatedNameException, ReservedWordException {
		renameOrdinaryVariableAndTables(variable, name);
	}

	/**
	 * Renames an ordinary variable. The tables, formulas and input nodes of its MFrag that name it get the new name too (#3472).
	 *
	 * @return the tables that changed, and those that keep the old name because it can't be changed there safely: tell the user
	 * @throws DuplicatedNameException if the MFrag has a variable with the name, or both the name and
	 *                                 <code>MFrag.name</code> are in use in the model
	 * @throws ReservedWordException   if the file format or the knowledge base uses the word
	 */
	public LpdRename renameOrdinaryVariableAndTables(OrdinaryVariable variable, String name)
			throws DuplicatedNameException, ReservedWordException {
		if (variable.getMFrag().getOrdinaryVariableByName(name) != null) {
			throw new DuplicatedNameException(name);
		}
		try {
			checkName(name);
		} catch (DuplicatedNameException e) {
			// PR-OWL usually supports "MFragName.OVName" as well
			checkName(variable.getMFrag().getName() + "." + name);
		}
		LpdRename tables = new LpdRename(variable, name); // all of it is known before anything changes
		variable.setName(name);
		variable.updateLabel();
		tables.apply();
		showNewName(variable);
		return tables;
	}

	/** Changes the type of an ordinary variable, and its label with it. */
	public void setOrdinaryVariableType(OrdinaryVariable variable, Type type) {
		variable.setValueType(type);
		variable.updateLabel();
	}

	/**
	 * The type a new ordinary variable gets.
	 *
	 * @return the first entity type that is neither built in nor the root of the entities; the default type if there
	 *         is none
	 */
	public Type getInitialType() {
		TypeContainer types = model.getTypeContainer();
		ObjectEntityContainer entities = model.getObjectEntityContainer(); // knows which entity is the root
		if (types == null || entities == null || types.getListOfTypes() == null) {
			return TypeContainer.getDefaultType();
		}
		for (Type type : types.getListOfTypes()) {
			if (type != null && !type.equals(TypeContainer.typeBoolean) && !type.equals(TypeContainer.typeCategoryLabel)
					&& !type.equals(TypeContainer.typeLabel) && !isRootType(type, entities)) {
				return type;
			}
		}
		return TypeContainer.getDefaultType();
	}

	private static boolean isRootType(Type type, ObjectEntityContainer entities) {
		for (Object entity : type.getIsTypeOfList()) {
			if (entity instanceof ObjectEntity) {
				List<ObjectEntity> parents = entities.getParentsOfObjectEntity((ObjectEntity) entity);
				if (parents == null || parents.isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Adds a new state to a resident node.
	 *
	 * @throws DuplicatedNameException if something in the model has the name
	 * @throws ReservedWordException   if the file format or the knowledge base uses the word
	 */
	public StateLink addPossibleValue(ResidentNode resident, String name)
			throws DuplicatedNameException, ReservedWordException {
		checkCanHaveStates(resident); // first, so that a refused state leaves no name behind
		checkName(name);
		CategoricalStateEntity value = model.getCategoricalStatesEntityContainer().createCategoricalEntity(name);
		model.getNamesUsed().add(name);
		StateLink link = resident.addPossibleValueLink(value);
		value.addNodeToListIsPossibleValueOf(resident);
		return link;
	}

	/**
	 * Adds a state the model already has, or an entity, to a resident node.
	 *
	 * @return the link to the state, or null if the node had it
	 */
	public StateLink addPossibleValue(ResidentNode resident, Entity state) {
		if (resident.hasPossibleValue(state)) {
			return null;
		}
		StateLink link = resident.addPossibleValueLink(state);
		state.addNodeToListIsPossibleValueOf(resident);
		return link;
	}

	private static void checkCanHaveStates(ResidentNode resident) {
		if (resident.getNumber() != null) {
			throw new IllegalStateException(resident.getName() + " is a number, so it can't have states.");
		}
	}

	/**
	 * Makes a resident node a number, or changes the number that it is (#2595). Its states go away, and so do the findings of
	 * {@link NumberFindings#thatDoNotFit}: ask the user first. Its table stays as it is.
	 */
	public void makeNumber(ResidentNode resident, NodeNumber number) {
		removeFindings(resident, NumberFindings.thatDoNotFit(resident, number));
		removeStates(resident);
		resident.setNumber(number);
	}

	/** Makes a number a node with states again, which has none yet. Its findings go away, because all of them are numbers. */
	public void makeNodeWithStates(ResidentNode resident) {
		removeFindings(resident, NumberFindings.thatDoNotFit(resident, null));
		resident.setNumber(null);
		resident.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES); // the first state decides, as in a new node
	}

	private static void removeFindings(ResidentNode resident, List<RandomVariableFinding> findings) {
		for (RandomVariableFinding finding : findings) {
			resident.removeRandomVariableFinding(finding);
		}
	}

	private static void removeStates(ResidentNode resident) {
		for (StateLink link : resident.getPossibleValueLinkList()) {
			link.getState().removeNodeFromListIsPossibleValueOf(resident);
		}
		resident.removeAllPossibleValues();
	}

	/** Adds false, true and absurd to a resident node, in this order. */
	public void addBooleanAsPossibleValue(IResidentNode resident) {
		resident.addPossibleValueLink(model.getBooleanStatesEntityContainer().getFalseStateEntity());
		resident.addPossibleValueLink(model.getBooleanStatesEntityContainer().getTrueStateEntity());
		resident.addPossibleValueLink(model.getBooleanStatesEntityContainer().getAbsurdStateEntity());
	}

	/** @return whether the model has a state with this name */
	public boolean existsPossibleValue(String name) {
		try {
			model.getCategoricalStatesEntityContainer().getCategoricalState(name);
			return true;
		} catch (CategoricalStateDoesNotExistException e) {
			return false;
		}
	}

	/** @param parent the new entity's parent, or null for the root */
	public ObjectEntity createObjectEntity(ObjectEntity parent) throws TypeException {
		ObjectEntityContainer entities = model.getObjectEntityContainer();
		String name = freeName("entityName", entities::getEntityNum,
				() -> entities.setEntityNum(entities.getEntityNum() + 1), model.getNamesUsed()::contains);
		ObjectEntity entity = entities.createObjectEntity(name, parent);
		model.getNamesUsed().add(name);
		return entity;
	}

	/**
	 * Renames an entity. If another entity has the name, this one is removed, and the one with that name gets its parents.
	 *
	 * @return true if the entity was renamed, false if it was removed
	 * @throws TypeAlreadyExistsException if something else has the name, such as an MFrag, a node or an entity's instance;
	 *                                    the model is as before (#3596)
	 * @throws ReservedWordException if the file format or the knowledge base uses the word
	 */
	public boolean renameObjectEntity(ObjectEntity entity, String name)
			throws TypeAlreadyExistsException, ReservedWordException {
		ObjectEntityContainer entities = model.getObjectEntityContainer();
		checkReservedWord(name);
		if (model.getNamesUsed().contains(name) && entities.getObjectEntityByName(name) == null) {
			throw new TypeAlreadyExistsException(name);
		}
		model.getNamesUsed().remove(entity.getName());
		if (!model.getNamesUsed().contains(name)) {
			model.getNamesUsed().add(name);
			entities.renameEntity(entity, name);
			return true;
		}
		for (ObjectEntity parent : entities.getParentsOfObjectEntity(entity)) {
			try {
				entities.createObjectEntity(name, parent);
			} catch (TypeException e) {
				e.printStackTrace();
			}
		}
		try {
			entities.removeEntity(entity);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return false;
	}

	/** Removes an entity with the ones below it, and frees their names. */
	public void removeObjectEntity(ObjectEntity entity) throws Exception {
		List<ObjectEntity> removed = model.getObjectEntityContainer().getDescendantsAndSelf(entity);
		List<ObjectEntityInstance> instances = new ArrayList<ObjectEntityInstance>();
		removed.forEach(one -> instances.addAll(one.getInstanceList()));
		model.getObjectEntityContainer().removeEntity(entity); // its type goes with it
		removeFindingsAbout(instances);
		for (ObjectEntity one : removed) {
			model.getNamesUsed().remove(one.getName());
		}
	}

	/**
	 * Adds an instance to an entity. One it already has stays as it is.
	 *
	 * @throws InvalidOperationException if the entity's instances have an order, or another entity has an instance with the name
	 * @throws ReservedWordException     if the file format or the knowledge base uses the word
	 * @see #createOrderableEntityInstance(ObjectEntity, String, ObjectEntityInstanceOrdereable)
	 */
	public void createEntityInstance(ObjectEntity entity, String name)
			throws InvalidOperationException, ReservedWordException {
		if (entity.isOrdereable()) {
			throw new InvalidOperationException();
		}
		checkEntityName(name);
		ObjectEntityInstance existing = model.getObjectEntityContainer().getEntityInstanceByName(name);
		if (existing != null) {
			if (existing.getInstanceOf() != entity) {
				// one of the two would be lost, and questions would get wrong numbers (#4413)
				throw new InvalidOperationException(
						say("sharedEntityName", existing.getName(), existing.getInstanceOf().getName(), entity.getName()));
			}
			Debug.println(getClass(), existing + " is already present in " + entity);
			return;
		}
		try {
			addInstance(entity.addInstance(name));
		} catch (TypeException e) {
			e.printStackTrace();
		} catch (EntityInstanceAlreadyExistsException e) {
			e.printStackTrace();
		}
	}

	/**
	 * Adds an instance to an entity whose instances have an order.
	 *
	 * @param previous the instance before the new one, or null if the new one is the first
	 * @throws InvalidOperationException            if the entity's instances have no order
	 * @throws EntityInstanceAlreadyExistsException if the model has an instance with the name
	 * @throws ReservedWordException                if the file format or the knowledge base uses the word
	 */
	public void createOrderableEntityInstance(ObjectEntity entity, String name, ObjectEntityInstanceOrdereable previous)
			throws EntityInstanceAlreadyExistsException, InvalidOperationException, ReservedWordException {
		if (!entity.isOrdereable()) {
			throw new InvalidOperationException();
		}
		checkEntityName(name);
		if (model.getObjectEntityContainer().getEntityInstanceByName(name) != null) {
			throw new EntityInstanceAlreadyExistsException();
		}
		try {
			// with no order to add it to, it gets none either, and the user is still told so (#3550)
			boolean unordered = ObjectEntityInstanceOrdereable.withoutPrevious(entity).size() > 1;
			ObjectEntityInstanceOrdereable instance = (ObjectEntityInstanceOrdereable) entity.addInstance(name);
			if (previous != null && !unordered) {
				instance.setPrev(previous);
				previous.setProc(instance);
			}
			addInstance(instance);
		} catch (TypeException e) {
			e.printStackTrace();
		} catch (EntityInstanceAlreadyExistsException e) {
			e.printStackTrace();
		}
	}

	private void addInstance(ObjectEntityInstance instance) throws EntityInstanceAlreadyExistsException {
		model.getObjectEntityContainer().addEntityInstance(instance);
		model.getNamesUsed().add(instance.getName());
		RemovedObservations.of(model).recordNew(instance); // not the one that was deleted under this name (#5107)
	}

	/**
	 * Renames an instance.
	 *
	 * @throws EntityInstanceAlreadyExistsException if the model has an instance with the name
	 * @throws ReservedWordException                if the file format or the knowledge base uses the word
	 */
	public void renameEntityInstance(ObjectEntityInstance instance, String name)
			throws EntityInstanceAlreadyExistsException, ReservedWordException {
		checkEntityName(name);
		ObjectEntityInstance known = model.getObjectEntityContainer().getEntityInstanceByName(name);
		if (known != null && known != instance) { // its own name in small or capital letters is found too
			throw new EntityInstanceAlreadyExistsException();
		}
		model.getNamesUsed().remove(instance.getName());
		instance.setName(name);
		model.getNamesUsed().add(name);
	}

	/** Removes the observations that name one of the instances: they would name something that isn't there (#5107). */
	private void removeFindingsAbout(Collection<ObjectEntityInstance> gone) {
		// by name, which no two share: a name typed in the classic window makes an instance of its own
		Set<String> names = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
		gone.forEach(one -> names.add(one.getName()));
		Predicate<Object> isGone = one -> one instanceof ObjectEntityInstance && names.contains(((ObjectEntityInstance) one).getName());
		for (ResidentNode node : model.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : new ArrayList<RandomVariableFinding>(node.getRandomVariableFindingList())) {
				if (isGone.test(finding.getState()) || Arrays.stream(finding.getArguments()).anyMatch(isGone)) {
					removeFinding(finding);
				}
			}
		}
	}

	/**
	 * Removes an instance and the observations that name it, and frees its name.
	 *
	 * @see #removeOrderableEntityInstance(ObjectEntityInstanceOrdereable)
	 */
	public void removeEntityInstance(ObjectEntityInstance instance) {
		removeFindingsAbout(Collections.singletonList(instance));
		RemovedObservations.of(model).record(instance); // a Clear doesn't come here, so it deletes nothing from an ontology
		model.getObjectEntityContainer().removeEntityInstance(instance);
		model.getNamesUsed().remove(instance.getName());
	}

	/** Removes an instance that has an order: the ones before and after it become neighbours. */
	public void removeOrderableEntityInstance(ObjectEntityInstanceOrdereable instance) {
		ObjectEntityInstanceOrdereable.removeEntityInstanceOrdereableReferences(instance);
		removeEntityInstance(instance);
	}

	/**
	 * Adds a finding to a resident node: its value for these arguments. The same finding again changes nothing.
	 *
	 * @throws SecondFindingException if the node has another value for these arguments, of whatever kind. It stays, and has to be
	 *                                removed first (#3873)
	 */
	public void addFinding(ResidentNode resident, ObjectEntityInstance[] arguments, Entity state) {
		RandomVariableFinding finding = new RandomVariableFinding(resident, arguments, state, model);
		RandomVariableFinding first = findingAbout(resident.getRandomVariableFindingList(), arguments);
		if (first == null) {
			resident.addRandomVariableFinding(finding);
		} else if (!isSameValue(first.getState(), state)) {
			String about = entitiesOf(first);
			throw new SecondFindingException(first.getState() instanceof SoftEvidenceEntity
					? about.isEmpty() ? RESOURCE.getString("findingUncertainAlone") : say("findingUncertain", about)
					: about.isEmpty() ? say("findingAlreadyAlone", first.getState()) : say("findingAlready", about, first.getState()), first);
		}
	}

	/** @return the first of the findings about these arguments; null if there is none */
	private static RandomVariableFinding findingAbout(List<RandomVariableFinding> findings, ObjectEntityInstance[] arguments) {
		for (RandomVariableFinding finding : findings) {
			if (Arrays.equals(finding.getArguments(), arguments)) {
				return finding;
			}
		}
		return null;
	}

	/** Uncertain findings are equal if they have the same name, so their numbers and their kind have to be compared, too. */
	private static boolean isSameValue(Entity one, Entity other) {
		if (one instanceof SoftEvidenceEntity && other instanceof SoftEvidenceEntity) {
			SoftEvidenceEntity first = (SoftEvidenceEntity) one, second = (SoftEvidenceEntity) other;
			return first.getLikelihoodExtractor() == second.getLikelihoodExtractor()
					&& first.getSoftEvidence().equals(second.getSoftEvidence());
		}
		return !(one instanceof SoftEvidenceEntity) && !(other instanceof SoftEvidenceEntity) && one.equals(other);
	}

	/**
	 * Leaves each node with one finding about the same entities, the first one, and notes the others for {@link #getLeftOut()}.
	 *
	 * @param source the lines of the file that was loaded; null if there are none
	 */
	private void keepFirstFindings(FindingsFile source) {
		for (ResidentNode resident : model.getDomainResidentNodes()) {
			List<RandomVariableFinding> all = resident.getRandomVariableFindingList();
			// by the names of the entities, which is how the entities are compared; a file can bring tens of thousands of findings
			Map<List<String>, RandomVariableFinding> firsts = new LinkedHashMap<List<String>, RandomVariableFinding>();
			for (RandomVariableFinding finding : all) {
				RandomVariableFinding first = firsts.putIfAbsent(namesOf(finding), finding);
				if (first != null && !isSameValue(first.getState(), finding.getState())) {
					noteLeftOut(first, valueOf(finding));
				}
			}
			if (firsts.size() < all.size()) {
				all.clear();
				all.addAll(firsts.values());
			}
			if (source != null) { // of two lines, the knowledge base gives only the one that it kept
				for (Map.Entry<RandomVariableFinding, List<String>> several : FindingsLoad.severalValues(source, all).entrySet()) {
					for (String value : several.getValue()) {
						if (!value.equalsIgnoreCase(several.getKey().getState().getName())) {
							StateLink known = resident.getPossibleValueByName(value);
							noteLeftOut(several.getKey(), known == null ? value : known.getState().getName());
						}
					}
				}
			}
		}
	}

	private void noteLeftOut(RandomVariableFinding counts, String value) {
		leftOut.add(say("findingLeftOut", counts.getNode().getName() + "(" + entitiesOf(counts) + ")", valueOf(counts), value));
	}

	/** @return the lines of the file; null if it has none that can be read. Then it is loaded all the same, as always */
	private FindingsFile linesOf(File file) {
		try {
			return file == null ? null : getKnowledgeBase().readFindings(file);
		} catch (UBIOException e) {
			Debug.println(getClass(), "Can't tell whether the file has two values for the same entities", e);
			return null;
		}
	}

	/**
	 * @return what the last {@link #loadFindings(File)} left out because a node had another value for the same entities, in sentences
	 *         for the user that say which one counts; empty if nothing
	 */
	public List<String> getLeftOut() {
		return Collections.unmodifiableList(new ArrayList<String>(leftOut));
	}

	/**
	 * @return sentences for the user about the entities of the last {@link #loadFindings(File)} whose names can't be used (#4424): at most ten, and
	 *         how many more there are; empty if all can
	 */
	public String describeUnusableNames() {
		List<String> lines = new ArrayList<String>(unusableNames.subList(0, Math.min(MOST_LINES, unusableNames.size())));
		if (unusableNames.size() > MOST_LINES) {
			lines.add(say("findingsLeftOutMore", unusableNames.size() - MOST_LINES));
		}
		return String.join("\n", lines);
	}

	/** @return what {@link #getLeftOut()} says, for a message: at most ten lines, and how many more there are; empty if nothing was left out */
	public String describeLeftOut() {
		List<String> all = getLeftOut();
		List<String> lines = new ArrayList<String>(all.subList(0, Math.min(MOST_LINES, all.size())));
		if (all.size() > MOST_LINES) {
			lines.add(say("findingsLeftOutMore", all.size() - MOST_LINES));
		}
		return String.join("\n", lines);
	}

	private static String valueOf(RandomVariableFinding finding) {
		return finding.getState() instanceof SoftEvidenceEntity ? RESOURCE.getString("findingUncertainValue") : finding.getState().getName();
	}

	private static String entitiesOf(RandomVariableFinding finding) {
		return String.join(", ", namesOf(finding));
	}

	private static List<String> namesOf(RandomVariableFinding finding) {
		List<String> names = new ArrayList<String>();
		for (ObjectEntityInstance entity : finding.getArguments()) {
			names.add(entity.getName());
		}
		return names;
	}

	private static String say(String key, Object... words) {
		return MessageFormat.format(RESOURCE.getString(key), words);
	}

	private MFrag currentMFrag() throws MFragDoesNotExistException {
		if (model.getCurrentMFrag() == null) {
			throw new MFragDoesNotExistException(RESOURCE.getString("withoutMFrag"));
		}
		return model.getCurrentMFrag();
	}

	/** Gives a new node its place and description, and marks its name as used. */
	private void place(Node node, double x, double y) {
		model.getNamesUsed().add(node.getName());
		node.setPosition(x, y);
		node.setDescription(node.getName());
	}

	/** @return the text of a resource key with the first number that makes a name nobody has */
	private static String freeName(String key, IntSupplier number, Runnable nextNumber, Predicate<String> isUsed) {
		while (true) {
			String name = RESOURCE.getString(key) + number.getAsInt();
			if (!isUsed.test(name)) {
				return name;
			}
			nextNumber.run();
		}
	}

	/** Refuses a name that something in the model has, or that a script reads as something else. */
	public void checkName(String name) throws DuplicatedNameException, ReservedWordException {
		if (model.getNamesUsed().contains(name)) {
			throw new DuplicatedNameException(name);
		}
		checkReservedWord(name);
	}

	/** A name for an entity: reserved words, and names that the knowledge base or a question can't use (#4424). */
	private void checkEntityName(String name) throws ReservedWordException {
		checkReservedWord(name);
		// adding or renaming an entity doesn't wait for the engine: while it is busy, a load names the name later
		// PowerLoom takes class and STELLA without refusing them, and an entity of that name comes back from a saved file as another one
		if ("class".equalsIgnoreCase(name) || "stella".equalsIgnoreCase(name) || !FindingsLoad.canBeAsked(name) || refuses(name)) {
			throw new ReservedWordException(name);
		}
	}

	private void checkReservedWord(String name) throws ReservedWordException {
		if (reservedWords.contains(name)) {
			throw new ReservedWordException(name);
		}
	}
}
