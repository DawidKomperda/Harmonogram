package pl.uczelnia.harmonogram.solver;

import java.time.DayOfWeek;

import ai.timefold.solver.core.api.score.HardSoftScore;
import ai.timefold.solver.core.api.score.stream.Constraint;
import ai.timefold.solver.core.api.score.stream.ConstraintCollectors;
import ai.timefold.solver.core.api.score.stream.ConstraintFactory;
import ai.timefold.solver.core.api.score.stream.ConstraintProvider;
import ai.timefold.solver.core.api.score.stream.Joiners;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.ManualDayOff;
import pl.uczelnia.harmonogram.domain.Shift;
import pl.uczelnia.harmonogram.domain.ShiftQuota;

public class HarmonogramConstraintProvider implements ConstraintProvider {

    @Override
    public Constraint[] defineConstraints(ConstraintFactory constraintFactory) {
        return new Constraint[]{
                pracownikNieMozePracowacWDzienWolny(constraintFactory),
                pracownikNieMozePracowacWRecznieUstawionyDzienWolny(constraintFactory),
                maksimum3ZmianyPodRzad(constraintFactory),
                absolutnyZakaz4ZmianPodRzad(constraintFactory),
                przynajmniejJedenPracownikBistroNaZmianie(constraintFactory),
                dokladnaLiczbaZmianWedlugUmowy(constraintFactory),
                contractorPreferujeDocelowaLiczbeZmian(constraintFactory),
                pracownikZLimitemMusiMiecPrzydzielonaZmiane(constraintFactory),
                kazdaZmianaMusiMiecPracownika(constraintFactory),
                najwyzejJednaZmianaDziennie(constraintFactory),
                zakazDniaPoNocyINocyPoDniu(constraintFactory),
                wymagaPrzynajmniejDwochInnychOsobNaZmianie(constraintFactory),
                pracaTylkoJakoOstatecznosc(constraintFactory),
                niezgodnoscPreferencjiZmiany(constraintFactory),
                niezgodnoscTrybuTygodniowego(constraintFactory),
                weekendowyKontraktorPracujeKazdegoDniaWeekendowego(constraintFactory),
                dostepnyKontraktorPowinienOtrzymacZmiane(constraintFactory),
                rowneRozprowadzenieZmianWsrodDostepnychKontraktorow(constraintFactory)
        };
    }

    private Constraint pracownikNieMozePracowacWDzienWolny(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                // Wybierz tylko te zmiany, do których algorytm przypisał pracownika
                .filter(shift -> shift.getEmployee() != null)
                // Sprawdź, czy lista dni wolnych pracownika zawiera datę tej zmiany
                .filter(shift -> matchesDayOff(shift.getEmployee().getPresetDaysOff(), shift))
                // Jeśli tak, nałóż twardą karę (Hard Score), co oznacza, że algorytm musi odrzucić ten układ
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Zakaz pracy w ustalony dzien wolny");
    }

    private Constraint pracownikNieMozePracowacWRecznieUstawionyDzienWolny(
            ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                .join(ManualDayOff.class,
                        Joiners.equal(Shift::getEmployee, ManualDayOff::getEmployee),
                        Joiners.equal(Shift::getDate, ManualDayOff::getDate))
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Zakaz pracy w recznie ustawiony dzien wolny");
    }

    // --- 3 ZMIANY Z RZĘDU (SOFT) ---
    private Constraint maksimum3ZmianyPodRzad(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                // Szukamy drugiej zmiany tego samego pracownika, dokładnie dzień później
                .join(Shift.class,
                        Joiners.equal(Shift::getEmployee),
                        Joiners.equal(shift1 -> shift1.getDate().plusDays(1), Shift::getDate))
                // Szukamy trzeciej zmiany tego samego pracownika, dzień po drugiej zmianie
                .join(Shift.class,
                        Joiners.equal((shift1, shift2) -> shift1.getEmployee(), Shift::getEmployee),
                        Joiners.equal((shift1, shift2) -> shift2.getDate().plusDays(1), Shift::getDate))
                // Jeśli znaleźliśmy taki ciąg (3 dni pod rząd), nakładamy karę miękką (Soft)
                .penalize(HardSoftScore.ONE_SOFT)
                .asConstraint("Maksymalnie 3 zmiany pod rzad (Soft)");
    }

