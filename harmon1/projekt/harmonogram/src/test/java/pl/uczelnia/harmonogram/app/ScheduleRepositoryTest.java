package pl.uczelnia.harmonogram.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScheduleRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void saveWorksWhenScheduleFileIsBlank() throws IOException {
        Path file = tempDir.resolve("schedules.json");
        Files.writeString(file, " \n\t");
        ScheduleRepository repository = new ScheduleRepository(file);

        repository.save("2026-10", Map.of("1|2026-10-01", "OFF"));

        assertEquals(Map.of("1|2026-10-01", "OFF"), repository.load("2026-10"));
    }

    @Test
    void loadReturnsEmptyMapWhenScheduleFileDoesNotExist() throws IOException {
        ScheduleRepository repository = new ScheduleRepository(tempDir.resolve("schedules.json"));

        assertTrue(repository.load("2026-10").isEmpty());
    }
}
