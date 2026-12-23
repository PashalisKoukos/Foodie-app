package gr.dit.hua.Foodie.core.service.impl;


import gr.dit.hua.Foodie.core.model.Restaurant;
import gr.dit.hua.Foodie.core.model.*;
import gr.dit.hua.Foodie.core.repository.RestaurantRepository;
import gr.dit.hua.Foodie.core.service.mapper.RestaurantMapper;
import gr.dit.hua.Foodie.core.service.model.RestaurantView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RestaurantServiceImplTest {

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private RestaurantMapper restaurantMapper;

    @InjectMocks
    private RestaurantServiceImpl restaurantService;

    private static final Long RESTAURANT_ID = 10L;
    private static final Long OWNER_ID = 1L;
    private static final String OWNER_USERNAME = "owner1";

    private Restaurant restaurant;
    private RestaurantView restaurantView;

    // ---------- helpers ----------

    // Creates a restaurant with an owner.
    private Restaurant restaurant() {
        User owner = new User(
                OWNER_USERNAME,
                "owner@test.com",
                "+306900000001",
                "hash",
                Role.OWNER
        );

        return new Restaurant(
                "Test Restaurant",
                "Greek",
                "Athens",
                "Test Street 1",
                true,
                new BigDecimal("5.00"),
                owner
        );
    }

    @BeforeEach
    void setUp() {
        restaurant = restaurant();
        restaurantView = mock(RestaurantView.class);
    }

    // Rule 1: retrieve all restaurants

    /**
     * The service maps stored restaurants to the public representation.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void getAllRestaurantsReturnsMappedRestaurants() {
        when(restaurantRepository.findAll())
                .thenReturn(List.of(restaurant));

        when(restaurantMapper.convertRestaurantToRestaurantView(restaurant))
                .thenReturn(restaurantView);

        List<RestaurantView> result = restaurantService.getAllRestaurants();

        // The returned list should contain the mapped restaurant.
        assertEquals(1, result.size());
        assertSame(restaurantView, result.get(0));

        verify(restaurantRepository).findAll();
        verify(restaurantMapper)
                .convertRestaurantToRestaurantView(restaurant);
    }

    // Rule 2: filter restaurants by region

    /**
     * The region filter returns matching restaurants.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void getRestaurantsByRegionReturnsMatchingRestaurants() {
        when(restaurantRepository.findByRegionIgnoreCase("Athens"))
                .thenReturn(List.of(restaurant));

        when(restaurantMapper.convertRestaurantToRestaurantView(restaurant))
                .thenReturn(restaurantView);

        List<RestaurantView> result =
                restaurantService.getRestaurantsByRegion("Athens");

        // Only restaurants returned by the repository should be mapped.
        assertEquals(1, result.size());
        assertSame(restaurantView, result.get(0));

        verify(restaurantRepository).findByRegionIgnoreCase("Athens");
    }

    // Rule 3: filter restaurants by cuisine

    /**
     * The cuisine filter returns matching restaurants.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void getRestaurantsByCuisineReturnsMatchingRestaurants() {
        when(restaurantRepository.findByCuisineIgnoreCase("Greek"))
                .thenReturn(List.of(restaurant));

        when(restaurantMapper.convertRestaurantToRestaurantView(restaurant))
                .thenReturn(restaurantView);

        List<RestaurantView> result =
                restaurantService.getRestaurantsByCuisine("Greek");

        // The matching restaurant should be converted into a view.
        assertEquals(1, result.size());
        assertSame(restaurantView, result.get(0));

        verify(restaurantRepository).findByCuisineIgnoreCase("Greek");
    }

    // Rule 4: retrieve restaurant by owner ID

    /**
     * An owner lookup returns the associated restaurant when present.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void getRestaurantByOwnerIdReturnsRestaurantWhenFound() {
        when(restaurantRepository.findByOwnerId(OWNER_ID))
                .thenReturn(Optional.of(restaurant));

        when(restaurantMapper.convertRestaurantToRestaurantView(restaurant))
                .thenReturn(restaurantView);

        Optional<RestaurantView> result =
                restaurantService.getRestaurantByOwnerId(OWNER_ID);

        assertTrue(result.isPresent());
        assertSame(restaurantView, result.get());
    }

    /**
     * An owner without an associated restaurant produces an empty result.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void getRestaurantByOwnerIdReturnsEmptyWhenNotFound() {
        when(restaurantRepository.findByOwnerId(OWNER_ID))
                .thenReturn(Optional.empty());

        Optional<RestaurantView> result =
                restaurantService.getRestaurantByOwnerId(OWNER_ID);

        // No restaurant should be returned when the owner has none.
        assertTrue(result.isEmpty());

        // The mapper should not be called for a missing restaurant.
        verifyNoInteractions(restaurantMapper);
    }

    // Rule 5: retrieve restaurant by its ID

    /**
     * A restaurant is returned when its identifier exists.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void getRestaurantByIdReturnsRestaurantWhenFound() {
        when(restaurantRepository.findById(RESTAURANT_ID))
                .thenReturn(Optional.of(restaurant));

        when(restaurantMapper.convertRestaurantToRestaurantView(restaurant))
                .thenReturn(restaurantView);

        Optional<RestaurantView> result =
                restaurantService.getRestaurantById(RESTAURANT_ID);

        assertTrue(result.isPresent());
        assertSame(restaurantView, result.get());
    }

    // Rule 6: toggle restaurant open status

    /**
     * Toggling the store status changes the persisted open flag.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void toggleOpenStatusChangesRestaurantStatus() {
        when(restaurantRepository.findByOwner_Username(OWNER_USERNAME))
                .thenReturn(Optional.of(restaurant));

        // The restaurant is initially open.
        assertTrue(restaurant.isOpen());

        restaurantService.toggleOpenStatusByOwnerUsername(OWNER_USERNAME);

        // Its status should change from open to closed.
        assertFalse(restaurant.isOpen());

        verify(restaurantRepository).save(restaurant);
    }

    // Rule 7: owner username must not be blank

    /**
     * A blank owner username is rejected.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void blankOwnerUsernameIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> restaurantService.toggleOpenStatusByOwnerUsername("   "));

        // No repository operation should happen for invalid input.
        verifyNoInteractions(restaurantRepository);
    }

    // Rule 8: restaurant must exist before toggling its status

    /**
     * A missing restaurant cannot have its status changed.
     *
     * Repository results are controlled to verify the service behavior.
     */
    @Test
    void toggleOpenStatusFailsWhenRestaurantDoesNotExist() {
        when(restaurantRepository.findByOwner_Username(OWNER_USERNAME))
                .thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> restaurantService.toggleOpenStatusByOwnerUsername(OWNER_USERNAME));

        // No restaurant should be saved when none exists.
        verify(restaurantRepository, never()).save(any());
    }
}
