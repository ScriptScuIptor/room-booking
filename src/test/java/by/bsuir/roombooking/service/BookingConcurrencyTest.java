package by.bsuir.roombooking.service;

import by.bsuir.roombooking.domain.AppUser;
import by.bsuir.roombooking.domain.Room;
import by.bsuir.roombooking.domain.TimeInterval;
import by.bsuir.roombooking.repository.AppUserRepository;
import by.bsuir.roombooking.repository.BookingRepository;
import by.bsuir.roombooking.repository.RoomRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Несколько потоков одновременно бронируют один и тот же слот.
 * Каждый вызов bookingService.book(...) — отдельная транзакция в своём потоке, как при реальных HTTP-запросах.
 */
@SpringBootTest
class BookingConcurrencyTest {

    private static final int THREADS = 10;

    @Autowired
    private BookingService bookingService;
    @Autowired
    private RoomRepository roomRepository;
    @Autowired
    private AppUserRepository userRepository;
    @Autowired
    private BookingRepository bookingRepository;

    @AfterEach
    void cleanUp() {
        bookingRepository.deleteAll();
    }

    @Test
    @DisplayName("С пессимистической блокировкой успешна ровно одна бронь из 10")
    void onlyOneBookingSucceedsWithLock() throws Exception {
        Outcome outcome = race(true);

        assertEquals(1, outcome.successes, "успешных броней");
        assertEquals(THREADS - 1, outcome.conflicts, "отказов из-за пересечения");
        assertEquals(0, outcome.otherErrors, "неожиданных ошибок");
        assertEquals(1, outcome.bookingsInDb, "броней в БД на этот слот");
    }

    @Test
    @DisplayName("Без блокировки возникают двойные брони (демонстрация проблемы)")
    void doubleBookingsWithoutLock() throws Exception {
        Outcome outcome = race(false);

        assertTrue(outcome.bookingsInDb > 1,
                "без блокировки ожидаются двойные брони, а в БД " + outcome.bookingsInDb);
    }

    private record Outcome(int successes, int conflicts, int otherErrors, int bookingsInDb) {
    }

    private Outcome race(boolean useLock) throws Exception {
        Room room = roomRepository.findAllByOrderByIdAsc().get(0);
        List<AppUser> users = userRepository.findAllByOrderByIdAsc();
        TimeInterval slot = BookingRules.intervalOf(LocalDate.now().plusDays(1).atTime(10, 0), 60);

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();

        for (int i = 0; i < THREADS; i++) {
            AppUser user = users.get(i % users.size());
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(); // все потоки стартуют одновременно
                try {
                    bookingService.book(user.getId(), room.getId(), slot, "Тест гонки", useLock);
                    return "OK";
                } catch (BookingConflictException e) {
                    return "CONFLICT";
                } catch (Exception e) {
                    return "ERROR: " + e;
                }
            }));
        }

        ready.await();
        start.countDown();

        int ok = 0, conflicts = 0, errors = 0;
        for (Future<String> f : futures) {
            String r = f.get(30, TimeUnit.SECONDS);
            if (r.equals("OK")) ok++;
            else if (r.equals("CONFLICT")) conflicts++;
            else {
                errors++;
                System.err.println(r);
            }
        }
        pool.shutdown();

        int inDb = bookingRepository.findOverlapping(room.getId(), slot.start(), slot.end()).size();
        return new Outcome(ok, conflicts, errors, inDb);
    }
}
