package com.quickbill.config;

import com.quickbill.product.dto.ProductResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, ProductResponse> productRedisTemplate(
            RedisConnectionFactory connectionFactory) {

        RedisTemplate<String, ProductResponse> template =
                new RedisTemplate<>();

        RedisTemplate<String, ProductResponse> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // String serializer for keys
        template.setKeySerializer(new StringRedisSerializer());

        // JSON serializer for ProductResponse values
        template.setValueSerializer(
                new GenericJackson2JsonRedisSerializer());

        template.setValueSerializer(new JacksonJsonRedisSerializer<>(ProductResponse.class));
        template.afterPropertiesSet();

        return template;
    }
}

