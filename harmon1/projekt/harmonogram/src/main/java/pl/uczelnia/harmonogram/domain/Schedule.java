package pl.uczelnia.harmonogram.domain;

import ai.timefold.solver.core.api.domain.solution.PlanningEntityCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.PlanningScore;
import ai.timefold.solver.core.api.domain.solution.PlanningSolution;
import ai.timefold.solver.core.api.domain.solution.ProblemFactCollectionProperty;
import ai.timefold.solver.core.api.domain.valuerange.ValueRangeProvider;
import ai.timefold.solver.core.api.score.HardSoftScore;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@PlanningSolution
public class Schedule {

    // Lista wszystkich dostępnych pracowników (nasza pula talentów)
    @ValueRangeProvider
    @ProblemFactCollectionProperty
    private List<Employee> employees;

    // Lista wszystkich zmian do obsadzenia na dany miesiąc
    @PlanningEntityCollectionProperty
    private List<Shift> shifts;

    // Ręcznie zapisane dni wolne dla konkretnych dat są faktami ograniczającymi solvera.
    @ProblemFactCollectionProperty
    private List<ManualDayOff> manualDaysOff;

    @ProblemFactCollectionProperty
    private List<ShiftQuota> shiftQuotas;

    // Wynik oceniający jakość ułożonego grafiku
    @PlanningScore
    private HardSoftScore score;

}