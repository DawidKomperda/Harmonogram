package pl.uczelnia.harmonogram.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import pl.uczelnia.harmonogram.domain.Employee;

final class EmployeeRepository {

    private final Path file;
    private final ObjectMapper mapper;

    /** Configures JSON handling for dates, unknown fields, and readable output. */
    EmployeeRepository(Path file) {
        this.file = file;
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    static Path defaultPath() {
        return dataFile("employees.json");
    }

    /**
     * Searches the current directory and its ancestors for the application's data folder.
     * If it is not found, returns the expected path under the project module.
     */
    static Path dataFile(String fileName) {
        Path currentDirectory = Path.of("").toAbsolutePath().normalize();
        Path directory = currentDirectory;
        while (directory != null) {
            Path candidate = directory.resolve("src/main/java/pl/uczelnia/harmonogram/data")
                    .resolve(fileName);
            if (Files.exists(candidate)) {
                return candidate;
            }
            Path moduleCandidate = directory.resolve("projekt/harmonogram")
                    .resolve("src/main/java/pl/uczelnia/harmonogram/data")
                    .resolve(fileName);
            if (Files.exists(moduleCandidate)) {
                return moduleCandidate;
            }
            directory = directory.getParent();
        }
        return currentDirectory.resolve("projekt/harmonogram")
                .resolve("src/main/java/pl/uczelnia/harmonogram/data")
                .resolve(fileName);
    }

    /**
     * Reads employees from the JSON file. A missing file is initialized with an empty list;
     * blank content or a JSON null value also produces an empty list.
     */
    List<Employee> load() throws IOException {
        if (Files.notExists(file)) {
            Files.createDirectories(file.getParent() == null ? Path.of(".") : file.getParent());
            save(new ArrayList<>());
            return new ArrayList<>();
        }

        String content = Files.readString(file);
        if (content == null || content.isBlank()) {
            return new ArrayList<>();
        }

        List<Employee> employees = mapper.readValue(content, new TypeReference<>() {});
        return employees == null ? new ArrayList<>() : new ArrayList<>(employees);
    }

    /** Writes employees as indented JSON, creating the parent directory when necessary. */
    void save(List<Employee> employees) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        // Treat a null list as empty so the file always contains a JSON array.
        List<Employee> safeEmployees = employees == null ? new ArrayList<>() : employees;
        mapper.writeValue(file.toFile(), safeEmployees);
    }
}
