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

    void save(String month, Map<String, String> states) throws IOException {
        Map<String, Map<String, String>> schedules = readSchedules();

        schedules.put(month, new HashMap<>(states));
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        mapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), schedules);
    }

    void delete(String month) throws IOException {
        if (Files.notExists(file)) {
            return;
        }
        Map<String, Map<String, String>> schedules = readSchedules();
        schedules.remove(month);
        mapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), schedules);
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
