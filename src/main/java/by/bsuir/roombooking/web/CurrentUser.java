package by.bsuir.roombooking.web;

import jakarta.servlet.http.HttpSession;

/** Текущий пользователь хранится в HTTP-сессии как id. */
public final class CurrentUser {

    public static final String SESSION_KEY = "currentUserId";

    private CurrentUser() {
    }

    public static Long id(HttpSession session) {
        return (Long) session.getAttribute(SESSION_KEY);
    }

    public static void set(HttpSession session, Long userId) {
        session.setAttribute(SESSION_KEY, userId);
    }
}
