package unbbayes.datamining.evaluation;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;

import org.junit.Test;

import unbbayes.datamining.classifiers.decisiontree.Id3;
import unbbayes.datamining.datamanipulation.ArffLoader;
import unbbayes.datamining.datamanipulation.InstanceSet;

/**
 * {@link Evaluation#evaluateModel(unbbayes.datamining.classifiers.Classifier)} must not print to
 * standard output (#521).
 */
public class EvaluationOutputTest {

	@Test
	public void evaluateModelPrintsNothing() throws Exception {
		ArffLoader loader = new ArffLoader(new File("examples/weather.nominal.arff"), -1);
		while (loader.getInstance()) {
			// read all instances
		}
		InstanceSet set = loader.getInstanceSet();
		set.setClassIndex(set.numAttributes() - 1);
		Id3 model = new Id3();
		model.buildClassifier(set);
		Evaluation evaluation = new Evaluation(set);

		PrintStream original = System.out;
		ByteArrayOutputStream captured = new ByteArrayOutputStream();
		System.setOut(new PrintStream(captured, true));
		try {
			evaluation.evaluateModel(model);
		} finally {
			System.setOut(original);
		}
		assertEquals("", captured.toString());
	}
}
