package by.bsuir.roombooking.web;

import by.bsuir.roombooking.domain.Booking;
import by.bsuir.roombooking.service.BookingException;
import by.bsuir.roombooking.service.BookingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** Страница «Мои брони» и отмена брони. */
@Controller
public class MyBookingsController {

    private final BookingService bookingService;
    private final Clock clock;

    public MyBookingsController(BookingService bookingService, Clock clock) {
        this.bookingService = bookingService;
        this.clock = clock;
    }

    @GetMapping("/my")
    public String myBookings(HttpSession session, Model model) {
        Long userId = CurrentUser.id(session);
        List<Booking> all = userId == null ? List.of() : bookingService.bookingsOf(userId);
        LocalDateTime now = LocalDateTime.now(clock);
        model.addAttribute("upcoming", all.stream().filter(b -> b.getEndTime().isAfter(now)).toList());
        model.addAttribute("past", all.stream().filter(b -> !b.getEndTime().isAfter(now)).toList().reversed());
        return "my-bookings";
    }

    @PostMapping("/bookings/{id}/cancel")
    public String cancel(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        Long userId = CurrentUser.id(session);
        if (userId == null) {
            redirect.addFlashAttribute("error", "Сначала выберите пользователя.");
            return "redirect:/my";
        }
        try {
            bookingService.cancel(id, userId);
            redirect.addFlashAttribute("success", "Бронь отменена.");
        } catch (BookingException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/my";
    }
}
