package gr.dit.hua.Foodie.core.fixture;

import gr.dit.hua.Foodie.core.model.Client;
import gr.dit.hua.Foodie.core.repository.ClientRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seed/fixture component that populates default API {@link Client} records on startup.
 *
 * <p>Role: Ensures sample API clients exist with BCrypt-encoded secrets so token
 * requests can be tested without storing plain-text secrets in the database.</p>
 */
@Component
public class ClientFixture {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClientFixture.class);

    private final ClientRepository clientRepository;
    private final PasswordEncoder passwordEncoder;

    public ClientFixture(final ClientRepository clientRepository,
                         final PasswordEncoder passwordEncoder) {
        this.clientRepository = clientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Seeds default API clients once if the {@code client} table is empty.
     */
    @PostConstruct
    public void run() {
        if (this.clientRepository.count() > 0) {
            return;
        }
        // Encode raw secrets with BCrypt before persisting
        final String encodedSecret = this.passwordEncoder.encode("s3cr3t");
        final List<Client> clientList = List.of(
                new Client(null, "client01", encodedSecret, "INTEGRATION_READ,INTEGRATION_WRITE"),
                new Client(null, "client02", encodedSecret, "INTEGRATION_READ")
        );
        this.clientRepository.saveAll(clientList);
        LOGGER.info("{} clients created", clientList.size());
    }
}