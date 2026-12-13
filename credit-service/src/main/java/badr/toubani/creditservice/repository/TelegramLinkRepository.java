package badr.toubani.creditservice.repository;

import badr.toubani.creditservice.entities.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, Long> {
    Optional<TelegramLink> findByClientId(String clientId);

    @Modifying
    @Query("delete from TelegramLink l where l.clientId = :clientId")
    void deleteByClientId(String clientId);
}
