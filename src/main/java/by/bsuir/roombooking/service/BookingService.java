package by.bsuir.roombooking.service;

import by.bsuir.roombooking.domain.AppUser;
import by.bsuir.roombooking.domain.Booking;
import by.bsuir.roombooking.domain.Room;
import by.bsuir.roombooking.domain.TimeInterval;
import by.bsuir.roombooking.repository.AppUserRepository;
import by.bsuir.roombooking.repository.BookingRepository;
import by.bsuir.roombooking.repository.RoomRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class BookingService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final RoomRepository roomRepository;
    private final AppUserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final BookingRules rules;
    private final long artificialDelayMs;

    public BookingService(RoomRepository roomRepository,
                          AppUserRepository userRepository,
                          BookingRepository bookingRepository,
                          BookingRules rules,
                          @Value("${app.booking.artificial-delay-ms:0}") long artificialDelayMs) {
        this.roomRepository = roomRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.rules = rules;
        this.artificialDelayMs = artificialDelayMs;
    }

    /** Обычное (защищённое) бронирование. */
    @Transactional
    public Booking book(Long userId, Long roomId, TimeInterval interval, String topic) {
        return book(userId, roomId, interval, topic, true);
    }

    /**
     * Создаёт бронь. Весь метод выполняется в ОДНОЙ транзакции.
     *
     * @param useLock true — защищённый режим (SELECT ... FOR UPDATE на строке комнаты);
     *                false — небезопасный режим, только для «Демо гонки».
     */
    @Transactional
    public Booking book(Long userId, Long roomId, TimeInterval interval, String topic, boolean useLock) {
        // 1. Проверки, не зависящие от других броней (прошлое, рабочие часы, длительность)
        rules.validate(interval);

        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidBookingException("Пользователь не найден."));

        // 2. КЛЮЧЕВОЙ МОМЕНТ. Берём строку комнаты с блокировкой (SELECT ... FOR UPDATE).
        //    Если другая транзакция уже держит эту строку, мы ЖДЁМ здесь, пока она не сделает commit.
        //    После её commit мы продолжаем и на шаге 3 уже видим её бронь — двойной брони не будет.
        //    Почему блокируем именно комнату: новой брони в базе ещё нет, блокировать «будущую строку»
        //    нельзя, а строка комнаты — общий для всех её броней объект. Разные комнаты не мешают друг другу.
        //
        //    Без блокировки (useLock = false) все параллельные транзакции проходят этот шаг сразу,
        //    на шаге 3 одновременно видят «свободно» и все сохраняют свою бронь — это и есть гонка.
        Room room = (useLock ? roomRepository.findByIdForUpdate(roomId) : roomRepository.findById(roomId))
                .orElseThrow(() -> new InvalidBookingException("Комната не найдена."));

        // 3. Проверка пересечения интервалов с уже существующими бронями этой комнаты
        List<Booking> overlapping = bookingRepository.findOverlapping(roomId, interval.start(), interval.end());
        if (!overlapping.isEmpty()) {
            Booking other = overlapping.get(0);
            throw new BookingConflictException(String.format(
                    "Комната «%s» уже занята с %s до %s (бронь: %s).",
                    room.getName(),
                    other.getStartTime().format(TIME),
                    other.getEndTime().format(TIME),
                    other.getUser().getName()));
        }

        // 4. Искусственная пауза между «проверил» и «сохранил» — только для наглядной демонстрации.
        //    Она расширяет окно гонки. С блокировкой она безопасна: остальные транзакции ждут на шаге 2.
        pauseForDemo();

        // 5. Сохраняем. Блокировка строки комнаты снимется при commit, когда метод завершится.
        return bookingRepository.save(new Booking(room, user, interval, topic.trim()));
    }

    /** Отмена брони. Отменить можно только свою бронь. */
    @Transactional
    public void cancel(Long bookingId, Long userId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new InvalidBookingException("Бронь не найдена (возможно, уже отменена)."));
        if (!booking.isOwnedBy(userId)) {
            throw new InvalidBookingException("Можно отменять только свои брони.");
        }
        bookingRepository.delete(booking);
    }

    @Transactional(readOnly = true)
    public List<Booking> bookingsOf(Long userId) {
        return bookingRepository.findByUserIdOrderByStartTimeAsc(userId);
    }

    @Transactional(readOnly = true)
    public List<Booking> overlapping(Long roomId, TimeInterval interval) {
        return bookingRepository.findOverlapping(roomId, interval.start(), interval.end());
    }

    /** Для «Демо гонки»: удалить все брони, пересекающие слот. */
    @Transactional
    public int clearSlot(Long roomId, TimeInterval interval) {
        return bookingRepository.deleteOverlapping(roomId, interval.start(), interval.end());
    }

    private void pauseForDemo() {
        if (artificialDelayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(artificialDelayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
