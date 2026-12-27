package badr.toubani.customerservice.config;

import badr.toubani.common.security.ResourceServerConfig;
import badr.toubani.common.security.ServiceTokenProvider;
import badr.toubani.customerservice.entities.Customer;
import badr.toubani.customerservice.repository.CustomerRepository;
import badr.toubani.customerservice.signup.SignupProperties;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import java.time.Clock;
import java.util.List;

@Configuration
@EnableConfigurationProperties({GlobalConfig.class, SignupProperties.class})
@Import({ResourceServerConfig.class, ServiceTokenProvider.class})
public class CustomerServiceConfig {

    /** Seul chemin public : la personne qui s'inscrit n'a pas encore de compte. */
    @Bean
    @Order(1)
    SecurityFilterChain signupSecurity(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/signup/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Clients de demonstration, crees au premier demarrage. username = identifiant de connexion Keycloak */
    @Bean
    CommandLineRunner demoCustomers(CustomerRepository customers) {
        return args -> List.of(
                Customer.builder().username("client1").firstName("Badr Eddine").lastName("Toubani")
                        .email("client1@ebank.ma").active(true).build(),
                Customer.builder().username("client2").firstName("Mohamed").lastName("Elyoussefi")
                        .email("client2@ebank.ma").active(true).build()
        ).forEach(c -> {
            if (customers.findByUsername(c.getUsername()).isEmpty()) customers.save(c);
        });
    }
}
