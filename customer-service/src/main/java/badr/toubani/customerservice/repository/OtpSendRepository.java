package badr.toubani.customerservice.repository;

import badr.toubani.customerservice.entities.OtpSend;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface OtpSendRepository extends JpaRepository<OtpSend, Long> {

    List<OtpSend> findByPhoneAndSentAtAfterOrderBySentAtDesc(String phone, Instant after);

    @Modifying
    @Query("delete from OtpSend o where o.sentAt < :limit")
    void deleteOlderThan(Instant limit);
}
