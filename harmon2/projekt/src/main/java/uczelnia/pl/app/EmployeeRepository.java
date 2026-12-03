package uczelnia.pl.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import uczelnia.pl.domain.Employee;

// Reads and writes employee data in a JSON file. Mapper is a converter between Java objects and JSON
final class EmployeeRepository {
    private final Path file;
    private final ObjectMapper mapper;

    EmployeeRepository(Path file) {
        this.file = file;
        // Configure Jackson to handle dates, ignore unknown fields, and format the JSON.
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    // Returns the default employees file path.
    static Path defaultPath() {
         return dataFile("employees.json");
    }

    // Looks for the named data file in the project folders.
    static Path dataFile(String fileName){
        Path currentDirectory = Path.of("").toAbsolutePath().normalize();
        Path directory = currentDirectory;
        while (directory != null){
            Path candidate = directory.resolve("src/main/java/uczelnia/pl/harmonogram/data").resolve(fileName);
            if (Files.exists(candidate)){
                return candidate;
            }
            Path moduleCandidate =directory.resolve("project/harmonogram").resolve("src/main/java/uczelnia/pl/harmonogram/data").resolve(fileName);
            if (Files.exists(moduleCandidate)) {
                return moduleCandidate;
            }
        }

        return currentDirectory.resolve("projekt/harmonogram")
                .resolve("src/main/java/uczelnia/pl/harmonogram/data")
                .resolve(fileName);
    }

    // Reads employees from the file, creating an empty file if it is missing.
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

    // Saves the employee list to the JSON file.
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