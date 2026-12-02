package gr.dit.hua.Foodie.core.security;

import gr.dit.hua.Foodie.core.model.Client;
import gr.dit.hua.Foodie.core.repository.ClientRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Default implementation of {@link ClientDetailsService} backed by {@link ClientRepository}.
 *
 * <p>Role: Validates non-blank client credentials, verifies the raw secret against the
 * stored BCrypt hash using {@link PasswordEncoder}, and maps CSV roles into a set.</p>
 */
@Service
public class ClientDetailsServiceImpl implements ClientDetailsService {

    private final ClientRepository clientRepository;
    private final PasswordEncoder passwordEncoder;

    public ClientDetailsServiceImpl(final ClientRepository clientRepository, final PasswordEncoder passwordEncoder) {
        if (clientRepository == null) throw new NullPointerException();
        if (passwordEncoder == null) throw new NullPointerException();
        this.clientRepository = clientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Authenticates an API client by looking up its name and matching the plain secret
     * against its BCrypt-hashed secret in the database.
     */
    @Override
    public Optional<ClientDetails> authenticate(final String id, final String secret) {
        // Reject null or blank credentials early
        if (id == null) throw new NullPointerException();
        if (id.isBlank()) throw new IllegalArgumentException();
        if (secret == null) throw new NullPointerException();
        if (secret.isBlank()) throw new IllegalArgumentException();

        // Look up client by name; return empty if not found
        final Client client = this.clientRepository.findByName(id).orElse(null);
        if (client == null) {
            return Optional.empty();
        }

        // Verify raw secret against BCrypt hash and map CSV roles into a set
        if (this.passwordEncoder.matches(secret, client.getSecret())) {
            final ClientDetails clientDetails = new ClientDetails(
                    client.getName(),
                    client.getSecret(),
                    Arrays.stream(client.getRolesCsv().split(","))
                            .map(String::strip)
                            .map(String::toUpperCase)
                            .collect(Collectors.toSet()));
            return Optional.of(clientDetails);
        } else {
            return Optional.empty();
        }
    }
}