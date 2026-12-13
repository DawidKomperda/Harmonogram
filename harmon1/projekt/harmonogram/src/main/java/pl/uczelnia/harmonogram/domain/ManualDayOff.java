package pl.uczelnia.harmonogram.domain;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Ręcznie ustawiony dzień wolny pracownika w konkretnej dacie.
 */
@Getter
@AllArgsConstructor
public class ManualDayOff {

    private final Employee employee;
    private final LocalDate date;
}
