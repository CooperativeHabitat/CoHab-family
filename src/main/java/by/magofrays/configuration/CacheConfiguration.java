package by.magofrays.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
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

import java.time.temporal.ChronoUnit;

@Configuration
@EnableCaching
public class CacheConfiguration {

    @Value("${redis.cache.ttl}")
    private String ttl;

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory cf) {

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
                .entryTtl(DurationStyle.detectAndParse(ttl, ChronoUnit.SECONDS))
                .disableCachingNullValues();

        return RedisCacheManager.builder(cf)
                .cacheDefaults(cfg)
                .transactionAware()
                .build();
    }
}
