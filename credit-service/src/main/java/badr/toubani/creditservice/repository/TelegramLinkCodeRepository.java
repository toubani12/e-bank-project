package badr.toubani.creditservice.repository;

import badr.toubani.creditservice.entities.TelegramLinkCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TelegramLinkCodeRepository extends JpaRepository<TelegramLinkCode, String> {
    @Modifying
    @Query("delete from TelegramLinkCode c where c.clientId = :clientId")
    void deleteByClientId(String clientId);

    /** Suppression atomique : un code ne sert qu'une fois. */
    @Modifying
    @Query("delete from TelegramLinkCode c where c.code = :code")
    int consume(String code);
}
