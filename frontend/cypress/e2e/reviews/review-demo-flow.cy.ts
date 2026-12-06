/// <reference types="cypress" />

// A module (not a global script), so helper names never clash with other teams' specs (e.g. m3-content signIn).
export {};

// M5 demo flow against the REAL backend with real M1 logins (JWT per login, no role toggle).
// Needs: backend seeded with DOCS/m5-demo/m5-demo-seed.sql (fresh), frontend with NEXT_PUBLIC_USE_MOCKS=false.
// Run:  npx cypress run --spec "cypress/e2e/reviews/**"          (mock-mode spec skips itself)
// The tests run in order and build on each other (learner -> admin -> public page -> trainer).

const PASSWORD = "ReviewDemo2026!";
const API = "http://localhost:8080";
const realMode = Cypress.expose("M5_MODE") !== "mock";
/** first look after a page load or login: dev-mode route compile + BCrypt-12 login can take a few seconds */
const SLOW = { timeout: 30000 };

function signIn(email: string) {
    cy.contains("h2", "Sign in to continue", SLOW).should("be.visible");
    cy.get("#review-signin-email").clear().type(email);
    cy.get("#review-signin-password").clear().type(PASSWORD, { log: false });
    cy.contains("button", "Sign in").click();
    cy.get("[data-testid=signed-in-user]", SLOW).should("be.visible");
}

function logOut() {
    // develop's shared header (AuthenticatedNav) logs out and goes to /auth; come back to the reviews
    cy.contains("button", "Log out").click();
    cy.location("pathname", SLOW).should("eq", "/auth");
    cy.visit("/reviews");
    cy.contains("h2", "Sign in to continue", SLOW).should("be.visible");
}

function apiToken(email: string) {
    return cy.request("POST", `${API}/api/v1/auth/login`, { email, password: PASSWORD })
        .its("body.accessToken");
}

