package by.bsuir.roombooking.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimeIntervalTest {

    private static TimeInterval at(int fromHour, int fromMin, int toHour, int toMin) {
        LocalDateTime day = LocalDateTime.of(2030, 1, 15, 0, 0);
        return new TimeInterval(day.withHour(fromHour).withMinute(fromMin), day.withHour(toHour).withMinute(toMin));
    }

    private static final TimeInterval TEN_TO_ELEVEN = at(10, 0, 11, 0);

    @Test
    @DisplayName("Частичное наложение слева и справа — пересекаются")
    void partialOverlap() {
        assertTrue(TEN_TO_ELEVEN.overlaps(at(9, 30, 10, 30)));
        assertTrue(TEN_TO_ELEVEN.overlaps(at(10, 30, 11, 30)));
    }

    @Test
    @DisplayName("Один интервал внутри другого — пересекаются")
    void containment() {
        assertTrue(TEN_TO_ELEVEN.overlaps(at(10, 15, 10, 45)));
        assertTrue(at(10, 15, 10, 45).overlaps(TEN_TO_ELEVEN));
        assertTrue(TEN_TO_ELEVEN.overlaps(at(9, 0, 12, 0)));
    }

    @Test
    @DisplayName("Совпадающие интервалы — пересекаются")
    void identical() {
        assertTrue(TEN_TO_ELEVEN.overlaps(at(10, 0, 11, 0)));
    }

    @Test
    @DisplayName("Касание границ (конец одного = начало другого) — НЕ пересекаются")
    void touchingBoundaries() {
        assertFalse(TEN_TO_ELEVEN.overlaps(at(11, 0, 12, 0)));
        assertFalse(TEN_TO_ELEVEN.overlaps(at(9, 0, 10, 0)));
    }

    @Test
    @DisplayName("Разнесённые интервалы — НЕ пересекаются")
    void disjoint() {
        assertFalse(TEN_TO_ELEVEN.overlaps(at(12, 0, 13, 0)));
        assertFalse(TEN_TO_ELEVEN.overlaps(at(8, 0, 9, 0)));
    }

    @Test
    @DisplayName("Пересечение симметрично")
    void symmetric() {
        TimeInterval other = at(10, 30, 12, 0);
        assertTrue(TEN_TO_ELEVEN.overlaps(other) && other.overlaps(TEN_TO_ELEVEN));
    }
}
