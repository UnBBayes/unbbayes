package unbbayes.controller;

import java.awt.Cursor;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;
import java.util.ResourceBundle;

import javax.xml.bind.JAXBException;

import unbbayes.controller.exception.InvalidFileNameException;
import unbbayes.controller.exception.NoObjectToBeSavedException;
import unbbayes.example.TextModeRunner;
import unbbayes.gui.Configurations;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.SplashScreen;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.WindowStyle;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.LearnedFromFileIO;
import unbbayes.io.configurations.ConfigurationsIO;
import unbbayes.io.configurations.ConfigurationsIOInputStream;
import unbbayes.io.exception.UBIOException;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.builder.NamedWindowBuilder;
import unbbayes.util.extension.builder.NetworkWindowBuilder;


/**
 *  This class is responsible for creating, loading and saving networks supported by UnBBayes.
 *
 * @author     Rommel Novaes Carvalho
 * @author     Michael S. Onishi
 * @created    June, 27th, 2001
 * @version    1.5 2006/09/14
 * 
 * 
 */
public class MainController {
	
	private UnBBayesFrame screen;
	
	private static boolean PRE_LOAD_PROTEGE; 
	private static boolean PRE_LOAD_POWERLOOM; 
	
	
	/** Load resource file from this package */
//	private static ResourceBundle resource = ResourceBundle.getBundle(
//			unbbayes.controller.resources.ControllerResources.class.getName());
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.controller.resources.ControllerResources.class.getName());
	
	
	/**
	 *  Contructs the main controller with the UnBBayes main frame.
	 */
	public MainController() {
//		eagleLoader(); 
		
		try {
			loadConfigurations();
		} catch (IOException e) {
			Debug.println(getClass(), "Error loading configuration", e);
		} 
		
		setScreen(new UnBBayesFrame(this));
	}
	
	/**
	 * Load the configuration file and setting the configurations object in the 
	 * ConfigurationsController. 
	 * The user's own file is read if it exists, else the installation copy as defaults
	 * (see {@link ConfigurationsController#getConfigurationsFileToLoad()}, issue #45).
	 * 
	 * @throws IOException Exception try to read the configurations file
	 */
	public void loadConfigurations() throws IOException{
		ConfigurationsController configController = ConfigurationsController.getInstance(); 
		ConfigurationsIO configurationsIO = new ConfigurationsIOInputStream(); 
		
		try {
			Configurations configurations = configurationsIO.load(configController.getConfigurationsFileToLoad());
			configController.setConfigurations(configurations); 
			configController.setFileOpenedSucessfull(true); 
		} catch (IOException e) { 
			configController.setFileOpenedSucessfull(false);
			throw e; 
		}
	}
	
	/**
	 * Saves the configurations to the per-user configuration file
	 * ({@link ConfigurationsController#getUserConfigurationsFile()}), creating its folder if
	 * needed. The installation copy is never written, so saving works on a read-only
	 * installation (issue #45).
	 * @throws IOException if the folder cannot be created or the file cannot be written
	 */
	public void saveConfigurations() throws IOException{
		ConfigurationsController configController = ConfigurationsController.getInstance(); 
		ConfigurationsIO configurationsIO = new ConfigurationsIOInputStream(); 
		configurationsIO.save(configController.prepareUserConfigurationsFile(), configController.getConfigurations());
	}

	/**
	 * Pre-loading of api's for a better performance
	 */
	private void eagleLoader(){
		
		SplashScreen splashScreen = new SplashScreen(); 
		
		splashScreen.pack(); 
		splashScreen.setVisible(true); 
		
		initializeLoadConfigurations(); 
		
		Debug.println("Init loader Protege"); 
		
		// Do not eager load MEBN content (which is plugin content)
//		//load Protege
//		if(PRE_LOAD_PROTEGE){
//		   ProtegeOWL.createJenaOWLModel();
//		}
//		
//		Debug.println("Init loader Powerloom"); 
//		
//		//load Powerloom
//		if(PRE_LOAD_POWERLOOM){
//		   PLI.initialize();
//		}
		
		Debug.println("Finish loader"); 
		
		splashScreen.dispose(); 
	}
	
	/**
	 * Initialize the load configurations of the plugins used by the UnBayes. 
	 * 
	 * TODO: This configurations will be in a external config file. 
	 */
	private void initializeLoadConfigurations(){
		PRE_LOAD_POWERLOOM = true; 
		PRE_LOAD_PROTEGE = true; 
	}

	/**
	 * This method is responsible for creating a new probabilistic network.
	 *
	 */
	public void newPN() {
		NamedWindowBuilder builder = new NetworkWindowBuilder();
		if (builder != null) {
			builder.setName(resource.getString(WindowStyle.current() == WindowStyle.NEW ? "newNetworkName" : "NewPNName"));
			if (getScreen() != null) {
				UnBBayesModule module = builder.buildUnBBayesModule();
				getScreen().addWindow(module);
			}
		}
	}

	/**
	 * Saves the probabilistic network in both .net and .xml format, depending
	 * on the file's extension.
	 *
	 * @param file
	 *            The file where to save the network.
	 * @param moduleToUse
	 *            : what module/plugin we shall use in order to store the file
	 * @throws JAXBException
	 * @throws IOException
	 *             : it can throw
	 *             {@link FileExtensionIODelegator.MoreThanOneCompatibleIOException}
	 *             if the module uses {@link FileExtensionIODelegator} and when
	 *             2 or more IO class can manage the same file.
	 * @throws FileNotFoundException
	 */
	public boolean saveNet(File file, UnBBayesModule moduleToUse)
			throws NoObjectToBeSavedException, InvalidFileNameException,
			FileNotFoundException, IOException, Exception {

		try {
			if (!moduleToUse.getIO().supports(file, false)) {

				throw new InvalidFileNameException("["
						+ moduleToUse.getClass().getSimpleName() + "] "
						+ resource.getString("cannotHandleFileFormat") + "\n"
						+ file + "\n" + resource.getString("cannotHandleFileFormatExpected") + ": " + moduleToUse.getIO()
								.getSupportedFilesDescription(false));
			}
			moduleToUse.getIO().save(file, moduleToUse.getPersistingGraph());
			if (!(moduleToUse.getIO() instanceof unbbayes.io.FileExtensionIODelegator)) { // it says which writer it used
				unbbayes.io.ReaderChoices.used(file, moduleToUse.getIO().getReaderId());
			}
			LearnedFromFileIO.saveBeside(file, moduleToUse.getIO(), moduleToUse.getPersistingGraph());
		} catch (NullPointerException e) {
			throw new NoObjectToBeSavedException(
					resource.getString("cannotHandleFileFormat"), e);
		}

		/*
		 * OBS. FileExtensionIODelegator may throw
		 * MoreThanOneCompatibleIOException. In such case, UnBBayesFrame will
		 * retry using saveNet(File file, BaseIO ioToUse, Graph graphToSave)
		 */

		/*
		 * OBS. FileExtensionIODelegator.MoreThanOneCompatibleIOException is
		 * managed differently by load and save. This is because load is done by
		 * the module and the save is done by IO (on load, we are not sure what
		 * module to use, but on save we are sure that we should use the
		 * currently active module/window). thats why
		 * MoreThanOneCompatibleIOException must be treated by modules on load,
		 * but treated by UnBBayesFrame on save.
		 */

		return true;

	}

	/**
	 * Saves the probabilistic network using the given IO class.
	 * 
	 * @param file The file where to save the network.
	 * @param ioToUse : this is the single IO class to be used
	 * @param graphToSave
	 * @throws IOException
	 */
	public boolean saveNet(File file, BaseIO ioToUse, Graph graphToSave)
			throws IOException {

		try {
			if (!ioToUse.supports(file, false)) {
				throw new IOException("[" + ioToUse.getClass().getSimpleName()
						+ "] " + resource.getString("cannotHandleFileFormat")
						+ "\n" + file + "\n"
						+ resource.getString("cannotHandleFileFormatExpected")
						+ ": " + ioToUse.getSupportedFilesDescription(false));
			}
			ioToUse.save(file, graphToSave);
			unbbayes.io.ReaderChoices.used(file, ioToUse.getReaderId());
			LearnedFromFileIO.saveBeside(file, ioToUse, graphToSave);
		} catch (NullPointerException e) {
			throw new UBIOException(
					resource.getString("cannotHandleFileFormat"), e);
		}

		return true;

	}
	
	/**
	 *  Loads the probabilistic network from both .net and .xml format, depending
	 *  on the file's extension
	 * @param file : file to load
	 * @param moduleToUse : the module/plugin to use in order to load file.
	 * @return the new created module filled the network described by file
	 * @throws IOException 
	 */
	public UnBBayesModule loadNet(final File file, UnBBayesModule moduleToUse) throws IOException {
		
		UnBBayesModule mod = null;
		mod = moduleToUse.openFile(file);
		
		// OBS. FileExtensionIODelegator.MoreThanOneCompatibleIOException is managed
		// differently by load and save. This is because load is done by the module and the
		// save is done by IO (on load, we are not sure what module to use, but on save we
		// are sure that we should use the currently active module/window).
		// Thats why MoreThanOneCompatibleIOException must be treated by modules on load,
		// but treated by UnBBayesFrame on save.
		
		return mod;
		
	}
	
	
	/**
	 * Method responsible for creating a network based on its variables.
	 *
	 * @param nodeList List of nodes to create the network.
	 * @return The probabilistic network created.
	 */
	public ProbabilisticNetwork makeProbabilisticNetwork(ArrayList<Node> nodeList) {
		getScreen().setCursor(new Cursor(Cursor.WAIT_CURSOR));
		ProbabilisticNetwork net = new ProbabilisticNetwork("learned net");
		Node noFilho = null;
		Node noPai = null;
		Edge arcoAux = null;
		Node aux;
		boolean direction = true;
		for (int i = 0; i < nodeList.size(); i++) {
			noFilho = nodeList.get(i);
			net.addNode(noFilho);
			for (int j = 0; j < noFilho.getParents().size(); j++) {
				noPai = (Node)noFilho.getParents().get(j);
				noPai.getChildren().add(noFilho);
				arcoAux = new Edge(noPai, noFilho);
				for(int k = 0 ; k < noPai.getParents().size() && direction; k++){
					aux = (Node)noPai.getParents().get(k);
					if(aux == noFilho){
						noPai.getParents().remove(k);
						direction = false;
					}                      		
				}                 
				arcoAux = new Edge(noPai, noFilho);                
				arcoAux.setDirection(direction);                	
				direction = true;
				net.getEdges().add(arcoAux);
			}
		}        		
		return net;
	}
	
	/**
	 * Shows the given probabilistic network in edition or compilation mode.
	 *  
	 * @param net
	 */
	public void showProbabilisticNetwork(ProbabilisticNetwork net){
		NetworkWindow netWindow = new NetworkWindow(net);
		if (! netWindow.getNetworkController().compileNetwork()) {
			netWindow.changeToPNEditionPane();            
			
		} else{
			netWindow.changeToPNCompilationPane();		
		}		
		getScreen().addWindow(netWindow);
		getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));    	
	}

	/**
	 * This method attempts to handle command line arguments in GUI mode
	 * @param args
	 * @throws IOException 
	 */
	public void handleCommandLineArguments(String[] args)  {
		try {
			if (args == null) {
				return;
			}
			TextModeRunner argumentExtractor = TextModeRunner.newInstance(args);
			Map<String, String> argumentValues = argumentExtractor.extractArguments(args);
			
			// extract the network file to load BN from.
			String netFileName = argumentValues.get(TextModeRunner.NET_FILE_ARGUMENT);
			if (netFileName != null) {
				File currentFile = new File(netFileName);
				UnBBayesModule mod = new NetworkWindowBuilder().buildUnBBayesModule();
				Thread.sleep(1);
				mod = loadNet(currentFile , mod);
				Thread.sleep(1);
				if (mod != null) {
					mod.setFile(currentFile);
					Thread.sleep(1);
					this.getScreen().addWindow(mod);
					final UnBBayesModule opened = mod;
					javax.swing.SwingUtilities.invokeLater(() -> getScreen().showLoadWarnings(opened, currentFile));
				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Error handling command line arguments", e);
		}
	}

	/**
	 * @return the screen
	 */
	public UnBBayesFrame getScreen() {
		return screen;
	}

	/**
	 * @param screen the screen to set
	 */
	public void setScreen(UnBBayesFrame screen) {
		this.screen = screen;
	}

	
	
}

