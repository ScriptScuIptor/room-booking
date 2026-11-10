package by.bsuir.roombooking.repository;

import by.bsuir.roombooking.domain.Room;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {

    List<Room> findAllByOrderByIdAsc();

    /**
     * Загружает комнату и ставит на её строку ПЕССИМИСТИЧЕСКУЮ блокировку на запись.
     * <p>
     * Hibernate превращает {@code PESSIMISTIC_WRITE} в SQL вида
     * <pre>select ... from room r where r.id = ? for update</pre>
     * Пока текущая транзакция не завершится (commit/rollback), любая другая транзакция,
     * выполняющая этот же запрос для той же комнаты, будет ЖДАТЬ на этой строке.
     * Так все попытки забронировать одну комнату выстраиваются в очередь и проверяют
     * пересечения по очереди, видя уже сохранённые брони предыдущих.
     * <p>
     * Брони других комнат при этом не блокируются — они идут параллельно.
     * Работает только внутри транзакции (@Transactional в сервисе).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);
}
