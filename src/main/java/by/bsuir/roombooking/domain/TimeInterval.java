package by.bsuir.roombooking.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Полуоткрытый интервал времени [start, end).
 * Конец не входит в интервал, поэтому брони 10:00–10:30 и 10:30–11:00 НЕ пересекаются.
 */
public record TimeInterval(LocalDateTime start, LocalDateTime end) {

    public TimeInterval {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
    }

    /**
     * Два интервала пересекаются тогда и только тогда, когда
     * каждый из них начинается раньше, чем заканчивается другой:
     * <pre>  this.start &lt; other.end  И  other.start &lt; this.end</pre>
     * Это условие покрывает все случаи: частичное наложение, вложение, совпадение.
     * То же самое условие используется в SQL-запросе BookingRepository.findOverlapping.
     */
    public boolean overlaps(TimeInterval other) {
        return this.start.isBefore(other.end) && other.start.isBefore(this.end);
    }

    public Duration duration() {
        return Duration.between(start, end);
    }
}
