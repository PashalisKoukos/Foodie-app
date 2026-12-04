package gr.dit.hua.Foodie.core.port;

import gr.dit.hua.Foodie.core.port.dto.PhoneNumberValidationResult;

/**
 * Defines the application boundary for phone-number validation.
 */
public interface PhoneNumberPort {

    /** Validates and normalizes a user-supplied phone number. */
    PhoneNumberValidationResult validate(final String rawPhoneNumber);
}
