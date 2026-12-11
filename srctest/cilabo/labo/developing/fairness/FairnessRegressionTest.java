package cilabo.labo.developing.fairness;

import static org.junit.Assert.*;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.tuple.Pair;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import org.uma.jmetal.solution.integersolution.impl.DefaultIntegerSolution;
import org.uma.jmetal.util.ConstraintHandling;
import org.uma.jmetal.util.SolutionListUtils;

import cilabo.data.AttributeVector;
import cilabo.data.DataSet;
import cilabo.data.Input;
import cilabo.fuzzy.classifier.classification.impl.SingleWinnerRuleSelection;
import cilabo.fuzzy.classifier.impl.Classifier_basic;
import cilabo.fuzzy.rule.consequent.classLabel.impl.ClassLabel_Basic;
import cilabo.gbml.objectivefunction.pittsburgh.fairness.PositivePredictiveValuesDifference;
import cilabo.gbml.problem.pittsburghFGBML_Problem.AbstractPittsburghFGBML;
import cilabo.gbml.solution.michiganSolution.MichiganSolution;
import cilabo.gbml.solution.michiganSolution.MichiganSolution.MichiganSolutionBuilder;
import cilabo.gbml.solution.pittsburghSolution.impl.PittsburghSolution_Basic;

public class FairnessRegressionTest {
	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private static DataSet<FairnessPattern> trainingFold() {
		DataSet<FairnessPattern> data = new DataSet<>(4, 2, 2);
		int[] labels = {0, 1, 1, 0};
		for (int i = 0; i < labels.length; i++) {
			data.addPattern(new FairnessPattern(i, new AttributeVector(new double[] {i, -1 - i / 2}),
					new ClassLabel_Basic(labels[i]), i / 2));
		}
		return data;
	}

	// Fix scores by row so objective values can be checked against hand-computed predictions.
	private static MichiganSolution<?> rule(int label, double... scores) {
		Map<Object, Object> attributes = new HashMap<>();
		ClassLabel_Basic classLabel = new ClassLabel_Basic(label);
		return (MichiganSolution<?>) Proxy.newProxyInstance(MichiganSolution.class.getClassLoader(),
				new Class<?>[] {MichiganSolution.class}, (self, method, args) -> {
					switch (method.getName()) {
					case "getClassLabel": return classLabel;
					case "getAttribute": return attributes.get(args[0]);
					case "setAttribute": attributes.put(args[0], args[1]); return null;
					case "getFitnessValue":
						return scores[(int) ((AttributeVector) args[0]).getAttributeValue(0)];
					default: throw new UnsupportedOperationException(method.getName());
					}
				});
	}

	@SuppressWarnings("unchecked")
	private static PittsburghSolution_Basic<MichiganSolution<?>> tiedSolution(int constraints) {
		return tiedSolution(2, constraints);
	}

	@SuppressWarnings("unchecked")
	private static PittsburghSolution_Basic<MichiganSolution<?>> tiedSolution(int objectives, int constraints) {
		List<MichiganSolution<?>> rules = Arrays.asList(
				rule(0, .9, .1, .1, .9), rule(1, .1, .9, .8, .1), rule(0, .1, .1, .8, .1));
		return solutionWithRules(objectives, constraints, rules);
	}

	@SuppressWarnings("unchecked")
	private static PittsburghSolution_Basic<MichiganSolution<?>> solutionWithRules(
			int objectives, int constraints, List<MichiganSolution<?>> rules) {
		MichiganSolutionBuilder<MichiganSolution<?>> builder =
				(MichiganSolutionBuilder<MichiganSolution<?>>) Proxy.newProxyInstance(
						MichiganSolutionBuilder.class.getClassLoader(), new Class<?>[] {MichiganSolutionBuilder.class},
						(self, method, args) -> {
							if ("createMichiganSolutions".equals(method.getName())) return rules;
							throw new UnsupportedOperationException(method.getName());
						});
		return new PittsburghSolution_Basic<>(rules.size(), objectives, constraints, builder,
				new Classifier_basic<>(new SingleWinnerRuleSelection<>()));
	}

	@Test
	public void removingATiedRuleUpdatesLossAndTheRuleCountObjective() {
		DataSet<FairnessPattern> train = trainingFold();
		MOP1_fairness<MichiganSolution<?>> mop = new MOP1_fairness<>(3, 2, 0, train, null, null);
		PittsburghSolution_Basic<MichiganSolution<?>> solution = tiedSolution(0);
		mop.evaluate(solution);
		assertTrue(solution.getObjective(0) > 0);
		assertEquals(3, solution.getObjective(1), 0);
		assertTrue(ConstraintHandling.isFeasible(solution)); // PPV is undefined for group 1.

		mop.removeNoWinnerMichiganSolution(solution);
		assertEquals(2, solution.getNumberOfVariables());
		assertArrayEquals(new double[] {0, 2}, solution.getObjectives(), 0);
	}

