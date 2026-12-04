/// <reference types="cypress" />

// M5 Assessment Management - end-to-end in MOCK mode (NEXT_PUBLIC_USE_MOCKS=true, the dev default), so it needs
// only `npm run dev` - no backend. The mock keeps its data in the browser's memory and a full page load resets it,
// so after the first visit the tests move around by clicking links, like a real user.
// Run: npm run dev   (in one terminal)   then   npx cypress run --spec cypress/e2e/assessments.cy.ts

const QUIZ_TITLE = "E2E Java Quiz";

/** The dev server compiles each page on its first visit, which can take longer than Cypress's 4 s default. */
const PAGE = { timeout: 30_000 };

function viewAs(role: "Trainer" | "Learner") {
    cy.contains("button", role).click().should("have.attr", "aria-pressed", "true");
}

function openAllQuizzes() {
    cy.contains("a", "All quizzes").click();
    cy.location("pathname", PAGE).should("eq", "/assessments");
    cy.contains("h1", "Assessments", PAGE).should("be.visible");
}

describe("M5 assessments - trainer builds a quiz, learner takes it, trainer sees the attempt", () => {
    beforeEach(() => {
        cy.visit("/assessments", { onBeforeLoad: (win) => win.localStorage.clear() });
        cy.contains("h1", "Assessments", PAGE).should("be.visible");
    });

    it("runs the whole flow", () => {
        // ---- Trainer: create a draft quiz
        viewAs("Trainer");
        cy.get("select[aria-label='Course']").should("have.value", "1");
        cy.contains("a", "New quiz").click();
        cy.contains("h1", "New quiz", PAGE).should("be.visible");

        cy.get("label").contains("Title").invoke("attr", "for").then((id) => cy.get(`#${id}`).type(QUIZ_TITLE));
        cy.get("fieldset").contains("legend", "Question 1").parent().within(() => {
            cy.get("label").contains("Prompt").invoke("attr", "for").then((id) =>
                cy.get(`#${id}`).type("Which type holds whole numbers?"));
            cy.get("input[aria-label='Option 1']").type("int");
            cy.get("input[aria-label='Option 2']").type("String");
            cy.get("input[aria-label='Option 1 is correct']").check();
        });
        cy.contains("button", "Create quiz").click();

        // ---- Trainer: the new draft opens; publish it
        cy.contains("h1", QUIZ_TITLE, PAGE).should("be.visible");
        cy.contains("Draft").should("be.visible");
        cy.contains("button", "Publish").click();
        cy.contains("Published").should("be.visible");

        // ---- Learner: finds it in the course list and takes it
        openAllQuizzes();
        viewAs("Learner");
        cy.contains("a", QUIZ_TITLE).click();
        cy.contains("h1", QUIZ_TITLE, PAGE).should("be.visible");
        cy.contains("a", "Start quiz").click();

        cy.contains("Attempt 1 of 1", PAGE).should("be.visible");
        cy.get("[role='radiogroup']").first().within(() => cy.contains("label", "int").click());
        cy.contains("1 of 1 answered").should("be.visible");
        cy.contains("button", "Submit answers").click();

        cy.get("section[aria-label='Result']").within(() => {
            cy.contains("100%").should("be.visible");
            cy.contains("Passed").should("be.visible");
            cy.contains("Correct").should("be.visible");
        });

        // ---- Learner: the attempt is in the history; no attempts left
        cy.contains("a", "Back to quiz").click();
        cy.get("section[aria-label='My attempts']", PAGE).within(() => {
            cy.contains("100%").should("be.visible");
        });
        cy.contains("No attempts left").should("be.visible");
        cy.contains("a", "Start quiz").should("not.exist");

        // ---- Trainer: sees the learner's attempt
        openAllQuizzes();
        viewAs("Trainer");
        cy.contains("a", QUIZ_TITLE).click();
        cy.contains("a", "View attempts", PAGE).click();
        cy.get("table", PAGE).within(() => {
            cy.contains("th", "Learner").should("be.visible");
            cy.get("tbody tr").should("have.length", 1).first().should("contain.text", "100%");
        });
    });

    it("never shows learners which option is correct", () => {
        viewAs("Trainer");
        cy.contains("a", "Java Basics Quiz", PAGE).click();
        cy.get("[title='Right answer']", PAGE).should("have.length.greaterThan", 0);   // the trainer sees the marks

        openAllQuizzes();
        viewAs("Learner");
        cy.contains("a", "Java Basics Quiz").click();
        cy.contains("h1", "Java Basics Quiz", PAGE).should("be.visible");
        cy.get("[title='Right answer']").should("not.exist");
    });
});
