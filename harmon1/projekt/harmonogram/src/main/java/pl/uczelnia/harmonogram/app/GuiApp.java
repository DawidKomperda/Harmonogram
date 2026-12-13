package pl.uczelnia.harmonogram.app;

import java.time.YearMonth;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;
import pl.uczelnia.harmonogram.domain.Schedule;

/**
 * JavaFX application shell. It wires the shared services and composes the employee and schedule
 * screens into non-closable tabs; each screen owns its own controls and interaction logic.
 */
public final class GuiApp extends Application {

    @Override
    public void start(Stage stage) {
        EmployeeRepository employeeRepository =
                new EmployeeRepository(EmployeeRepository.defaultPath());
        ScheduleRepository scheduleRepository =
                new ScheduleRepository(ScheduleRepository.defaultPath());
        ShiftDemandRepository shiftDemandRepository =
                new ShiftDemandRepository(ShiftDemandRepository.defaultPath());
        MonthlyShiftQuotaRepository shiftQuotaRepository =
                new MonthlyShiftQuotaRepository(MonthlyShiftQuotaRepository.defaultPath());
        ScheduleService scheduleService = new ScheduleService(employeeRepository);
        Schedule initialSchedule = scheduleService.createProblem(YearMonth.now());

        EmployeeManagementPane employeePane =
                new EmployeeManagementPane(initialSchedule.getEmployees(), employeeRepository);
        ScheduleManagementPane schedulePane = new ScheduleManagementPane(
                initialSchedule.getEmployees(), initialSchedule, scheduleService,
                scheduleRepository, shiftDemandRepository, shiftQuotaRepository);

        TabPane tabs = new TabPane(
                new Tab("Pracownicy", employeePane),
                new Tab("Grafik", schedulePane));
        tabs.getTabs().forEach(tab -> tab.setClosable(false));

        stage.setTitle("Harmonogram");
        stage.setScene(new Scene(tabs, 1100, 700));
        stage.show();
    }
}
