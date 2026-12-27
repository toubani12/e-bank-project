package badr.toubani.telegrambot.config;

import badr.toubani.common.security.ResourceServerConfig;
import badr.toubani.telegrambot.chat.CreditLimits;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@EnableConfigurationProperties(CreditLimits.class)
@Import(ResourceServerConfig.class)
public class TelegramBotConfig {
}
