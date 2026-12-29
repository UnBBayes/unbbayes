package unbbayes.learning;


import java.awt.event.MouseEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

import javax.swing.DefaultListModel;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.SwingWorker;

import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.StructureLearner;
import unbbayes.learning.bootstrap.BootstrapArcStrength;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

public class OrdenationInterationController {
	
	private ArrayList<Node> variables;
	private OrdenationWindow frame;
	/*Paradigm algorithm metric parameter*/
	private String[] pamp;

	/** Whether the user moved a variable in the order list; K2 on an unchanged order gets a warning (#1083). */
	private boolean orderChanged = false;

	/** Asks about K2 without an order; a message box unless a test sets another (#1083). */
	private LearnerDefaults.OrderWarningPrompt orderWarningPrompt = new LearnerDefaults.OrderWarningPrompt() {
		public LearnerDefaults.OrderWarningChoice ask() {
			return showOrderWarning();
		}
	};
	
	/** The data, for bootstrap averaging (#1863); null when the window was opened without them. */
	private int[][] matrix;
	private int[] vector;
	private long caseNumber;
	private boolean compacted;

	/** The averaged network of the last bootstrap run that finished; null if none did (#1863). */
	private Dag bootstrapNetwork;

	/** The bootstrap run in progress, or null; touched on the window's thread only. */
	private SwingWorker<Dag, Integer> bootstrapWorker;

	/** Stops {@link #bootstrapWorker} between resamples; the worker's thread is interrupted as well. */
	private CancelFlag bootstrapCancel;

	/** Shows an error message; a message box unless a test sets another (#1863). */
	private ErrorPrompt errorPrompt = new ErrorPrompt() {
		public void show(String message) {
			javax.swing.JOptionPane.showMessageDialog(frame, message, LearningWindows.text("errorTitle"),
					javax.swing.JOptionPane.ERROR_MESSAGE);
		}
	};

	/** Where the controller reports an error the user must read (#1863): a message box, or a test's list. */
	interface ErrorPrompt {
		/** @param message the error, in the interface's language */
		void show(String message);
	}

	public OrdenationInterationController(ArrayList<Node> variables, OrdenationWindow frame){
		this.variables = variables;
		this.frame = frame;				
		pamp = new String[4];			
	}
	
	public void upEvent(){
		JList ordenationJL = frame.getOrdenationJL();		
		DefaultListModel listModel   =  (DefaultListModel)ordenationJL.getModel();
		ArrayList<Node> auxVector = new ArrayList<Node>();
        String auxName = (String)ordenationJL.getSelectedValue();
        LearningNode aux = null;
        int index = ordenationJL.getSelectedIndex();
        if (index != 0){
            orderChanged = true;
            listModel.remove(index);
            index--;
            listModel.add(index, auxName);
            for (int i = 0 ; i < variables.size() ; i++ ){
                 aux = (LearningNode)variables.get(i);
                 if (aux.getName().equals(auxName)){
                     variables.remove(i);
                     for(int j = 0; j < i -1 ; j++){
                         auxVector.add(variables.get(j));
                     }
                     auxVector.add(aux);
                     for (int k = i -1 ; k < variables.size() ; k++){
                          auxVector.add(variables.get(k));
                     }
                     variables = auxVector;            
                     ordenationJL.setSelectedIndex(index);
                     break;
                 }
            }
        }			        
	}
	
	public void downEvent(){
		JList ordenationJL = frame.getOrdenationJL();		
		DefaultListModel listModel   =  (DefaultListModel)ordenationJL.getModel();
		ArrayList<Node> auxVector = new ArrayList<Node>();
        String auxName = (String)ordenationJL.getSelectedValue();
        LearningNode aux = null;
        int index = ordenationJL.getSelectedIndex();
        if (index < listModel.getSize()-1){
            orderChanged = true;
            listModel.remove(index);
            index++;
            listModel.add(index, auxName);
            for (int i = 0 ; i < variables.size() ; i++ ){
                 aux = (LearningNode)variables.get(i);
                 if (aux.getName().equals(auxName)){
                     variables.remove(i);
                     for(int j = 0; j < i +1 ; j++){
                         auxVector.add(variables.get(j));
                     }
                     auxVector.add(aux);
                     for (int k = i +1 ; k < variables.size() ; k++){
                          auxVector.add(variables.get(k));
                     }
                     variables = auxVector;    
                     ordenationJL.setSelectedIndex(index);
                     break;
                 }
            }
        }				
	}
	
	public String[] getPamp(){
		return pamp;		
	}	
	
	public void continueEvent(String p, String a, String m, String param){
		continueEvent(p, a, m, param, null);
	}

