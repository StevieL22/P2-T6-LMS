/// <reference types="cypress" />

// A module (not a global script), so helper names never clash with other teams' specs.
export {};

// M5 private Trainer Feedback, end to end:
//   trainer requests feedback -> learner answers -> trainer sees ANONYMOUS results -> admin sees insights (with names);
//   a learner cannot open the trainer results or the admin insights (403 message in the UI and from the API).
// Real mode (default): backend freshly seeded with DOCS/m5-demo/m5-demo-seed.sql, frontend NEXT_PUBLIC_USE_MOCKS=false.
//   npx cypress run --spec "cypress/e2e/reviews/review-trainer-feedback.cy.ts"   (API elsewhere: --expose M5_API=http://localhost:8081)
// Mock mode: npx cypress run --spec "cypress/e2e/reviews/review-trainer-feedback.cy.ts" --expose M5_MODE=mock

const PASSWORD = "ReviewDemo2026!";
const API = (Cypress.expose("M5_API") as string | undefined) ?? "http://localhost:8080";
const mockMode = Cypress.expose("M5_MODE") === "mock";
const SLOW = { timeout: 30000 };

function signIn(email: string) {
    cy.contains("h2", "Sign in to continue", SLOW).should("be.visible");
    cy.get("#review-signin-email").clear().type(email);
    cy.get("#review-signin-password").clear().type(PASSWORD, { log: false });
    cy.contains("button", "Sign in").click();
    cy.get("[data-testid=signed-in-user]", SLOW).should("be.visible");
}

function logOut() {
    cy.contains("button", "Log out").click();
    cy.location("pathname", SLOW).should("eq", "/auth");
}

function viewAs(role: "Learner" | "Trainer" | "Admin") {
    cy.get("[role=group][aria-label='View as']").contains("button", role).click();
}

// ---------- the steps, shared by both modes ----------

function trainerRequestsFeedback() {
    cy.contains("h1", "My teaching feedback", SLOW);
    cy.contains("article", "Spring Boot APIs").within(() => {
        cy.contains("button", "Request feedback").click();
        cy.get("textarea").type("How is the API part going?");
        cy.contains("button", "Send request").click();
    });
    cy.contains("Feedback requested for Spring Boot APIs. Its learners have been notified.", SLOW);
    cy.contains("article", "Spring Boot APIs").should("contain", "Feedback request open");
    cy.get("article[aria-label='Feedback request 9301']").should("contain", "4.3").and("contain", "4 responses");
    cy.get("article[aria-label='Feedback request 9302']").should("contain", "Waiting for more responses (0/3)");
    cy.screenshot("tf-01-trainer-requests-feedback");
}

function learnerAnswers() {
    cy.contains("section", "Feedback requests", SLOW).within(() => {
        cy.get("article").should("have.length", 2);
        cy.contains("article", "Java Fundamentals").contains("a", "Give feedback").click();
    });
    cy.contains("h1", "Rate the teaching in Java Fundamentals", SLOW);
    cy.contains("button", "Send feedback").should("be.disabled");
    cy.get("[role=radiogroup][aria-label='Overall'] [aria-label='4 stars']").click();
    cy.get("[role=radiogroup][aria-label='Clarity'] [aria-label='5 stars']").click();
    cy.get("[role=radiogroup][aria-label='Pace'] [aria-label='3 stars']").click();
    cy.get("#feedback-comment").type("The live coding helps a lot.");
    cy.get("[data-testid=feedback-comment-count]").should("contain", "28 / 1000");
    cy.screenshot("tf-02-learner-feedback-form");
    cy.contains("button", "Send feedback").click();
    cy.contains("Thanks, your feedback is anonymous to your trainer.", SLOW);
    cy.contains("a", "Back to my reviews").click();
    cy.contains("section", "Feedback requests", SLOW).contains("article", "Java Fundamentals").should("contain", "Answered - thank you");
}

function learnerIsBlocked() {
    cy.visit("/reviews/teaching");
}

function trainerSeesAnonymousResults() {
    cy.contains("h1", "My teaching feedback", SLOW);
    cy.get("article[aria-label='Feedback request 9302']").should("contain", "Waiting for more responses (1/3)")
        .and("not.contain", "Leo");
    cy.get("article[aria-label='Feedback request 9301']").within(() => {
        cy.get("[aria-label='Clarity: 4.5 out of 5']").should("exist");
        cy.get("ul[aria-label='Anonymous comments'] li").should("have.length", 3);
        cy.root().should("not.contain", "Mia").and("not.contain", "Noah").and("not.contain", "Raj");
    });
    cy.screenshot("tf-03-trainer-anonymous-results");
}

