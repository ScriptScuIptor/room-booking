package by.bsuir.roombooking.web;

import by.bsuir.roombooking.repository.RoomRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.Clock;
import java.time.LocalDate;

/** Страница «Демо гонки». Сами запросы отправляет race.js в RaceApiController. */
@Controller
public class RaceDemoController {

    private final RoomRepository roomRepository;
    private final Clock clock;

    public RaceDemoController(RoomRepository roomRepository, Clock clock) {
        this.roomRepository = roomRepository;
        this.clock = clock;
    }

    @GetMapping("/race")
    public String racePage(Model model) {
        model.addAttribute("rooms", roomRepository.findAllByOrderByIdAsc());
        model.addAttribute("defaultDate", LocalDate.now(clock).plusDays(1)); // завтра — точно не в прошлом
        return "race-demo";
    }
}
