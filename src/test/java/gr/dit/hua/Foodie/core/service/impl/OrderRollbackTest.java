package gr.dit.hua.Foodie.core.service.impl;

import gr.dit.hua.Foodie.core.model.OrderType;
import gr.dit.hua.Foodie.core.service.OrderService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies transaction rollback against a dedicated PostgreSQL test database.
 * The test flushes inserts before forcing a failure and checks the database afterward.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/foodie_rollback_test"
})
class OrderRollbackTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactions;

    private static class ForcedFailure extends RuntimeException {
    }

    /**
     * Verifies that an order and its items are rolled back
     * when a failure occurs before transaction commit.
     */
    @Test
    void orderAndItemsAreRolledBack() {
        AtomicLong orderId = new AtomicLong();
        String suffix = UUID.randomUUID().toString();

        assertThrows(ForcedFailure.class, () ->
                transactions.executeWithoutResult(tx -> {

                    Long customerId = insertUser(
                            "customer_" + suffix,
                            "+306900000071",
                            "CUSTOMER"
                    );

                    Long ownerId = insertUser(
                            "owner_" + suffix,
                            "+306900000072",
                            "OWNER"
                    );

                    Long restaurantId = jdbc.queryForObject("""
                            INSERT INTO foodie_restaurant
                            (restaurant_name, cuisine_type, region,
                             address, is_open, owner_id,
                             minimum_order_amount, created_at)
                            VALUES (?, 'Greek', 'Athens', ?,
                                    true, ?, 5.00, now())
                            RETURNING id
                            """,
                            Long.class,
                            "Restaurant_" + suffix,
                            "Address_" + suffix,
                            ownerId
                    );

                    Long itemId = jdbc.queryForObject("""
                            INSERT INTO foodie_restaurant_items
                            (item_name, description, price,
                             available, restaurant_id, created_at)
                            VALUES ('Test meal', 'Rollback test',
                                    10.00, true, ?, now())
                            RETURNING id
                            """, Long.class, restaurantId);

                    var order = orderService.createOrder(
                            customerId,
                            restaurantId,
                            List.of(itemId),
                            OrderType.PICKUP,
                            null
                    );

                    orderId.set(order.id());

                    // Execute SQL before forcing the rollback.
                    entityManager.flush();

                    assertEquals(1L, countOrders(orderId.get()));
                    assertEquals(1L, countItems(orderId.get()));

                    // Force the transaction to roll back.
                    throw new ForcedFailure();
                })
        );

        // Verify the database after the transaction ends.
        assertTrue(orderId.get() > 0);
        assertEquals(0L, countOrders(orderId.get()));
        assertEquals(0L, countItems(orderId.get()));
    }

    /** Inserts a test user within the active transaction and returns its ID. */
    private Long insertUser(
            String username, String phone, String role) {

        return jdbc.queryForObject("""
                INSERT INTO foodie_user
                (username, email, mobile_phone_number,
                 password_hash, role, created_at)
                VALUES (?, ?, ?, 'test-only', ?, now())
                RETURNING id
                """,
                Long.class,
                username,
                username + "@example.test",
                phone,
                role
        );
    }

    /** Counts persisted orders with the supplied ID. */
    private long countOrders(long id) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM foodie_order WHERE id = ?
                """, Long.class, id);
    }

    /** Counts persisted items belonging to the supplied order ID. */
    private long countItems(long id) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM foodie_order_item
                WHERE order_id = ?
                """, Long.class, id);
    }
}
