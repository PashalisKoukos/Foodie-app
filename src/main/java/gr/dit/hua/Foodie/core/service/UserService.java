package gr.dit.hua.Foodie.core.service;

/**
 * Defines user registration and user lookup operations.
 */
public interface UserService {
    /** Returns the database ID for a username or fails when no user exists. */
    Long getUserIdByUsername(String username);
}
