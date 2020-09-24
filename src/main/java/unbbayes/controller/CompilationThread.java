package unbbayes.controller;

import unbbayes.gui.NetworkWindow;


public class CompilationThread implements Runnable {

	private NetworkController controller;
	private NetworkWindow netWindow;
	public static Thread t;

	public CompilationThread(NetworkController controller, NetworkWindow netWindow) {
		this.controller=controller;
		this.netWindow=netWindow;
		t = new Thread(this,"progress");
		t.start();
	}

	// TODO - Rommel - It would be better to have a controller that had the code below and we just had to delegate
	// responsability to this controller.
	public void run() {
		if (! controller.compileNetwork()) {
            return;
        }
        netWindow.changeToPNCompilationPane();
	}
	

}
