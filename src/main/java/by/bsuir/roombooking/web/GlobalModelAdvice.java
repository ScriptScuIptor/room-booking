package by.bsuir.roombooking.web;

import by.bsuir.roombooking.domain.AppUser;
import by.bsuir.roombooking.repository.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

/** Добавляет во все HTML-страницы данные для шапки: список пользователей и текущего пользователя. */
@ControllerAdvice(assignableTypes = {ScheduleController.class, MyBookingsController.class, RaceDemoController.class})
public class GlobalModelAdvice {

    private final AppUserRepository userRepository;

    public GlobalModelAdvice(AppUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @ModelAttribute("users")
    public List<AppUser> users() {
        return userRepository.findAllByOrderByIdAsc();
    }

    @ModelAttribute("currentUser")
    public AppUser currentUser(HttpSession session) {
        Long id = CurrentUser.id(session);
        return id == null ? null : userRepository.findById(id).orElse(null);
    }

    /** Адрес текущей страницы — чтобы после смены пользователя вернуться туда же. */
    @ModelAttribute("currentUri")
    public String currentUri(HttpServletRequest request) {
        String query = request.getQueryString();
        return request.getRequestURI() + (query == null ? "" : "?" + query);
    }
}