    // --- 4 ZMIANY Z RZĘDU (HARD) ---
    private Constraint absolutnyZakaz4ZmianPodRzad(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .join(Shift.class,
                        Joiners.equal(Shift::getEmployee),
                        Joiners.equal(shift1 -> shift1.getDate().plusDays(1), Shift::getDate))
                .join(Shift.class,
                        Joiners.equal((shift1, shift2) -> shift1.getEmployee(), Shift::getEmployee),
                        Joiners.equal((shift1, shift2) -> shift2.getDate().plusDays(1), Shift::getDate))
                // Dodajemy czwarte ogniwo łańcucha (dzień po trzeciej zmianie)
                .join(Shift.class,
                        Joiners.equal((shift1, shift2, shift3) -> shift1.getEmployee(), Shift::getEmployee),
                        Joiners.equal((shift1, shift2, shift3) -> shift3.getDate().plusDays(1), Shift::getDate))
                // 4 dni pod rząd to złamanie twardej zasady (Hard)
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Absolutny zakaz 4 zmian pod rzad (Hard)");
    }
    // --- WYMÓG BISTRO (HARD) ---
    private Constraint przynajmniejJedenPracownikBistroNaZmianie(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                // Grupujemy wszystkie obiekty Shift po tej samej dacie i tym samym typie (Dzień/Noc)
                // W ten sposób z 3 wolnych "krzeseł" na poniedziałek rano robimy jedną listę
                .groupBy(Shift::getDate, Shift::getShiftType, ConstraintCollectors.toList())
                // Sprawdzamy, czy na tej wygenerowanej liście nie ma ANI JEDNEJ osoby obsługującej bistro
                .filter((date, shiftType, shifts) -> 
                        shifts.stream().noneMatch(shift -> shift.getEmployee().isOperateBistro()))
                // Jeśli nie ma, nakładamy twardą karę (Hard)
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Brak pracownika bistro na zmianie");
    }

    // --- DOKŁADNA LICZBA ZMIAN WEDŁUG UMOWY ---
    private Constraint dokladnaLiczbaZmianWedlugUmowy(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                .filter(shift -> shift.getEmployee().getContractType()
                        != Employee.ContractType.CONTRACTOR)
                .groupBy(Shift::getEmployee, ConstraintCollectors.count())
                .join(ShiftQuota.class,
                        Joiners.equal((employee, shiftCount) -> employee, ShiftQuota::getEmployee),
                        Joiners.filtering((employee, shiftCount, quota) ->
                                shiftCount != quota.getTargetCount()))
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Nieprawidlowa liczba zmian wedlug limitu");
    }

