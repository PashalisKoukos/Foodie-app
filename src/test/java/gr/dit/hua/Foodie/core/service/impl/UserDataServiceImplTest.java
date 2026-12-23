package gr.dit.hua.Foodie.core.service.impl;

import gr.dit.hua.Foodie.core.model.*;
import gr.dit.hua.Foodie.core.repository.UserRepository;
import gr.dit.hua.Foodie.core.service.mapper.UserMapper;
import gr.dit.hua.Foodie.core.service.model.UserView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserDataServiceImplTest {

    @Mock
    private UserRepository userRepository;

    private UserDataServiceImpl userDataService;

    @BeforeEach
    void setUp() {
        userDataService = new UserDataServiceImpl(userRepository, new UserMapper());
    }

    // Creates a sample customer.
    private User customer() {
        return new User("maria", "maria@test.com",
                "+306900000001", "hash", Role.CUSTOMER);
    }

    // Creates another sample customer.
    private User customer2() {
        return new User("nikos", "nikos@test.com",
                "+306900000002", "hash", Role.CUSTOMER);
    }

    // Rule 1: all users must be retrieved and converted into UserView objects.

    /**
     * Stored users are mapped to the expected view objects.
     *
     * The repository is mocked to isolate the mapping behavior.
     */
    @Test
    void getAllPeopleReturnsMappedUsers() {
        User user1 = customer();
        User user2 = customer2();

        when(userRepository.findAll()).thenReturn(List.of(user1, user2));

        List<UserView> result = userDataService.getAllPeople();

        // Both users should be returned with the correct information.
        assertEquals(2, result.size());

        assertEquals(user1.getUsername(), result.get(0).username());
        assertEquals(user1.getEmail(), result.get(0).email());
        assertEquals(user1.getMobilePhoneNumber(), result.get(0).mobilePhoneNumber());
        assertEquals(user1.getRole(), result.get(0).role());

        assertEquals(user2.getUsername(), result.get(1).username());
        assertEquals(user2.getEmail(), result.get(1).email());
        assertEquals(user2.getMobilePhoneNumber(), result.get(1).mobilePhoneNumber());
        assertEquals(user2.getRole(), result.get(1).role());

        verify(userRepository).findAll();
    }

    // Rule 2: when no users exist, an empty list should be returned.

    /**
     * An empty repository produces an empty user list.
     *
     * The repository is mocked to isolate the mapping behavior.
     */
    @Test
    void getAllPeopleReturnsEmptyListWhenNoUsersExist() {
        when(userRepository.findAll()).thenReturn(List.of());

        List<UserView> result = userDataService.getAllPeople();

        assertTrue(result.isEmpty());

        verify(userRepository).findAll();
    }

    // Rule 3: a single user should be converted correctly.

    /**
     * A single stored user is mapped to one view.
     *
     * The repository is mocked to isolate the mapping behavior.
     */
    @Test
    void getAllPeopleReturnsSingleMappedUser() {
        User user = customer();

        when(userRepository.findAll()).thenReturn(List.of(user));

        List<UserView> result = userDataService.getAllPeople();

        assertEquals(1, result.size());
        assertEquals(user.getUsername(), result.get(0).username());
        assertEquals(user.getEmail(), result.get(0).email());
        assertEquals(user.getMobilePhoneNumber(), result.get(0).mobilePhoneNumber());
        assertEquals(user.getRole(), result.get(0).role());

        verify(userRepository).findAll();
    }
}

