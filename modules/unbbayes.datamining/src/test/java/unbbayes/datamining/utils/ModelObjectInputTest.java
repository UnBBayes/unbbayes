package unbbayes.datamining.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.ArrayList;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.datamining.classifiers.Classifier;
import unbbayes.datamining.classifiers.CombinatorialNeuralModel;
import unbbayes.datamining.classifiers.NeuralNetwork;
import unbbayes.datamining.classifiers.decisiontree.C45;
import unbbayes.datamining.classifiers.decisiontree.Id3;
import unbbayes.datamining.datamanipulation.ArffLoader;
import unbbayes.datamining.datamanipulation.InstanceSet;
import unbbayes.datamining.evaluation.batchEvaluation.BatchEvaluation;

/**
 * Saved data-mining models are read with a class allow-list (#369): the models the tools save
 * still load, and a file naming another class is rejected.
 */
public class ModelObjectInputTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static InstanceSet weather() throws Exception {
		ArffLoader loader = new ArffLoader(new File("examples/weather.nominal.arff"), -1);
		while (loader.getInstance()) {
			// read all instances
		}
		InstanceSet set = loader.getInstanceSet();
		set.setClassIndex(set.numAttributes() - 1);
		return set;
	}

	/** Saves the object the way the GUIs do, then reads it back through the allow-list. */
	private Object roundTrip(Object model) throws Exception {
		File file = tmp.newFile();
		ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file));
		out.writeObject(model);
		out.close();
		ObjectInputStream in = ModelObjectInput.open(file);
		try {
			return in.readObject();
		} finally {
			in.close();
		}
	}

	private void assertSameModel(Classifier model) throws Exception {
		Object read = roundTrip(model);
		assertEquals(model.getClass(), read.getClass());
		assertEquals(model.toString(), read.toString());
	}

	@Test
	public void id3ModelStillLoads() throws Exception {
		Id3 model = new Id3();
		model.buildClassifier(weather());
		assertSameModel(model);
	}

	@Test
	public void c45ModelStillLoads() throws Exception {
		C45 model = new C45();
		model.buildClassifier(weather());
		assertSameModel(model);
	}

	@Test
	public void combinatorialNeuralModelStillLoads() throws Exception {
		CombinatorialNeuralModel model = new CombinatorialNeuralModel(3);
		model.buildClassifier(weather());
		Object read = roundTrip(model);
		assertEquals(CombinatorialNeuralModel.class, read.getClass());
		assertEquals(count(model.getModel()), count(((CombinatorialNeuralModel) read).getModel()));
	}

	private static int count(java.util.Iterator<?> it) {
		int n = 0;
		for (; it.hasNext(); it.next()) {
			n++;
		}
		return n;
	}

	@Test
	public void neuralNetworkStillLoads() throws Exception {
		NeuralNetwork model = new NeuralNetwork(0.3f, 0.2f, 3, NeuralNetwork.SIGMOID, 20);
		model.buildClassifier(weather());
		assertSameModel(model);
	}

	@Test
	public void batchEvaluationScriptStillLoads() throws Exception {
		File script = tmp.newFile("script.bin");
		assertNull(new BatchEvaluation().saveScript(script));
		assertNull(new BatchEvaluation().openScript(script));
	}

	/** Serializable, but not on the allow-list. */
	public static class NotAModel implements Serializable {
		private static final long serialVersionUID = 1L;
	}

	@Test
	public void otherClassesAreRejected() throws Exception {
		// a JDK class outside the list, at the top level and nested in an allowed collection
		ArrayList<Object> list = new ArrayList<Object>();
		list.add("ok");
		list.add(new File("x"));
		for (Object payload : new Object[] { new File("x"), list, new javax.swing.JLabel("x") }) {
			try {
				roundTrip(payload);
				fail("read a " + payload.getClass().getName());
			} catch (InvalidClassException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("REJECTED"));
			}
		}
	}

	@Test
	public void batchEvaluationRejectsOtherClasses() throws Exception {
		File file = tmp.newFile();
		ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file));
		out.writeObject(new File("x"));
		out.close();
		String error = new BatchEvaluation().openScript(file);
		assertTrue(String.valueOf(error), error != null && error.contains("REJECTED"));
	}
}
