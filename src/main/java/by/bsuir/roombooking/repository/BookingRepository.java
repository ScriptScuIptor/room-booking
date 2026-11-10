package by.bsuir.roombooking.repository;

import by.bsuir.roombooking.domain.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /**
     * Брони комнаты, пересекающиеся с интервалом [start, end).
     * Условие то же, что в TimeInterval.overlaps: b.start &lt; end И start &lt; b.end.
     */
    @Query("""
            select b from Booking b
            where b.room.id = :roomId
              and b.startTime < :end
              and b.endTime > :start
            order by b.startTime
            """)
    List<Booking> findOverlapping(@Param("roomId") Long roomId,
                                  @Param("start") LocalDateTime start,
                                  @Param("end") LocalDateTime end);

    /** Все брони, попадающие в интервал (для отрисовки сетки на день). */
    @Query("""
            select b from Booking b
            where b.startTime < :end and b.endTime > :start
            order by b.room.id, b.startTime
            """)
    List<Booking> findAllOverlapping(@Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end);

    List<Booking> findByUserIdOrderByStartTimeAsc(Long userId);

    @Modifying
    @Query("""
            delete from Booking b
            where b.room.id = :roomId and b.startTime < :end and b.endTime > :start
            """)
    int deleteOverlapping(@Param("roomId") Long roomId,
                          @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end);
}
