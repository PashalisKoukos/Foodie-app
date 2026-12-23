package gr.dit.hua.Foodie.core.service.impl;

import gr.dit.hua.Foodie.core.model.*;
import gr.dit.hua.Foodie.core.model.Restaurant;
import gr.dit.hua.Foodie.core.model.RestaurantItem;
import gr.dit.hua.Foodie.core.repository.RestaurantItemRepository;
import gr.dit.hua.Foodie.core.repository.RestaurantRepository;
import gr.dit.hua.Foodie.core.service.mapper.RestaurantItemMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;


@ExtendWith(MockitoExtension.class)
class RestaurantItemServiceImplTest {

    @Mock
    private RestaurantItemRepository itemRepository;

    @Mock
    private RestaurantItemMapper itemMapper;

    @Mock
    private RestaurantRepository restaurantRepository;

    @InjectMocks
    private RestaurantItemServiceImpl itemService;

    private static final String OWNER_USERNAME = "owner1";
    private static final String OTHER_USERNAME = "otherUser";

    private Restaurant restaurant;
    private RestaurantItem item;

    // ---------- helpers ----------

    // Creates a restaurant owned by OWNER_USERNAME.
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

    // Creates a valid menu item belonging to the given restaurant.
    private RestaurantItem item(Restaurant restaurant) {
        return new RestaurantItem(
                "Moussaka",
                "Eggplant and beef",
                new BigDecimal("10.00"),
                true,
                restaurant
        );
    }

    @BeforeEach
    void setUp() {
        restaurant = restaurant();
        item = item(restaurant);
    }

    // Rule 1: valid item creation

    /**
     * A valid menu item is saved for the restaurant.
     *
     * The service is tested with controlled repository results.
     */
    @Test
    void validItemIsAddedSuccessfully() {
        when(restaurantRepository.findById(10L))
                .thenReturn(Optional.of(restaurant));

        itemService.addItem(
                10L,
                OWNER_USERNAME,
                "  Pizza  ",
                "  Italian pizza  ",
                new BigDecimal("12.00"),
                true
        );

        // Capture the saved item to verify its data.
        ArgumentCaptor<RestaurantItem> captor =
                ArgumentCaptor.forClass(RestaurantItem.class);

        verify(itemRepository).save(captor.capture());

        RestaurantItem saved = captor.getValue();

        // Input values should be trimmed before saving.
        assertEquals("Pizza", saved.getName());
        assertEquals("Italian pizza", saved.getDescription());
        assertEquals(0, new BigDecimal("12.00").compareTo(saved.getPrice()));
        assertTrue(saved.isAvailable());
        assertSame(restaurant, saved.getRestaurantBelongsTo());
    }

    // Rule 2: invalid item data

    /**
     * A menu item without a name is rejected.
     *
     * The service is tested with controlled repository results.
     */
    @Test
    void blankItemNameIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> itemService.addItem(
                        10L,
                        OWNER_USERNAME,
                        "   ",
                        "Valid description",
                        new BigDecimal("10.00"),
                        true
                ));

        // No repository interaction should occur for invalid input.
        verifyNoInteractions(itemRepository, restaurantRepository);
    }

    /**
     * An invalid menu item price is rejected.
     *
     * The service is tested with controlled repository results.
     */
    @Test
    void invalidPriceIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> itemService.addItem(
                        10L,
                        OWNER_USERNAME,
                        "Pizza",
                        "Italian pizza",
                        BigDecimal.ZERO,
                        true
                ));

        // An invalid price must prevent the item from being saved.
        verifyNoInteractions(itemRepository, restaurantRepository);
    }

    /**
     * A missing menu item description is rejected.
     *
     * The service is tested with controlled repository results.
     */
    @Test
    void blankDescriptionIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> itemService.addItem(
                        10L,
                        OWNER_USERNAME,
                        "Pizza",
                        "   ",
                        new BigDecimal("10.00"),
                        true
                ));

        // No database operation should happen when the description is blank.
        verifyNoInteractions(itemRepository, restaurantRepository);
    }

    // Rule 3: only the restaurant owner can manage its items

    /**
     * A user who does not own the restaurant cannot add an item.
     *
     * The service is tested with controlled repository results.
     */
    @Test
    void nonOwnerCannotAddItem() {
        when(restaurantRepository.findById(10L))
                .thenReturn(Optional.of(restaurant));

        assertThrows(SecurityException.class,
                () -> itemService.addItem(
                        10L,
                        OTHER_USERNAME,
                        "Pizza",
                        "Italian pizza",
                        new BigDecimal("10.00"),
                        true
                ));

        // Unauthorized users must not be able to save new items.
        verify(itemRepository, never()).save(any());
    }

    /**
     * A user who does not own the restaurant cannot change an item price.
     *
     * The service is tested with controlled repository results.
     */
    @Test
    void nonOwnerCannotUpdateItemPrice() {
        when(itemRepository.findById(1L))
                .thenReturn(Optional.of(item));

        assertThrows(SecurityException.class,
                () -> itemService.updatePrice(
                        1L,
                        OTHER_USERNAME,
                        new BigDecimal("15.00")
                ));

        // The original price must remain unchanged.
        assertEquals(0, new BigDecimal("10.00").compareTo(item.getPrice()));

        // Unauthorized users must not be able to save price changes.
        verify(itemRepository, never()).save(any());
    }

    /**
     * A user who does not own the restaurant cannot delete an item.
     *
     * The service is tested with controlled repository results.
     */
    @Test
    void nonOwnerCannotDeleteItem() {
        when(itemRepository.findById(1L))
                .thenReturn(Optional.of(item));

        assertThrows(SecurityException.class,
                () -> itemService.deleteItem(1L, OTHER_USERNAME));

        // Unauthorized users must not be able to delete items.
        verify(itemRepository, never()).delete(any());
    }

    // Rule 4: item availability

    /**
     * An authorized owner can change a menu item's availability.
     *
     * The service is tested with controlled repository results.
     */
    @Test
    void availabilityCanBeChanged() {
        when(itemRepository.findById(1L))
                .thenReturn(Optional.of(item));

        itemService.setAvailability(1L, OWNER_USERNAME, false);

        // The item's availability should be updated.
        assertFalse(item.isAvailable());

        // The updated item should be saved.
        verify(itemRepository).save(item);
    }
}
