package unbbayes.controller;

import java.awt.Container;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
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
	
	/** start the loading 
	 * @return boolean value indication if activity was terminated successfully or not
	 * */
	public boolean load()
	{
		if(max>NEED_DIALOG_VALUE)
		{
			activity.start();
			activityMonitor.start();
			show();
			return !activity.wasActivityCancelled();
		}
		else
		{
			while (progress.next());
			return true;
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
