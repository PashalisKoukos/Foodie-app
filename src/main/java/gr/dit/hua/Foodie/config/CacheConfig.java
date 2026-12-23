package gr.dit.hua.Foodie.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Configures the local cache used for phone validation results.
 * Entries expire after a write and the size limit bounds memory usage.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    /**
     * Creates the cache manager for the phone validation cache.
     *
     * @return the configured Caffeine cache manager
     */
    @Bean
    public CaffeineCacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager("phoneValidation");

        // Expiration is measured from the write, so reads do not extend the TTL.
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(Duration.ofSeconds(60)));

        return manager;
    }
}
