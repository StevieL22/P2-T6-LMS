/// <reference types="cypress" />

// A module (not a global script), so helper names never clash with other teams' specs (e.g. m3-content signIn).
export {};

// Backup: the same demo flow in mock mode (NEXT_PUBLIC_USE_MOCKS=true, no backend), using the
// View-as toggle. State lives in sessionStorage, so this spec turns test isolation off.
// Run:  npx cypress run --spec "cypress/e2e/reviews/**" --expose M5_MODE=mock

const mockMode = Cypress.expose("M5_MODE") === "mock";

function viewAs(role: "Learner" | "Trainer" | "Admin") {
    cy.get("[role=group][aria-label='View as']").contains("button", role).click();
}

(mockMode ? describe : describe.skip)("M5 reviews - demo flow in mock mode", { testIsolation: false }, () => {
    it("starts from fresh demo data", () => {
        cy.visit("/reviews");
        cy.contains("Demo data").should("be.visible");
        cy.contains("button", "Reset demo data").click();
        viewAs("Learner");
        cy.contains("section", "Still in progress").should("contain", "Finish the course to leave a review");
        cy.screenshot("mock-01-learner-home");
    });

    it("learner writes a review; a duplicate is blocked", () => {
        cy.contains("section", "Courses you can review").contains("article", "Java Fundamentals").contains("a", "Write a review").click();
        cy.contains("button", "Submit review").should("be.disabled");
        cy.get("[role=radio][aria-label='4 stars']").click();
        cy.get("#review-comment").type("Clear explanations and useful labs, a bit fast at the end.");
        cy.contains("button", "Submit review").click();
        cy.contains("Thanks! Your review of Java Fundamentals is pending approval.");
        cy.visit("/reviews/new?enrolmentId=9201");
        cy.contains("You have already reviewed Java Fundamentals.");
        cy.visit("/reviews/moderation");
        cy.contains("Your role cannot open this page.");
    });

    it("admin approves it and rejects the spam review", () => {
        viewAs("Admin");
        cy.contains("a", "Moderation").click();
        cy.get("article[aria-label='Review of Java Fundamentals by Leo L.']").contains("button", "Approve").click();
        cy.contains("Approved Leo L.'s review of Java Fundamentals.");
        cy.get("article[aria-label='Review of Spring Boot APIs by Noah N.']").within(() => {
            cy.contains("button", "Reject").click();
            cy.get("#reject-reason").type("Advertising is not allowed in reviews.");
            cy.contains("button", "Confirm reject").click();
        });
        cy.contains("Rejected Noah N.'s review of Spring Boot APIs.");
        cy.screenshot("mock-02-admin-after-moderation");
    });

    it("course page average updates; trainer sees own courses only", () => {
        cy.visit("/reviews/course/9101");
        cy.get("[data-testid=average-rating]").should("have.text", "4.5");
        cy.get("article[aria-label='Review by Leo L.']").should("exist");
        viewAs("Trainer");
        cy.visit("/reviews/trainer");
        cy.contains("a", "Java Fundamentals").should("contain", "4.5");
        cy.contains("a", "React Basics").should("not.exist");
        cy.screenshot("mock-03-trainer");
    });
});
