/**
 * TODO make it compatible with Hermit 1.3.4
 */
package unbbayes.io.mebn.protege;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import org.osgi.framework.BundleException;
import org.protege.editor.core.ProtegeManager;
import org.protege.editor.core.ProtegeApplication;
import org.protege.editor.core.editorkit.EditorKit;
import org.protege.editor.owl.OWLEditorKit;
import org.protege.editor.owl.model.OWLModelManager;
import org.protege.editor.owl.model.inference.ProtegeOWLReasonerInfo;
import org.protege.editor.owl.model.inference.ReasonerStatus;
import org.protege.editor.owl.ui.inference.ReasonerProgressUI;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;
import org.semanticweb.owlapi.reasoner.ConsoleProgressMonitor;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.mebn.MebnIO;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.io.mebn.owlapi.ReadingWarnings;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ontology.owlapi.OWLAPIObjectEntityContainer;
import unbbayes.prs.mebn.ontology.protege.IBundleLauncher;
import unbbayes.prs.mebn.ontology.protege.OWLClassExpressionParserFacade;
import unbbayes.prs.mebn.ontology.protege.ProtegeBundleLauncher;
import unbbayes.util.Debug;

/**
 * This class extends {@link OWLAPICompatiblePROWL2IO} in order
 * to fill {@link MultiEntityBayesianNetwork#getStorageImplementor()}
 * using {@link ProtegeStorageImplementorDecorator}
 * @author Shou Matsumoto
 *
 */
public class Protege41CompatiblePROWL2IO extends OWLAPICompatiblePROWL2IO {

	
	private long maximumBusyWaitingCount = 1000;
	private long sleepTimeWaitingReasonerInitialization = 900;

	/** How often, in milliseconds, the reasoner's status is read while waiting for it (#2775). */
	static final long REASONER_POLL_MILLIS = 25;
	
	private IBundleLauncher protegeBundleLauncher;
	private boolean isToShowProgressMonitorUI = false;

	/** Tells whether the reasoner of the file opened last has failed; null before the first one (#4220). */
	private ReasonerFailure reasonerFailure;
	
