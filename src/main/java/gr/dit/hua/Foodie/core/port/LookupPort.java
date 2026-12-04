package gr.dit.hua.Foodie.core.port;

import java.util.Optional ;
import gr.dit.hua.Foodie.core.model.Role ;


/**
 * Defines the application boundary for phone-number lookup.
 */
public interface LookupPort {

    /** Looks up the application role associated with a username. */
    Optional<Role> lookup(final String username);
}
