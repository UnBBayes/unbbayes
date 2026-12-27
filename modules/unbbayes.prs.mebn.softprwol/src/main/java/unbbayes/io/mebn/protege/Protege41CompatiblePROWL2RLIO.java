package unbbayes.io.mebn.protege;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.function.BooleanSupplier;

import org.osgi.framework.BundleException;
import org.protege.editor.core.ProtegeApplication;
import org.protege.editor.core.ProtegeManager;
import org.protege.editor.core.editorkit.EditorKit;
import org.protege.editor.owl.OWLEditorKit;
import org.protege.editor.owl.model.OWLModelManager;
import org.protege.editor.owl.model.inference.ProtegeOWLReasonerInfo;
import org.protege.editor.owl.model.inference.ReasonerStatus;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.mebn.MebnIO;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.io.mebn.owlapi.ReadingWarnings;
import unbbayes.io.mebn.prowl2rl.IPROWL2RLModelUser;
import unbbayes.io.mebn.prowl2rl.OWLAPICompatiblePROWL2RLIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ontology.owlapi.OWLAPIObjectEntityContainer;
import unbbayes.prs.mebn.ontology.protege.IBundleLauncher;
import unbbayes.prs.mebn.ontology.protege.OWLClassExpressionParserFacade;
import unbbayes.prs.mebn.ontology.protege.ProtegeBundleLauncher;
import unbbayes.util.Debug;

/**
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com), based on code of class 
 *         Protege41CompatiblePROWL2IO, by Shou Matsumoto (cardialfly@gmail.com). 
 */

public class Protege41CompatiblePROWL2RLIO extends OWLAPICompatiblePROWL2RLIO{
	private long maximumBuzyWaitingCount = 300;
	private long sleepTimeWaitingReasonerInitialization = 8000;
	
	private IBundleLauncher protegeBundleLauncher;

	/** Tells whether the reasoner of the file opened last has failed; null before the first one (#4220). */
	private ReasonerFailure reasonerFailure;

	/** How often, in milliseconds, the reasoner's status is read while waiting for it (#2694). */
	static final long REASONER_POLL_MILLIS = 25;
	
	/**
	 * This is public just to enable plug-in compatibility
	 * @deprecated
	 */
	protected Protege41CompatiblePROWL2RLIO() {
		this.setToInitializeReasoner(true);
	}
	
