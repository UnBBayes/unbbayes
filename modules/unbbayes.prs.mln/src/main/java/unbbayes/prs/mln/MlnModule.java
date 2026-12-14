package unbbayes.prs.mln;

import java.awt.Container;
import java.io.File;
import java.io.IOException;

import javax.swing.JDialog;
import javax.swing.JFrame;

import unbbayes.io.BaseIO;
import unbbayes.prs.Graph;
import unbbayes.util.extension.UnBBayesModule;

/**
 * @author estevaoaguiar
 * 
 */
public class MlnModule extends UnBBayesModule {

	private static final long serialVersionUID = 1L;
	private Janela janela = null;

	public MlnModule() {
		super();
		initialize();
		this.setVisible(true);
	}

	private void initialize() {
		this.setSize(1200, 700);
		this.setResizable(false);
		this.setTitle("MLN"); // the menu item's name; was "Tuffy-UnBBayes" (#512)
		this.setContentPane(getJanela());
	}

	public void criarPopup(Container container) {
		this.setEnabled(false);
		JDialog dialog = new JDialog();
		dialog.setContentPane(container);
		dialog.setAlwaysOnTop(true);
	}

	public Janela getJanela() {
		if (janela == null) {
			janela = new Janela();
		}
		return janela;
	}

	public BaseIO getIO() {
		// TODO Auto-generated method stub
		return null;
	}

	public Graph getPersistingGraph() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public String getModuleName() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public UnBBayesModule openFile(File arg0) throws IOException {
		// TODO Auto-generated method stub
		return null;
	}

}
