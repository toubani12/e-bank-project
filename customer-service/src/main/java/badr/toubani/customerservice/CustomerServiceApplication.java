package badr.toubani.customerservice;

import badr.toubani.common.security.ResourceServerConfig;
import badr.toubani.customerservice.config.GlobalConfig;
import badr.toubani.customerservice.entities.Customer;
import badr.toubani.customerservice.repository.CustomerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.util.List;

@SpringBootApplication
@EnableConfigurationProperties(GlobalConfig.class)
@Import(ResourceServerConfig.class)
public class CustomerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerServiceApplication.class, args);
    }

    /** username = identifiant de connexion Keycloak du client */
    @Bean
    CommandLineRunner commandLineRunner(CustomerRepository customerRepository) {
        return args -> customerRepository.saveAll(List.of(
                Customer.builder().username("client1").firstName("Badr Eddine").lastName("Toubani")
                        .email("client1@ebank.ma").build(),
                Customer.builder().username("client2").firstName("Mohamed").lastName("Elyoussefi")
                        .email("client2@ebank.ma").build()));
    }
}
