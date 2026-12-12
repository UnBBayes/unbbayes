package org.protege.editor.core;

import org.apache.log4j.Logger;
import org.protege.editor.core.editorkit.*;
import org.protege.editor.core.ui.workspace.Workspace;
import org.protege.editor.core.ui.workspace.WorkspaceFrame;
import org.protege.editor.owl.model.OWLModelManager;
import org.protege.editor.owl.model.io.WebConnectionIRIMapper;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


/**
 * Author: Matthew Horridge<br> The University Of Manchester<br> Medical Informatics Group<br> Date: Mar 15,
 * 2006<br><br>
 * <p/>
 * matthew.horridge@cs.man.ac.uk<br> www.cs.man.ac.uk/~horridgm<br><br>
 * <p/>
 * ProtegeManager is a singleton that manages the Protege application. This means that the <code>ProtegeManager</code>
 * manages the creation and deletion of <code>EditorKit</code>s.  A list of the installed
 * <code>EditorKitFactoryPlugin</code>s
 * 
 * 
 * @version UnBBayes-PR-OWL2 190830 : adapted the application to support https -> http redirection.
 */
public class ProtegeManager {

    public static final Logger logger = Logger.getLogger(ProtegeManager.class);

    private static ProtegeManager instance;

    private EditorKitManager editorKitManager;

    private Map<EditorKitFactoryPlugin, EditorKitFactory> editorKitFactoriesMap;

    private ProtegeApplication application;

	private boolean isToRedirectHTTPS = true;

	/**
	 * IRI mappers added to every editor kit before it loads its ontology (#601). PR-OWL 2 RL registers
	 * one that maps http://www.pr-owl.org/pr-owl2rl.owl to the copy its plug-in ships: pr-owl.org does
	 * not serve that file, so without it Protégé asks the user for the missing import.
	 */
	private static final List<OWLOntologyIRIMapper> iriMappersForNewEditorKits = new ArrayList<OWLOntologyIRIMapper>();

	/**
	 * Adds an IRI mapper that {@link #loadAndSetupEditorKitFromURI(EditorKitFactoryPlugin, URI)} gives to
	 * every editor kit it creates from now on, after the http-to-https mapper so that it is asked first.
	 * Adding the same mapper twice has no effect.
	 *
	 * @param mapper the mapper; {@code null} is ignored
	 */
	public static void addIRIMapperForNewEditorKits(OWLOntologyIRIMapper mapper) {
		synchronized (iriMappersForNewEditorKits) {
			if (mapper != null && !iriMappersForNewEditorKits.contains(mapper)) {
				iriMappersForNewEditorKits.add(mapper);
			}
		}
	}


    private ProtegeManager() {
        editorKitFactoriesMap = new HashMap<EditorKitFactoryPlugin, EditorKitFactory>();
        EditorKitFactoryPluginLoader loader = new EditorKitFactoryPluginLoader();
        for (EditorKitFactoryPlugin plugin : loader.getPlugins()) {
            editorKitFactoriesMap.put(plugin, null);
        }
        setupRepositories();
    }

    /**
     * Gets hold of the one and only <code>ProtegeManager</code>
     */
    public static synchronized ProtegeManager getInstance() {
        if (instance == null) {
            instance = new ProtegeManager();
        }
        return instance;
    }


    public void dispose() {
        for(OntologyRepository repository : OntologyRepositoryManager.getManager().getOntologyRepositories()) {
            try {
                repository.dispose();
            }
            catch (Exception e) {
                ProtegeApplication.getErrorLog().logError(e);
            }
        }
        instance = null;
    }


    protected void initialise(ProtegeApplication application) {
        this.application = application;
    }


    public ProtegeApplication getApplication() {
        return application;
    }


    /**
     * Gets the <code>EditorKitManager</code>, which controls the selected <code>EditorKit</code> etc. for the
     * application.
     */
    public EditorKitManager getEditorKitManager() {
        if (editorKitManager == null) {
            editorKitManager = new EditorKitManager();
        }
        return editorKitManager;
    }


    /**
     * This is a convenience method that can be used to obtain the top level frame for a <code>Workspace</code>. This
     * method actually delegates to the <code>WorkspaceManager</code>
     *
     * @param workspace The <code>Workspace</code> for which the top level frame is to be retrieved.
     *
     * @return The top level frame for a <code>Workspace</code> or <code>null</code> if there is no such
     *         <code>Workspace</code> or no frame exists.
     */
    public WorkspaceFrame getFrame(Workspace workspace) {
        return getEditorKitManager().getWorkspaceManager().getFrame(workspace);
    }


    /**
     * Obtains a list of the installed <code>EditorKitFactory</code> plugins. These plugins can be passed to the
     * createAndSetupNewEditorKit and openAndSetupNewEditorKit methods.
     */
    public List<EditorKitFactoryPlugin> getEditorKitFactoryPlugins() {
        return new ArrayList<EditorKitFactoryPlugin>(editorKitFactoriesMap.keySet());
    }


