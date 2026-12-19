package by.magofrays.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.convert.DurationUnit;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

@Configuration
@EnableCaching
@EnableConfigurationProperties(CacheConfiguration.CacheProperties.class)
public class CacheConfiguration {

    @ConfigurationProperties("redis.cache")
    public record CacheProperties(@DurationUnit(ChronoUnit.SECONDS) Duration ttl) {
    }

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory cf, CacheProperties properties) {

        ObjectMapper mapper = new ObjectMapper();
        JacksonJsonRedisSerializer<Object> serializer =
                new JacksonJsonRedisSerializer<>(mapper, Object.class);

        RedisCacheConfiguration cfg = RedisCacheConfiguration.defaultCacheConfig()
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(serializer)
                )
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(new StringRedisSerializer())
                )
                .entryTtl(properties.ttl())
                .disableCachingNullValues();

        return RedisCacheManager.builder(cf)
                .cacheDefaults(cfg)
                .transactionAware()
                .build();
    }
}
