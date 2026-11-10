package by.bsuir.roombooking.web;

import by.bsuir.roombooking.domain.Booking;
import by.bsuir.roombooking.domain.TimeInterval;
import by.bsuir.roombooking.service.BookingException;
import by.bsuir.roombooking.service.BookingRules;
import by.bsuir.roombooking.service.BookingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * JSON-API для «Демо гонки». Каждый из 10 параллельных запросов браузера — отдельный HTTP-запрос,
 * который обрабатывается в своём потоке Tomcat и в своей транзакции.
 */
@RestController
@RequestMapping("/api/race")
public class RaceApiController {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    public record RaceBookingRequest(@NotNull Long roomId,
                                     @NotNull LocalDateTime start,
                                     @Min(30) @Max(180) int durationMinutes,
                                     @NotNull Long userId,
                                     boolean useLock) {
    }

    /** Ответ на одну попытку: ok, текст, сколько миллисекунд запрос провёл на сервере. */
    public record RaceResult(boolean ok, String message, long elapsedMs) {
    }

    public record SlotBooking(Long id, String user, String from, String to) {
    }

    private final BookingService bookingService;

    public RaceApiController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/book")
    public ResponseEntity<RaceResult> book(@Valid @RequestBody RaceBookingRequest request) {
        long started = System.nanoTime();
        TimeInterval interval = BookingRules.intervalOf(request.start(), request.durationMinutes());
        try {
            Booking b = bookingService.book(request.userId(), request.roomId(), interval,
                    "Демо гонки", request.useLock());
            return ResponseEntity.ok(new RaceResult(true,
                    "Забронировано для " + b.getUser().getName() + " (id брони " + b.getId() + ")", ms(started)));
        } catch (BookingException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new RaceResult(false, e.getMessage(), ms(started)));
        } catch (RuntimeException e) {
            // Например, таймаут ожидания блокировки — показываем как отказ с текстом, а не как страницу ошибки
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new RaceResult(false, "Ошибка сервера: " + e.getClass().getSimpleName(), ms(started)));
        }
    }

    /** Какие брони сейчас лежат в БД на этот слот (больше одной = двойная бронь). */
    @GetMapping("/slot")
    public List<SlotBooking> slot(@RequestParam Long roomId,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
                                  @RequestParam int durationMinutes) {
        return bookingService.overlapping(roomId, BookingRules.intervalOf(start, durationMinutes)).stream()
                .map(b -> new SlotBooking(b.getId(), b.getUser().getName(),
                        b.getStartTime().format(TIME), b.getEndTime().format(TIME)))
                .toList();
    }

    /** Очистить слот перед новым запуском демо. */
    @PostMapping("/clear")
    public int clear(@RequestParam Long roomId,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
                     @RequestParam int durationMinutes) {
        return bookingService.clearSlot(roomId, BookingRules.intervalOf(start, durationMinutes));
    }

    private static long ms(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000;
    }
}
