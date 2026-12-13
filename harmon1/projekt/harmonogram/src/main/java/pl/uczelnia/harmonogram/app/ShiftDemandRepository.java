package pl.uczelnia.harmonogram.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import pl.uczelnia.harmonogram.domain.DailyShiftDemand;

/**
 * Wczytuje i zapisuje miesięczne zapotrzebowanie na zmiany.
 *
 * <p>W pamięci dane jednego miesiąca mają postać
 * {@code Map<LocalDate, DailyShiftDemand>}. W pliku JSON są grupowane najpierw
 * według miesiąca, a potem daty, na przykład:
 * {@code {"2026-12":{"2026-12-01":{"dayCount":3,"nightCount":2}}}}.</p>
 */
final class ShiftDemandRepository {

    /** Docelowy plik JSON, przekazywany zwykle przez {@link #defaultPath()}. */
    private final Path file;

    /** Jackson konwertuje mapy i rekordy zapotrzebowania na JSON i z powrotem. */
    private final ObjectMapper mapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    /** Pozwala testom i aplikacji wskazać plik danych. */
    ShiftDemandRepository(Path file) {
        this.file = file;
    }

    /** Zwraca plik danych obok pozostałych danych aplikacji. */
    static Path defaultPath() {
        return EmployeeRepository.dataFile("shift-demands.json");
    }

    /**
     * Zwraca zapotrzebowanie dla każdego dnia miesiąca.
     * Najpierw ustawia domyślne wartości, a następnie nadpisuje je zapisanymi
     * wartościami. Brak pliku lub brak wpisu dla miesiąca nie zapisuje pliku —
     * domyślne wartości istnieją wtedy tylko w pamięci, dopóki użytkownik ich nie zmieni.
     */
    Map<LocalDate, DailyShiftDemand> load(YearMonth month) throws IOException {
        Map<String, Map<String, DailyShiftDemand>> savedMonths = read();
        String monthKey = month.toString();
        Map<String, DailyShiftDemand> savedDemands = savedMonths.get(monthKey);
        if (savedDemands == null) {
            if (savedMonths.containsKey(monthKey)) {
                throw new IOException("Brak wartości zapotrzebowania dla miesiąca " + month + ".");
            }
            savedDemands = Map.of();
        }

        // Domyślna mapa zawiera wszystkie dni, również te bez własnego wpisu w JSON-ie.
        Map<LocalDate, DailyShiftDemand> demands = defaultsForMonth(month);

        for (Map.Entry<String, DailyShiftDemand> entry : savedDemands.entrySet()) {
            LocalDate date;
            try {
                date = LocalDate.parse(entry.getKey());
            } catch (DateTimeException exception) {
                throw new IOException("Nieprawidłowa data w zapisanym zapotrzebowaniu: "
                        + entry.getKey(), exception);
            }
            if (!YearMonth.from(date).equals(month)) {
                throw new IOException("Data zapotrzebowania " + date
                        + " nie należy do miesiąca " + month + ".");
            }
            if (entry.getValue() == null) {
                throw new IOException("Brak wartości zapotrzebowania dla daty " + date + ".");
            }
            // Wpisane w JSON-ie wartości zastępują domyślne dla tej konkretnej daty.
            demands.put(date, entry.getValue());
        }
        return demands;
    }

    /**
     * Zapisuje komplet zapotrzebowania dla miesiąca, zachowując ustawienia innych miesięcy.
     * Brak daty albo wpis spoza wybranego miesiąca jest błędem programistycznym i nie trafia do pliku.
     */
    void save(YearMonth month, Map<LocalDate, DailyShiftDemand> demands) throws IOException {
        Map<String, DailyShiftDemand> monthDemands = new LinkedHashMap<>();

        // Najpierw sprawdza każdą przekazaną pozycję, także tę spoza bieżącego miesiąca.
        for (Map.Entry<LocalDate, DailyShiftDemand> entry : demands.entrySet()) {
            if (!YearMonth.from(entry.getKey()).equals(month)) {
                throw new IllegalArgumentException(
                        "Zapotrzebowanie zawiera datę spoza miesiąca " + month + ".");
            }
            if (entry.getValue() == null) {
                throw new IllegalArgumentException(
                        "Brak wartości zapotrzebowania dla daty " + entry.getKey() + ".");
            }
        }

        // Zapisuje daty w kolejności kalendarzowej i wymaga wartości dla każdego dnia miesiąca.
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            DailyShiftDemand demand = demands.get(date);
            if (demand == null) {
                throw new IllegalArgumentException(
                        "Brak zapotrzebowania dla daty " + date + ".");
            }
            monthDemands.put(date.toString(), demand);
        }

        // Odczyt zachowuje pozostałe miesiące; aktualizowany jest tylko wskazany miesiąc.
        Map<String, Map<String, DailyShiftDemand>> savedMonths = read();
        savedMonths.put(month.toString(), monthDemands);
        write(savedMonths);
    }

    /** Buduje w pamięci pełną mapę miesiąca z domyślną obsadą 3 dni i 2 nocy. */
    static Map<LocalDate, DailyShiftDemand> defaultsForMonth(YearMonth month) {
        Map<LocalDate, DailyShiftDemand> demands = new LinkedHashMap<>();
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            demands.put(month.atDay(day), DailyShiftDemand.defaults());
        }
        return demands;
    }

    /**
     * Odczytuje zagnieżdżoną mapę JSON: miesiąc -> data -> zapotrzebowanie.
     * Brak pliku lub pusty plik oznacza brak zapisanych ustawień; błędny JSON zgłasza IOException.
     */
    private Map<String, Map<String, DailyShiftDemand>> read() throws IOException {
        if (Files.notExists(file)) {
            return new HashMap<>();
        }
        String content = Files.readString(file);
        if (content.isBlank()) {
            return new HashMap<>();
        }
        Map<String, Map<String, DailyShiftDemand>> savedMonths =
                mapper.readValue(content, new TypeReference<>() {});
        if (savedMonths == null) {
            throw new IOException("Plik zapotrzebowania nie może zawierać wartości null.");
        }
        return new HashMap<>(savedMonths);
    }

    /** Tworzy katalog nadrzędny, jeśli trzeba, i zapisuje całą mapę w czytelnym formacie JSON. */
    private void write(Map<String, Map<String, DailyShiftDemand>> savedMonths)
            throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        mapper.writeValue(file.toFile(), savedMonths);
    }
}