	/**
	 * Continue, with or without bootstrap averaging (#1863). Without it, the choice is kept and the window
	 * closes, as before. With it, the resamples are learned here, off the window's thread, while the window
	 * shows the progress and a Cancel; when they finish, the averaged network is kept
	 * ({@link #getBootstrapNetwork()}) and the window closes. A cancelled run leaves the window open, with no
	 * network and no message.
	 *
	 * @param p         the paradigm
	 * @param a         the algorithm
	 * @param m         the metric
	 * @param param     the parameter
	 * @param bootstrap the bootstrap options, or null to learn once; ignored unless
	 *                  {@link BootstrapStructureRunner#supports(String, String)} and the window has data
	 */
	public void continueEvent(String p, String a, String m, String param, BootstrapStructureRunner bootstrap){
		/*Paradigm Algorithm Metric Parameter*/
		// K2 on the file's own order gets a warning first (#1083, D4); null: back to the dialog to set the order
		String[] chosen = LearnerDefaults.resolve(p, a, m, param, orderChanged, orderWarningPrompt);
		if (chosen == null) {
			return;
		}
		if (bootstrap != null && hasLearningData() && BootstrapStructureRunner.supports(chosen[0], chosen[1])) {
			startBootstrap(chosen, bootstrap);
			return;
		}
		bootstrapNetwork = null;
		System.arraycopy(chosen, 0, pamp, 0, pamp.length);
		if (frame != null) {
			frame.dispose();
		}
	}

	/**
	 * Gives the controller the data the window learns from, for bootstrap averaging (#1863). Without them
	 * the window does not offer it (TAN and BAN, which open the window without data).
	 *
	 * @param matrix     the state indexes, one row per case
	 * @param vector     how many times each row occurs, for compacted data; may be null
	 * @param caseNumber the number of rows read
	 * @param compacted  whether the rows carry a count
	 */
	public void setLearningData(int[][] matrix, int[] vector, long caseNumber, boolean compacted) {
		this.matrix = matrix;
		this.vector = vector;
		this.caseNumber = caseNumber;
		this.compacted = compacted;
	}

	/** @return whether the window has the data that bootstrap averaging needs */
	public boolean hasLearningData() {
		return matrix != null;
	}

	/**
	 * @return the averaged network of the bootstrap run the user continued with, to be set as the variables'
	 *         parents ({@link BootstrapStructureRunner#applyTo}) instead of running the algorithm once; null
	 *         when the user continued without bootstrap averaging (#1863)
	 */
	public Dag getBootstrapNetwork() {
		return bootstrapNetwork;
	}

	/** @return whether a bootstrap run is in progress */
	public boolean isBootstrapRunning() {
		return bootstrapWorker != null;
	}

	/**
	 * Stops the bootstrap run in progress, if any: the window comes back with no network and no message.
	 * Safe to call when nothing runs.
	 */
	public void cancelBootstrap() {
		if (bootstrapWorker == null) {
			return;
		}
		bootstrapCancel.cancel();
		// interrupts the worker thread, which stops the search within one score (#1687)
		bootstrapWorker.cancel(true);
		// the window comes back now, whether or not the worker has handed back its end yet
		bootstrapFinished();
	}

	/** Forgets the run and unlocks the window; called once per run, from Cancel or when the run ends. */
	private void bootstrapFinished() {
		bootstrapWorker = null;
		bootstrapCancel = null;
		if (frame != null) {
			frame.bootstrapEnded();
		}
	}

	/**
	 * Starts a bootstrap run on a worker thread. The data and the variables' options are read here, on the
	 * window's thread; the progress and the result come back to it.
	 */
	private void startBootstrap(final String[] chosen, final BootstrapStructureRunner bootstrap) {
		if (bootstrapWorker != null) {
			return; // one run at a time; the window disables Continue while one runs
		}
		final Dataset data;
		try {
			data = BootstrapStructureRunner.countedDataset(variables, matrix, vector, caseNumber, compacted);
		} catch (IllegalArgumentException e) {
			errorPrompt.show(e.getMessage()); // missing values, or too many cases
			return;
		}
		final StructureLearner base = BootstrapStructureRunner.baseLearner(chosen, variables);
		final CancelFlag cancel = new CancelFlag();
		final int total = bootstrap.getResamples();
		bootstrapCancel = cancel;
		bootstrapWorker = new SwingWorker<Dag, Integer>() {
			@Override
			protected Dag doInBackground() {
				return bootstrap.learn(base, data, cancel, new BootstrapArcStrength.Progress() {
					public void resampleDone(int done, int all) {
						publish(done);
					}
				});
			}

			@Override
			protected void process(List<Integer> chunks) {
				if (frame != null && bootstrapWorker == this) {
					frame.showBootstrapProgress(chunks.get(chunks.size() - 1), total);
				}
			}

			@Override
			protected void done() {
				if (bootstrapWorker != this) {
					return; // cancelled: cancelBootstrap already brought the window back
				}
				bootstrapFinished();
				Dag result;
				try {
					result = get();
				} catch (CancellationException e) {
					return; // Cancel: back to the window, no network, no message
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				} catch (ExecutionException e) {
					Throwable cause = e.getCause() == null ? e : e.getCause();
					if (!(cause instanceof LearningCancelledException)) {
						errorPrompt.show(MessageFormat.format(LearningWindows.text("bootstrapFailed"),
								String.valueOf(cause.getMessage())));
					}
					return;
				}
				bootstrapNetwork = result;
				System.arraycopy(chosen, 0, pamp, 0, pamp.length);
				if (frame != null) {
					frame.dispose();
				}
			}
		};
		if (frame != null) {
			frame.bootstrapStarted(total);
		}
		bootstrapWorker.execute();
	}

