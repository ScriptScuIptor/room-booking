package by.bsuir.roombooking.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;

/** Данные формы бронирования из модального окна на главной странице. */
public class BookingForm {

    @NotNull(message = "Не выбрана комната.")
    private Long roomId;

    @NotNull(message = "Не указана дата.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate date;

    @NotNull(message = "Не указано время начала.")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @Min(value = 30, message = "Минимальная длительность — 30 минут.")
    @Max(value = 180, message = "Максимальная длительность — 3 часа.")
    private int durationMinutes = 60;

    @NotBlank(message = "Укажите тему встречи.")
    @Size(max = 200, message = "Тема встречи — не длиннее 200 символов.")
    private String topic;

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }
}