	/**
	 * This is public just to enable plug-in compatibility
	 * @deprecated
	 */
	protected Protege41CompatiblePROWL2IO() {
		// ontologies loaded with this class are expected to contain complex DL formulas, and such inferred knowledge must be reused by IO
		this.setToInitializeReasoner(true);

		try {
			// This is so the JUnit test does not die on AssertionError thrown by the HermiT
			org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader()
					.setClassAssertionStatus(org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to reconfigure hermit's instance manager...", e);
		}
	}
	
	/**
	 * Default constructor method.
	 * @return
	 */
	public static MebnIO newInstance() {
		return new Protege41CompatiblePROWL2IO();
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.OWLAPICompatiblePROWL2IO#loadMebn(java.io.File)
	 */
	public MultiEntityBayesianNetwork loadMebn(File file) throws IOException,
			IOMebnException {
//		System.gc();
		
		this.refuseOtherFormat(file); // before Protege asks for its definitions
		
		OWLEditorKit kit = null;	// kit to extract ontology and fill storage implementor (of mebn)
		
		try {
			
			kit = this.startProtegeEditorKit(file.toURI());
			if (kit == null) {
				System.err.println("Could not open Protege");
				return null;
			}
			
			
			// indicate the super class to use the ontology loaded by protege
			this.setLastOWLOntology(kit.getOWLModelManager().getActiveOntology());
			OWLAPIObjectEntityContainer.joinDividedClasses(this.getLastOWLOntology()); // before the reasoner starts (#3598)

			if (isToInitializeReasoner()) {
				
				if (isToShowProgressMonitorUI()) {
					// popup reasoner progress monitor
					kit.getOWLModelManager().getOWLReasonerManager().setReasonerProgressMonitor(new ReasonerProgressUI(kit));
				} else {
					// do not popup reasoner progress monitor
					kit.getOWLModelManager().getOWLReasonerManager().setReasonerProgressMonitor(new ConsoleProgressMonitor());
				}
				
				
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
			defaultMEBNName = this.extractName(this.getLastOWLOntology());
//			defaultMEBNName = this.getLastOWLOntology().getOntologyID().getOntologyIRI().getFragment();
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		// load mebn using the super class
		MultiEntityBayesianNetwork ret = this.getMEBNFactory().createMEBN(defaultMEBNName);	// instantiate using temporary name
		
		// force cache to be reset
		this.resetCache();
		
		try {
			super.loadMEBNFromOntology(ret, this.getLastOWLOntology(), this.getLastOWLReasoner());					// populate MEBN including its name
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
		

		
//		System.gc();
		
		return ret;
	}

	/**
	 * The IRI mappers that resolve the definitions ontologies a PR-OWL 2 file imports to the local copies
	 * the plug-in ships. {@link #startProtegeEditorKit(URI)} hands them to {@link ProtegeManager} before
	 * Protege loads the file, so that opening a file does not contact www.pr-owl.org (#2177). This class
	 * returns the PR-OWL 2 definitions mapper ({@link #getProwl2DefinitionIRIMapper()}), but only if it
	 * resolves to a local copy; subclasses whose files import more definitions add their own.
	 *
	 * @return the mappers, possibly empty; never {@code null}
	 */
	protected List<OWLOntologyIRIMapper> getLocalIRIMappers() {
		List<OWLOntologyIRIMapper> mappers = new ArrayList<OWLOntologyIRIMapper>();
		OWLOntologyIRIMapper prowl2 = this.getProwl2DefinitionIRIMapper();
		if (isLocalCopy(prowl2, IRI.create(PROWL2_NAMESPACEURI))) {
			mappers.add(prowl2);
		}
		return mappers;
	}

	/**
	 * Hands {@link #getLocalIRIMappers()} to {@link ProtegeManager} for the editor kits it creates. Each mapper is
	 * registered with the ontology IRIs of {@link #getLocalOntologyIRIs()}, so that the mappers of the next file
	 * opened, new objects with the same mapping, take the place of these instead of piling up (#2236).
	 */
	void registerLocalIRIMappers() {
		IRI[] ontologyIRIs = this.getLocalOntologyIRIs().toArray(new IRI[0]);
		for (OWLOntologyIRIMapper mapper : this.getLocalIRIMappers()) {
			ProtegeManager.addIRIMapperForNewEditorKits(mapper, ontologyIRIs);
		}
	}

	/**
	 * The ontology IRIs by which {@link #registerLocalIRIMappers()} tells two mappers apart: two mappers of one
	 * class that resolve each of these to the same document do the same thing (#2236).
	 *
	 * @return the PR-OWL 2 definitions IRI; subclasses that resolve more definitions may add theirs
	 */
	protected List<IRI> getLocalOntologyIRIs() {
		List<IRI> iris = new ArrayList<IRI>();
		iris.add(IRI.create(PROWL2_NAMESPACEURI));
		return iris;
	}

	/**
	 * Tells whether a mapper resolves an ontology IRI to a local copy, that is, to a document that is not
	 * read over HTTP or HTTPS. When the plug-in's copy of the PR-OWL 2 definitions is not found,
	 * {@link OWLAPICompatiblePROWL2IO} maps their IRI to itself: such a mapper reads the network and
	 * must not take the place of Protege's https redirection.
	 *
	 * @param mapper the mapper; may be {@code null}
	 * @param ontologyIRI the IRI an import names
	 * @return true if the mapper resolves the IRI to a document outside the web (a file or a jar entry)
	 */
	static boolean isLocalCopy(OWLOntologyIRIMapper mapper, IRI ontologyIRI) {
		if (mapper == null || ontologyIRI == null) {
			return false;
		}
		IRI document = mapper.getDocumentIRI(ontologyIRI);
		if (document == null) {
			return false;
		}
		String scheme = document.toURI().getScheme();
		return scheme != null && !scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https");
	}

	/**
	 * It starts protege and obtains the editor kit (a link to protege GUI and ontology).
	 * The kit is always one that this call opened, with the ontology of the given file. A kit that was open before
	 * may be of another file, or have an older content of the same one (#3911, #4213).
	 * @param uri : the ontology to be opened by protege
	 * @return the editor kit, or null if it could not be obtained
	 * @throws IOException if Protege did not open the file, so that the caller reads it without Protege
	 * @throws BundleException
	 * @throws InstantiationException
	 * @throws IllegalAccessException
	 */
	protected OWLEditorKit startProtegeEditorKit(URI uri) throws BundleException, IOException, InstantiationException, IllegalAccessException {
		OWLEditorKit kit = null;
		
		// resolve the definitions ontologies to the copies the plug-in ships, not to www.pr-owl.org: Protege
		// loads the file with its own manager, which knows only the https redirection (#2177, as #601 did for RL)
		this.registerLocalIRIMappers();
		
		// of an earlier file. The manager can't be asked before Protege's first start in this process.
		final EditorKit kitBefore = ProtegeApplication.getContext() == null ? null : lastEditorKit(ProtegeManager.getInstance());
		
		// specify the bundle laucher that the desired URI is from file (this will set up the system properties and force protege to load this file)
		this.getProtegeBundleLauncher().setDefaultOntolgyURI(uri);
		
		// load ontology using protege
		this.getProtegeBundleLauncher().startProtegeBundles();
		
		// obtain manager. We expect it to be an instance of ProtegeManager
		final ProtegeManager manager = getProtegeManager();
		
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
				throw new IOException("Protege did not open " + uri); // never the model of another file or an older one
			}
		}
		
		// obtain the last opened kit (which is the one opened now)
		try {
			kit = (OWLEditorKit)manager.getEditorKitManager().getEditorKits().get(manager.getEditorKitManager().getEditorKitCount() - 1);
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
	public static EditorKit lastEditorKit(ProtegeManager manager) {
		if (manager == null || manager.getEditorKitManager() == null) {
			return null;
		}
		int count = manager.getEditorKitManager().getEditorKitCount();
		return count <= 0 ? null : manager.getEditorKitManager().getEditorKits().get(count - 1);
	}

	/**
	 * Used also by the PR-OWL 2 RL reader.
	 * @param manager : protege manager
	 * @param before : the last editor kit before this file was asked for; null if there was none
	 * @param uri : the file that Protege was asked to open
	 * @return true if the last editor kit is a new one and its ontology was read from the file. False also when that
	 * cannot be told, because a kit of another file, or of an older content, would give its model without an error
	 * (#3911, #4213).
	 */
	public static boolean isNewKitFor(ProtegeManager manager, EditorKit before, URI uri) {
		try {
			EditorKit last = lastEditorKit(manager);
			if (last == null || last == before) {
				return false;
			}
			OWLModelManager modelManager = ((OWLEditorKit) last).getOWLModelManager();
			URI opened = modelManager.getOntologyPhysicalURI(modelManager.getActiveOntology());
			return opened != null && new File(opened).getAbsoluteFile().equals(new File(uri).getAbsoluteFile());
		} catch (RuntimeException e) {
			Debug.println(Protege41CompatiblePROWL2IO.class, "Could not tell which file Protege opened", e);
			return false;
		}
	}

	/**
	 * @return {@link #getProtegeBundleLauncher()}
	 * and {@link IBundleLauncher#getProtegeManager()}
	 * casted to {@link ProtegeManager}.
	 * Will return null if it could not be cast.
	 */
	public ProtegeManager getProtegeManager() {
		Object manager = this.getProtegeBundleLauncher().getProtegeManager();
		if (manager instanceof ProtegeManager) {
			return (ProtegeManager)manager;
		}
		return null;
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
						protegeModelManager.getOWLReasonerManager().classifyAsynchronously(ReasonerStart.inferences(protegeModelManager.getOWLReasonerManager()));
						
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
								protegeModelManager.getOWLReasonerManager().classifyAsynchronously(ReasonerStart.inferences(protegeModelManager.getOWLReasonerManager()));
								continue;
							}
							if (ReasonerStatus.INITIALIZED.equals(protegeModelManager.getOWLReasonerManager().getReasonerStatus())) {
								// reasoner is ready now
								break;
							}
							Debug.println(this.getClass(), "Waiting for reasoner initialization...");
							// wait up to the same time as before, but stop as soon as the reasoner reaches a status this
							// loop acts on: a whole 0.9 s step was spent even when HermiT was ready a moment later (#2775)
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
	 * @see #getMaximumBusyWaitingCount()
	 * @deprecated : method not spelled correctly.
	 */
	public long getMaximumBuzyWaitingCount() {
		return maximumBusyWaitingCount;
	}
	/**
	 * This is the maximum time we buzy-wait an uninitialized reasoner until it gets ready.
	 * @return the maximumBusyWaitingCount
	 * @deprecated TODO stop using buzy waiting
	 */
	public long getMaximumBusyWaitingCount() {
		return maximumBusyWaitingCount;
	}
	
	/**
	 * @see #setMaximumBusyWaitingCount(long)
	 * @deprecated : method not spelled correctly.
	 */
	public void setMaximumBuzyWaitingCount(long maximumBuzyWaitingCount) {
		this.maximumBusyWaitingCount = maximumBuzyWaitingCount;
	}

	/**
	 * This is the maximum time we buzy-wait an uninitialized reasoner until it gets ready.
	 * @param maximumBusyWaitingCount the maximumBusyWaitingCount to set
	 * @deprecated TODO stop using buzy waiting
	 */
	public void setMaximumBusyWaitingCount(long maximumBuzyWaitingCount) {
		this.maximumBusyWaitingCount = maximumBuzyWaitingCount;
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
	 * @return the isToShowProgressMonitorUI
	 */
	public boolean isToShowProgressMonitorUI() {
		return isToShowProgressMonitorUI;
	}

	/**
	 * @param isToShowProgressMonitorUI the isToShowProgressMonitorUI to set
	 */
	public void setToShowProgressMonitorUI(boolean isToShowProgressMonitorUI) {
		this.isToShowProgressMonitorUI = isToShowProgressMonitorUI;
	}

//	/**
//	 * @return the isToRedirectHTTPS
//	 * if true, force redirection of http to https
//	 * in case web loading fails in http.
//	 * This was implemented because
//	 * old versions of Protege does not automatically
//	 * redirect http to https in 302 error.
//	 * @see ProtegeManager#isToRedirectHTTPS()
//	 */
//	public boolean isToRedirectHTTPS() {
//		ProtegeManager manager = getProtegeManager();
//		if (manager != null) {
//			return manager.isToRedirectHTTPS();
//		}
//		return false;
//	}
//
//	/**
//	 * @param isToRedirectHTTPS :
//	 * if true, force redirection of http to https
//	 * in case web loading fails in http.
//	 * This was implemented because
//	 * old versions of Protege does not automatically
//	 * redirect http to https in 302 error.
//	 * @see ProtegeManager#setToRedirectHTTPS(boolean)
//	 */
//	public void setToRedirectHTTPS(boolean isToRedirectHTTPS) {
//		ProtegeManager manager = getProtegeManager();
//		if (manager != null) {
//			manager.setToRedirectHTTPS(isToRedirectHTTPS);
//		}
//	}

//	/* (non-Javadoc)
//	 * @see unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO#saveMebn(java.io.File, unbbayes.prs.mebn.MultiEntityBayesianNetwork)
//	 */
//	@Override
//	public void saveMebn(File file, MultiEntityBayesianNetwork mebn) throws IOException, IOMebnException {
//		// update storage implementor if it is not set
//		if (mebn.getStorageImplementor() == null || !(mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator)) {
//			try {
//				// start new protege instance
//				OWLEditorKit kit = this.startProtegeEditorKit(file.toURI());
//				// initialize reasoner (to be used)
//				this.setLastOWLReasoner(this.setupOWLReasoner(kit.getOWLModelManager()));
//				mebn.setStorageImplementor(ProtegeStorageImplementorDecorator.newInstance(kit));
//			} catch (BundleException e) {
//				// perform exception translation to match method signature
//				throw new IOMebnException(e);
//			} catch (InstantiationException e) {
//				// perform exception translation to match method signature
//				throw new IOMebnException(e);
//			} catch (IllegalAccessException e) {
//				// perform exception translation to match method signature
//				throw new IOMebnException(e);
//			}
//		}
//		super.saveMebn(file, mebn);
//	}
	
	

	/**
	 * Waits until a condition holds or a time has passed, reading the condition every {@code pollMillis}.
	 * It replaces a plain {@link Thread#sleep(long)} of {@code maxMillis}: the longest wait is the same, but it ends as
	 * soon as there is something to act on (#2775; the PR-OWL 2 RL reader has the same helper since #2694). It never
	 * returns before {@code maxMillis} unless the condition holds. An interrupt ends this wait only, as the plain
	 * sleep's catch did: the flag stays cleared, so the caller's polling loop goes on waiting instead of running through
	 * every step at once.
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
			// compare in nanoseconds and round the sleep up, so the wait never ends early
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
