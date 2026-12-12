package unbbayes.simulation.montecarlo.controller;


public class MonteCarloThread implements Runnable {
	
	protected MCMainController controller;

	public static Thread t;

	public MonteCarloThread(MCMainController controller) {
		this.controller = controller;
		t = new Thread(this, "Progress");
		t.start();
	}

	public void run() // The long task that needs to be run as a thread
	{
		controller.startMC();
	}

}
