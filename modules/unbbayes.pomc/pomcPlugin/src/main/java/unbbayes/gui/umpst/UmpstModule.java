/**
 * 
 */
package unbbayes.gui.umpst;

import java.io.File;
import java.io.IOException;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;

import unbbayes.io.BaseIO;
import unbbayes.io.umpst.UmpIO;
import unbbayes.model.umpst.project.UMPSTProject;
import unbbayes.prs.Graph;
import unbbayes.util.extension.UnBBayesModule;

/**
 * @author rafaelmezzomo
 *
 */
public class UmpstModule extends UnBBayesModule {
	
	private JTabbedPane topTabbedPane;
	
	private MainPanel menuPanel;

	private BaseIO io;
	
	public MainPanel getMenuPanel(){
		if(menuPanel == null){
			menuPanel = new MainPanel(this);
		}
		return menuPanel;
	}

	protected void initComponents(){
		
		//this.setTopTabbedPane(new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT));
		
		this.setContentPane(getMenuPanel());
	
	}
	
	
	
	/**
	 * 
	 */
	public UmpstModule() {
		try {
			this.initComponents();
		} catch (Throwable t) {
			t.printStackTrace();
		}

		this.setName("UMP-ST"); 
		// TODO Auto-generated constructor stub
	}

	
	/* (non-Javadoc)
	 * @see unbbayes.util.extension.UnBBayesModule#getModuleName()
	 */
	@Override
	public String getModuleName() {
		
		// TODO Auto-generated method stub
		return "umpst";
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.extension.UnBBayesModule#openFile(java.io.File)
	 */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		UMPSTProject project = (UMPSTProject) getIO().load(file);
		getMenuPanel().openProject(project);
		setFile(file);
		setTitle(getName() + " - " + file.getName());
		return this;
	}

	/**
	 * The I/O for UMP-ST projects (.ump), so that the UnBBayes File menu can open and save them
	 * (issue #372).
	 * @see unbbayes.gui.IPersistenceAwareWindow#getIO()
	 */
	public BaseIO getIO() {
		if (io == null) {
			io = new UmpIO();
		}
		return io;
	}

	/**
	 * @return the project being edited, or null if no project was created or opened yet.
	 * @see unbbayes.gui.IPersistenceAwareWindow#getPersistingGraph()
	 */
	public Graph getPersistingGraph() {
		return getMenuPanel().getUmpstProject();
	}
	
	
	/**
	 * this is the top level container where all MEBN edition panels (tabs) will be placed
	 * @return the topTabbedPane
	 */
	public JTabbedPane getTopTabbedPane() {
		return topTabbedPane;
	}

	/**
	 * this is the top level container where all MEBN edition panels (tabs) will be placed
	 * @param topTabbedPane the topTabbedPane to set
	 */
	public void setTopTabbedPane(JTabbedPane topTabbedPane) {
		this.topTabbedPane = topTabbedPane;
	}

	public static void main(String... args){
		UmpstModule umpstModule = new UmpstModule(); 
		JFrame jframe = new JFrame(); 
		jframe.setContentPane(umpstModule.getContentPane());
		jframe.pack();
		jframe.setVisible(true); 
	}
	
	
}
