package by.bsuir.roombooking.service;

import by.bsuir.roombooking.domain.AppUser;
import by.bsuir.roombooking.domain.Room;
import by.bsuir.roombooking.repository.AppUserRepository;
import by.bsuir.roombooking.repository.RoomRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Заполняет справочники при первом запуске (если таблицы пустые). */
@Component
@Order(1)
public class DataInitializer implements ApplicationRunner {

    private final RoomRepository roomRepository;
    private final AppUserRepository userRepository;

    public DataInitializer(RoomRepository roomRepository, AppUserRepository userRepository) {
        this.roomRepository = roomRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() == 0) {
            userRepository.saveAll(List.of(
                    new AppUser("Анна"), new AppUser("Борис"), new AppUser("Вика"), new AppUser("Дима")));
        }
        if (roomRepository.count() == 0) {
            roomRepository.saveAll(List.of(
                    new Room("Альфа", 4), new Room("Бета", 6), new Room("Гамма", 10), new Room("Дельта", 20)));
        }
    }
}
