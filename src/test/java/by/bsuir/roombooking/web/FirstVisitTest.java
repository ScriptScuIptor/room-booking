package by.bsuir.roombooking.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Первый заход без cookie (как в режиме инкогнито): ссылки не должны содержать ;jsessionid,
 * а переход на другой день без выбранного пользователя должен открываться без ошибки.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FirstVisitTest {

    @Autowired
    private TestRestTemplate http;

    @Test
    @DisplayName("Без выбранного пользователя расписание открывается, в ссылках нет jsessionid")
    void scheduleWorksOnFirstVisit() {
        ResponseEntity<String> first = http.getForEntity("/", String.class);
        assertEquals(HttpStatus.OK, first.getStatusCode());
        assertFalse(first.getBody().contains("jsessionid"), "идентификатор сессии попал в ссылки");

        ResponseEntity<String> nextDay = http.getForEntity("/?date=" + LocalDate.now().plusDays(1), String.class);
        assertEquals(HttpStatus.OK, nextDay.getStatusCode());
    }
}
