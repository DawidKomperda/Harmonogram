package pl.uczelnia.harmonogram.domain;

import java.time.LocalDate;

import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor 
@AllArgsConstructor
@PlanningEntity 
public class Shift {

    
    @PlanningId
    private String id;

    private LocalDate date;
    private ShiftType shiftType;

    @PlanningVariable 
    private Employee employee;


    public enum ShiftType{
        DAY,
        NIGHT,
    }

}
