package gr.dit.hua.Foodie.core.service.impl;
import gr.dit.hua.Foodie.core.model.*;
import gr.dit.hua.Foodie.core.port.EmailNotificationPort;
import gr.dit.hua.Foodie.core.port.PhoneNumberPort;
import gr.dit.hua.Foodie.core.port.dto.PhoneNumberValidationResult;
import gr.dit.hua.Foodie.core.port.SmsNotificationPort;
import gr.dit.hua.Foodie.core.repository.UserRepository;
import gr.dit.hua.Foodie.core.service.model.RegistrationRequest;
import gr.dit.hua.Foodie.core.service.model.RegistrationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private PhoneNumberPort phoneNumberPort;

    @Mock
    private SmsNotificationPort smsNotificationPort;

    @Mock
    private EmailNotificationPort emailNotificationPort;

    @InjectMocks
    private UserServiceImpl userService;

    private static final String USERNAME = "maria";
    private static final String EMAIL = "maria@test.com";
    private static final String PHONE = "+306900000001";
    private static final String E164_PHONE = "+306900000001";
    private static final String PASSWORD = "password123";
    private static final String ENCODED_PASSWORD = "encodedPassword";

    // Creates a valid registration request.
    private RegistrationRequest registrationRequest() {
        return new RegistrationRequest(USERNAME, EMAIL, PHONE, PASSWORD);
    }

    // Creates a valid mobile phone validation result.
    private PhoneNumberValidationResult validPhoneResult() {
        return new PhoneNumberValidationResult(PHONE, true, "mobile", E164_PHONE);
    }

    // Rule 1: a valid registration creates a CUSTOMER account.

    /**
     * A valid registration creates a customer account.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerCreatesCustomerSuccessfully() {
        RegistrationRequest request = registrationRequest();

        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByMobilePhoneNumber(PHONE)).thenReturn(false);
        when(phoneNumberPort.validate(PHONE)).thenReturn(validPhoneResult());
        when(passwordEncoder.encode(PASSWORD)).thenReturn(ENCODED_PASSWORD);

        RegistrationResult result = userService.register(request);

        assertTrue(result.created());
        assertNull(result.reason());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());

        User savedUser = userCaptor.getValue();

        assertEquals(USERNAME, savedUser.getUsername());
        assertEquals(EMAIL, savedUser.getEmail());
        assertEquals(E164_PHONE, savedUser.getMobilePhoneNumber());
        assertEquals(ENCODED_PASSWORD, savedUser.getPasswordHash());
        assertEquals(Role.CUSTOMER, savedUser.getRole());

        verify(smsNotificationPort).sendSms(eq(E164_PHONE), anyString());
        verify(emailNotificationPort).sendEmail(eq(EMAIL), anyString(), anyString());
    }

    // Rule 2: an existing username must be rejected.

    /**
     * An existing username prevents a duplicate registration.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerFailsWhenUsernameAlreadyExists() {
        when(userRepository.existsByUsername(USERNAME)).thenReturn(true);

        RegistrationResult result = userService.register(registrationRequest());

        assertFalse(result.created());
        assertEquals("Username already exists!", result.reason());

        verify(userRepository, never()).saveAndFlush(any(User.class));
        verifyNoInteractions(phoneNumberPort);
    }

    // Rule 3: an existing email must be rejected.

    /**
     * An existing email address prevents a duplicate registration.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerFailsWhenEmailAlreadyExists() {
        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        RegistrationResult result = userService.register(registrationRequest());

        assertFalse(result.created());
        assertEquals("Email already exists!", result.reason());

        verify(userRepository, never()).saveAndFlush(any(User.class));
        verifyNoInteractions(phoneNumberPort);
    }

    // Rule 4: an existing raw phone number must be rejected.

    /**
     * An existing phone number prevents a duplicate registration.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerFailsWhenPhoneAlreadyExists() {
        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByMobilePhoneNumber(PHONE)).thenReturn(true);

        RegistrationResult result = userService.register(registrationRequest());

        assertFalse(result.created());
        assertEquals("Mobile phone number already exists!", result.reason());

        verify(userRepository, never()).saveAndFlush(any(User.class));
        verifyNoInteractions(phoneNumberPort);
    }

    // Rule 5: an invalid mobile phone number must be rejected.

    /**
     * An invalid phone validation result prevents registration.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerFailsWhenPhoneNumberIsInvalid() {
        PhoneNumberValidationResult invalidResult =
                new PhoneNumberValidationResult(PHONE, false, "mobile", null);

        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByMobilePhoneNumber(PHONE)).thenReturn(false);
        when(phoneNumberPort.validate(PHONE)).thenReturn(invalidResult);

        RegistrationResult result = userService.register(registrationRequest());

        assertFalse(result.created());
        assertEquals("Invalid mobile phone number!", result.reason());

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    // Rule 6: a phone validation exception must stop registration.

    /**
     * A failed external phone validation prevents registration.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerFailsWhenPhoneValidationThrowsException() {
        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByMobilePhoneNumber(PHONE)).thenReturn(false);
        when(phoneNumberPort.validate(PHONE)).thenThrow(new RuntimeException("Service unavailable"));

        RegistrationResult result = userService.register(registrationRequest());

        assertFalse(result.created());
        assertEquals("Could not validate mobile phone number!", result.reason());

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    // Rule 7: an existing normalized E.164 phone number must be rejected.

    /**
     * A normalized number already on file prevents duplicate registration.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerFailsWhenNormalizedPhoneAlreadyExists() {
        String normalizedPhone = "+306999999999";

        PhoneNumberValidationResult validationResult =
                new PhoneNumberValidationResult(PHONE, true, "mobile", normalizedPhone);

        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByMobilePhoneNumber(PHONE)).thenReturn(false);
        when(phoneNumberPort.validate(PHONE)).thenReturn(validationResult);
        when(userRepository.existsByMobilePhoneNumber(normalizedPhone)).thenReturn(true);

        RegistrationResult result = userService.register(registrationRequest());

        assertFalse(result.created());
        assertEquals("Mobile phone number already exists!", result.reason());

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    // Rule 8: a database constraint violation must result in registration failure.

    /**
     * A database rejection is surfaced as a registration failure.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerFailsWhenDatabaseRejectsUser() {
        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByMobilePhoneNumber(PHONE)).thenReturn(false);
        when(phoneNumberPort.validate(PHONE)).thenReturn(validPhoneResult());
        when(passwordEncoder.encode(PASSWORD)).thenReturn(ENCODED_PASSWORD);
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        RegistrationResult result = userService.register(registrationRequest());

        assertFalse(result.created());
        assertEquals("Username, email or phone number already exists!", result.reason());

        verifyNoInteractions(smsNotificationPort);
        verifyNoInteractions(emailNotificationPort);
    }

    // Rule 9: notification failures must not affect successful registration.

    /**
     * A notification failure does not undo a successful registration.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerSucceedsWhenNotificationsFail() {
        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByMobilePhoneNumber(PHONE)).thenReturn(false);
        when(phoneNumberPort.validate(PHONE)).thenReturn(validPhoneResult());
        when(passwordEncoder.encode(PASSWORD)).thenReturn(ENCODED_PASSWORD);

        when(smsNotificationPort.sendSms(anyString(), anyString()))
                .thenThrow(new RuntimeException("SMS service unavailable"));

        doThrow(new RuntimeException("Email service unavailable"))
                .when(emailNotificationPort).sendEmail(anyString(), anyString(), anyString());

        RegistrationResult result = userService.register(registrationRequest());

        assertTrue(result.created());

        verify(userRepository).saveAndFlush(any(User.class));
        verify(smsNotificationPort).sendSms(anyString(), anyString());
        verify(emailNotificationPort).sendEmail(anyString(), anyString(), anyString());
    }

    // Rule 10: when E.164 is blank, the original phone number must be used.

    /**
     * The raw number is retained when the normalized E.164 value is blank.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void registerUsesRawPhoneWhenE164IsBlank() {
        PhoneNumberValidationResult validationResult =
                new PhoneNumberValidationResult(PHONE, true, "mobile", " ");

        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByMobilePhoneNumber(PHONE)).thenReturn(false);
        when(phoneNumberPort.validate(PHONE)).thenReturn(validationResult);
        when(passwordEncoder.encode(PASSWORD)).thenReturn(ENCODED_PASSWORD);

        RegistrationResult result = userService.register(registrationRequest());

        assertTrue(result.created());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());

        assertEquals(PHONE, userCaptor.getValue().getMobilePhoneNumber());

        verify(smsNotificationPort).sendSms(eq(PHONE), anyString());
    }

    // Rule 11: the user ID must be returned when the username exists.

    /**
     * A known username resolves to its stored user identifier.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void getUserIdByUsernameReturnsUserId() {
        User user = mock(User.class);

        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(1L);

        Long result = userService.getUserIdByUsername(USERNAME);

        assertEquals(1L, result);

        verify(userRepository).findByUsername(USERNAME);
    }

    // Rule 12: an unknown username must result in an exception.

    /**
     * An unknown username produces an error instead of an identifier.
     *
     * External validation and persistence are controlled by test doubles.
     */
    @Test
    void getUserIdByUsernameThrowsWhenUserDoesNotExist() {
        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> userService.getUserIdByUsername(USERNAME)
        );

        assertEquals("Customer not found: " + USERNAME, exception.getMessage());
    }
}