package pl.uczelnia.harmonogram.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

final class ScheduleRepository {

    private final Path file;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    ScheduleRepository(Path file) {
        this.file = file;
    }

    static Path defaultPath() {
        return EmployeeRepository.dataFile("schedules.json");
    }

    Map<String, String> load(String month) throws IOException {
        Map<String, Map<String, String>> schedules = readSchedules();
        return new HashMap<>(schedules.getOrDefault(month, Map.of()));
    }

    Map<String, String> loadManualStates(String month) throws IOException {
        Map<String, Map<String, String>> schedules = readSchedules();
        Map<String, String> manualStates = schedules.get(manualKey(month));
        if (manualStates != null) {
            return new HashMap<>(manualStates);
        }

        // The legacy format did not distinguish manual states from generated assignments.
        // Preserve only OFF states as manual day-off requests during migration.
        Map<String, String> legacyStates = schedules.getOrDefault(month, Map.of());
        Map<String, String> legacyManualStates = new HashMap<>();
        legacyStates.forEach((key, state) -> {
            if ("OFF".equals(state)) {
                legacyManualStates.put(key, state);
            }
        });
        return legacyManualStates;
    }

    void save(String month, Map<String, String> states) throws IOException {
        Map<String, Map<String, String>> schedules = readSchedules();

        schedules.put(month, new HashMap<>(states));
        writeSchedules(schedules);
    }

    void saveManualStates(String month, Map<String, String> states) throws IOException {
        Map<String, Map<String, String>> schedules = readSchedules();
        schedules.put(manualKey(month), new HashMap<>(states));
        writeSchedules(schedules);
    }

    void saveManualState(String month, String stateKey, String state) throws IOException {
        Map<String, String> manualStates = loadManualStates(month);
        if (state.isEmpty()) {
            manualStates.remove(stateKey);
        } else {
            manualStates.put(stateKey, state);
        }
        saveManualStates(month, manualStates);
    }

    void delete(String month) throws IOException {
        if (Files.notExists(file)) {
            return;
        }
        Map<String, Map<String, String>> schedules = readSchedules();
        schedules.remove(month);
        schedules.remove(manualKey(month));
        writeSchedules(schedules);
    }

    private void writeSchedules(Map<String, Map<String, String>> schedules) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        mapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), schedules);
    }

    private String manualKey(String month) {
        return "@manual:" + month;
    }

    private Map<String, Map<String, String>> readSchedules() throws IOException {
        if (Files.notExists(file)) {
            return new HashMap<>();
        }

        String content = Files.readString(file);
        if (content.isBlank()) {
            return new HashMap<>();
        }

        Map<String, Map<String, String>> schedules =
                mapper.readValue(content, new TypeReference<>() {});
        return schedules == null ? new HashMap<>() : new HashMap<>(schedules);
    }
}
