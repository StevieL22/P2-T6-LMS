package com.revature.lms.review.integration;

import com.revature.lms.review.ReviewH2;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;

/** The full review flow on H2 (always runs). */
class ReviewFlowH2IntegrationTest extends ReviewFlowScenario {

    @Autowired
    private DataSource dataSource;

    @Override
    protected void ensureForeignTables() {
        new ResourceDatabasePopulator(new ClassPathResource(ReviewH2.FOREIGN_TABLES_SQL.substring(1))).execute(dataSource);
    }
}