function adminSeesInsights() {
    cy.contains("h1", "Trainer insights", SLOW);
    cy.get("table[aria-label='Trainer insights'] tbody tr", SLOW).should("have.length", 2).first().within(() => {
        cy.contains("a", "Omar Okafor");
        cy.contains("Needs attention");
        cy.get("[aria-label='Overall average 2.7']").should("exist");
    });
    cy.get("[aria-label='Needs attention: 1']").should("exist");
    cy.contains("button", /delete|edit/i).should("not.exist");
    cy.screenshot("tf-04-admin-trainer-insights");
    cy.get("label").contains("Flagged only").click();
    cy.get("table[aria-label='Trainer insights'] tbody tr").should("have.length", 1);
    cy.contains("a", "Omar Okafor").click();
    cy.contains("h1", "Omar Okafor", SLOW);
    cy.get("table[aria-label='Answers to request 9303']").should("contain", "Leo Learner").and("contain", "Mia Moreno");
    cy.screenshot("tf-05-admin-trainer-detail", { capture: "viewport" });
}

// ---------- real backend (JWT per login) ----------

(mockMode ? describe.skip : describe)("M5 trainer feedback - real backend", () => {
    it("trainer requests feedback on a course", () => {
        cy.visit("/reviews/teaching");
        signIn("tara.trainer@m5.demo");
        trainerRequestsFeedback();
        logOut();
    });

    it("learner answers, then cannot open results or insights (UI + API 403)", () => {
        cy.visit("/reviews");
        signIn("leo.learner@m5.demo");
        learnerAnswers();
        learnerIsBlocked();
        cy.contains("Your role cannot open this page.", SLOW);
        cy.visit("/reviews/insights"); // still signed in: the token is kept in sessionStorage
        cy.contains("Your role cannot open this page.", SLOW);
        cy.screenshot("tf-06-learner-blocked");
        cy.request("POST", `${API}/api/v1/auth/login`, { email: "leo.learner@m5.demo", password: PASSWORD })
            .its("body.accessToken").then((token) => {
                const headers = { Authorization: `Bearer ${token}` };
                cy.request({ url: `${API}/api/v1/trainer-feedback/admin/insights`, headers, failOnStatusCode: false })
                    .its("status").should("eq", 403);
                cy.request({ url: `${API}/api/v1/trainer-feedback/trainer/requests/9301/results`, headers, failOnStatusCode: false })
                    .its("status").should("eq", 403);
                cy.request({ method: "POST", url: `${API}/api/v1/trainer-feedback/learner/requests/9302/responses`, headers,
                    body: { overall: 5 }, failOnStatusCode: false }).its("body.code").should("eq", "DUPLICATE_FEEDBACK");
            });
        cy.request({ url: `${API}/api/v1/trainer-feedback/admin/insights`, failOnStatusCode: false }).its("status").should("eq", 401);
    });

    it("trainer sees only anonymous results", () => {
        cy.visit("/reviews/teaching");
        signIn("tara.trainer@m5.demo");
        trainerSeesAnonymousResults();
        logOut();
    });

    it("admin sees trainer insights with the Needs attention flag and learner names", () => {
        cy.visit("/reviews/insights");
        signIn("ada.admin@m5.demo");
        adminSeesInsights();
    });
});

// ---------- mock mode (View-as toggle, no backend) ----------

(mockMode ? describe : describe.skip)("M5 trainer feedback - mock mode", { testIsolation: false }, () => {
    it("trainer requests feedback on a course", () => {
        cy.visit("/reviews/teaching");
        cy.contains("button", "Reset demo data").click();
        viewAs("Trainer");
        trainerRequestsFeedback();
    });

    it("learner answers, then cannot open results or insights", () => {
        viewAs("Learner");
        cy.visit("/reviews");
        learnerAnswers();
        learnerIsBlocked();
        cy.contains("Your role cannot open this page.");
        cy.visit("/reviews/insights");
        cy.contains("Your role cannot open this page.");
    });

    it("trainer sees only anonymous results", () => {
        viewAs("Trainer");
        cy.visit("/reviews/teaching");
        trainerSeesAnonymousResults();
    });

    it("admin sees trainer insights", () => {
        viewAs("Admin");
        cy.visit("/reviews/insights");
        adminSeesInsights();
    });
});
