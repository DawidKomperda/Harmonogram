package pl.uczelnia.harmonogram.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShiftQuota {

    private Employee employee;
    private int targetCount;
}
