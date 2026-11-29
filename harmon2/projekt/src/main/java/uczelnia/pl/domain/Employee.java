package uczelnia.pl.domain;

import lombok.Getter;
import lombok.Setter;

@Setter 
@Getter

public class Employee{
    private String id;
    private String name;

    private boolean bistro;
    private boolean requiresTwoOtherEmployee;
    private boolean workOnlyAsLastResolt;

    public enum ContractType {
        FULLTIME,
        THREE_QUARTERS,
        PART_TIME,
        ONE_QUARTER,
        CONTRACOTR,
    }

    public enum Shiftpreference{
        ONLU_DAYS,
        ONLY_NIGHTS,
        BOTH,
    }

    public enum Weeklymode{
        WEEKENDS_ONLY,
        WEEKDAYS_ONLY,
        BOTH,
    }
}