package badr.toubani.notificationservice.config;

import badr.toubani.common.events.CreditTopicConfig;
import badr.toubani.common.security.ResourceServerConfig;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import({ResourceServerConfig.class, CreditTopicConfig.class})
public class NotificationServiceConfig {
}
