package unbbayes.controller;

import java.awt.Container;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.ResourceBundle;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** This class shows a screen that initializes a loading and shows
 *  it's status for the FileHistoryController instance
 *
 *  @author Danilo Balby Silva Castanheira (danbalby@yahoo.com)
 *  @version $1.0 $ (07/04/2003)
 */
public class ProgressDialog extends JDialog
{
	
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	
	
	/** Create an instance of this class  */
	public ProgressDialog(String message, IProgress progress)
	{
		resource = unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.controller.resources.ControllerResources.class.getName());
		
		setTitle(resource.getString("loading"));
		setSize(280,130);
		setModal(true);
		setResizable(false);
		
		//center screen
		Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
   		Dimension frameSize = getSize();
   		if (frameSize.height > screenSize.height) 
   		{
      		frameSize.height = screenSize.height;
    	}
    	if (frameSize.width > screenSize.width) 
    	{
     		 frameSize.width = screenSize.width;
    	}
		setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);

		Container contentPane = getContentPane();
		
		//label
		JPanel panelLabel = new JPanel();
		contentPane.add(panelLabel, "North");
		if (message != null)
		{
			JLabel label = new JLabel(resource.getString("loading")+message);		
			panelLabel.add(label);
		}
		
		
		//progress bar
		JPanel panelProgress = new JPanel();
		contentPane.add(panelProgress, "Center");
		///////////
		min = 0;
		max = progress.maxCount();
		this.progress = progress;
		///////////
		progressBar = new JProgressBar(min,max);
		panelProgress.add(progressBar);
						
		//button
		JPanel panelButton = new JPanel();
		contentPane.add(panelButton, "South");
		JButton cancelButton = new JButton(resource.getString("cancel"));
		panelButton.add(cancelButton);
		cancelButton.addActionListener(
			new ActionListener()
			{
				public void actionPerformed(ActionEvent e)
				{
					activity.requestCancel();
					activity.interrupt();
					activityMonitor.stop();
					hide();		
				}
			});
		
		//startActivity: when it ends, the dialog closes at once instead of at the next tick of the 500 ms monitor,
		// which held every save open for at least half a second (#2694)
		activity = new LoadingActivity(progress,max) {
			@Override
			public void run() {
				try {
					super.run();
				} finally {
					finished = true;
					SwingUtilities.invokeLater(new Runnable() {
						public void run() {
							closeIfFinished();
						}
					});
				}
			}
		};
		// the activity may end before the dialog is on screen: then it closes as soon as it opens
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowOpened(WindowEvent e) {
				closeIfFinished();
			}
		});
					
		//activityMonitor
		activityMonitor = new Timer(500,
			new ActionListener()
			{
				public void actionPerformed(ActionEvent e)
				{
					int current = activity.getCurrent();
					progressBar.setValue(current);
					progressBar.setStringPainted(true);
					progressBar.setString(current+resource.getString("of")+max);
					if(current==activity.getTarget())
					{	
						activityMonitor.stop();
						hide();
					}
				}
			});
	}
	
	/**
	 * Starts the loading and waits for it to end. Any thread may call it.
	 * @return whether the activity ran to its end: false if the user cancelled it, or if the calling thread was
	 *         interrupted while it waited (the activity is then cancelled, and the thread's interrupt flag stays set)
	 */
	public boolean load()
	{
		if(max>NEED_DIALOG_VALUE)
		{
			activity.start();
			activityMonitor.start();
			showOnEventThread();
			return !activity.wasActivityCancelled();
		}
		else
		{
			while (progress.next());
			return true;
		}
	}
	
	/**
	 * Shows this modal dialog on the event thread and returns once it is hidden. {@code Dialog.show()} makes the dialog
	 * visible first and starts its modal loop a moment later; a {@code hide()} between the two finds no loop to end, and
	 * {@code show()} then waits forever (#2899). Every {@code hide()} here runs on the event thread, so with
	 * {@code show()} there too, none can run before the loop does.
	 */
	private void showOnEventThread() {
		if (SwingUtilities.isEventDispatchThread()) {
			show();
			return;
		}
		try {
			SwingUtilities.invokeAndWait(new Runnable() {
				public void run() {
					show();
				}
			});
		} catch (InterruptedException e) {
			// nobody waits for the result any more: stop the activity, whose end closes the dialog
			activity.requestCancel();
			Thread.currentThread().interrupt();
		} catch (InvocationTargetException e) {
			// show() throws only unchecked exceptions: hand on what it threw
			activity.requestCancel();
			activityMonitor.stop();
			throw new IllegalStateException(e.getCause());
		}
	}

	//--------------------------------------------------------------------//
	
	public final int NEED_DIALOG_VALUE = 1000;
	private IProgress progress;	
	private Timer activityMonitor;
	/** Set by the activity's thread when it ends, normally or not (#2694). */
	private volatile boolean finished = false;

	/**
	 * Closes the dialog if the activity has ended and the dialog is showing, on the event thread. A modal
	 * {@code show()} returns once the dialog is hidden; the window-opened check covers an activity that ended
	 * before the dialog appeared, so {@code show()} can never wait for a monitor tick that will not close it.
	 */
	private void closeIfFinished() {
		if (finished && isVisible()) {
			activityMonitor.stop();
			hide();
		}
	}
	private LoadingActivity activity;
	private JProgressBar progressBar;
	private int min;
	private int max;
	private ResourceBundle resource;
}
