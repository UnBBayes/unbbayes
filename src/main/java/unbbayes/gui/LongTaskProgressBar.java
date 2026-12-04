package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;

import unbbayes.util.longtask.ILongTaskProgressObserver;
import unbbayes.util.longtask.LongTaskProgressChangedEvent;

public class LongTaskProgressBar implements ILongTaskProgressObserver {

	private JButton cancelButton;
	
	public JButton getCancelButton() {
		return cancelButton;
	}

	private JProgressBar progressBar;
	
	public JProgressBar getProgressBar() {
		return progressBar;
	}

	/**
	 * The bar's own window, created only when the bar is shown in it
	 * ({@link #showProgressBar()}). A caller that puts the bar and its Cancel button in its
	 * own pane, as the evaluation pane does, gets no frame: each run used to leave a hidden,
	 * undisposed JFrame behind (issue #121).
	 */
	private JFrame frm;

	private Container content;

	private Thread t;

	public LongTaskProgressBar(boolean showProgressBar) {
		this("Reading...", showProgressBar);
	}
	
	public LongTaskProgressBar(String title, boolean showProgressBar) {
		cancelButton = new JButton("Cancel");
		cancelButton.setBounds(100, 35, 100, 25);
		cancelButton.addActionListener(new CancelActionListener()); // Add the button's action
		progressBar = new JProgressBar(0, 10000);
		progressBar.setValue(0);
		progressBar.setStringPainted(true);
		Border border = BorderFactory.createTitledBorder(title);
		progressBar.setBorder(border);
		if (showProgressBar) {
			showProgressBar();
		}
	}

	/**
	 * @param t thread to interrupt when Cancel is clicked. The task it runs must check
	 * for the interrupt and stop by itself (issue #121).
	 */
	public void setThread(Thread t) {
		this.t = t;
	}

	public void setProgressBar(int n) {
		progressBar.setValue(n);
	}

	public void hideProgressBar() {
		if (frm != null) {
			frm.setVisible(false);
		}
	}
	
	/** Shows the bar and its Cancel button in a frame of their own, created on first use. */
	public void showProgressBar() {
		if (frm == null) {
			frm = new JFrame();
			frm.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			content = frm.getContentPane();
			content.add(cancelButton);
			content.add(progressBar, BorderLayout.NORTH);
			frm.setSize(300, 100);
		}
		frm.setVisible(true);
	}
	
	public void update(){
		progressBar.paintImmediately(0, 0, progressBar.getWidth(), progressBar.getHeight()); 
	}
	
	/**
	 * Shows the task's progress. Called by the task, usually on its own thread: then the
	 * bar is updated later on the event dispatch thread, as Swing requires (issue #117).
	 * On the event dispatch thread (a task that blocks it) the bar is painted at once.
	 */
	public void update(final LongTaskProgressChangedEvent status) {
		if (!SwingUtilities.isEventDispatchThread()) {
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					progressBar.setValue(status.getPercentageDone());
				}
			});
			return;
		}
		progressBar.setValue(status.getPercentageDone()); 
		update(); 
	}

	/**
	 * Cancels the task: closes the frame (if shown) and interrupts the thread set with
	 * {@link #setThread(Thread)}, if any. It used to call {@code Thread.stop()}, which
	 * throws {@code UnsupportedOperationException} since Java 20 (issue #121).
	 */
	protected class CancelActionListener implements ActionListener {

		public void actionPerformed(ActionEvent e) {
			if (frm != null) {
				frm.setVisible(false);
				frm.dispose();
			}
			if (t != null) {
				t.interrupt();
			}
		}
	}

}
