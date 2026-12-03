package com.portfolio.qainference.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Enables Spring Data MongoDB repositories only when MongoTemplate is present,
 * keeping @WebMvcTest slices lightweight and isolated.
 */
@Configuration
@ConditionalOnBean(MongoTemplate.class)
@EnableMongoRepositories(basePackages = "com.portfolio.qainference.repository")
public class MongoConfig {
}