(realMode ? describe : describe.skip)("M5 reviews - live demo flow (real backend)", () => {
    it("learner sees the courses to review, the in-progress one greyed out, and writes a review", () => {
        cy.visit("/reviews");
        signIn("leo.learner@m5.demo");
        cy.get("[data-testid=signed-in-user]").should("contain", "Leo Learner").and("contain", "LEARNER");

        cy.contains("section", "Courses you can review", SLOW).within(() => {
            cy.get("article").should("have.length", 2);
            cy.contains("article", "React Basics").should("contain", "Trainer: Omar O.");
            cy.contains("article", "Java Fundamentals").should("contain", "Trainer: Tara T.").and("contain", "Completed");
        });
        cy.contains("section", "Still in progress")
            .contains("article", "Spring Boot APIs")
            .should("contain", "Finish the course to leave a review")
            .find("a").should("not.exist");
        cy.screenshot("01-learner-courses-you-can-review");

        cy.contains("section", "Courses you can review").contains("article", "Java Fundamentals").contains("a", "Write a review").click();
        cy.location("search").should("eq", "?enrolmentId=9201");
        cy.contains("h1", "Java Fundamentals", SLOW);
        cy.contains("button", "Submit review").should("be.disabled");
        cy.get("[role=radio][aria-label='4 stars']").click();
        cy.contains("button", "Submit review").should("be.enabled");
        cy.get("#review-comment").type("Clear explanations and useful labs, a bit fast at the end.");
        cy.get("[data-testid=comment-count]").should("contain", "58 / 1000");
        cy.screenshot("02-learner-review-form");
        cy.contains("button", "Submit review").click();

        cy.location("pathname", SLOW).should("eq", "/reviews");
        cy.contains("Thanks! Your review of Java Fundamentals is pending approval.").should("be.visible");
        cy.contains("section", "Already reviewed").contains("article", "Java Fundamentals").should("contain", "Pending");
        cy.contains("section", "Courses you can review").find("article").should("have.length", 1);
        cy.screenshot("03-learner-review-pending");
        logOut();
    });

    it("a duplicate review is blocked (page message + API 409) and an unfinished course is 403", () => {
        cy.visit("/reviews/new?enrolmentId=9201");
        signIn("leo.learner@m5.demo");
        cy.contains("You have already reviewed Java Fundamentals.", SLOW).should("be.visible");
        cy.contains("a", "See or edit your review").should("have.attr", "href", "/reviews");
        cy.screenshot("04-duplicate-blocked");

        apiToken("leo.learner@m5.demo").then((token) => {
            const auth = { Authorization: `Bearer ${token}` };
            const body = { rating: 5, comment: "Trying to review the same course twice." };
            cy.request({ method: "POST", url: `${API}/api/v1/enrolments/9201/reviews`, headers: auth, body, failOnStatusCode: false })
                .then((res) => {
                    expect(res.status).to.eq(409);
                    expect(res.body.code).to.eq("DUPLICATE_REVIEW");
                });
            cy.request({ method: "POST", url: `${API}/api/v1/enrolments/9202/reviews`, headers: auth, body, failOnStatusCode: false })
                .then((res) => {
                    expect(res.status).to.eq(403);
                    expect(res.body.code).to.eq("ENROLMENT_NOT_COMPLETED");
                });
        });
    });

    it("a learner cannot open the admin moderation page (UI message + API 403)", () => {
        cy.visit("/reviews/moderation");
        signIn("leo.learner@m5.demo");
        cy.contains("Your role cannot open this page.", SLOW).should("be.visible");
        cy.contains("button", "Approve").should("not.exist");
        cy.screenshot("05-learner-blocked-from-moderation");
        apiToken("leo.learner@m5.demo").then((token) => {
            cy.request({ url: `${API}/api/v1/reviews/moderation`, headers: { Authorization: `Bearer ${token}` }, failOnStatusCode: false })
                .then((res) => {
                    expect(res.status).to.eq(403);
                    expect(res.body.code).to.eq("ACCESS_DENIED");
                });
        });
        cy.request({ url: `${API}/api/v1/reviews/moderation`, failOnStatusCode: false }).then((res) => {
            expect(res.status).to.eq(401);
            expect(res.body.code).to.eq("UNAUTHENTICATED");
        });
    });

    it("admin approves the learner's review and rejects a spam review with a reason", () => {
        cy.visit("/reviews/moderation");
        signIn("ada.admin@m5.demo");
        cy.contains("h1", "Review moderation", SLOW);
        cy.get("[aria-label='Pending: 4']").should("be.visible");
        cy.screenshot("06-admin-queue");

        cy.get("article[aria-label='Review of Java Fundamentals by Leo L.']").within(() => {
            cy.contains("Clear explanations and useful labs");
            cy.contains("button", "Approve").click();
        });
        cy.contains("Approved Leo L.'s review of Java Fundamentals.").should("be.visible");
        cy.get("[aria-label='Pending: 3']").should("be.visible");

        cy.get("article[aria-label='Review of Spring Boot APIs by Noah N.']").within(() => {
            cy.contains("button", "Reject").click();
            cy.get("#reject-reason").type("Advertising is not allowed in reviews.");
            cy.contains("button", "Confirm reject").click();
        });
        cy.contains("Rejected Noah N.'s review of Spring Boot APIs.").should("be.visible");
        cy.get("[aria-label='Rejected: 1']").should("be.visible");
        cy.contains("button", "Rejected").click();
        cy.contains("article", "Spring Boot APIs").should("contain", "Advertising is not allowed in reviews.");
        cy.screenshot("07-admin-after-moderation");
        logOut();
    });

    it("the public course page shows the approved review with the new average", () => {
        cy.visit("/reviews/course/9101");
        cy.contains("h1", "Java Fundamentals", SLOW);
        cy.get("[data-testid=average-rating]").should("have.text", "4.5");
        cy.get("[data-testid=review-count]").should("have.text", "2 reviews");
        cy.get("[aria-label='4 stars: 1']").should("exist");
        cy.get("[aria-label='5 stars: 1']").should("exist");
        cy.get("article[aria-label='Review by Leo L.']").should("contain", "Clear explanations and useful labs");
        cy.contains("button", "Lowest").click();
        cy.get("section[aria-label='Learner reviews'] article").first().should("have.attr", "aria-label", "Review by Leo L.");
        cy.screenshot("08-course-page-new-average");
    });

    it("the rejected learner sees the admin's reason", () => {
        cy.visit("/reviews");
        signIn("noah.learner@m5.demo");
        cy.contains("section", "Already reviewed", SLOW).contains("article", "Spring Boot APIs")
            .should("contain", "Rejected").and("contain", "Advertising is not allowed in reviews.");
        cy.screenshot("09-learner-sees-rejection-reason");
        logOut();
    });

    it("trainer sees feedback for their own courses only", () => {
        cy.visit("/reviews/trainer");
        signIn("tara.trainer@m5.demo");
        cy.contains("h1", "Feedback on my courses", SLOW);
        cy.contains("a", "Java Fundamentals").should("contain", "4.5").and("contain", "2 reviews");
        cy.contains("a", "Spring Boot APIs").should("contain", "0 reviews");
        cy.contains("a", "React Basics").should("not.exist");
        cy.screenshot("10-trainer-own-courses");
        cy.contains("a", "Java Fundamentals").click();
        cy.contains("h1", "Java Fundamentals", SLOW);
        cy.get("article[aria-label='Review by Leo L.']").should("exist");
        cy.screenshot("11-trainer-course-feedback");
        logOut();

        cy.visit("/reviews/trainer/9103");
        signIn("tara.trainer@m5.demo");
        cy.contains("You can only see feedback for your own courses.", SLOW).should("be.visible");
        cy.screenshot("12-trainer-blocked-other-course");
    });
});
