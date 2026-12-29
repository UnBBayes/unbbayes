package unbbayes.controller;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import unbbayes.controller.resources.ControllerResources;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.util.ResourceController;

/**
 * Propagates new probabilities on several nodes, which can take many rounds (#3494). The caller, on the event dispatch thread,
 * gets the answer or the exception as from {@link JunctionTreeAlgorithm#propagate()}. If it takes longer than a second, a dialog
 * shows the seconds, with <i>Cancel</i>. It shows no percentage, because nobody knows how many rounds are left.
 */
public final class LongPropagation {

	/** A shorter calculation shows nothing, so that nothing flashes. In milliseconds. */
	static final int SHOWN_AFTER = 1000;

	private final JunctionTreeAlgorithm algorithm;
	private final Consumer<BooleanSupplier> work;
	private final CountDownLatch done = new CountDownLatch(1);
	private final Worker worker = new Worker();
	private volatile boolean canceled;
	private Throwable failure;
	private JDialog dialog;
	/** the one that the event dispatch thread waits for, or null */
	private static LongPropagation running;
	private Component window;

	/** What listeners want to do in the window waits until the event dispatch thread is free. */
	private final class Worker extends Thread {
		private final List<Runnable> afterwards = new ArrayList<Runnable>();

		private Worker() {
			super("propagation");
			setDaemon(true);
		}

		@Override
		public void run() {
			try {
				work.accept(() -> canceled);
			} catch (Throwable e) {
				failure = e;
			} finally {
				done.countDown();
				SwingUtilities.invokeLater(() -> {
					if (dialog != null) {
						dialog.dispose();
					}
				});
			}
		}
	}

	private LongPropagation(JunctionTreeAlgorithm algorithm, Consumer<BooleanSupplier> work) {
		this.algorithm = algorithm;
		this.work = work;
	}

	/**
	 * Call on the event dispatch thread.
	 * @param window the dialog's place, may be null
	 * @throws CancellationException if the user canceled it: the evidence and the probabilities are as they were before
	 */
	public static void propagate(JunctionTreeAlgorithm algorithm, Component window) {
		propagate(algorithm, window, SHOWN_AFTER);
	}

	/**
	 * As {@link #propagate(JunctionTreeAlgorithm, Component)}, for a calculation of which that is only a part.
	 * @param work runs on another thread; it is given what tells whether the user canceled it
	 */
	static void run(JunctionTreeAlgorithm algorithm, Component window, Consumer<BooleanSupplier> work) {
		new LongPropagation(algorithm, work).run(window, SHOWN_AFTER);
	}

	static void propagate(JunctionTreeAlgorithm algorithm, Component window, int shownAfter) {
		new LongPropagation(algorithm, canceled -> algorithm.propagate()).run(window, shownAfter);
	}

	/**
	 * For listeners of the algorithm, which must not use the window from another thread, nor wait for the event dispatch thread.
	 * @return true if the step will run after the propagation; false if this isn't the thread of one, so the caller can do it now
	 */
	public static boolean runAfterwards(Runnable step) {
		if (!(Thread.currentThread() instanceof Worker)) {
			return false;
		}
		((Worker) Thread.currentThread()).afterwards.add(step);
		return true;
	}

	/**
	 * Call on the event dispatch thread, which can still get here from the dialog, such as by the system's <i>Quit</i> (#2984).
	 * @return whether a calculation runs for this window
	 */
	public static boolean isRunningFor(Component window) {
		return running != null && running.window != null && running.done.getCount() > 0
				&& SwingUtilities.isDescendingFrom(running.window, window);
	}

	private void run(Component window, int shownAfter) {
		this.window = window;
		LongPropagation before = running;
		running = this;
		algorithm.setFitCanceled(() -> canceled);
		try {
			worker.start();
			if (!isDone(shownAfter)) {
				dialog = createDialog(window);
				if (!isDone(0)) { // the worker's own dispose() can only come later, as this thread handles it
					dialog.setVisible(true); // until it is disposed of
				}
				dialog.dispose();
				isDone(Integer.MAX_VALUE);
			}
		} finally {
			algorithm.setFitCanceled(null);
			running = before;
		}
		for (Runnable step : worker.afterwards) {
			step.run();
		}
		if (failure instanceof RuntimeException) {
			throw (RuntimeException) failure;
		} else if (failure instanceof Error) {
			throw (Error) failure;
		}
	}

	private boolean isDone(int milliseconds) {
		boolean isInterrupted = false;
		try {
			while (true) {
				try {
					return done.await(milliseconds, TimeUnit.MILLISECONDS);
				} catch (InterruptedException e) {
					isInterrupted = true;
				}
			}
		} finally {
			if (isInterrupted) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private JDialog createDialog(Component window) {
		ResourceBundle texts = ResourceController.newInstance().getBundle(ControllerResources.class.getName());
		JDialog ret = new JDialog(window == null ? null : SwingUtilities.getWindowAncestor(window), "UnBBayes",
				JDialog.ModalityType.APPLICATION_MODAL);
		long start = System.nanoTime() - TimeUnit.MILLISECONDS.toNanos(SHOWN_AFTER);
		JLabel label = new JLabel(seconds(texts, 9999)); // wide enough for later
		JButton cancel = new JButton(texts.getString("cancel"));
		Timer timer = new Timer(200, e -> label.setText(canceled ? texts.getString("fitStopping")
				: seconds(texts, TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start))));
		Runnable stop = () -> {
			canceled = true;
			cancel.setEnabled(false);
			label.setText(texts.getString("fitStopping"));
		};
		cancel.addActionListener(e -> stop.run());
		JPanel content = new JPanel(new BorderLayout(0, 12));
		content.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
		content.add(label, BorderLayout.CENTER);
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
		buttons.add(cancel);
		content.add(buttons, BorderLayout.SOUTH);
		ret.setContentPane(content);
		ret.getRootPane().registerKeyboardAction(e -> stop.run(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
		ret.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
		ret.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				stop.run();
			}

			@Override
			public void windowClosed(WindowEvent e) {
				timer.stop();
			}
		});
		ret.pack();
		ret.setResizable(false);
		ret.setLocationRelativeTo(window);
		label.setText(seconds(texts, 1));
		timer.start();
		return ret;
	}

	private String seconds(ResourceBundle texts, long seconds) {
		return MessageFormat.format(texts.getString(algorithm.getLongPropagationText()), String.valueOf(seconds));
	}
}
