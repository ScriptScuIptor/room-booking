package by.bsuir.roombooking.service;

import by.bsuir.roombooking.domain.AppUser;
import by.bsuir.roombooking.domain.Booking;
import by.bsuir.roombooking.domain.Room;
import by.bsuir.roombooking.domain.TimeInterval;
import by.bsuir.roombooking.repository.AppUserRepository;
import by.bsuir.roombooking.repository.BookingRepository;
import by.bsuir.roombooking.repository.RoomRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Тестовые брони на сегодня и завтра, чтобы сетка на демонстрации не была пустой.
 * Создаются при запуске, если на сегодня и завтра ещё нет ни одной брони.
 * Вставляются напрямую через репозиторий, минуя BookingRules: утренние брони «сегодня»
 * могут быть уже в прошлом, и это нормально — так сетка выглядит реалистично.
 * <p>
 * Слот «Альфа, завтра 9:00–11:30» намеренно оставлен свободным: он используется
 * в сценарии демонстрации и по умолчанию на странице «Демо гонки».
 * Отключается свойством app.demo-data.enabled=false (так сделано в тестах).
 */
@Component
@Order(2) // после DataInitializer, который создаёт комнаты и пользователей
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true", matchIfMissing = true)
public class DemoBookingsInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoBookingsInitializer.class);

    private record Demo(int dayOffset, String room, String user, String from, String to, String topic) {
    }

    private static final List<Demo> DEMO = List.of(
            // сегодня
            new Demo(0, "Альфа", "Борис", "09:00", "10:00", "Утренний стендап"),
            new Demo(0, "Альфа", "Анна", "14:00", "15:30", "Ревью макетов"),
            new Demo(0, "Бета", "Вика", "10:00", "12:00", "Собеседование"),
            new Demo(0, "Бета", "Дима", "16:00", "17:00", "Созвон с заказчиком"),
            new Demo(0, "Гамма", "Анна", "11:00", "13:00", "Планирование спринта"),
            new Demo(0, "Гамма", "Вика", "17:30", "18:00", "Короткая синхронизация"),
            new Demo(0, "Дельта", "Борис", "15:00", "18:00", "Общее собрание отдела"),
            // завтра
            new Demo(1, "Альфа", "Вика", "13:00", "14:00", "Обсуждение отчёта"),
            new Demo(1, "Альфа", "Дима", "16:30", "17:30", "Встреча один на один"),
            new Demo(1, "Бета", "Анна", "09:00", "10:30", "Подготовка к защите"),
            new Demo(1, "Бета", "Борис", "11:00", "12:00", "Код-ревью"),
            new Demo(1, "Гамма", "Дима", "10:00", "11:30", "Демо для заказчика"),
            new Demo(1, "Гамма", "Анна", "15:00", "16:00", "Ретроспектива"),
            new Demo(1, "Дельта", "Вика", "12:00", "14:00", "Воркшоп по SQL"),
            new Demo(1, "Дельта", "Борис", "17:00", "19:00", "Хакатон: старт")
    );

    private final RoomRepository roomRepository;
    private final AppUserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public DemoBookingsInitializer(RoomRepository roomRepository, AppUserRepository userRepository,
                                   BookingRepository bookingRepository, Clock clock) {
        this.roomRepository = roomRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        LocalDate today = LocalDate.now(clock);
        boolean hasBookings = !bookingRepository.findAllOverlapping(
                today.atTime(BookingRules.WORK_START), today.plusDays(1).atTime(BookingRules.WORK_END)).isEmpty();
        if (hasBookings) {
            return;
        }

        Map<String, Room> rooms = roomRepository.findAll().stream()
                .collect(Collectors.toMap(Room::getName, Function.identity()));
        Map<String, AppUser> users = userRepository.findAll().stream()
                .collect(Collectors.toMap(AppUser::getName, Function.identity()));

        for (Demo d : DEMO) {
            LocalDate day = today.plusDays(d.dayOffset());
            bookingRepository.save(new Booking(rooms.get(d.room()), users.get(d.user()),
                    new TimeInterval(
                            day.atTime(LocalTime.parse(d.from())), day.atTime(LocalTime.parse(d.to()))),
                    d.topic()));
        }
        log.info("Добавлены тестовые брони на {} и {}: {} шт.", today, today.plusDays(1), DEMO.size());
    }
}