    private Constraint contractorPreferujeDocelowaLiczbeZmian(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null
                        && shift.getEmployee().getContractType()
                                == Employee.ContractType.CONTRACTOR)
                .groupBy(Shift::getEmployee, ConstraintCollectors.count())
                .join(ShiftQuota.class,
                        Joiners.equal((employee, shiftCount) -> employee, ShiftQuota::getEmployee))
                .penalize(HardSoftScore.ONE_SOFT, (employee, shiftCount, quota) ->
                        Math.max(0, shiftCount - quota.getTargetCount()))
                .asConstraint("Preferowana liczba zmian kontraktora");
    }

    private Constraint weekendowyKontraktorPracujeKazdegoDniaWeekendowego(ConstraintFactory factory) {
        return factory.forEach(Employee.class)
                .filter(employee -> employee.getContractType() == Employee.ContractType.CONTRACTOR)
                .filter(employee -> employee.getWeeklyMode() == Employee.WeeklyMode.WEEKENDS_ONLY)
                .filter(employee -> !employee.isWorkOnlyAsLastResort())
                .join(Shift.class,
                        Joiners.filtering((employee, shift) ->
                                (shift.getDate().getDayOfWeek() == DayOfWeek.SATURDAY
                                        || shift.getDate().getDayOfWeek() == DayOfWeek.SUNDAY)
                                        && mozePracowacNaZmianie(employee, shift)))
                .ifNotExists(Shift.class,
                        Joiners.equal((employee, weekendShift) -> employee, Shift::getEmployee),
                        Joiners.equal((employee, weekendShift) -> weekendShift.getDate(), Shift::getDate))
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Kontraktor weekendowy pracuje kazdego dnia weekendowego");
    }

    private Constraint rowneRozprowadzenieZmianWsrodDostepnychKontraktorow(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null
                        && jestDostepnymKontraktorem(shift.getEmployee()))
                .groupBy(ConstraintCollectors.loadBalance(Shift::getEmployee))
                .penalize(HardSoftScore.ONE_SOFT, loadBalance ->
                        loadBalance.unfairness().movePointRight(6).intValue())
                .asConstraint("Rowne rozprowadzenie zmian wsrod dostepnych kontraktorow");
    }

    private Constraint dostepnyKontraktorPowinienOtrzymacZmiane(ConstraintFactory factory) {
        return factory.forEach(Employee.class)
                .filter(this::jestDostepnymKontraktorem)
                .ifNotExists(Shift.class, Joiners.equal(employee -> employee, Shift::getEmployee))
                .penalize(HardSoftScore.ONE_SOFT)
                .asConstraint("Dostepny kontraktor powinien otrzymac zmiane");
    }

    private boolean jestDostepnymKontraktorem(Employee employee) {
        return employee.getContractType() == Employee.ContractType.CONTRACTOR
                && employee.getWeeklyMode() != Employee.WeeklyMode.WEEKENDS_ONLY
                && !employee.isWorkOnlyAsLastResort();
    }

    private Constraint pracownikZLimitemMusiMiecPrzydzielonaZmiane(ConstraintFactory factory) {
        return factory.forEach(ShiftQuota.class)
                .filter(quota -> quota.getEmployee().getContractType()
                                != Employee.ContractType.CONTRACTOR
                        && quota.getTargetCount() > 0)
                .ifNotExists(Shift.class,
                        Joiners.equal(ShiftQuota::getEmployee, Shift::getEmployee))
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Pracownik z limitem musi miec przydzielona zmiane");
    }

    private Constraint kazdaZmianaMusiMiecPracownika(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() == null)
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Kazda zmiana musi miec pracownika");
    }

    private Constraint najwyzejJednaZmianaDziennie(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                .join(Shift.class,
                        Joiners.equal(Shift::getEmployee),
                        Joiners.equal(Shift::getDate),
                        Joiners.lessThan(Shift::getId))
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Pracownik ma najwyzej jedna zmiane dziennie");
    }

    private Constraint zakazDniaPoNocyINocyPoDniu(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                .join(Shift.class,
                        Joiners.equal(Shift::getEmployee),
                        Joiners.equal(shift -> shift.getDate().plusDays(1), Shift::getDate))
                .filter((earlierShift, nextShift) ->
                        earlierShift.getShiftType() == Shift.ShiftType.NIGHT
                                && nextShift.getShiftType() == Shift.ShiftType.DAY)
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Zakaz dniowki po nocce");
    }

    // --- WYMÓG 2 INNYCH OSOB NA ZMIANIE (HARD) ---
    private Constraint wymagaPrzynajmniejDwochInnychOsobNaZmianie(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                // Grupujemy zmiany (tworzymy zespół na konkretny dzień i porę)
                .groupBy(Shift::getDate, Shift::getShiftType, ConstraintCollectors.toList())
                .filter((date, shiftType, shifts) -> {
                    // Sprawdzamy, czy w tym zespole jest ktoś, kto wymaga 2 innych osób
                    boolean maPracownikaSpecjalnego = shifts.stream()
                            .anyMatch(shift -> shift.getEmployee().isRequiresAtLeastTwoOthers());
                    
                    // Jeśli taka osoba jest na zmianie, to cały zespół musi liczyć minimum 3 osoby 
                    // (ten pracownik + przynajmniej 2 inne osoby). 
                    // Zwracamy true (nakładamy karę), jeśli zespół jest za mały.
                    return maPracownikaSpecjalnego && shifts.size() < 3;
                })
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Pracownik wymaga przynajmniej dwoch innych osob na zmianie");
    }
    // --- PRACA TYLKO JAKO OSTATECZNOŚĆ (SOFT) ---
    private Constraint pracaTylkoJakoOstatecznosc(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                .filter(shift -> shift.getEmployee().isWorkOnlyAsLastResort())
                .join(Employee.class,
                        Joiners.filtering((shift, employee) ->
                                employee != shift.getEmployee()
                                        && !employee.isWorkOnlyAsLastResort()
                                        && mozePracowacNaZmianie(employee, shift)))
                .ifNotExists(Shift.class,
                        Joiners.equal((shift, employee) -> employee, Shift::getEmployee),
                        Joiners.equal((shift, employee) -> shift.getDate(), Shift::getDate))
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Pracownik ostatecznosci tylko bez alternatywy");
    }

    private boolean mozePracowacNaZmianie(Employee employee, Shift shift) {
        if (matchesDayOff(employee.getPresetDaysOff(), shift)) {
            return false;
        }
        if (employee.getPresetWorkingDays() != null
                && !employee.getPresetWorkingDays().isEmpty()
                && !matchesPreset(employee.getPresetWorkingDays(), shift)) {
            return false;
        }
        if (employee.getShiftPreference() == Employee.ShiftPreference.ONLY_DAYS
                && shift.getShiftType() != Shift.ShiftType.DAY) {
            return false;
        }
        if (employee.getShiftPreference() == Employee.ShiftPreference.ONLY_NIGHTS
                && shift.getShiftType() != Shift.ShiftType.NIGHT) {
            return false;
        }
        boolean weekend = shift.getDate().getDayOfWeek() == DayOfWeek.SATURDAY
                || shift.getDate().getDayOfWeek() == DayOfWeek.SUNDAY;
        return employee.getWeeklyMode() == Employee.WeeklyMode.BOTH
                || (employee.getWeeklyMode() == Employee.WeeklyMode.WEEKENDS_ONLY && weekend)
                || (employee.getWeeklyMode() == Employee.WeeklyMode.WEEKDDAYS_ONLY && !weekend);
    }

    private boolean matchesPreset(java.util.Set<Employee.WeeklyPreset> presets, Shift shift) {
        if (presets == null) {
            return false;
        }
        return presets.stream()
                .anyMatch(preset -> preset != null
                        && preset.getDayOfWeek() == shift.getDate().getDayOfWeek()
                        && (preset.getShift() == Employee.PresetShift.BOTH
                        || (preset.getShift() == Employee.PresetShift.DAY
                        && shift.getShiftType() == Shift.ShiftType.DAY)
                        || (preset.getShift() == Employee.PresetShift.NIGHT
                        && shift.getShiftType() == Shift.ShiftType.NIGHT)));
    }

    private boolean matchesDayOff(java.util.Set<Employee.WeeklyPreset> presets, Shift shift) {
        if (presets == null) {
            return false;
        }
        return presets.stream()
                        .anyMatch(preset -> preset != null
                                && preset.getDayOfWeek() == shift.getDate().getDayOfWeek());
    }

    private Constraint niezgodnoscPreferencjiZmiany(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                .filter(shift -> {
                    Employee.ShiftPreference preference = shift.getEmployee().getShiftPreference();
                    if (preference == null) {
                        return false;
                    }
                    return (preference == Employee.ShiftPreference.ONLY_DAYS
                            && shift.getShiftType() != Shift.ShiftType.DAY)
                            || (preference == Employee.ShiftPreference.ONLY_NIGHTS
                            && shift.getShiftType() != Shift.ShiftType.NIGHT);
                })
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Niezgodnosc preferencji zmiany");
    }
    // --- TRYB TYGODNIOWY (WEEKENDY / DNI ROBOCZE) ---
    private Constraint niezgodnoscTrybuTygodniowego(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> shift.getEmployee() != null)
                .filter(shift -> {
                    Employee.WeeklyMode tryb = shift.getEmployee().getWeeklyMode();
                    if (tryb == null) {
                        return false;
                    }
                    DayOfWeek dzienTygodnia = shift.getDate().getDayOfWeek();
                    
                    // Sprawdzamy, czy data zmiany wypada w sobotę lub niedzielę
                    boolean toWeekend = (dzienTygodnia == DayOfWeek.SATURDAY || dzienTygodnia == DayOfWeek.SUNDAY);
                    
                    // Wyłapujemy błędy przypisań:
                    boolean chceTylkoWeekendyAjestDzienRoboczy = (tryb == Employee.WeeklyMode.WEEKENDS_ONLY && !toWeekend);
                    boolean chceTylkoDniRoboczeAjestWeekend = (tryb == Employee.WeeklyMode.WEEKDDAYS_ONLY && toWeekend);
                    
                    // Zwracamy true, jeśli wystąpiła którakolwiek z niepożądanych sytuacji
                    return chceTylkoWeekendyAjestDzienRoboczy || chceTylkoDniRoboczeAjestWeekend;
                })
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Niezgodnosc trybu tygodniowego (weekendy-dni robocze)");
    }
}