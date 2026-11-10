package by.bsuir.roombooking.service;

import by.bsuir.roombooking.domain.Booking;
import by.bsuir.roombooking.domain.Room;
import by.bsuir.roombooking.domain.TimeInterval;
import by.bsuir.roombooking.repository.BookingRepository;
import by.bsuir.roombooking.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Готовит данные для главной страницы: временную шкалу «комнаты × рабочий день» и сводку над ней.
 * Здесь только отображение — правила бронирования и блокировки живут в BookingService.
 */
@Service
public class ScheduleService {

    /** Сколько минут в рабочем дне (8:00–20:00) — 100% ширины шкалы. */
    private static final long DAY_MINUTES =
            Duration.between(BookingRules.WORK_START, BookingRules.WORK_END).toMinutes();

    /** Количество цветов пользователей в CSS (классы .u0 … .u3). */
    private static final int USER_COLORS = 4;

    public enum CellState { FREE, BUSY, PAST }

    /** Клетка-слот 30 минут под блоками броней. Кликабельна только FREE. */
    public record Cell(LocalTime time, CellState state) {
    }

    /**
     * Бронь, нарисованная цельным блоком: left/width — проценты от ширины рабочего дня.
     * ended — встреча уже закончилась (блок рисуется приглушённым).
     */
    public record Block(Booking booking, double leftPct, double widthPct, boolean mine, int colorIndex,
                        boolean ended) {
    }

    public record RoomRow(Room room, List<Cell> cells, List<Block> blocks) {
    }

    /**
     * @param nowPct  положение линии «сейчас» в процентах или null, если линию не рисуем
     * @param pastPct какая часть дня уже прошла (0–100) — её затеняем
     */
    public record Timeline(LocalDate date, List<LocalTime> hours, List<RoomRow> rows,
                           Double nowPct, double pastPct) {
    }

    /**
     * Сводка над сеткой.
     *
     * @param freeRoomsNow  комнаты, свободные прямо сейчас; null — сейчас нерабочее время
     * @param busyRoomIdsNow id комнат, занятых прямо сейчас
     * @param myNext        моя ближайшая (или идущая сейчас) встреча; null — нет или пользователь не выбран
     */
    public record Summary(List<Room> rooms, Integer freeRoomsNow, Set<Long> busyRoomIdsNow,
                          int bookingsOnDay, int roomsUsedOnDay, Booking myNext) {
    }

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public ScheduleService(RoomRepository roomRepository, BookingRepository bookingRepository, Clock clock) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    /** Какой день открыть, если дата не выбрана: после 20:00 сегодняшний день уже бесполезен — открываем завтра. */
    public LocalDate defaultDate() {
        LocalDateTime now = LocalDateTime.now(clock);
        return now.toLocalTime().isBefore(BookingRules.WORK_END) ? now.toLocalDate() : now.toLocalDate().plusDays(1);
    }

    @Transactional(readOnly = true)
    public Timeline buildTimeline(LocalDate date, Long currentUserId) {
        LocalDateTime dayStart = date.atTime(BookingRules.WORK_START);
        LocalDateTime dayEnd = date.atTime(BookingRules.WORK_END);
        LocalDateTime now = LocalDateTime.now(clock);

        List<LocalTime> hours = new ArrayList<>();
        for (LocalTime t = BookingRules.WORK_START; t.isBefore(BookingRules.WORK_END); t = t.plusHours(1)) {
            hours.add(t);
        }

        List<Booking> dayBookings = bookingRepository.findAllOverlapping(dayStart, dayEnd);
        List<RoomRow> rows = new ArrayList<>();
        for (Room room : roomRepository.findAllByOrderByIdAsc()) {
            List<Booking> roomBookings = dayBookings.stream()
                    .filter(b -> b.getRoom().getId().equals(room.getId()))
                    .toList();
            rows.add(new RoomRow(room, cells(date, roomBookings, now),
                    blocks(roomBookings, dayStart, dayEnd, currentUserId, now)));
        }

        return new Timeline(date, hours, rows, nowPct(dayStart, dayEnd, now), pastPct(dayStart, dayEnd, now));
    }