    /**
     * Creates and sets up a new (probably empty) . The new <code>EditorKit</code> will be passed to the
     * <code>EditorKitManager</code> for installation.
     *
     * @param plugin The <code>EditorKitFactoryPlugin</code> that describes the <code>EditorKitFactory</code> which will
     *               be used to create the <code>EditorKit</code>.
     */
    public boolean createAndSetupNewEditorKit(EditorKitFactoryPlugin plugin) throws Exception {
        EditorKitFactory editorKitFactory = getEditorKitFactory(plugin);
        if (editorKitFactory != null) {
            boolean success = false;
            EditorKit editorKit = editorKitFactory.createEditorKit();
            try {
                if (editorKit.handleNewRequest()) {
                    getEditorKitManager().addEditorKit(editorKit);
                    success = true;
                    return true;
                }
            }
            finally {
                if (!success) {
                    editorKit.dispose();
                }
            }
        }
        return false;
    }


    /**
     * Opens an <code>EditorKit</code> using the <code>EditorKitFactory</code> specified by the given Id.
     *
     * @param plugin The <code>EditorKitFactoryPlugin</code> that describes the <code>EditorKitFactory</code> which will
     *               be used to create the <code>EditorKit</code>.
     */
    public boolean openAndSetupEditorKit(EditorKitFactoryPlugin plugin) throws Exception {
        EditorKitFactory editorKitFactory = getEditorKitFactory(plugin);
        if (editorKitFactory != null) {
            boolean success = false;
            EditorKit editorKit = editorKitFactory.createEditorKit();
            try {
                if (editorKit.handleLoadRequest()) {
                    getEditorKitManager().addEditorKit(editorKit);
                    success = true;
                    return true;
                }
            }
            finally {
                if (!success) {
                    editorKit.dispose();
                }
            }
        }
        return false;
    }


    public boolean loadAndSetupEditorKitFromURI(EditorKitFactoryPlugin plugin, URI uri) throws Exception {
        EditorKitFactory editorKitFactory = getEditorKitFactory(plugin);
        if (editorKitFactory != null) {
            boolean success = false;
            EditorKit editorKit = editorKitFactory.createEditorKit();

    		if (isToRedirectHTTPS()) {
    			// force redirection to https
    			ModelManager modelManager = editorKit.getModelManager();
    			if (modelManager instanceof OWLModelManager) {
					OWLModelManager owlModelManager = (OWLModelManager) modelManager;
					owlModelManager.getOWLOntologyManager().addIRIMapper(new WebConnectionIRIMapper() {
						@Override
						public IRI getDocumentIRI(IRI arg0) {
							// try https first
							String stringIRI = arg0.toString().replace("http://", "https://");
							arg0 = IRI.create(stringIRI);
							IRI ret = super.getDocumentIRI(arg0);
							if (ret == null) {
								// attempt http
								stringIRI = stringIRI.replace("https://", "http://");
								ret = super.getDocumentIRI(arg0);
							}
							return ret;
						}
					});
    			}
    		}
            // local copies first: the OWL API asks the mapper added last first (#601)
            if (editorKit.getModelManager() instanceof OWLModelManager) {
                synchronized (iriMappersForNewEditorKits) {
                    for (OWLOntologyIRIMapper mapper : iriMappersForNewEditorKits) {
                        ((OWLModelManager) editorKit.getModelManager()).getOWLOntologyManager().addIRIMapper(mapper);
                    }
                }
            }
            try {
                if (editorKit.handleLoadFrom(uri)) {
                    getEditorKitManager().addEditorKit(editorKit);
                    success = true;
                    return true;
                }
            }
            finally {
                if (!success) {
                    editorKit.dispose();
                }
            }
        }
        return false;
    }


    public boolean openAndSetupRecentEditorKit(EditorKitDescriptor editorKitDescriptor) throws Exception {
        for (EditorKitFactoryPlugin plugin : getEditorKitFactoryPlugins()) {
            if (plugin.getId().equals(editorKitDescriptor.getEditorKitFactoryID())) {
                EditorKitFactory editorKitFactory = getEditorKitFactory(plugin);
                EditorKit editorKit = editorKitFactory.createEditorKit();
                if (editorKit.handleLoadRecentRequest(editorKitDescriptor)) {
                    getEditorKitManager().addEditorKit(editorKit);
                    return true;
                }
            }
        }
        return false;
    }
    
