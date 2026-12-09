package com.carsharing.reviews.infrastructure.config;

import com.carsharing.reviews.application.config.ReviewProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ReviewProperties.class)
public class ReviewsConfig {
}
