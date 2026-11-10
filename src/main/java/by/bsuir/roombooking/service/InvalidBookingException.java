package by.bsuir.roombooking.service;

/** Некорректные данные брони: прошлое время, выход за рабочие часы, чужая бронь и т.п. */
public class InvalidBookingException extends BookingException {

    public InvalidBookingException(String message) {
        super(message);
    }
}
