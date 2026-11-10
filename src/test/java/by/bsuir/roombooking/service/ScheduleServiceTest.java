package by.bsuir.roombooking.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScheduleServiceTest {

    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final LocalDate DAY = LocalDate.of(2030, 1, 15);

    private static ScheduleService at(int hour, int minute) {
        Clock clock = Clock.fixed(DAY.atTime(hour, minute).atZone(ZONE).toInstant(), ZONE);
        return new ScheduleService(null, null, clock); // для defaultDate репозитории не нужны
    }

    @Test
    @DisplayName("В рабочее время по умолчанию открывается сегодняшний день")
    void todayDuringWorkingHours() {
        assertEquals(DAY, at(7, 0).defaultDate());
        assertEquals(DAY, at(12, 0).defaultDate());
        assertEquals(DAY, at(19, 59).defaultDate());
    }

    @Test
    @DisplayName("После окончания рабочего дня по умолчанию открывается завтрашний день")
    void tomorrowAfterWorkingHours() {
        assertEquals(DAY.plusDays(1), at(20, 0).defaultDate());
        assertEquals(DAY.plusDays(1), at(23, 30).defaultDate());
    }

    @Test
    @DisplayName("Положение на шкале: 8:00 — 0%, 14:00 — 50%, 20:00 — 100%")
    void percentOfDay() {
        LocalDateTime start = DAY.atTime(8, 0);
        assertEquals(0.0, ScheduleService.percentOfDay(start, DAY.atTime(8, 0)));
        assertEquals(50.0, ScheduleService.percentOfDay(start, DAY.atTime(14, 0)));
        assertEquals(100.0, ScheduleService.percentOfDay(start, DAY.atTime(20, 0)));
        assertEquals(12.5, ScheduleService.percentOfDay(start, DAY.atTime(9, 30)));
    }
}
