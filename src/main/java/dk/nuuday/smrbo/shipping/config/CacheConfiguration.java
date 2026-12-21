package dk.nuuday.smrbo.shipping.config;


import dk.nuuday.smrbo.platform.caching.CacheConfigurationHelper;
import io.micrometer.core.instrument.Tag;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.metrics.cache.CacheMetricsRegistrar;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "hazelcast")
@RequiredArgsConstructor
public class CacheConfiguration {

    private final CacheMetricsRegistrar cacheMetricsRegistrar;
    private final CacheManager cacheManager;
    private final CacheConfigurationHelper instance;

    @PostConstruct
    public void configureCaches() {
        addCache("item_metadata", 86400);
        addCache("store", 3600);
        addCache("stores", 3600);
    }

    private void addCache(final String cacheName, final Integer cacheTtl) {
        instance.addCache(cacheName, cacheTtl, 200);
        this.cacheMetricsRegistrar.bindCacheToRegistry(cacheManager.getCache(cacheName), Tag.of("cacheManager", "cacheManager"));
    }
}
