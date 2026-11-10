package by.bsuir.roombooking.service;

import by.bsuir.roombooking.domain.Booking;
import by.bsuir.roombooking.domain.Room;
import by.bsuir.roombooking.domain.TimeInterval;
import by.bsuir.roombooking.repository.BookingRepository;
import by.bsuir.roombooking.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Строит сетку «комнаты × слоты по 30 минут» на выбранную дату. */
@Service
public class ScheduleService {

    public enum SlotState { FREE, MINE, TAKEN, PAST }

    /**
     * Одна клетка сетки. firstOfBooking — true в первой клетке брони (там пишем имя и тему),
     * span — сколько клеток занимает бронь начиная с этой (чтобы подпись не вылезала за бронь).
     */
    public record SlotCell(LocalTime time, SlotState state, Booking booking, boolean firstOfBooking, int span) {
    }

    public record RoomRow(Room room, List<SlotCell> cells) {
    }

    public record ScheduleGrid(LocalDate date, List<LocalTime> slots, List<RoomRow> rows) {
    }

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public ScheduleService(RoomRepository roomRepository, BookingRepository bookingRepository, Clock clock) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ScheduleGrid buildGrid(LocalDate date, Long currentUserId) {
        List<LocalTime> slots = new ArrayList<>();
        for (LocalTime t = BookingRules.WORK_START; t.isBefore(BookingRules.WORK_END);
             t = t.plusMinutes(BookingRules.SLOT_MINUTES)) {
            slots.add(t);
        }

        LocalDateTime dayStart = date.atTime(BookingRules.WORK_START);
        LocalDateTime dayEnd = date.atTime(BookingRules.WORK_END);
        List<Booking> dayBookings = bookingRepository.findAllOverlapping(dayStart, dayEnd);
        LocalDateTime now = LocalDateTime.now(clock);

        List<RoomRow> rows = new ArrayList<>();
        for (Room room : roomRepository.findAllByOrderByIdAsc()) {
            List<SlotCell> cells = new ArrayList<>();
            Booking previous = null;
            for (LocalTime time : slots) {
                LocalDateTime slotStart = date.atTime(time);
                TimeInterval slot = new TimeInterval(slotStart, slotStart.plusMinutes(BookingRules.SLOT_MINUTES));
                Booking booking = findBooking(dayBookings, room, slot);

                SlotState state;
                if (booking != null) {
                    state = booking.isOwnedBy(currentUserId) ? SlotState.MINE : SlotState.TAKEN;
                } else if (slotStart.isBefore(now)) {
                    state = SlotState.PAST;
                } else {
                    state = SlotState.FREE;
                }
                boolean first = booking != null && booking != previous;
                int span = 0;
                if (first) {
                    LocalDateTime end = booking.getEndTime().isBefore(dayEnd) ? booking.getEndTime() : dayEnd;
                    long minutes = java.time.Duration.between(slotStart, end).toMinutes();
                    span = (int) Math.max(1, (minutes + BookingRules.SLOT_MINUTES - 1) / BookingRules.SLOT_MINUTES);
                }
                cells.add(new SlotCell(time, state, booking, first, span));
                previous = booking;
            }
            rows.add(new RoomRow(room, cells));
        }
        return new ScheduleGrid(date, slots, rows);
    }

    private static Booking findBooking(List<Booking> bookings, Room room, TimeInterval slot) {
        for (Booking b : bookings) {
            if (b.getRoom().getId().equals(room.getId()) && b.interval().overlaps(slot)) {
                return b;
            }
        }
        return null;
    }
}
