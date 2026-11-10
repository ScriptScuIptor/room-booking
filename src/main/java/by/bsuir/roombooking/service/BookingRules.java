package by.bsuir.roombooking.service;

import by.bsuir.roombooking.domain.TimeInterval;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Правила, которые бронь должна соблюдать сама по себе (без учёта других броней).
 * Clock внедряется, чтобы в тестах можно было «заморозить» текущее время.
 */
@Component
public class BookingRules {

    public static final LocalTime WORK_START = LocalTime.of(8, 0);
    public static final LocalTime WORK_END = LocalTime.of(20, 0);
    public static final int SLOT_MINUTES = 30;
    public static final int MIN_DURATION_MINUTES = 30;
    public static final int MAX_DURATION_MINUTES = 180;

    private final Clock clock;

    public BookingRules(Clock clock) {
        this.clock = clock;
    }

    public void validate(TimeInterval interval) {
        LocalDateTime start = interval.start();
        LocalDateTime end = interval.end();

        if (!end.isAfter(start)) {
            throw new InvalidBookingException("Время окончания должно быть позже времени начала.");
        }
        if (start.isBefore(LocalDateTime.now(clock))) {
            throw new InvalidBookingException("Нельзя бронировать в прошлом.");
        }
        if (start.getMinute() % SLOT_MINUTES != 0 || start.getSecond() != 0 || start.getNano() != 0) {
            throw new InvalidBookingException("Начало брони должно совпадать с началом слота (:00 или :30).");
        }

        long minutes = interval.duration().toMinutes();
        if (minutes < MIN_DURATION_MINUTES || minutes > MAX_DURATION_MINUTES) {
            throw new InvalidBookingException("Длительность брони — от 30 минут до 3 часов.");
        }
        if (minutes % SLOT_MINUTES != 0) {
            throw new InvalidBookingException("Длительность должна быть кратна 30 минутам.");
        }

        LocalDateTime dayStart = start.toLocalDate().atTime(WORK_START);
        LocalDateTime dayEnd = start.toLocalDate().atTime(WORK_END);
        if (start.isBefore(dayStart) || end.isAfter(dayEnd)) {
            throw new InvalidBookingException("Бронь должна укладываться в рабочие часы с 8:00 до 20:00.");
        }
    }

    public static TimeInterval intervalOf(LocalDateTime start, int durationMinutes) {
        return new TimeInterval(start, start.plus(Duration.ofMinutes(durationMinutes)));
    }
}
