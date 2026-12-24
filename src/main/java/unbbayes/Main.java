package unbbayes;

import java.io.IOException;

import javax.swing.SwingUtilities;

import unbbayes.controller.MainController;
import unbbayes.example.TextModeRunner;
import unbbayes.gui.Theme;
import unbbayes.util.Debug;
import unbbayes.util.LocalHostNameConfigurationFactory;

/**
 *  This class starts UnBBayes
 *
 *@author   Michael S. Onishi (mso@gmail.com)
 *@author 	Rommel N. Carvalho (rommel.carvalho@gmail.com)
 *@version    24 de Junho de 2001
 *
 *@author Shou Matsumoto
 *@version 13-08-2009
 *			Added console mode.
 *
 * The graphical user interface is created on the Swing event dispatch thread
 * (see {@link #startGraphicalMode(String[])}), as required by Swing's
 * single-thread rule (issue #36).
 */

public class Main {
	
    /**
     *  Starts UnBBayes.
     * @throws IOException 
     */
    public static void main(String[] args) {
    	// before anything logs: keeps Log4j from looking up this computer's name on the network (#2903)
    	LocalHostNameConfigurationFactory.install();
    	// TextModeRunner was moved to MEBN plugin
//    	// extract -t param, expecting at first place
//    	if (args.length > 0 && args[0].equalsIgnoreCase("-t")) {
//    		String[] newArgs = new String[args.length-1];
//    		System.arraycopy(args, 1, newArgs, 0, newArgs.length);
//    		// start in text mode
//    		TextModeRunner.main(newArgs);    		
//    	} else {
//    		// normal mode
//    		new MainController();
//    	}
    	
    	
    	boolean hasForceGUIMode = false;
    	// check if debug mode and/or gui mode
    	for (String arg : args) {
			if (arg.equalsIgnoreCase("-d")) {
				Debug.setDebug(true);
				Debug.println("Debug mode is on.");
				if (hasForceGUIMode) {
					// break only if we found all relevant arguments
					break;
				}
			}
			if (arg.equalsIgnoreCase("-gui")) {
				hasForceGUIMode = true;
				Debug.println("Forcing GUI.");
				if (Debug.isDebugMode()) {
					// break only if we found all relevant arguments
					break;
				}
			}
		}
    	
    	if (!hasForceGUIMode && TextModeRunner.hasTextModeCommandLineArgument(args)) {
    		// run command line mode
    		TextModeRunner.main(args);
    	} else {
    		// graphical mode: build and show the GUI on the event dispatch thread
    		startGraphicalMode(args);
    	}
    	
    }
    
    /**
     * Starts the graphical user interface (the {@link MainController} and its
     * {@link unbbayes.gui.UnBBayesFrame}) on the Swing event dispatch thread
     * and returns immediately.
     * <p>
     * Swing components must be created and accessed only on the event dispatch thread (EDT).
     * Building the main frame directly on the thread that runs {@link #main(String[])}
     * may cause intermittent painting glitches or deadlocks, so the start-up
     * is posted with {@link SwingUtilities#invokeLater(Runnable)} instead (issue #36).
     * </p>
     * @param args : command line arguments, passed to {@link MainController#handleCommandLineArguments(String[])}
     * (e.g. a network file to open).
     * @see #startGraphicalMode(String[], GuiStarter)
     */
    public static void startGraphicalMode(final String[] args) {
    	startGraphicalMode(args, new GuiStarter() {
			public void start(String[] arguments) {
				// install the UnBBayes look and feel (issue #2) before any window is built
				try {
					Theme.installAtStartup();
				} catch (Throwable t) {
					// keep the platform default look and feel
					System.err.println("Could not install the UnBBayes theme: " + t);
				}
				MainController controller = new MainController();
				controller.handleCommandLineArguments(arguments);
			}
		});
    }
    
    /**
     * Runs the given GUI start-up routine on the Swing event dispatch thread,
     * using {@link SwingUtilities#invokeLater(Runnable)}.
     * This method returns immediately (it does not wait for the routine to finish).
     * It is separated from {@link #startGraphicalMode(String[])} so that
     * the threading policy can be tested without opening the real main window.
     * @param args : command line arguments to pass to the starter.
     * @param starter : the routine that builds the GUI. Must not be null.
     */
    static void startGraphicalMode(final String[] args, final GuiStarter starter) {
    	SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				starter.start(args);
			}
		});
    }
    
    /**
     * A routine that builds and shows the graphical user interface.
     * {@link Main#startGraphicalMode(String[], GuiStarter)} always calls it
     * on the Swing event dispatch thread.
     */
    interface GuiStarter {
    	/**
    	 * Builds and shows the GUI.
    	 * @param args : the command line arguments of the application.
    	 */
    	void start(String[] args);
    }
    
}
// one changed line, to be taken out again (#3627)
