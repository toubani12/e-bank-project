package badr.toubani.auditservice.repository;

import badr.toubani.auditservice.entities.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, String> {
    List<AuditEntry> findByReferenceOrderByOccurredAt(String reference);
}
