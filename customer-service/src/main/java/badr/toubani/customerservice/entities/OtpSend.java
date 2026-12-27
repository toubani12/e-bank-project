package badr.toubani.customerservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Envoi d'un code, compte par numero meme si le client recommence une inscription. */
@Entity
@Table(indexes = @Index(columnList = "phone"))
@Getter @NoArgsConstructor
public class OtpSend {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String phone;
    private Instant sentAt;

    public OtpSend(String phone, Instant sentAt) {
        this.phone = phone;
        this.sentAt = sentAt;
    }
}
