package unbbayes.learning.gui.page;

import javax.swing.JComponent;

/**
 * One card on the start page of the {@link LearningPage}: a task that is ready. A task that isn't built, or whose plug-in
 * isn't installed, is left out of the list the page is given.
 * <p>
 * <b>Not yet public API:</b> it may change until Learning 2.0 ships.
 */
public class StartTask {

	private final String name, title, text, button;
	private final JComponent picture;
	private final Runnable action;

	/**
	 * @param name    a name that is the same in every language, for tests
	 * @param title   the card's heading
	 * @param text    what the task does
	 * @param button  what the card's button says
	 * @param picture a drawing of the task, or null
	 * @param action  what the button does
	 */
	public StartTask(String name, String title, String text, String button, JComponent picture, Runnable action) {
		this.name = name;
		this.title = title;
		this.text = text;
		this.button = button;
		this.picture = picture;
		this.action = action;
	}

	public String getName() {
		return name;
	}

	public String getTitle() {
		return title;
	}

	public String getText() {
		return text;
	}

	public String getButton() {
		return button;
	}

	public JComponent getPicture() {
		return picture;
	}

	public Runnable getAction() {
		return action;
	}
}
