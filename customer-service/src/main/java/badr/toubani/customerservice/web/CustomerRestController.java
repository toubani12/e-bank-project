package badr.toubani.customerservice.web;

import badr.toubani.customerservice.entities.Customer;
import badr.toubani.customerservice.repository.CustomerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class CustomerRestController {
    private final CustomerRepository customerRepository;

    public CustomerRestController(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @GetMapping("/customers")
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<Customer> customerList() {
        return customerRepository.findAll();
    }

    @GetMapping("/customers/me")
    @PreAuthorize("hasRole('CLIENT')")
    public Customer me(Authentication authentication) {
        return customerRepository.findByUsername(authentication.getName()).orElseThrow(this::notFound);
    }

    @GetMapping("/customers/{id}")
    @PreAuthorize("hasRole('CONSEILLER')")
    public Customer customerById(@PathVariable Long id) {
        return customerRepository.findById(id).orElseThrow(this::notFound);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Client introuvable");
    }
}
