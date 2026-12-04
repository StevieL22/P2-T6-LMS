/// <reference types="cypress" />

describe("M3 content against the demo backend", () => {
  it("creates and reorders trainer content, then completes a lesson as the learner", function () {
    cy.env(["m3CourseId", "m3TrainerPassword", "m3LearnerPassword"], { log: false }).then((env) => {
      if (!env.m3CourseId || !env.m3TrainerPassword || !env.m3LearnerPassword) {
        this.skip();
        return;
      }

      const courseId = String(env.m3CourseId);
      const moduleTitle = `Browser module ${Date.now()}`;
      const lessonTitle = `${moduleTitle} required lesson`;
      const optionalTitle = `${moduleTitle} optional lesson`;

      cy.visit(`/trainer/courses/${courseId}/content`);
      cy.get('input[name="secret"]').type(String(env.m3TrainerPassword), { log: false });
      cy.contains("button", "Open course").click();
      cy.contains("button", "Add module").click();
      cy.get('input[name="title"]').type(moduleTitle);
      cy.contains("button", "Save module").click();
      cy.contains('[role="status"]', "Module saved.");

      cy.contains("article", moduleTitle).within(() => cy.contains("button", "Add lesson").click());
      cy.get('input[name="title"]').type(lessonTitle);
      cy.get('textarea[name="content"]').type("This lesson was created through the real API.");
      cy.contains("button", "Save lesson").click();
      cy.contains('[role="status"]', "Lesson saved.");

      cy.contains("article", moduleTitle).within(() => cy.contains("button", "Add lesson").click());
      cy.get('input[name="title"]').type(optionalTitle);
      cy.get('input[name="required"]').uncheck();
      cy.contains("button", "Save lesson").click();
      cy.contains('[role="status"]', "Lesson saved.");

      cy.get(`button[aria-label="Move ${optionalTitle} up"]`).click();
      cy.contains('[role="status"]', "Lessons reordered.");
      cy.contains("article", moduleTitle).find("h3").first().should("have.text", optionalTitle);

      cy.contains("h3", lessonTitle).parent().within(() => cy.contains("button", "Add resource").click());
      cy.get('input[name="title"]').type("Accessibility reference");
      cy.get('input[name="resourceUrl"]').type("https://www.w3.org/WAI/");
      cy.contains("button", "Save resource").click();
      cy.contains('[role="status"]', "Resource saved.");

      cy.visit(`/learn/courses/${courseId}`);
      cy.get('input[name="secret"]').type(String(env.m3LearnerPassword), { log: false });
      cy.contains("button", "Open course").click();
      cy.contains("button", lessonTitle).click();
      cy.contains("a", "Accessibility reference").should("have.attr", "href", "https://www.w3.org/WAI/");
      cy.contains("button", "Start lesson").click();
      cy.contains("button", lessonTitle).should("contain.text", "In progress");
      cy.contains("button", "Mark complete").click();
      cy.contains("p", "Lesson complete").should("be.visible");
      cy.contains("button", lessonTitle).should("contain.text", "Completed");

      cy.reload();
      cy.get('input[name="secret"]').type(String(env.m3LearnerPassword), { log: false });
      cy.contains("button", "Open course").click();
      cy.contains("button", lessonTitle).should("contain.text", "Completed");
    });
  });
});