	@Test
	public void pruningCanRestorePpvFeasibility() {
		DataSet<FairnessPattern> train = trainingFold();
		MOP4_fairness<MichiganSolution<?>> mop = new MOP4_fairness<>(3, 2, 1, train, null, null);
		PittsburghSolution_Basic<MichiganSolution<?>> solution = tiedSolution(1);
		mop.evaluate(solution);
		assertFalse(ConstraintHandling.isFeasible(solution));
		assertEquals(1, solution.getObjective(1), 0);
		assertTrue(Double.isNaN(new PositivePredictiveValuesDifference<>().function(solution, train)));

		mop.removeNoWinnerMichiganSolution(solution);
		assertTrue(ConstraintHandling.isFeasible(solution));
		assertArrayEquals(new double[] {0, 0}, solution.getObjectives(), 0);
	}

	@Test
	public void everyMopUsesItsOwnObjectivesAfterPruning() {
		int previousIndex = CommandLineArgs.sensitiveIndex;
		CommandLineArgs.sensitiveIndex = 1;
		int[] modes = {0, 1, 2, 3, 4, 5, 6, 7, 100};
		double[][] expected = {{0}, {0, 2}, {0, 0}, {0, 0}, {0, 0}, {0, 2, 0}, {0, 2, 0}, {0, 2, 0}, {0, 0}};
		try {
			for (int i = 0; i < modes.length; i++) {
				int mode = modes[i];
				int constraints = mode == 4 || mode == 7 ? 1 : 0;
				AbstractPittsburghFGBML<PittsburghSolution_Basic<MichiganSolution<?>>, MichiganSolution<?>> problem =
						Fairness_Main.createProblem(mode, 3, trainingFold(), null, null);
				assertEquals("MOP " + mode, expected[i].length, problem.getNumberOfObjectives());
				assertEquals("MOP " + mode, constraints, problem.getNumberOfConstraints());
				PittsburghSolution_Basic<MichiganSolution<?>> solution = tiedSolution(expected[i].length, constraints);
				problem.evaluate(solution);
				// Only PPV MOPs are infeasible when one group has no positive prediction.
				assertEquals("MOP " + mode, constraints == 0, ConstraintHandling.isFeasible(solution));
				for (double objective : solution.getObjectives()) assertTrue(Double.isFinite(objective));
				problem.removeNoWinnerMichiganSolution(solution);
				assertArrayEquals("MOP " + mode, expected[i], solution.getObjectives(), 0);
				assertTrue("MOP " + mode, ConstraintHandling.isFeasible(solution));
			}
		} finally {
			CommandLineArgs.sensitiveIndex = previousIndex;
		}
	}

	@Test
	public void everyMopMatchesHandComputedDistinctFairnessValues() {
		int[] labels = {0, 0, 0, 1, 1, 1, 0, 0, 1, 1, 1, 1};
		int[] predictions = {1, 0, 0, 1, 1, 0, 1, 1, 1, 1, 1, 0};
		DataSet<FairnessPattern> train = new DataSet<>(labels.length, 2, 2);
		double[] negativeScores = new double[labels.length];
		double[] positiveScores = new double[labels.length];
		for (int i = 0; i < labels.length; i++) {
			int group = i / 6;
			train.addPattern(new FairnessPattern(i, new AttributeVector(new double[] {i, -1 - group}),
					new ClassLabel_Basic(labels[i]), group));
			negativeScores[i] = predictions[i] == 0 ? .9 : .1;
			positiveScores[i] = predictions[i] == 1 ? .9 : .1;
		}
		// TP=5/7, TN=2/5; group positive rates=3/6,5/6; FPR=1/3,2/2; PPV=2/3,3/5.
		double loss = 1 - Math.sqrt(2.0 / 7);
		double dp = 1.0 / 3, fpr = 2.0 / 3, ppv = 1.0 / 15;
		int[] modes = {0, 1, 2, 3, 4, 5, 6, 7, 100};
		double[][] expected = {{loss}, {loss, 2}, {loss, dp}, {loss, fpr}, {loss, ppv},
				{loss, 2, dp}, {loss, 2, fpr}, {loss, 2, ppv}, {loss, 0}};
		int previousIndex = CommandLineArgs.sensitiveIndex;
		CommandLineArgs.sensitiveIndex = 1;
		try {
			for (int i = 0; i < modes.length; i++) {
				AbstractPittsburghFGBML<PittsburghSolution_Basic<MichiganSolution<?>>, MichiganSolution<?>> problem =
						Fairness_Main.createProblem(modes[i], 2, train, null, null);
				PittsburghSolution_Basic<MichiganSolution<?>> solution = solutionWithRules(
						problem.getNumberOfObjectives(), problem.getNumberOfConstraints(),
						Arrays.asList(rule(0, negativeScores), rule(1, positiveScores)));
				Fairness_Main.validateTraining(train, modes[i]);
				problem.evaluate(solution);
				assertArrayEquals("MOP " + modes[i], expected[i], solution.getObjectives(), 1e-12);
				assertTrue(ConstraintHandling.isFeasible(solution));
			}
		} finally {
			CommandLineArgs.sensitiveIndex = previousIndex;
		}
	}

