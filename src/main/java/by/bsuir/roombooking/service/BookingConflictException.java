package by.bsuir.roombooking.service;

/** Слот уже занят: новая бронь пересекается с существующей. */
public class BookingConflictException extends BookingException {

    public BookingConflictException(String message) {
        super(message);
    }
}
