package badr.toubani.customerservice.signup;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Reglages definis dans config-repo/customer-service.yml. */
@ConfigurationProperties(prefix = "signup")
public record SignupProperties(String botUsername, String otpSecret, int maxPerMinute,
                               String accountServiceUrl, String creditServiceUrl) {
}
