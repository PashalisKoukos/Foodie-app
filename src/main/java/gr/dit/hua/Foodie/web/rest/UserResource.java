package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.service.UserDataService;
import gr.dit.hua.Foodie.core.service.model.UserView;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing read-only user data ({@link UserView}) for API consumers.
 * Role: Delegates retrieval to {@link UserDataService} and enforces
 * {@code INTEGRATION_READ} authorization on {@code GET /api/v1/person}.
 */
@RestController
@RequestMapping(value = "/api/v1/person", produces = MediaType.APPLICATION_JSON_VALUE)
public class UserResource {

    private final UserDataService userDataService;
    public UserResource(final UserDataService userDataService) {
        if (userDataService == null) throw new NullPointerException();
        this.userDataService = userDataService;
    }

    /**
     * Returns all users as {@link UserView} JSON objects for callers with {@code INTEGRATION_READ}.
     */
    @PreAuthorize("hasRole('INTEGRATION_READ')")
    @GetMapping("")
    public List<UserView> people() {
        return this.userDataService.getAllPeople();
    }
}