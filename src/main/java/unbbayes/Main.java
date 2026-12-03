package unbbayes;

import java.io.IOException;

import unbbayes.controller.MainController;
import unbbayes.example.TextModeRunner;
import unbbayes.gui.Theme;
import unbbayes.util.Debug;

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
 */

public class Main {
	
    /**
     *  Starts UnBBayes.
     * @throws IOException 
     */
    public static void main(String[] args) {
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
    		// graphical mode
    		try {
    			Theme.installAtStartup();
    		} catch (Throwable t) {
    			// keep the platform default look and feel
    			System.err.println("Could not install the UnBBayes theme: " + t);
    		}
    		MainController controller = new MainController();
    		controller.handleCommandLineArguments(args);
    	}
    	
    }
    
}