	/**
	 * Default constructor method.
	 * @return
	 */
	public static MebnIO newInstance() {
		return new Protege41CompatiblePROWL2RLIO();
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.OWLAPICompatiblePROWL2IO#loadMebn(java.io.File)
	 */
	public MultiEntityBayesianNetwork loadMebn(File file) throws IOException,
			IOMebnException {
		
		this.refuseOtherFormat(file); // before Protege asks for its definitions
		
		OWLEditorKit kit = null;	// kit to extract ontology and fill storage implementor (of mebn)
		
		Debug.println("Load MEBN");
		
		try {
			
			kit = this.startProtegeEditorKit(file.toURI());
			if (kit == null) {
				System.err.println("Could not open Protege");
				return null;
			}
			
			// indicate the super class to use the ontology loaded by protege
			this.setLastOWLOntology(kit.getOWLModelManager().getActiveOntology());
			OWLAPIObjectEntityContainer.joinDividedClasses(this.getLastOWLOntology()); // before the reasoner starts (#3598)

			//For the constructor, yes. 
			if (isToInitializeReasoner()) {
				// Check if reasoner is set up. Set it as the reasoner to use for I/O operation
				// null if it isn't ready: then this file is read without it, never with the reasoner of an earlier file
				AddressesWithAccents.allow();
				this.reasonerFailure = ReasonerFailure.watch(kit);
				try {
					this.setLastOWLReasoner(this.setupOWLReasoner(kit.getOWLModelManager()));
				} finally {
					this.reasonerFailure.stopWatching();
				}
			} else {
				// explicitly indicate that we don't want to use reasoners
				this.setLastOWLReasoner(null);
			}
			
			try {
				Debug.println(this.getClass(), "Ontology loaded by Protege : " + kit.getOWLModelManager().getActiveOntology());
			} catch (Throwable t) {
				t.printStackTrace();
			}
		} catch (Throwable e) {
			e.printStackTrace();
			System.err.println("Could not use protege's ontology loader. Using OWLAPI instead...");
			return super.loadMebn(file);
		}
		
		// update and initialize the parser of manchester owl syntax expressions (so that owl reasoners can be used for string expressions)
		this.setOwlClassExpressionParserDelegator(OWLClassExpressionParserFacade.getInstance(kit.getOWLModelManager()));
		
		// extract default name
		String defaultMEBNName = "MEBN";
		
		try {
			defaultMEBNName = extractName(getLastOWLOntology());
//			defaultMEBNName = this.getLastOWLOntology().getOntologyID().getOntologyIRI().getFragment();
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		// load mebn using the super class
		MultiEntityBayesianNetwork ret = getMEBNFactory().createMEBN(defaultMEBNName);	// instantiate using temporary name
		
		try {
			super.loadMEBNFromOntology(ret, getLastOWLOntology(), getLastOWLReasoner());					// populate MEBN including its name
		} catch (RuntimeException e) {
			e.printStackTrace();
			Debug.println(getClass(), "Could not load MTheory, but since we loaded the ontology, we will display it...");
		}
		if (this.reasonerFailed()) {
			this.readingWarnings.add(ReadingWarnings.NO_REASONER, this.reasonerFailure.getMessage()); // after the reading, which starts with an empty list
		}
		
		// fill mebn with protege's storage implementor if we could load protege previously
		if (kit != null) {
			// set storage implementor as the protege's decorator
			try {
				ret.setStorageImplementor(ProtegeStorageImplementorDecorator.newInstance(kit));
			} catch (Exception e) {
				e.printStackTrace();
				System.err.println("Could not update storage implementor.");
			}
			try {
				Debug.println(this.getClass(), "Storage implementor set to protege editor kit: " + kit);
			} catch (Throwable t) {
				t.printStackTrace();
			}
		}
		
		return ret;
	}

	/**
	 * Hands the PR-OWL 2 RL definitions mapper to {@link ProtegeManager} for the editor kits it creates, keyed by
	 * the PR-OWL 2 RL IRI, so that the mapper of the next file opened, a new object with the same mapping, takes
	 * the place of this one instead of piling up (#2236). A Protégé plug-in older than that method gets the
	 * mapper as before.
	 */
	void registerProwl2RLIRIMapper() {
		try {
			ProtegeManager.addIRIMapperForNewEditorKits(this.getProwl2DefinitionIRIMapper(),
					IRI.create(IPROWL2RLModelUser.PROWL2RL_NAMESPACEURI));
		} catch (NoSuchMethodError olderProtegePlugin) {
			ProtegeManager.addIRIMapperForNewEditorKits(this.getProwl2DefinitionIRIMapper());
		}
	}

	/**
	 * It starts protege and obtains the editor kit (a link to protege GUI and ontology).
	 * The kit is always one that this call opened, with the ontology of the given file. A kit that was open before
	 * may be of another file, or have an older content of the same one (#3911).
	 * @param uri : the ontology to be opened by protege
	 * @return the editor kit, or null if it could not be obtained
	 * @throws IOException if Protege did not open the file, so that the caller reads it without Protege
	 * @throws BundleException
	 * @throws IOException
	 * @throws InstantiationException
	 * @throws IllegalAccessException
	 */
	protected OWLEditorKit startProtegeEditorKit(URI uri) throws BundleException, IOException, InstantiationException, IllegalAccessException {
		
		OWLEditorKit kit = null;
		// of an earlier file. The manager can't be asked before Protege's first start in this process.
		final EditorKit kitBefore = ProtegeApplication.getContext() == null ? null : lastEditorKit(ProtegeManager.getInstance());
		
		// resolve the PR-OWL 2 RL definitions to the plug-in's copy, not to pr-owl.org, which does not serve
		// them: Protégé would otherwise ask the user for the missing import (#601)
		this.registerProwl2RLIRIMapper();

		// specify the bundle laucher that the desired URI is from file (this will set up the system properties and force protege to load this file)
		this.getProtegeBundleLauncher().setDefaultOntolgyURI(uri);
		
		// load ontology using protege
		this.getProtegeBundleLauncher().startProtegeBundles();
		
		// obtain manager. We expect it to be an instance of ProtegeManager
		final ProtegeManager manager = (ProtegeManager)this.getProtegeBundleLauncher().getProtegeManager();
		
		// The start opens the file only sometimes, for example the first time. Otherwise the last kit is of an earlier file.
		if (!isNewKitFor(manager, kitBefore, uri)) {
			try {
				Debug.println(this.getClass(), "Could not open Protege editor kit using bundle launcher's default ontology URI = " + this.getProtegeBundleLauncher().getDefaultOntolgyURI()
						+ ". Retry calling ProtegeApplication#editURI(" + uri + ") instead.");
			} catch (Throwable t) {
				t.printStackTrace();
			}
			// Open ontology (and editor kit) using file. An editor kit will be created "automagically". 
			try {
				manager.getApplication().editURI(uri);
			} catch (Exception e) {
				throw new BundleException(this.getResource().getString("FileNotFoundException") + " : " + uri, e);
			}
			// normally the kit is there already, and this doesn't wait
			if (!waitUntil(() -> isNewKitFor(manager, kitBefore, uri), getSleepTimeWaitingReasonerInitialization(), REASONER_POLL_MILLIS)) {
				throw new IOException("Protege did not open " + uri); // never the model of another file
			}
		}
		
		// obtain the last opened kit (which is the one opened now)
		try {
			kit = (OWLEditorKit)manager.getEditorKitManager().getEditorKits().get(
					manager.getEditorKitManager().getEditorKitCount() - 1);
		}catch (Exception e) {
			e.printStackTrace();
			try {
				if (this.getProtegeBundleLauncher() instanceof ProtegeBundleLauncher) {
					((ProtegeBundleLauncher)this.getProtegeBundleLauncher()).hideProtegeGUI();
				}
			} catch (Exception e2) {
				e2.printStackTrace();
			}
			
			return null;
			
		}
		
		// hide protege's frame immediately (this is because the loading process may take so long, and the protege frame may be visible to users during that)
		try {
			manager.getFrame(kit.getWorkspace()).setVisible(false);
		} catch (Throwable t) {
			t.printStackTrace();
			// it is OK to ignore, because this frame will be removed from view after the ontology is created.
		}
		
		return kit;
	}

	/** @return the editor kit that Protege opened last, or null if there is none */
	private static EditorKit lastEditorKit(ProtegeManager manager) {
		if (manager == null || manager.getEditorKitManager() == null) {
			return null;
		}
		int count = manager.getEditorKitManager().getEditorKitCount();
		return count <= 0 ? null : manager.getEditorKitManager().getEditorKits().get(count - 1);
	}

	/**
	 * @param manager : protege manager
	 * @param before : the last editor kit before this file was asked for; null if there was none
	 * @param uri : the file that Protege was asked to open
	 * @return true if the last editor kit is a new one and its ontology was read from the file. False also when that
	 * cannot be told, because a kit of another file would give its model without an error (#3911).
	 */
	private static boolean isNewKitFor(ProtegeManager manager, EditorKit before, URI uri) {
		try {
			EditorKit last = lastEditorKit(manager);
			if (last == null || last == before) {
				return false;
			}
			OWLModelManager modelManager = ((OWLEditorKit) last).getOWLModelManager();
			URI opened = modelManager.getOntologyPhysicalURI(modelManager.getActiveOntology());
			return opened != null && new File(opened).getAbsoluteFile().equals(new File(uri).getAbsoluteFile());
		} catch (RuntimeException e) {
			Debug.println(Protege41CompatiblePROWL2RLIO.class, "Could not tell which file Protege opened", e);
			return false;
		}
	}

	/** @return whether the reasoner of the file that is being opened has stopped with an error (#4220) */
	private boolean reasonerFailed() {
		return this.reasonerFailure != null && this.reasonerFailure.hasHappened();
	}

	/**
	 * This method initializes OWL reasoner from protege bundles.
	 * If {@link #isToInitializeReasoner()} is false, it will return null.
	 * It currently uses polling (a loop with a sleep) to check if reasoner is ready.
	 * {@link #getMaximumBuzyWaitingCount()} is the polling limit.
	 * @param protegeModelManager : this is a protege's object for general purpose.
	 * @return : the initialized reasoner or null if it could not be initialized.
	 */
	protected OWLReasoner setupOWLReasoner(OWLModelManager protegeModelManager) {
		// force it to use the first reasoner different than "NoOpReasoner" (which in protege is a null object)
		if (this.isToInitializeReasoner()) {
			// it will hold the reasoner's ID except the null object (which is an instance of NoOPReasoner, and it's assigned name is "None")
			String reasonerIDExceptNone = null;
			for (ProtegeOWLReasonerInfo info : protegeModelManager.getOWLReasonerManager().getInstalledReasonerFactories()) {
//				if ( ! NoOpReasonerInfo.NULL_REASONER_ID.equals( info.getReasonerId() ) ){ // We are now sure that this is not a NULL reasoner.
				if ( info.getReasonerId().contains("HermiT") ){	// only initialize hermit, because waiting for all reasoners to initialize is too much time
					// user must manually initialize other reasoners by pressing the button Load KB after changing the reasoner.
					try {
						protegeModelManager.getOWLReasonerManager().setCurrentReasonerFactoryId(info.getReasonerId());
						protegeModelManager.getOWLReasonerManager().classifyAsynchronously(protegeModelManager.getOWLReasonerManager().getReasonerPreferences().getPrecomputedInferences());
						
						// maybe there would be some synchronization problems, because of protege's asynchronous initialization of reasoners. Let's wait until it becomes ready
						for (long i = 0; i < this.getMaximumBuzyWaitingCount(); i++) {
							if (reasonerFailed()) {
								return null; // the file is read without it (#4220)
							}
							// TODO Stop using buzy waiting!!!
							if (ReasonerStatus.NO_REASONER_FACTORY_CHOSEN.equals(protegeModelManager.getOWLReasonerManager().getReasonerStatus())) {
								// reasoner is not chosen...
								Debug.println(this.getClass(), "No reasoner is chosen. Trying to reload...");
								// try reloading again
								protegeModelManager.getOWLReasonerManager().setCurrentReasonerFactoryId(info.getReasonerId());
								protegeModelManager.getOWLReasonerManager().classifyAsynchronously(protegeModelManager.getOWLReasonerManager().getReasonerPreferences().getPrecomputedInferences());
								continue;
							}
							if (ReasonerStatus.INITIALIZED.equals(protegeModelManager.getOWLReasonerManager().getReasonerStatus())) {
								// reasoner is ready now
								break;
							}
							Debug.println(this.getClass(), "Waiting for reasoner initialization...");
							// wait up to the same time as before, but stop as soon as the reasoner reaches a status this
							// loop acts on: a whole 8 s step was spent even when HermiT finished in 0.1 s (#2694)
							final OWLModelManager modelManager = protegeModelManager;
							waitUntil(new BooleanSupplier() {
								public boolean getAsBoolean() {
									ReasonerStatus status = modelManager.getOWLReasonerManager().getReasonerStatus();
									return reasonerFailed() || ReasonerStatus.INITIALIZED.equals(status)
											|| ReasonerStatus.NO_REASONER_FACTORY_CHOSEN.equals(status);
								}
							}, this.getSleepTimeWaitingReasonerInitialization(), REASONER_POLL_MILLIS);
						}
						
						// if the reasoner tells the ontology is consistent, use it to load MEBN.
						if (protegeModelManager.getReasoner().isConsistent()) {
							// let's just use the 1st (non NULL) option and ignore other protege reasoners
							return protegeModelManager.getReasoner();
						} else {
							try {
								Debug.println(this.getClass(), protegeModelManager.getActiveOntology() + " is an inconsistent ontology.");
							}catch (Throwable t) {
								t.printStackTrace();
							}
							// we will try another reasoner or we will not use a reasoner to load PR-OWL
						}
					} catch (Exception e) {
						e.printStackTrace();
						continue;
					}
				}
			}
		}
		return null;
	}

	/**
	 * This is a bundle laucher which launches protege using osgi.
	 * @return the protegeBundleLauncher. A non null value (it will lazily instantiate if none was specified)
	 */
	public IBundleLauncher getProtegeBundleLauncher() {
		if (protegeBundleLauncher == null) {
			protegeBundleLauncher = ProtegeBundleLauncher.getInstance();
		}
		return protegeBundleLauncher;
	}

	/**
	 * This is a bundle laucher which launches protege using osgi.
	 * @param protegeBundleLauncher the protegeBundleLauncher to set
	 */
	public void setProtegeBundleLauncher(IBundleLauncher protegeBundleLauncher) {
		this.protegeBundleLauncher = protegeBundleLauncher;
	}

	/**
	 * This is the maximum time we buzy-wait an uninitialized reasoner until it gets ready.
	 * @return the maximumBuzyWaitingCount
	 * @deprecated TODO stop using buzy waiting
	 */
	public long getMaximumBuzyWaitingCount() {
		return maximumBuzyWaitingCount;
	}

	/**
	 * This is the maximum time we buzy-wait an uninitialized reasoner until it gets ready.
	 * @param maximumBuzyWaitingCount the maximumBuzyWaitingCount to set
	 * @deprecated TODO stop using buzy waiting
	 */
	public void setMaximumBuzyWaitingCount(long maximumBuzyWaitingCount) {
		this.maximumBuzyWaitingCount = maximumBuzyWaitingCount;
	}

	/**
	 * This is the argument that will be passed to {@link Thread#sleep(long)} when we have to wait for reasoner initialization
	 * and reasoner is not ready yet.
	 * @return the sleepTimeWaitingReasonerInitialization
	 * @see #getMaximumBuzyWaitingCount()
	 */
	public long getSleepTimeWaitingReasonerInitialization() {
//		System.gc();	// ...just because methods calling this method are "expensive"
		return sleepTimeWaitingReasonerInitialization;
	}

	/**
	 * This is the argument that will be passed to {@link Thread#sleep(long)} when we have to wait for reasoner initialization
	 * and reasoner is not ready yet.
	 * @param sleepTimeWaitingReasonerInitialization the sleepTimeWaitingReasonerInitialization to set
	 * @see #getMaximumBuzyWaitingCount()
	 */
	public void setSleepTimeWaitingReasonerInitialization(
			long sleepTimeWaitingReasonerInitialization) {
		this.sleepTimeWaitingReasonerInitialization = sleepTimeWaitingReasonerInitialization;
	}

	/**
	 * Waits until a condition holds or a time has passed, reading the condition every {@code pollMillis}.
	 * It replaces a plain {@link Thread#sleep(long)} of {@code maxMillis}: the longest wait is the same, but it ends as
	 * soon as there is something to act on (#2694). An interrupt ends this wait only, as the plain sleep's catch did:
	 * the flag stays cleared, so the caller's polling loop goes on waiting instead of running through every step at once.
	 * @param condition what to wait for; read at once, then after each poll.
	 * @param maxMillis the longest wait, in milliseconds.
	 * @param pollMillis the time between two reads of the condition, in milliseconds (at least 1).
	 * @return whether the condition held when the wait ended.
	 */
	static boolean waitUntil(BooleanSupplier condition, long maxMillis, long pollMillis) {
		long deadline = System.nanoTime() + maxMillis * 1000000L;
		long step = Math.max(1, pollMillis);
		while (true) {
			if (condition.getAsBoolean()) {
				return true;
			}
			// compare in nanoseconds and round the sleep up: rounding the time left down to whole milliseconds
			// returned up to 1 ms before the longest wait
			long leftNanos = deadline - System.nanoTime();
			if (leftNanos <= 0) {
				return false;
			}
			long leftMillis = (leftNanos + 999999L) / 1000000L;
			try {
				Thread.sleep(Math.min(step, leftMillis));
			} catch (InterruptedException e) {
				// a waiting time that was interrupted should not interrupt the loading
				e.printStackTrace();
				return condition.getAsBoolean();
			}
		}
	}

}