    @Transactional(readOnly = true)
    public Summary summary(LocalDate date, Long currentUserId) {
        List<Room> rooms = roomRepository.findAllByOrderByIdAsc();
        LocalDateTime now = LocalDateTime.now(clock);

        Integer freeNow = null;
        Set<Long> busyNow = Set.of();
        LocalTime time = now.toLocalTime();
        if (!time.isBefore(BookingRules.WORK_START) && time.isBefore(BookingRules.WORK_END)) {
            busyNow = bookingRepository.findAllOverlapping(now, now.plusSeconds(1)).stream()
                    .map(b -> b.getRoom().getId())
                    .collect(Collectors.toSet());
            freeNow = rooms.size() - busyNow.size();
        }

        List<Booking> onDay = bookingRepository.findAllOverlapping(
                date.atTime(BookingRules.WORK_START), date.atTime(BookingRules.WORK_END));
        int roomsUsed = (int) onDay.stream().map(b -> b.getRoom().getId()).distinct().count();

        Booking myNext = currentUserId == null ? null : bookingRepository.findByUserIdOrderByStartTimeAsc(currentUserId)
                .stream()
                .filter(b -> b.getEndTime().isAfter(now))
                .min(Comparator.comparing(Booking::getStartTime))
                .orElse(null);

        return new Summary(rooms, freeNow, busyNow, onDay.size(), roomsUsed, myNext);
    }

    /** Цвет пользователя: одинаковый на всех страницах (класс .u0 … .u3). */
    public static int colorIndexOf(Long userId) {
        return (int) Math.floorMod(userId - 1, USER_COLORS);
    }

    private static List<Cell> cells(LocalDate date, List<Booking> roomBookings, LocalDateTime now) {
        List<Cell> cells = new ArrayList<>();
        for (LocalTime t = BookingRules.WORK_START; t.isBefore(BookingRules.WORK_END);
             t = t.plusMinutes(BookingRules.SLOT_MINUTES)) {
            LocalDateTime start = date.atTime(t);
            TimeInterval slot = new TimeInterval(start, start.plusMinutes(BookingRules.SLOT_MINUTES));
            boolean busy = roomBookings.stream().anyMatch(b -> b.interval().overlaps(slot));
            CellState state = busy ? CellState.BUSY : start.isBefore(now) ? CellState.PAST : CellState.FREE;
            cells.add(new Cell(t, state));
        }
        return cells;
    }

    private static List<Block> blocks(List<Booking> roomBookings, LocalDateTime dayStart, LocalDateTime dayEnd,
                                      Long currentUserId, LocalDateTime now) {
        List<Block> blocks = new ArrayList<>();
        for (Booking b : roomBookings) {
            // Обрезаем по границам рабочего дня, чтобы блок не вылез за шкалу
            LocalDateTime from = b.getStartTime().isBefore(dayStart) ? dayStart : b.getStartTime();
            LocalDateTime to = b.getEndTime().isAfter(dayEnd) ? dayEnd : b.getEndTime();
            double left = percentOfDay(dayStart, from);
            double width = percentOfDay(dayStart, to) - left;
            blocks.add(new Block(b, left, width, b.isOwnedBy(currentUserId), colorIndexOf(b.getUser().getId()),
                    !b.getEndTime().isAfter(now)));
        }
        return blocks;
    }

    private static Double nowPct(LocalDateTime dayStart, LocalDateTime dayEnd, LocalDateTime now) {
        return now.isBefore(dayStart) || !now.isBefore(dayEnd) ? null : percentOfDay(dayStart, now);
    }

    private static double pastPct(LocalDateTime dayStart, LocalDateTime dayEnd, LocalDateTime now) {
        if (!now.isAfter(dayStart)) return 0;
        if (!now.isBefore(dayEnd)) return 100;
        return percentOfDay(dayStart, now);
    }

    static double percentOfDay(LocalDateTime dayStart, LocalDateTime moment) {
        double minutes = Duration.between(dayStart, moment).getSeconds() / 60.0;
        return Math.round(minutes / DAY_MINUTES * 100_000) / 1000.0; // три знака после запятой
    }
}
