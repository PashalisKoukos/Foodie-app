package gr.dit.hua.Foodie.core.port.impl;

import gr.dit.hua.Foodie.config.CacheConfig;
import gr.dit.hua.Foodie.core.port.PhoneNumberPort;
import gr.dit.hua.Foodie.core.port.dto.PhoneNumberValidationResult;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(classes = {
        CacheConfig.class,
        PhoneValidationCacheTest.TestConfig.class
})
class PhoneValidationCacheTest {

    private static final String PHONE = "+306900000000";

    private static final String URL =
            "http://localhost:8081/api/v1/phone-numbers/"
                    + PHONE + "/validations";

    @Autowired
    private PhoneNumberPort phoneNumberPort;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private CaffeineCacheManager cacheManager;

    @Configuration
    static class TestConfig {

        @Bean
        RestTemplate restTemplate() {
            return mock(RestTemplate.class);
        }

        @Bean
        PhoneNumberPort phoneNumberPort(RestTemplate restTemplate) {
            return new PhoneNumberPortImpl(
                    restTemplate,
                    "http://localhost:8081",
                    0
            );
        }
    }

    private CaffeineCache cache() {
        return (CaffeineCache) cacheManager.getCache("phoneValidation");
    }

    @BeforeEach
    void setUp() {
        cache().clear();
        reset(restTemplate);

        PhoneNumberValidationResult result = new PhoneNumberValidationResult(PHONE, true, "mobile", PHONE);
        when(restTemplate.getForEntity(URL, PhoneNumberValidationResult.class)).thenReturn(ResponseEntity.ok(result));
    }

    @AfterEach
    void cleanUp() {
        cache().getNativeCache()
                .policy().expireAfterWrite().orElseThrow()
                .setExpiresAfter(Duration.ofSeconds(60));

        cache().clear();
    }

    /**
     * Verifies that the configured TTL is 60 seconds.
     */
    @Test
    void cacheHasExpectedTtl() {
        long ttl = cache().getNativeCache()
                .policy().expireAfterWrite().orElseThrow()
                .getExpiresAfter(TimeUnit.SECONDS);

        assertEquals(60, ttl);
    }

    /**
     * Verifies that repeated requests use the cached result.
     */
    @Test
    void repeatedValidationUsesCache() {
        var first = phoneNumberPort.validate(PHONE);
        var second = phoneNumberPort.validate(PHONE);

        assertEquals(first, second);

        verify(restTemplate, times(1))
                .getForEntity(URL, PhoneNumberValidationResult.class);
    }

    /**
     * Verifies that an expired entry causes another HTTP request.
     */
    @Test
    void expiredEntryTriggersNewRequest() {
        phoneNumberPort.validate(PHONE);

        // Force expiration without waiting 60 seconds.
        cache().getNativeCache()
                .policy().expireAfterWrite().orElseThrow()
                .setExpiresAfter(Duration.ZERO);

        phoneNumberPort.validate(PHONE);

        verify(restTemplate, times(2))
                .getForEntity(URL, PhoneNumberValidationResult.class);
    }
}