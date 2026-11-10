package by.bsuir.roombooking.service;

/**
 * Базовое «бизнес-исключение» бронирования. Его сообщение предназначено для пользователя:
 * контроллеры показывают его как обычное уведомление, а не как страницу ошибки.
 */
public class BookingException extends RuntimeException {

    public BookingException(String message) {
        super(message);
    }
}
