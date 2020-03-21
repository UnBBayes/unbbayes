package unbbayes.evaluation.controller;


public class EvaluationThread implements Runnable {

	public static Thread t;

	private EvaluationController controller;

	public EvaluationThread(EvaluationController controller) {
		this.controller = controller;
		t = new Thread(this, "Progress");
		t.start();
	}

	public void run() {
		controller.runEvaluation();
	}

}

