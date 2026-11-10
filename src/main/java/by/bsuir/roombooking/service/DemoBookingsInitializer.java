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
 * Тестовые брони на сегодня, завтра и послезавтра, чтобы сетка на демонстрации не была пустой.
 * Каждый день заполняется отдельно и только если на него ещё нет ни одной брони —
 * так в день показа достаточно перезапустить приложение.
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
            new Demo(0, "Гамма", "Вика", "17:30", "18:00", "Синхронизация"),
            new Demo(0, "Дельта", "Борис", "15:00", "18:00", "Общее собрание отдела"),
            new Demo(0, "Дельта", "Дима", "08:30", "09:30", "Разбор инцидента"),
            // завтра
            new Demo(1, "Альфа", "Вика", "13:00", "14:00", "Обсуждение отчёта"),
            new Demo(1, "Альфа", "Дима", "16:30", "17:30", "Встреча один на один"),
            new Demo(1, "Бета", "Анна", "09:00", "10:30", "Подготовка к защите"),
            new Demo(1, "Бета", "Борис", "11:00", "12:00", "Код-ревью"),
            new Demo(1, "Бета", "Вика", "14:30", "16:00", "Интервью с пользователями"),
            new Demo(1, "Гамма", "Дима", "10:00", "11:30", "Демо для заказчика"),
            new Demo(1, "Гамма", "Анна", "15:00", "16:00", "Ретроспектива"),
            new Demo(1, "Дельта", "Вика", "12:00", "14:00", "Воркшоп по SQL"),
            new Demo(1, "Дельта", "Борис", "17:00", "19:00", "Хакатон: старт"),
            // послезавтра
            new Demo(2, "Альфа", "Анна", "09:30", "10:30", "Планёрка"),
            new Demo(2, "Альфа", "Борис", "12:00", "13:30", "Обед с партнёрами"),
            new Demo(2, "Бета", "Дима", "08:00", "09:00", "Ранний созвон с Минском"),
            new Demo(2, "Бета", "Вика", "13:00", "15:00", "Тренинг для новичков"),
            new Demo(2, "Гамма", "Борис", "10:00", "12:00", "Архитектурный совет"),
            new Demo(2, "Гамма", "Дима", "16:00", "17:30", "Разбор метрик"),
            new Demo(2, "Дельта", "Анна", "14:00", "17:00", "Лекция по транзакциям"),
            new Demo(2, "Дельта", "Вика", "18:00", "19:30", "Клуб чтения")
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
        Map<String, Room> rooms = roomRepository.findAll().stream()
                .collect(Collectors.toMap(Room::getName, Function.identity()));
        Map<String, AppUser> users = userRepository.findAll().stream()
                .collect(Collectors.toMap(AppUser::getName, Function.identity()));

        for (int offset = 0; offset <= 2; offset++) {
            LocalDate day = today.plusDays(offset);
            boolean dayHasBookings = !bookingRepository.findAllOverlapping(
                    day.atTime(BookingRules.WORK_START), day.atTime(BookingRules.WORK_END)).isEmpty();
            if (dayHasBookings) {
                continue;
            }
            int finalOffset = offset;
            List<Demo> forDay = DEMO.stream().filter(d -> d.dayOffset() == finalOffset).toList();
            for (Demo d : forDay) {
                bookingRepository.save(new Booking(rooms.get(d.room()), users.get(d.user()),
                        new TimeInterval(day.atTime(LocalTime.parse(d.from())), day.atTime(LocalTime.parse(d.to()))),
                        d.topic()));
            }
            log.info("Добавлены тестовые брони на {}: {} шт.", day, forDay.size());
        }
    }
}
