package unbbayes.plugin.module.stub;

import java.awt.Container;
import java.io.File;
import java.io.IOException;

import javax.swing.JDialog;

import unbbayes.io.BaseIO;
import unbbayes.prs.Graph;
import unbbayes.util.extension.UnBBayesModule;

/**
 * @author estevaoaguiar
 * 
 */
public class StubModule extends UnBBayesModule {

	private static final long serialVersionUID = 1L;
	private Hello hello = null;

	public StubModule() {
		super();
		initialize();
		this.setVisible(true);
	}

	private void initialize() {
		this.setSize(700, 300);
		this.setResizable(false);
		this.setTitle("Stub");
		this.setContentPane(getHello());
	}

	public Hello getHello() {
		if (hello == null) {
			hello = new Hello();
		}
		return hello;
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
