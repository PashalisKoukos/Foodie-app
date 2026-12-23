package gr.dit.hua.Foodie.core.service.impl;

import gr.dit.hua.Foodie.core.model.Role;
import gr.dit.hua.Foodie.core.model.User;
import gr.dit.hua.Foodie.core.port.EmailNotificationPort;
import gr.dit.hua.Foodie.core.port.PhoneNumberPort;
import gr.dit.hua.Foodie.core.port.SmsNotificationPort;
import gr.dit.hua.Foodie.core.port.dto.PhoneNumberValidationResult;
import gr.dit.hua.Foodie.core.repository.UserRepository;
import gr.dit.hua.Foodie.core.service.RegistrationService;
import gr.dit.hua.Foodie.core.service.UserService;
import gr.dit.hua.Foodie.core.service.model.RegistrationRequest;
import gr.dit.hua.Foodie.core.service.model.RegistrationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * - Default role assigned on registration: Role.CUSTOMER
 * - Uniqueness checks: username, email, raw mobile phone number, and normalized E.164 phone number (when different)
 * - Phone validation: requires valid mobile result; falls back to raw phone if E.164 is blank
 * - Persistence: saveAndFlush; DataIntegrityViolationException maps to registration failure
 * - Welcome notifications (SMS and email): non-blocking; failures log warnings without failing registration
 */
@Service
public class UserServiceImpl implements RegistrationService , UserService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserServiceImpl.class) ;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SmsNotificationPort smsNotificationPort ;
    private final PhoneNumberPort phoneNumberPort;
    private final EmailNotificationPort emailNotificationPort ;



    // Injects repositories, password encoder, and external validation/notification ports.
    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder, PhoneNumberPort phoneNumberPort, SmsNotificationPort smsNotificationPort, EmailNotificationPort  emailNotificationPort) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.phoneNumberPort = phoneNumberPort ;
        this.smsNotificationPort = smsNotificationPort ;
        this.emailNotificationPort = emailNotificationPort ;
    }

    /**
     * Registers a customer after checking uniqueness and validating the phone number.
     * Welcome notification failures are logged without undoing registration.
     *
     * @param request registration details
     * @return the registration result
     */
    @Override
    public RegistrationResult register(RegistrationRequest request) {

        // Check uniqueness
        if (userRepository.existsByUsername(request.username())) {
            return RegistrationResult.failure("Username already exists!");
        }

        if (userRepository.existsByEmail(request.email())) {
            return RegistrationResult.failure("Email already exists!");
        }

        if (userRepository.existsByMobilePhoneNumber(request.mobilePhoneNumber())) {
            return RegistrationResult.failure("Mobile phone number already exists!");
        }

        // Validate phone number
        final PhoneNumberValidationResult phoneValidation;

        try {
            phoneValidation = phoneNumberPort.validate(request.mobilePhoneNumber());
        } catch (Exception e) {
            LOGGER.error(
                    "Phone number validation failed for user '{}'. Registration aborted.",
                    request.username(),
                    e
            );
            return RegistrationResult.failure("Could not validate mobile phone number!");
        }

        if (phoneValidation == null || !phoneValidation.isValidMobile()) {
            return RegistrationResult.failure("Invalid mobile phone number!");
        }

        // Check the normalized number too, since different inputs can identify the same phone.
        final String e164Phone = (phoneValidation.e164() != null && !phoneValidation.e164().isBlank()) ? phoneValidation.e164() : request.mobilePhoneNumber();

        if (!e164Phone.equals(request.mobilePhoneNumber())
                && userRepository.existsByMobilePhoneNumber(e164Phone)) {
            return RegistrationResult.failure("Mobile phone number already exists!");
        }

        // Create user
        User user = new User(
                request.username(),
                request.email(),
                e164Phone,
                passwordEncoder.encode(request.rawPassword()),
                Role.CUSTOMER
        );

        // Save user in database
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            LOGGER.warn(
                    "Registration rejected by a database constraint for user '{}'.",
                    request.username()
            );
            return RegistrationResult.failure(
                    "Username, email or phone number already exists!"
            );
        }

        // Send welcome SMS - failure must not affect registration
        try {
            boolean sent = smsNotificationPort.sendSms(
                    e164Phone, "Your account on Foodie-App was successfully created."
            );

            if (!sent) LOGGER.warn("Welcome SMS was not sent to user '{}'.", user.getUsername());
        } catch (Exception e) {
            LOGGER.warn("Welcome SMS delivery failed for user '{}'. Registration remains successful.", user.getUsername(), e);
        }

        // Send welcome email - failure must not affect registration
        try {
            emailNotificationPort.sendEmail(
                    user.getEmail(),
                    "Welcome to Foodie-App",
                    "Your account on Foodie-App was successfully created."
            );
        } catch (Exception e) {
            LOGGER.warn(
                    "Welcome email delivery failed for user '{}'. Registration remains successful.",
                    user.getUsername(),
                    e
            );
        }

        return RegistrationResult.success();
    }


    // Looks up a user ID by username or throws IllegalStateException if not found.
    @Override
    public Long getUserIdByUsername(String username) {return userRepository.findByUsername(username).orElseThrow(() -> new IllegalStateException("Customer not found: " + username)).getId();}
}