	/**
	 * Shows an error the user must read, such as a bootstrap option out of range (#1863).
	 *
	 * @param message the error, in the interface's language
	 */
	void showError(String message) {
		errorPrompt.show(message);
	}

	/** @param prompt shows errors in place of the message box (tests) */
	void setErrorPrompt(ErrorPrompt prompt) {
		this.errorPrompt = prompt;
	}

	/**
	 * The K2 warning as a message box over the dialog, its texts from the Learning bundle (EN/PT).
	 *
	 * @return the user's answer; closing the box goes back to the dialog
	 */
	private LearnerDefaults.OrderWarningChoice showOrderWarning() {
		java.util.ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.learning.resources.Resources.class.getName());
		Object[] options = { resource.getString("k2UseRecommended"), resource.getString("k2KeepK2"),
				resource.getString("k2SetOrder") };
		int answer = javax.swing.JOptionPane.showOptionDialog(frame, resource.getString("k2OrderWarning"),
				resource.getString("k2OrderWarningTitle"), javax.swing.JOptionPane.DEFAULT_OPTION,
				javax.swing.JOptionPane.WARNING_MESSAGE, null, options, options[0]);
		switch (answer) {
		case 0:
			return LearnerDefaults.OrderWarningChoice.USE_RECOMMENDED;
		case 1:
			return LearnerDefaults.OrderWarningChoice.KEEP_K2;
		default:
			return LearnerDefaults.OrderWarningChoice.CANCEL;
		}
	}

	/** @param prompt asks about K2 without an order in place of the message box (tests) */
	void setOrderWarningPrompt(LearnerDefaults.OrderWarningPrompt prompt) {
		this.orderWarningPrompt = prompt;
	}

	/** @return whether the user moved a variable in the order list */
	boolean isOrderChanged() {
		return orderChanged;
	}
	
	public void relationsEvent(){
		new RelationsWindow(variables);		
	}
	

	public void doubleClickEvent(MouseEvent e){
		int nClick = e.getClickCount();
        if (nClick == 2){
             JList list = (JList)e.getSource();
             if (!list.isSelectionEmpty()){
                 LearningNode aux = null;
                 Object object = list.getSelectedValue();
                 String name = object.toString();
                 for (int i = 0 ; i < variables.size(); i++ ){
                     aux = (LearningNode)variables.get(i);
                     if (aux.getName().equals(name)){
                         break;
                     }
                 }
                 new OptionsWindow(aux);
             }
        }				
	}
	
	public void paradigmEvent(int index){			
    	JComboBox algorithmsList = frame.getAlgorithmList(); 		
        algorithmsList.removeAllItems();	    	
		JComboBox metricList = frame.getMetricList();
   	    metricList.removeAllItems();    
        if(index ==0 ){            	        	
          	for(int i = 0; i < frame.getScoringSize(); i++){			    
           		algorithmsList.addItem(frame.getPonctuatioAlgorithms(i));            		
           	}
           	for(int i = 0; i < frame.getMetricsSize(); i++){			    
           		metricList.addItem(frame.getMetrics(i));            		
           	}
           	metricList.setEnabled(true);
           	// back on score-based search: the default learner again, not the first items (#1083)
           	LearnerDefaults.select(algorithmsList, metricList);
	    } else if(index == 1) {	    	
	 	    for(int i = 0; i < frame.getIcSize(); i++){			    
           		algorithmsList.addItem(frame.getIcAlgorithms(i));            		
		    }            	            	
		    metricList.setEnabled(false);
        }		
	}	
	
	public ArrayList<Node> getVariables(){
		return this.variables;	
	}

}
