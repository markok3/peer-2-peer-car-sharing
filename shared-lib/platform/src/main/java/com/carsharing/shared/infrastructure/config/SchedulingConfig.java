package com.carsharing.shared.infrastructure.config;

import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on {@code @Scheduled} jobs (for example Booking's request expiry). Technical only; the jobs live in their
 * modules.
 * <p>
 * Every job also carries {@code @SchedulerLock(name = "<module>.<Job>")} (migration step 3): with two instances of a
 * deployable, a job runs on one of them at a time. The lock is a row in {@code public.shedlock}, timed by the
 * database's clock; {@code lockAtMostFor} only frees a lock whose instance died mid-run, so each job sets it well
 * above its usual run time.
 */
@Configuration
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
public class SchedulingConfig {

    @Bean
    LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .withTableName("public.shedlock")
                .usingDbTime()
                .build());
    }
}
