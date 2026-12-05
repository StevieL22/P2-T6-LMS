/// <reference types="cypress" />

describe("LMS Frontend Setup", () => {
  it("opens the LMS sign-in screen from the home route", () => {
    cy.visit("/");

    cy.location("pathname").should("eq", "/auth");
    cy.contains('[role="tab"]', "Sign in").should("be.visible").and("have.attr", "aria-selected", "true");
  });
});
