package by.bsuir.roombooking.web;

import by.bsuir.roombooking.repository.AppUserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Выбор «кто я» в шапке страницы. Без паролей — для учебного примера. */
@Controller
public class UserController {

    private final AppUserRepository userRepository;

    public UserController(AppUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @PostMapping("/user")
    public String selectUser(@RequestParam Long userId,
                             @RequestParam(defaultValue = "/") String redirect,
                             HttpSession session) {
        if (userRepository.existsById(userId)) {
            CurrentUser.set(session, userId);
        }
        // Возвращаемся только на свои же страницы (защита от open redirect)
        boolean safe = redirect.startsWith("/") && !redirect.startsWith("//");
        return "redirect:" + (safe ? redirect : "/");
    }
}
