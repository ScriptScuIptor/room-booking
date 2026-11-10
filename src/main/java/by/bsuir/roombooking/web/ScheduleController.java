package by.bsuir.roombooking.web;

import by.bsuir.roombooking.domain.Booking;
import by.bsuir.roombooking.domain.TimeInterval;
import by.bsuir.roombooking.service.BookingException;
import by.bsuir.roombooking.service.BookingRules;
import by.bsuir.roombooking.service.BookingService;
import by.bsuir.roombooking.service.ScheduleService;
import by.bsuir.roombooking.web.dto.BookingForm;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Главная страница: сетка на дату и создание брони. */
@Controller
public class ScheduleController {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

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
        LocalDate day = date != null ? date : LocalDate.now(clock);
        model.addAttribute("grid", scheduleService.buildGrid(day, CurrentUser.id(session)));
        model.addAttribute("date", day);
        model.addAttribute("prevDate", day.minusDays(1));
        model.addAttribute("nextDate", day.plusDays(1));
        model.addAttribute("today", LocalDate.now(clock));
        return "index";
    }

    @PostMapping("/bookings")
    public String book(@Valid @ModelAttribute BookingForm form, BindingResult binding,
                       HttpSession session, RedirectAttributes redirect) {
        String back = "redirect:/" + (form.getDate() != null ? "?date=" + form.getDate() : "");

        Long userId = CurrentUser.id(session);
        if (userId == null) {
            redirect.addFlashAttribute("error", "Сначала выберите себя в списке пользователей вверху страницы.");
            return back;
        }
        if (binding.hasErrors()) {
            redirect.addFlashAttribute("error", binding.getAllErrors().get(0).getDefaultMessage());
            return back;
        }

        TimeInterval interval = BookingRules.intervalOf(form.getDate().atTime(form.getStartTime()),
                form.getDurationMinutes());
        try {
            Booking booking = bookingService.book(userId, form.getRoomId(), interval, form.getTopic());
            redirect.addFlashAttribute("success", String.format("Готово: «%s», %s %s–%s, тема «%s».",
                    booking.getRoom().getName(), booking.getStartTime().format(DATE),
                    booking.getStartTime().format(TIME), booking.getEndTime().format(TIME), booking.getTopic()));
        } catch (BookingException e) {
            // Конфликт или нарушение правил — показываем понятное сообщение над сеткой
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return back;
    }
}
