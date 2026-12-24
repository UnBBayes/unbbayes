package unbbayes.simulation.montecarlo.controller;

import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.util.ResourceBundle;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import unbbayes.controller.FileHistoryController;
import unbbayes.gui.LongTaskProgressBar;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.montecarlo.gui.MCParametersPane;
import unbbayes.simulation.montecarlo.io.MonteCarloIO;
import unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling;

/**
 * Class responsible for controlling the user action for generating samples for a BN.
 * 
 * @author Danilo Custódio (danilocustodio@gmail.com)
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 */
public class MCMainController {
	
	/** Load resource file from this package */
  	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.simulation.montecarlo.resources.MCResources.class.getName());
	
	private MCParametersPane paramPane;
	private BaseIO io;
	private ProbabilisticNetwork pn;
	private IMonteCarloSampling mc;
	/** The UnBBayes window the dialogs belong to (#552); may be null. */
	private Window owner;
	
	/**
	 * Constructs this controller and run immediately
	 * @param mc
	 */
	public MCMainController(IMonteCarloSampling mc){	
		this(mc,true);
	}	
	
	/**
	 * Constructor using fields
	 * @param mc : the sampling to be used by thread
	 * @param run : if true, tells this controller to run the program immediately
	 */
	public MCMainController(IMonteCarloSampling mc, boolean run){	
		this(mc, run, null);
	}	
	
	/**
	 * Constructor with the window the file chooser and the sample size dialog belong to (#552).
	 * @param mc : the sampling to be used by thread
	 * @param run : if true, tells this controller to run the program immediately
	 * @param owner : the UnBBayes window; null gives dialogs without owner
	 */
	public MCMainController(IMonteCarloSampling mc, boolean run, Window owner){	
		this.mc = mc;
		this.owner = owner;
		// start only once a network is loaded: cancelling the file chooser ends quietly,
		// and a file that fails to load has already been reported by loadNet (#477)
		if (run && loadNet()) {
			this.startupParameters();
		}
	}	
	
	/**
	 * Asks the user for a network file (.net or XMLBIF) and loads it as this controller's
	 * network ({@link #setPn}). Shows an error message if the file can't be loaded.
	 *
	 * @return true if a network was loaded; false if the user cancelled or loading failed
	 */
	protected boolean loadNet(){			
		try{			
			JFileChooser chooser = createFileChooser();
			int option = chooser.showOpenDialog(owner);
			if (option == JFileChooser.APPROVE_OPTION) {
				if (chooser.getSelectedFile() != null) {
					rememberFolder(chooser);
					String fileName = chooser.getSelectedFile().getName();
					if(fileName.endsWith(".net")){
						io = new NetIO();						
					}
					else{
						io = new XMLBIFIO(); 
					}
					this.setPn((ProbabilisticNetwork)io.load(chooser.getSelectedFile()));
					return getPn() != null;
				}
			}
		}catch(Exception e){
        	JOptionPane.showMessageDialog(paramPane, resource.getString("loadNetException"), resource.getString("error"), JOptionPane.ERROR_MESSAGE);
        }
		return false;
	}
	
	/**
	 * The file window for the network. It starts in the folder that File &gt; Open and Save use, not in the
	 * folder UnBBayes was started from: the desktop app is started in the root of the disk (#2958).
	 *
	 * @return a new file window, not shown yet
	 */
	JFileChooser createFileChooser() {
		String[] nets = new String[] { "net", "xml" };
		JFileChooser chooser = new JFileChooser(FileHistoryController.getInstance().getCurrentDirectory());
		chooser.setMultiSelectionEnabled(false);
		chooser.addChoosableFileFilter(new SimpleFileFilter(nets, resource.getString("netFileFilter")));
		return chooser;
	}

	/**
	 * Makes the folder the user chose a file in the one that the next file window starts in, File &gt; Open's
	 * included (#2958).
	 *
	 * @param chooser the file window the user has just accepted
	 */
	void rememberFolder(JFileChooser chooser) {
		FileHistoryController.getInstance().setCurrentDirectory(chooser.getCurrentDirectory());
	}

	public void addListeners(){
		paramPane.addOKListener(okListener);
	}
	
	private int validaNatural(String n){
		try{
			int numero = Integer.parseInt(n);
			if(numero > 0){			
				return numero;
			}
			return -1;
		}catch(NumberFormatException nfe){
			return -1;			
		}		
	}
	
	ActionListener okListener = new ActionListener(){
		public void actionPerformed(ActionEvent ae){
			// to do on pressing OK
			if (getPn() != null) {
				new MonteCarloThread(MCMainController.this); // calling thread interface
			} else {
				throw new IllegalStateException(resource.getString("selectFile"));
			}
		}	
	};
	
	public void startMC() {
		int n = validaNatural(paramPane.getSampleSize());
		if (n != -1) {
			// Start progress bar
	    	LongTaskProgressBar pb = new LongTaskProgressBar("Sampling", true);
	    	// Register progress bar as observer of the long task mc
	    	mc.registerObserver(pb);
	    	// Add thread to progress bar to allow canceling the operation
	    	pb.setThread(MonteCarloThread.t);
	    	// Run the long task
			mc.start(pn, n);
			// Hides the frame of the progress bar
			pb.hideProgressBar(); 
			try {
				MonteCarloIO io = new MonteCarloIO(mc.getSampledStatesMatrix());
				io.makeFile(mc.getSamplingNodeOrderQueue());
				JOptionPane.showMessageDialog(paramPane, resource
						.getString("saveSuccess"), resource
						.getString("success"), JOptionPane.INFORMATION_MESSAGE);
				closeParameters(); // done: the dialog no longer stays open after saving (#552)
			} catch (IOException e) {
				JOptionPane.showMessageDialog(paramPane, resource
						.getString("saveException"), resource
						.getString("error"), JOptionPane.ERROR_MESSAGE);
			}
		} else {
			JOptionPane.showMessageDialog(paramPane, resource
					.getString("sampleSizeException"), resource
					.getString("error"), JOptionPane.ERROR_MESSAGE);
		}
		
		
	}

	/**
	 * @return the paramPane
	 */
	public MCParametersPane getParamPane() {
		return paramPane;
	}

	/**
	 * @param paramPane the paramPane to set
	 */
	public void setParamPane(MCParametersPane paramPane) {
		this.paramPane = paramPane;
	}

	/**
	 * 
	 * @return
	 */
	public ProbabilisticNetwork getPn() {
		return pn;
	}

	/**
	 * Sets the value of Probabilistic network 
	 * @param pn
	 */
	public void setPn(ProbabilisticNetwork pn) {
		this.pn = pn;
	}
	
	/**
	 * Opens the parameter panel.
	 */
	public void startupParameters() {
		if (getPn() == null) {
			throw new IllegalStateException(resource.getString("selectFile"));
		}
		paramPane = new MCParametersPane(owner);
		addListeners();
		// shown later on the event thread: the dialog is modal, and showing it here would block the caller
		// (a module being added to the desktop) until it closes
		final MCParametersPane pane = paramPane;
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				pane.setVisible(true);
			}
		});
	}
	
	/** Closes the sample size dialog, on the event thread. */
	protected void closeParameters() {
		final MCParametersPane pane = paramPane;
		if (pane == null) {
			return;
		}
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				pane.dispose();
			}
		});
	}
	
	/** @return the UnBBayes window the dialogs belong to, or null */
	public Window getOwner() {
		return owner;
	}
	
	/** @param owner the UnBBayes window the next dialogs belong to */
	public void setOwner(Window owner) {
		this.owner = owner;
	}

}