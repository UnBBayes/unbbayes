package unbbayes.controller.mebn;

import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import unbbayes.controller.INetworkMediator;
import unbbayes.io.exception.UBIOException;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.IMediatorAwareSSBNGenerator;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * The part of {@link MEBNController} that needs no window (#2959): a model with its findings, its knowledge base and
 * the algorithm that answers questions. {@link MEBNController} uses it for the classic editor; the MEBN 2.0 editor
 * uses it directly.
 * <p>
 * Whatever uses the engine holds {@link EngineLock} while the engine works. It never waits for it: when something
 * else has the engine, the method does nothing and throws {@link unbbayes.prs.mebn.ssbn.EngineBusyException}, which
 * names the holder.
 */
public class ModelController {

	private static final ResourceBundle RESOURCE = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.controller.mebn.resources.Resources.class.getName());

	private MultiEntityBayesianNetwork model;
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

	/**
	 * Uses another knowledge base, without filling it.
	 *
	 * @param knowledgeBase the knowledge base; null for a new PowerLoom one when it is needed
	 * @see #resetKnowledgeBase()
	 */
	public void setKnowledgeBase(KnowledgeBase knowledgeBase) {
		this.knowledgeBase = knowledgeBase;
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

	/** Removes every finding and every entity from the model, and empties the knowledge base. */
	public void clearFindings() {
		// held from the start: when the engine is busy, the model keeps its findings too
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			for (MFrag mfrag : model.getDomainMFragList()) {
				for (IResidentNode residentNode : mfrag.getResidentNodeList()) {
					residentNode.cleanRandomVariableFindingList();
				}
			}
			// the model keeps track of the names in use, so each entity's name goes with it
			for (ObjectEntityInstance instance : new ArrayList<ObjectEntityInstance>(
					model.getObjectEntityContainer().getListEntityInstances())) {
				model.getObjectEntityContainer().removeEntityInstance(instance);
				model.getNamesUsed().remove(instance.getName());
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
			resetKnowledgeBase();
			getKnowledgeBase().saveFindings(model, file);
		}
	}

	/**
	 * Fills the knowledge base from the model, loads a file of findings into it, and copies what it finds to the
	 * model's resident nodes. A node whose findings can't be read doesn't stop the others.
	 *
	 * @param file the file, or null for a knowledge base that isn't in a file
	 * @return true if the findings of every node were read
	 */
	public boolean loadFindings(File file) throws UBIOException, MEBNException {
		try (EngineLock.Hold hold = holdForKnowledgeBase()) {
			resetKnowledgeBase();

			long initialTime = System.currentTimeMillis();
			getKnowledgeBase().loadModule(file, true);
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
			System.out.println("Load time = " + (System.currentTimeMillis() - initialTime)
					+ "ms (with time to load on GUI)");
			return allRead;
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
		try (EngineLock.Hold hold = holdForQuery()) {
			resetKnowledgeBase();
			return generateSSBN(queries, null);
		}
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
		try (EngineLock.Hold hold = holdForQuery()) {
			ISSBNGenerator generator = getSSBNGenerator();
			if (generator instanceof IMediatorAwareSSBNGenerator) {
				((IMediatorAwareSSBNGenerator) generator).setMediator(mediator);
			}
			try {
				return newQueryService().generateSSBN(queries, getKnowledgeBase(), generator);
			} catch (Exception e) {
				throw new MEBNException(e);
			}
		}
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
}