	@Test
	public void deletedAndUnknownMopsAreRejected() {
		int previousMop = CommandLineArgs.mopIndex;
		try {
			for (int mop : new int[] {-1, 8, 9, 99, 101}) {
				assertThrows(IllegalArgumentException.class,
						() -> Fairness_Main.createProblem(mop, 3, trainingFold(), null, null));
				assertThrows(IllegalArgumentException.class, () -> new CommandLineArgs().load(
						new String[] {"test", "test", "test", "1", "train", "test", "" + mop, "100", "-1"}));
			}
		} finally {
			CommandLineArgs.mopIndex = previousMop;
		}
	}

	@Test
	public void binaryGroupEncodingRequiresAnExplicitInputOption() throws Exception {
		Path file = temporary.newFile("fold.dat").toPath();
		byte[] source = "2,1,2\n0.2,0,0\n0.8,1,1\n".getBytes(StandardCharsets.UTF_8);
		Files.write(file, source);
		DataSet<FairnessPattern> original = Input.inputDataSet_Fairness(file.toString());
		DataSet<FairnessPattern> encoded = Input.inputDataSet_Fairness(file.toString(), 0, true);
		assertEquals(.2, original.getPattern(0).getAttributeValue(0), 0);
		assertEquals(-1, encoded.getPattern(0).getAttributeValue(0), 0);
		assertEquals(-2, encoded.getPattern(1).getAttributeValue(0), 0);
		assertArrayEquals(source, Files.readAllBytes(file));
		assertThrows(IllegalArgumentException.class, () -> Input.inputDataSet_Fairness(file.toString(), 0, false));
		assertThrows(IllegalArgumentException.class, () -> Input.inputDataSet_Fairness(file.toString(), -1, true));
		assertThrows(IllegalArgumentException.class, () -> Input.inputDataSet_Fairness(file.toString(), 1, true));
	}

	@Test
	public void missingGroupIsCheckedOnlyForObjectivesThatNeedIt() {
		DataSet<FairnessPattern> data = new DataSet<>(2, 1, 2);
		for (int y = 0; y < 2; y++) {
			data.addPattern(new FairnessPattern(y, new AttributeVector(new double[] {y}),
					new ClassLabel_Basic(y), 0));
		}
		Fairness_Main.validateTraining(data, 0);
		Fairness_Main.validateTraining(data, 1);
		Fairness_Main.validateTraining(data, 100);
		for (int mop : new int[] {2, 3, 4, 5, 6, 7}) {
			assertThrows(IllegalArgumentException.class, () -> Fairness_Main.validateTraining(data, mop));
		}
	}

	@Test
	public void onlyFprMopsRequireNegativesInEachGroup() {
		DataSet<FairnessPattern> data = new DataSet<>(2, 1, 2);
		for (int y = 0; y < 2; y++) {
			data.addPattern(new FairnessPattern(y, new AttributeVector(new double[] {y}),
					new ClassLabel_Basic(y), y));
		}
		for (int mop : new int[] {0, 1, 2, 4, 5, 7, 100}) {
			Fairness_Main.validateTraining(data, mop);
		}
		for (int mop : new int[] {3, 6}) {
			assertThrows(IllegalArgumentException.class, () -> Fairness_Main.validateTraining(data, mop));
		}
	}

	@Test
	public void partitionedArchiveMatchesRankingAllFeasibleSolutions() {
		for (int size : new int[] {0, 1, 37, 99, 100, 101, 208}) {
			Set<DefaultIntegerSolution> archive = new LinkedHashSet<>();
			List<DefaultIntegerSolution> feasible = new ArrayList<>();
			for (int i = 0; i < size; i++) {
				DefaultIntegerSolution s = new DefaultIntegerSolution(Collections.singletonList(Pair.of(0, size)), 2, 1);
				s.setVariable(0, i);
				s.setObjective(0, i * 3 % 17);
				s.setObjective(1, i * 7 % 13);
				s.setConstraint(0, size == 37 || (size > 101 && i % 7 == 0) ? -1 : 0);
				archive.add(s);
				if (ConstraintHandling.isFeasible(s)) feasible.add(s);
			}
			List<DefaultIntegerSolution> expected = feasible.isEmpty() ? Collections.emptyList()
					: SolutionListUtils.getNonDominatedSolutions(feasible);
			assertEquals("archive size " + size, new HashSet<>(expected), new HashSet<>(Fairness_Main.archiveFront(archive)));
		}
	}
}
