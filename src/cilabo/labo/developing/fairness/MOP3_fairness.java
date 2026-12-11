package cilabo.labo.developing.fairness;

import java.util.List;

import org.uma.jmetal.problem.Problem;

import cilabo.data.DataSet;
import cilabo.fuzzy.classifier.Classifier;
import cilabo.gbml.objectivefunction.pittsburgh.Gmean;
import cilabo.gbml.objectivefunction.pittsburgh.fairness.FalsePositiveRateDifference;
import cilabo.gbml.problem.pittsburghFGBML_Problem.AbstractPittsburghFGBML;
import cilabo.gbml.solution.michiganSolution.MichiganSolution;
import cilabo.gbml.solution.michiganSolution.MichiganSolution.MichiganSolutionBuilder;
import cilabo.gbml.solution.pittsburghSolution.impl.PittsburghSolution_Basic;

/** Minimize 1-Gmean, FPRdiff. */
public class MOP3_fairness<michiganSolution extends MichiganSolution<?>>
        extends AbstractPittsburghFGBML<PittsburghSolution_Basic<michiganSolution>, michiganSolution> implements Problem<PittsburghSolution_Basic<michiganSolution>> {

    public MOP3_fairness(
            int numberOfVariables,
            int numberOfObjectives,
            int numberOfConstraints,
            DataSet<?> train,
            MichiganSolutionBuilder<michiganSolution> michiganSolutionBuilder,
            Classifier<michiganSolution> classifier) {
        super(numberOfVariables, numberOfObjectives, numberOfConstraints,
                    train, michiganSolutionBuilder, classifier);
        this.setName("MOP3");
    }

    @Override
    public void evaluate(PittsburghSolution_Basic<michiganSolution> solution) {
        /* The first objective */
        Gmean<PittsburghSolution_Basic<michiganSolution>> function1 = new Gmean<PittsburghSolution_Basic<michiganSolution>>();
        double f1 = function1.function(solution, train);
        /* The second objective */
        FalsePositiveRateDifference<PittsburghSolution_Basic<michiganSolution>> function2 = new FalsePositiveRateDifference<PittsburghSolution_Basic<michiganSolution>>();
        double f2 = function2.function(solution, train);

        // Gmean is a maximization objective: Calculate 1-Gmean and convert to minimization
        solution.setObjective(0, 1.0-f1);
        solution.setObjective(1, f2);
    }


    @Override
    public PittsburghSolution_Basic<michiganSolution> createSolution() {
        PittsburghSolution_Basic<michiganSolution> pittsburghSolution = new PittsburghSolution_Basic<michiganSolution>(
                this.getNumberOfVariables(),
                this.getNumberOfObjectives(),
                this.getNumberOfConstraints(),
                this.michiganSolutionBuilder.copy(),
                this.classifier.copy());

        List<michiganSolution> solutionArray = this.michiganSolutionBuilder.createMichiganSolutions(this.getNumberOfVariables());
        for(int i=0; i<this.getNumberOfVariables(); i++) {
            pittsburghSolution.setVariable(i, solutionArray.get(i));
        }
        return pittsburghSolution;
    }

    @Override
    public String toString() {
        return "MOP3_fairness [michiganSolutionBuilder=" + michiganSolutionBuilder
                + ", classifier=" + classifier + "]";
    }

}
