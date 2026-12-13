package pl.uczelnia.harmonogram.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

/**
 * Persists monthly employment-type and contractor shift targets.
 */
final class MonthlyShiftQuotaRepository {

    private final Path file;
    private final ObjectMapper mapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    MonthlyShiftQuotaRepository(Path file) {
        this.file = file;
    }

    static Path defaultPath() {
        return EmployeeRepository.defaultPath().resolveSibling("monthly-shift-quotas.json");
    }

    MonthlyShiftQuotas load(YearMonth month) throws IOException {
        Map<String, MonthlyShiftQuotas> months = read();
        MonthlyShiftQuotas saved = months.get(month.toString());
        if (saved == null) {
            return new MonthlyShiftQuotas();
        }

        MonthlyShiftQuotas quotas = new MonthlyShiftQuotas();
        quotas.getEmployeeTypeTargets().putAll(saved.getEmployeeTypeTargets());
        quotas.getContractorTargets().putAll(saved.getContractorTargets());
        validate(quotas);
        return quotas;
    }

    void save(YearMonth month, MonthlyShiftQuotas quotas) throws IOException {
        validate(quotas);
        Map<String, MonthlyShiftQuotas> months = read();
        months.put(month.toString(), quotas);
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        mapper.writeValue(file.toFile(), months);
    }

    private Map<String, MonthlyShiftQuotas> read() throws IOException {
        Path sourceFile = file;
        Path legacyFile = EmployeeRepository.dataFile("monthly-shift-quotas.json");
        if (file.equals(defaultPath()) && Files.notExists(file)
                && Files.exists(legacyFile) && !legacyFile.equals(file)) {
            sourceFile = legacyFile;
        }
        if (Files.notExists(sourceFile)) {
            return new HashMap<>();
        }
        String content = Files.readString(sourceFile);
        if (content.isBlank()) {
            return new HashMap<>();
        }
        Map<String, MonthlyShiftQuotas> months =
                mapper.readValue(content, new TypeReference<>() {});
        return months == null ? new HashMap<>() : new HashMap<>(months);
    }

    private void validate(MonthlyShiftQuotas quotas) throws IOException {
        if (quotas == null
                || quotas.getEmployeeTypeTargets() == null
                || quotas.getContractorTargets() == null
                || quotas.getEmployeeTypeTargets().values().stream()
                        .anyMatch(value -> value == null || value < 0)
                || quotas.getContractorTargets().values().stream()
                        .anyMatch(value -> value == null || value < 0)) {
            throw new IOException("Limity zmian muszą być nieujemnymi liczbami całkowitymi.");
        }
    }
}
