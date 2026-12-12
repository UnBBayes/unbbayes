package unbbayes.metaphor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.WindowEvent;

import javax.swing.JFrame;

public class MetaphorFrame extends JFrame{
	
  /** Serialization runtime version number */
  private static final long serialVersionUID = 0;	
	
  private MetaphorMainPanel mainPanel = new MetaphorMainPanel();
  private BorderLayout borderLayout1 = new BorderLayout();
  public MetaphorFrame() {
    try {
      jbInit();
    }
    catch(Exception e) {
      e.printStackTrace();
    }
  }
  private void jbInit() throws Exception {
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    this.setSize(screenSize);
    this.setTitle(unbbayes.util.ResourceController.newInstance().getBundle(
        unbbayes.metaphor.resources.Resources.class.getName()).getString("frameTitle"));

    this.getContentPane().setLayout(borderLayout1);
    this.getContentPane().add(mainPanel, BorderLayout.CENTER);
    this.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
  }

  public static void main(String[] args)
  {
    new MetaphorFrame().setVisible(true);
  }
/**
 * @return the mainPanel
 */
public MetaphorMainPanel getMainPanel() {
	return mainPanel;
}
/**
 * @param mainPanel the mainPanel to set
 */
public void setMainPanel(MetaphorMainPanel mainPanel) {
	this.mainPanel = mainPanel;
}
}