    /**
     * Loads an ontology from an ontology repository.  The appropriate editorkit is selected as dictated by the
     * repository.
     *
     * @param entry The repository entry that describes the ontology to be loaded.
     *
     * @return <code>true</code> if the ontology was loaded, returns <code>false</code> if an editor kit
     * could not be found to load the ontology.
     */
    public boolean loadAndSetupEditorKitFromRepository(OntologyRepository repository,
                                                       OntologyRepositoryEntry entry) throws Exception {
        for (EditorKitFactoryPlugin plugin : getEditorKitFactoryPlugins()) {
            String id = plugin.getId();
            if (id.equals(entry.getEditorKitId())) {
                boolean success = false;
                EditorKitFactory editorKitFactory = getEditorKitFactory(plugin);
                if (editorKitFactory != null) {
                    EditorKit editorKit = editorKitFactory.createEditorKit();
                    try {
                        entry.configureEditorKit(editorKit);
                        if (editorKit.handleLoadFrom(entry.getPhysicalURI())) {
                            getEditorKitManager().addEditorKit(editorKit);
                            success = true;
                        }
                    }
                    finally {
                        entry.restoreEditorKit(editorKit);
                        if (!success) {
                            editorKit.dispose();
                        }
                    }
                }
                return success;
            }
        }
        return false;
    }
    
    


    public boolean handleOpenFromBuilder(OntologyBuilderPlugin builder) {
        try {
            for (EditorKitFactoryPlugin plugin : getEditorKitFactoryPlugins()) {
                String id = plugin.getId();
                if (id.equals(builder.getEditorKitId())) {
                    EditorKitFactory editorKitFactory = getEditorKitFactory(plugin);
                    if (editorKitFactory != null) {
                        EditorKit editorKit = editorKitFactory.createEditorKit();
                        boolean success = false;
                        try {
                            if (builder.newInstance().loadOntology(editorKit)) {
                                getEditorKitManager().addEditorKit(editorKit);
                                success = true;
                                return true;
                            }
                        }
                        finally {
                            if (!success) {
                                editorKit.dispose();
                            }
                        }
                    }   
                }
            }
        }
        catch (Throwable t) {
            ProtegeApplication.getErrorLog().logError(t);
        }
        return false;

    }

    public void saveEditorKit(EditorKit editorKit) throws Exception {
        editorKit.handleSave();
    }


    public void saveEditorKitAs(EditorKit editorKit) throws Exception {
        editorKit.handleSaveAs();
        getFrame(editorKit.getWorkspace()).updateTitle();
    }


    /**
     * Closes an <code>EditorKit</code>.  This disposes of the clsdescriptioneditor kit's <code>Workspace</code>, and
     * closes the clsdescriptioneditor kit's model manager.
     */
    public void disposeOfEditorKit(EditorKit editorKit) {
        ProtegeManager.getInstance().getEditorKitManager().removeEditorKit(editorKit);
        try {
            // Dispose of the workspace
            editorKit.getWorkspace().dispose();
            // Dispose of the model
            editorKit.getModelManager().dispose();
            editorKit.dispose();
        }
        catch (Exception e) {
            ProtegeApplication.getErrorLog().logError(e);
        }
        System.gc();
        application.handleClose();
    }


    /**
     * Gets an <code>EditorKitFactory</code> by its corresponding plugin.
     *
     * @param plugin The plugin that describes the clsdescriptioneditor kit that will be returned.
     *
     * @return An <code>EditorKitFactory</code> or <code>null</code> if there is no installed
     *         <code>EditorKitFactory</code> with the specified Id.
     */
    public EditorKitFactory getEditorKitFactory(EditorKitFactoryPlugin plugin) {
        EditorKitFactory editorKitFactory = editorKitFactoriesMap.get(plugin);
        if (editorKitFactory != null) {
            return editorKitFactory;
        }
        EditorKitFactory editorKitFactory1 = plugin.newInstance();
        editorKitFactoriesMap.put(plugin, editorKitFactory1);
        return editorKitFactory1;
    }

    private void setupRepositories() {
            OntologyRepositoryFactoryPluginLoader loader = new OntologyRepositoryFactoryPluginLoader();
            for(OntologyRepositoryFactoryPlugin plugin : loader.getPlugins()) {
                try {
                    OntologyRepositoryFactory factory = plugin.newInstance();
                    OntologyRepositoryManager.getManager().addRepository(factory.createRepository());
                }
                // CATCH EVERYTHING!  We don't want to bring down P4 even before it has appeared to start!
                catch (Throwable e) {
                    ProtegeApplication.getErrorLog().logError(e);
                }
            }
    }
    


	/**
	 * @return the isToRedirectHTTPS
	 * if true, force redirection of http to https
	 * in case web loading fails in http.
	 * This was implemented because
	 * old versions of Protege does not automatically
	 * redirect http to https in 302 error.
	 * @see #loadMebn(File)
	 */
	public boolean isToRedirectHTTPS() {
		return isToRedirectHTTPS ;
	}

	/**
	 * @param isToRedirectHTTPS :
	 * if true, force redirection of http to https
	 * in case web loading fails in http.
	 * This was implemented because
	 * old versions of Protege does not automatically
	 * redirect http to https in 302 error.
	 */
	public void setToRedirectHTTPS(boolean isToRedirectHTTPS) {
		this.isToRedirectHTTPS = isToRedirectHTTPS;
	}
    
}
