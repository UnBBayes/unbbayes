import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Proof for the Windows tries of #2967: real mouse and keyboard input reaches a Swing window on GitHub's Windows computer. It drags
 * a box and types a name with {@link Robot}, takes a picture after each, and checks what the window has.
 * <p>
 * It moves the real mouse, so it refuses to start anywhere but a GitHub-hosted Windows computer.
 */
public class Proof {

	private static JFrame frame;
	private static JLabel box;
	private static JTextField field;

	public static void main(String[] args) throws Exception {
		if (!"github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")) || !"Windows".equals(System.getenv("RUNNER_OS"))) {
			System.err.println("This moves the real mouse, so it only runs on a GitHub-hosted Windows computer.");
			System.exit(2);
		}
		File pictures = new File(args[0]);
		pictures.mkdirs();
		SwingUtilities.invokeAndWait(Proof::open);
		Robot robot = new Robot();
		robot.setAutoDelay(50);
		robot.setAutoWaitForIdle(true);
		robot.delay(2000);
		boolean ok = true;

		Point before = onEventThread(box, false);
		Point from = onEventThread(box, true);
		robot.mouseMove(from.x, from.y);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		for (int step = 1; step <= 10; step++) {
			robot.mouseMove(from.x + 20 * step, from.y + 10 * step);
		}
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		robot.delay(500);
		picture(robot, new File(pictures, "1-dragged.png"));
		Point after = onEventThread(box, false);
		ok &= check("dragged by (200, 100)", after.x - before.x == 200 && after.y - before.y == 100,
				"moved by (" + (after.x - before.x) + ", " + (after.y - before.y) + ")");

		Point name = onEventThread(field, true);
		robot.mouseMove(name.x, name.y);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		for (int key : new int[] { KeyEvent.VK_S, KeyEvent.VK_T, KeyEvent.VK_A, KeyEvent.VK_R }) {
			robot.keyPress(key);
			robot.keyRelease(key);
		}
		robot.delay(500);
		picture(robot, new File(pictures, "2-typed.png"));
		String[] typed = new String[1];
		SwingUtilities.invokeAndWait(() -> typed[0] = field.getText());
		ok &= check("typed star", "star".equals(typed[0]), "the field has \"" + typed[0] + "\"");

		System.exit(ok ? 0 : 1);
	}

	private static void open() {
		frame = new JFrame("Windows tries: proof");
		JPanel panel = new JPanel(null);
		box = new JLabel("Drag me", SwingConstants.CENTER);
		box.setBorder(BorderFactory.createLineBorder(java.awt.Color.BLUE, 3));
		box.setBounds(40, 80, 120, 60);
		MouseAdapter drag = new MouseAdapter() {
			private Point pressed;

			@Override
			public void mousePressed(MouseEvent e) {
				pressed = e.getPoint();
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				box.setLocation(box.getX() + e.getX() - pressed.x, box.getY() + e.getY() - pressed.y);
			}
		};
		box.addMouseListener(drag);
		box.addMouseMotionListener(drag);
		field = new JTextField();
		field.setBounds(40, 20, 200, 30);
		panel.add(field);
		panel.add(box);
		frame.add(panel);
		frame.setSize(600, 400);
		frame.setLocation(50, 50);
		frame.setAlwaysOnTop(true);
		frame.setVisible(true);
	}

	/** @return the component's place in its parent, or the middle of it on the screen */
	private static Point onEventThread(java.awt.Component component, boolean onScreen) throws Exception {
		Point[] point = new Point[1];
		SwingUtilities.invokeAndWait(() -> {
			if (onScreen) {
				Point corner = component.getLocationOnScreen();
				point[0] = new Point(corner.x + component.getWidth() / 2, corner.y + component.getHeight() / 2);
			} else {
				point[0] = component.getLocation();
			}
		});
		return point[0];
	}

	private static void picture(Robot robot, File file) throws Exception {
		ImageIO.write(robot.createScreenCapture(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize())), "png", file);
	}

	private static boolean check(String what, boolean ok, String found) {
		System.out.println((ok ? "OK   " : "FAIL ") + what + ": " + found);
		return ok;
	}
}
