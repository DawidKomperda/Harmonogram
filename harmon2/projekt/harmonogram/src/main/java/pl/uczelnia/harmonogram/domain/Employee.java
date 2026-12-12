package pl.uczelnia.harmonogram.domain;

import java.util.Set;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor 
@AllArgsConstructor
public class Employee {
    
    private String id;
    private String fullName;
    
    private ContractType contractType;
    private ShiftPreference shiftPreference;
    private WeeklyMode weeklyMode;

    private Set<WeeklyPreset> presetDaysOff;
    private Set<WeeklyPreset> presetWorkingDays;

    private boolean operateBistro;
    private boolean isNew;
    private boolean isRequiresAtLeastTwoOthers;
    private boolean workOnlyAsLastResort;
    
    
    public enum ContractType{
        FULL_TIME,
        THREE_QUARTERS,
        PART_TIME,
        ONE_QUARTER,
        CONTRACTOR,
    }
    
    public enum ShiftPreference{
        ONLY_DAYS,
        ONLY_NIGHTS,
        BOTH,
    }

    public enum WeeklyMode{
        WEEKENDS_ONLY,
        WEEKDDAYS_ONLY,
        BOTH,
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WeeklyPreset {
        private java.time.DayOfWeek dayOfWeek;
        private PresetShift shift;
    }

    public enum PresetShift {
        DAY,
        NIGHT,
        BOTH
    }

}
