package by.bsuir.roombooking.web;

import by.bsuir.roombooking.domain.Booking;
import by.bsuir.roombooking.domain.TimeInterval;
import by.bsuir.roombooking.service.BookingConflictException;
import by.bsuir.roombooking.service.BookingException;
import by.bsuir.roombooking.service.BookingRules;
import by.bsuir.roombooking.service.BookingService;
import by.bsuir.roombooking.service.ScheduleService;
import by.bsuir.roombooking.web.dto.BookingForm;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Главная страница: временная шкала на дату и создание брони. */
@Controller
public class ScheduleController {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"));

    private final ScheduleService scheduleService;
    private final BookingService bookingService;
    private final Clock clock;

    public ScheduleController(ScheduleService scheduleService, BookingService bookingService, Clock clock) {
        this.scheduleService = scheduleService;
        this.bookingService = bookingService;
        this.clock = clock;
    }

    @GetMapping("/")
    public String schedule(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                           HttpSession session, Model model) {
        LocalDate today = LocalDate.now(clock);
        LocalDate day = date != null ? date : scheduleService.defaultDate();
        Long userId = CurrentUser.id(session);

        model.addAttribute("timeline", scheduleService.buildTimeline(day, userId));
        model.addAttribute("summary", scheduleService.summary(day, userId));
        model.addAttribute("date", day);
        model.addAttribute("prevDate", day.minusDays(1));
        model.addAttribute("nextDate", day.plusDays(1));
        model.addAttribute("today", today);
        // Дату не выбирали, а открыли завтра — значит, рабочий день уже закончился: покажем подсказку
        model.addAttribute("shiftedToTomorrow", date == null && !day.equals(today));
        return "index";
    }

    /** Результат попытки бронирования — общий для HTML-формы и JSON-варианта. */
    public record BookingResult(boolean ok, String message, Long bookingId) {
    }

    /** Модальное окно отправляет форму сюда через fetch и показывает ответ всплывающим уведомлением. */
    @PostMapping("/api/bookings")
    @ResponseBody
    public ResponseEntity<BookingResult> bookJson(@Valid @ModelAttribute BookingForm form, BindingResult binding,
                                                  HttpSession session) {
        Long userId = CurrentUser.id(session);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new BookingResult(false,
                    "Сначала выберите себя вверху страницы.", null));
        }
        if (binding.hasErrors()) {
            return ResponseEntity.badRequest().body(new BookingResult(false,
                    binding.getAllErrors().get(0).getDefaultMessage(), null));
        }
        try {
            Booking b = bookingService.book(userId, form.getRoomId(), intervalOf(form), form.getTopic());
            return ResponseEntity.ok(new BookingResult(true, successText(b), b.getId()));
        } catch (BookingConflictException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new BookingResult(false, e.getMessage(), null));
        } catch (BookingException e) {
            return ResponseEntity.badRequest().body(new BookingResult(false, e.getMessage(), null));
        }
    }

    /** Запасной вариант без JavaScript: обычная отправка формы с редиректом и flash-сообщением. */
    @PostMapping("/bookings")
    public String book(@Valid @ModelAttribute BookingForm form, BindingResult binding,
                       HttpSession session, RedirectAttributes redirect) {
        String back = "redirect:/" + (form.getDate() != null ? "?date=" + form.getDate() : "");

        Long userId = CurrentUser.id(session);
        if (userId == null) {
            redirect.addFlashAttribute("error", "Сначала выберите себя вверху страницы.");
            return back;
        }
        if (binding.hasErrors()) {
            redirect.addFlashAttribute("error", binding.getAllErrors().get(0).getDefaultMessage());
            return back;
        }
        try {
            Booking booking = bookingService.book(userId, form.getRoomId(), intervalOf(form), form.getTopic());
            redirect.addFlashAttribute("success", successText(booking));
        } catch (BookingException e) {
            // Конфликт или нарушение правил — показываем понятное сообщение, а не страницу ошибки
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return back;
    }

    private static TimeInterval intervalOf(BookingForm form) {
        return BookingRules.intervalOf(form.getDate().atTime(form.getStartTime()), form.getDurationMinutes());
    }

    private static String successText(Booking b) {
        return String.format("Забронировано: «%s», %s, %s–%s", b.getRoom().getName(),
                b.getStartTime().format(DAY), b.getStartTime().format(TIME), b.getEndTime().format(TIME));
    }
}
