package com.revature.lms.review.trainerfeedback.integration;

import com.revature.lms.review.ReviewH2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

/** The trainer feedback flow on H2 (always runs). */
class TrainerFeedbackFlowH2IntegrationTest extends TrainerFeedbackFlowScenario {

    @Autowired
    private DataSource dataSource;

    @Override
    protected void ensureForeignTables() {
        new ResourceDatabasePopulator(new ClassPathResource(ReviewH2.FOREIGN_TABLES_SQL.substring(1))).execute(dataSource);
    }
}
