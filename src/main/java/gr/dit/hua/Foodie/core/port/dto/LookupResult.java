package gr.dit.hua.Foodie.core.port.dto;
import gr.dit.hua.Foodie.core.model.Role ;


/**
 * Contains the result of an external phone-number lookup.
 */
public record LookupResult(
    String raw,
    boolean exists,
    String username,
    Role role
){}
