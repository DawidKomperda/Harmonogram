package uczelnia.pl.domain;

import java.time.LocalDate;

import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
// Marks a shift as an object containing planning variables that Timefold
// can modify while solving.
@PlanningEntity 
public class Shift {

    // Provides a stable unique identifier for each shift.
    @PlanningId
    private String id;

    private LocalDate date;
    private ShiftType shiftType;

    // This is the planning variable: Timefold chooses an Employee from the
    // employee value range and assigns it to the shift.
    @PlanningVariable 
    private Employee employee;


    public enum ShiftType{
        DAY,
        NIGHT,
    }

}
