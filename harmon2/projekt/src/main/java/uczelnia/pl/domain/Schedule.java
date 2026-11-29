package uczelnia.pl.domain;

import java.util.List;

import ai.timefold.solver.core.api.domain.solution.PlanningEntityCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.PlanningScore;
import ai.timefold.solver.core.api.domain.solution.PlanningSolution;
import ai.timefold.solver.core.api.domain.solution.ProblemFactCollectionProperty;
import ai.timefold.solver.core.api.domain.valuerange.ValueRangeProvider;
import ai.timefold.solver.core.api.score.HardSoftScore;
import lombok.Data;

@Data
// Marks this class as the planning solution: it contains the problem facts,
// planning entities and score that Timefold uses to find and evaluate a schedule.
@PlanningSolution 
public class Schedule {
    // Supplies the possible values for a planning variable. In this case,
    // Timefold may assign any employee from this list to a shift.
    @ValueRangeProvider 
    // Identifies the employees as problem facts: Timefold may read them and use
    // them to score moves, but it does not change the Employee objects themselves.
    @ProblemFactCollectionProperty
    private List<Employee> employees;

    // Contains the planning entities that Timefold can change while searching
    // for a schedule.
    @PlanningEntityCollectionProperty
    private List<Shift> shifts;

    // Stores the hard/soft score of the schedule. Higher scores represent better
    // schedules; hard constraints must be satisfied before soft constraints matter.
    @PlanningScore
    private HardSoftScore score;
}

