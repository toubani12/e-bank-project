package badr.toubani.customerservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Inscription en cours. Le signupId du navigateur, le jeton du lien et le code ne sont gardes que haches. */
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Signup {

    public enum Status { STARTED, OPENED, CODE_SENT, VERIFIED, COMPLETED }

    @Id
    private String idHash;
    @Column(nullable = false, unique = true)
    private String tokenHash;
    private String firstName;
    private String lastName;
    @Column(nullable = false)
    private String phone;
    @Enumerated(EnumType.STRING)
    private Status status;
    private Long telegramUserId;
    private String otpHash;
    private Instant otpExpiresAt;
    private int otpAttempts;
    @Column(nullable = false)
    private Instant createdAt;
    /** repousse a chaque etape franchie */
    @Column(nullable = false)
    private Instant expiresAt;
}
