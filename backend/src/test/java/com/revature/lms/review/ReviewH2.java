package com.revature.lms.review;

/**
 * Shared H2 settings for review tests (same style as M1's tests): an in-memory database in
 * PostgreSQL mode with the "monolith" schema, tables built from the entities, Flyway off.
 * Each test class passes its own database name so test classes never share data.
 */
public final class ReviewH2 {

    public static final String DRIVER = "spring.datasource.driver-class-name=org.h2.Driver";
    public static final String USER = "spring.datasource.username=sa";
    public static final String PASSWORD = "spring.datasource.password=";
    public static final String DDL = "spring.jpa.hibernate.ddl-auto=create-drop";
    public static final String SCHEMA = "spring.jpa.properties.hibernate.default_schema=monolith";
    public static final String FLYWAY_OFF = "spring.flyway.enabled=false";
    public static final String SQL_INIT_OFF = "spring.sql.init.mode=never";

    /** Same test secret/issuer as M1's tests (Base64 of 32 bytes). */
    public static final String JWT_SECRET = "app.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    public static final String JWT_ISSUER = "app.security.jwt.issuer=https://lms.revature.com";
    public static final String JWT_EXPIRATION = "app.security.jwt.expiration=PT15M";
    public static final String CORS = "app.cors.allowed-origins=http://localhost:3000";
    public static final String LOGIN_ATTEMPTS = "app.security.login.max-failed-attempts=5";
    public static final String LOCKOUT = "app.security.login.lockout-duration=PT15M";

    /** Script that creates the other modules' tables (course, enrollment) my gateways read. */
    public static final String FOREIGN_TABLES_SQL = "/review/foreign-tables.sql";

    public static String url(String databaseName) {
        return "spring.datasource.url=jdbc:h2:mem:" + databaseName
                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith";
    }

    private ReviewH2() {
    }
}
