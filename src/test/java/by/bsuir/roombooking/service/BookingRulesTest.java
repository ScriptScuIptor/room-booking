package by.bsuir.roombooking.service;

import by.bsuir.roombooking.domain.TimeInterval;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookingRulesTest {

    // «Сейчас» зафиксировано: 15.01.2030 12:10
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final LocalDateTime NOW = LocalDateTime.of(2030, 1, 15, 12, 10);
    private final BookingRules rules = new BookingRules(Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));

    private static TimeInterval interval(LocalDateTime start, int minutes) {
        return BookingRules.intervalOf(start, minutes);
    }

    @Test
    void validBookingPasses() {
        assertDoesNotThrow(() -> rules.validate(interval(NOW.withHour(14).withMinute(0), 60)));
    }

    @Test
    void cannotBookInThePast() {
        assertThrows(InvalidBookingException.class, () -> rules.validate(interval(NOW.withHour(12).withMinute(0), 30)));
        assertThrows(InvalidBookingException.class, () -> rules.validate(interval(NOW.minusDays(1).withHour(10).withMinute(0), 60)));
    }

    @Test
    void endMustBeAfterStart() {
        LocalDateTime start = NOW.withHour(14).withMinute(0);
        assertThrows(InvalidBookingException.class, () -> rules.validate(new TimeInterval(start, start)));
        assertThrows(InvalidBookingException.class, () -> rules.validate(new TimeInterval(start, start.minusMinutes(30))));
    }

    @Test
    void mustFitWorkingHours() {
        LocalDateTime tomorrow = NOW.plusDays(1);
        assertThrows(InvalidBookingException.class, () -> rules.validate(interval(tomorrow.withHour(7).withMinute(30), 60)));
        assertThrows(InvalidBookingException.class, () -> rules.validate(interval(tomorrow.withHour(19).withMinute(30), 60)));
        assertDoesNotThrow(() -> rules.validate(interval(tomorrow.withHour(19).withMinute(0), 60)));
        assertDoesNotThrow(() -> rules.validate(interval(tomorrow.withHour(8).withMinute(0), 30)));
    }

    @Test
    void durationBetween30MinutesAnd3Hours() {
        LocalDateTime start = NOW.plusDays(1).withHour(10).withMinute(0);
        assertThrows(InvalidBookingException.class, () -> rules.validate(interval(start, 210)));
        assertThrows(InvalidBookingException.class, () -> rules.validate(interval(start, 15)));
        assertThrows(InvalidBookingException.class, () -> rules.validate(interval(start, 45)));
        assertDoesNotThrow(() -> rules.validate(interval(start, 180)));
    }
}
