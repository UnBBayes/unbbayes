package unbbayes.datamining.classifiers;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.ObjectInputStream;
import java.util.Iterator;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.datamining.datamanipulation.ArffLoader;
import unbbayes.datamining.datamanipulation.InstanceSet;
import unbbayes.datamining.utils.ModelObjectInput;

/** Saving a CNM model prunes the file, not the model that is open (#3110). */
public class CnmSaveTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static int count(Iterator<?> it) {
		int n = 0;
		for (; it.hasNext(); it.next()) {
			n++;
		}
		return n;
	}

	@Test
	public void savingKeepsTheOpenModel() throws Exception {
		ArffLoader loader = new ArffLoader(new File("examples/weather.nominal.arff"), -1);
		while (loader.getInstance()) {
			// read every row
		}
		InstanceSet weather = loader.getInstanceSet();
		weather.setClassIndex(weather.numAttributes() - 1);
		CombinatorialNeuralModel model = new CombinatorialNeuralModel(3);
		model.buildClassifier(weather);
		assertEquals(89, count(model.getModel()));

		File file = tmp.newFile("weather.cnm");
		model.savePruned(file, 7, 60);
		assertEquals(89, count(model.getModel()));
		try (ObjectInputStream in = ModelObjectInput.open(file)) {
			assertEquals(73, count(((CombinatorialNeuralModel) in.readObject()).getModel()));
		}
	}
}
