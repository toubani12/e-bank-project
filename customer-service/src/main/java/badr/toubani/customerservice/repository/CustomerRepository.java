package badr.toubani.customerservice.repository;

import badr.toubani.customerservice.entities.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByUsername(String username);

    Optional<Customer> findByPhone(String phone);

    boolean existsByPhoneAndActiveTrue(String phone);
}
