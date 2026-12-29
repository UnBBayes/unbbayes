import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning;

/**
 * <i>Virtual Evidence Learning</i>: the class is N0 and every other node is a clue, a child of the class that may have one more
 * parent. A file has the class of each case and, for some clues, the chance that the clue is true there; some cells are empty or no
 * chance. The right table of a clue is (1 + sum of the chances) / (number of states + cases with a number) for its true state, the
 * others share the rest, the same beside every state of another parent. The class is (1 + cases) / (states + all cases). A clue
 * without a column keeps its table. What is shown is each table, cell by cell.
 */
final class VirtualEvidenceMethod extends UnBBayesMethod {

	VirtualEvidenceMethod() {
		super("learning-virtual-evidence");
	}

	private static final class Data {
		List<Integer> clues = new ArrayList<>();
		int[] trueState;
		int[] classes;
		String[][] cells; // [row][column of clues]
	}

	@Override
	public RandomCase suited(RandomCase given, Random random) {
		RandomCase ret = new RandomCase(given.states, new int[given.states.length][], new float[given.states.length][]);
		for (int i = 0; i < ret.states.length; i++) {
			ret.parents[i] = i == 0 ? new int[0]
					: i > 1 && random.nextBoolean() ? (random.nextBoolean() ? new int[] { 0, 1 + random.nextInt(i - 1) } : new int[] { 1 + random.nextInt(i - 1), 0 })
							: new int[] { 0 };
			int size = ret.states[i];
			for (int parent : ret.parents[i]) {
				size *= ret.states[parent];
			}
			ret.tables[i] = RandomCase.randomTable(ret.states[i], size, random);
		}
		return ret;
	}

	private Data data(RandomCase now) {
		Random data = new Random(Arrays.deepHashCode(now.tables) * 31L + 13);
		Data ret = new Data();
		ret.trueState = new int[now.states.length];
		for (int i = 1; i < now.states.length; i++) {
			ret.trueState[i] = data.nextInt(now.states[i]);
			if (data.nextInt(4) != 0) {
				ret.clues.add(i);
			}
		}
		java.util.Collections.shuffle(ret.clues, data);
		if (ret.clues.isEmpty()) {
			ret.clues.add(1);
		}
		int size = data.nextInt(4) == 0 ? data.nextInt(5) : 5 + data.nextInt(100);
		ret.classes = new int[size];
		ret.cells = new String[size][ret.clues.size()];
		for (int r = 0; r < size; r++) {
			ret.classes[r] = data.nextInt(now.states[0]);
			for (int c = 0; c < ret.cells[r].length; c++) {
				int kind = data.nextInt(12);
				ret.cells[r][c] = kind == 0 ? "" : kind == 1 ? "1.5" : kind == 2 ? "?" : kind == 3 ? "1" : kind == 4 ? "0" : Float.toString(data.nextFloat());
			}
		}
		return ret;
	}

	@Override
	public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
		Data data = data(now);
		RandomCase.Answer ret = new RandomCase.Answer();
		ret.total = 1;
		ret.probabilities = new double[now.states.length][];
		for (int i = 0; i < now.states.length; i++) {
			ret.probabilities[i] = new double[now.tables[i].length];
			for (int c = 0; c < now.tables[i].length; c++) {
				ret.probabilities[i][c] = now.tables[i][c];
			}
		}
		int classStates = now.states[0];
		for (int s = 0; s < classStates; s++) {
			int cases = 0;
			for (int each : data.classes) {
				cases += each == s ? 1 : 0;
			}
			ret.probabilities[0][s] = (1.0 + cases) / (classStates + data.classes.length);
		}
		for (int column = 0; column < data.clues.size(); column++) {
			int i = data.clues.get(column);
			int states = now.states[i];
			for (int cell = 0; cell < now.tables[i].length; cell++) {
				int rest = cell / states;
				int classState = 0;
				for (int parent : now.parents[i]) {
					if (parent == 0) {
						classState = rest % now.states[parent];
					}
					rest /= now.states[parent];
				}
				double sum = 0;
				int count = 0;
				for (int r = 0; r < data.classes.length; r++) {
					String text = data.cells[r][column];
					if (data.classes[r] != classState || text.isEmpty() || text.equals("?") || text.equals("1.5")) {
						continue;
					}
					sum += Float.parseFloat(text);
					count++;
				}
				double cases = cell % states == data.trueState[i] ? sum : (count - sum) / (states - 1);
				ret.probabilities[i][cell] = (1 + cases) / (states + count);
			}
		}
		return ret;
	}

	@Override
	public boolean takes(Kind kind) {
		return false;
	}

	@Override
	public boolean has(Situation situation) {
		return situation == Situation.NOTHING;
	}

	@Override
	protected void compile() {
	}

	@Override
	protected void compileAgain() {
	}

	@Override
	public void clear() {
	}

	@Override
	public Shown calculate(long samples) {
		Data data = data(of);
		StringBuilder csv = new StringBuilder("N0");
		for (int clue : data.clues) {
			csv.append(",N").append(clue);
		}
		for (int r = 0; r < data.classes.length; r++) {
			csv.append("\ns").append(data.classes[r]);
			for (String cell : data.cells[r]) {
				csv.append(',').append(cell);
			}
		}
		CSVLikelihoodEvidenceParameterLearning learning = (CSVLikelihoodEvidenceParameterLearning) CSVLikelihoodEvidenceParameterLearning
				.getInstance(network, new ByteArrayInputStream(csv.append('\n').toString().getBytes(StandardCharsets.UTF_8)));
		for (int clue : data.clues) {
			learning.setTrueState("N" + clue, "s" + data.trueState[clue]);
		}
		learning.run();
		double[][] ret = new double[of.states.length][];
		for (int i = 0; i < ret.length; i++) {
			unbbayes.prs.bn.PotentialTable table = node(i).getProbabilityFunction();
			int[] coordinate = new int[of.parents[i].length + 1];
			ret[i] = new double[of.tables[i].length];
			for (int cell = 0; cell < ret[i].length; cell++) {
				int rest = cell;
				coordinate[table.indexOfVariable(node(i))] = rest % of.states[i];
				rest /= of.states[i];
				for (int parent : of.parents[i]) {
					coordinate[table.indexOfVariable(node(parent))] = rest % of.states[parent];
					rest /= of.states[parent];
				}
				ret[i][cell] = table.getValue(coordinate);
			}
		}
		return new Shown(ret, null, 0);
	}
}
