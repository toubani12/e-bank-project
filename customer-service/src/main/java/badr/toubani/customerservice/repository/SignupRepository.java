package badr.toubani.customerservice.repository;

import badr.toubani.customerservice.entities.Signup;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SignupRepository extends JpaRepository<Signup, String> {

    long countByCreatedAtAfter(Instant after);

    /** Mise a jour atomique : un jeton ne sert qu'une fois. */
    @Modifying(clearAutomatically = true)
    @Query("""
            update Signup s set s.status = 'OPENED', s.telegramUserId = :telegramUserId, s.expiresAt = :newExpiry
            where s.tokenHash = :tokenHash and s.status = 'STARTED' and s.expiresAt > :now""")
    int open(String tokenHash, long telegramUserId, Instant now, Instant newExpiry);

    /** Verrou : des essais simultanes sont comptes un par un. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Signup s where s.idHash = :idHash")
    Optional<Signup> findForUpdate(String idHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Signup> findByTelegramUserIdAndStatusInAndExpiresAtAfterOrderByExpiresAtDesc(
            long telegramUserId, Collection<Signup.Status> statuses, Instant now);

    @Modifying
    @Query("delete from Signup s where s.expiresAt < :limit")
    void deleteExpiredBefore(Instant limit);
}
