package com.dms.store.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.*;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Duration;

@Configuration
class KafkaTopicConfig {
    @Bean public NewTopic storeEvents() {
        return TopicBuilder.name("dms.store.events").partitions(10).replicas(1).build();
    }
    @Bean public NewTopic storeNotified() {
        return TopicBuilder.name("dms.store.notified").partitions(20).replicas(1).build();
    }
}

@Configuration
class CacheConfig {
    @Bean
    public CacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(5))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer()));

        return RedisCacheManager.builder(factory)
                .cacheDefaults(config)
                .withCacheConfiguration("stores",
                        config.entryTtl(Duration.ofMinutes(10)))
                .withCacheConfiguration("zones",
                        config.entryTtl(Duration.ofMinutes(30)))
                .build();
    }
}

@Configuration
@OpenAPIDefinition(
    info = @Info(title = "DMS Store Service API", version = "v1.0",
                 description = "Manages store locations, delivery zones, and store staff"),
    servers = @Server(url = "/api/v1")
)
@SecurityScheme(name = "Bearer", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class OpenApiConfig {}
