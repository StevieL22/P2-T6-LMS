// In-memory stand-in for the M4 backend, used only when NEXT_PUBLIC_M4_MOCK=true.
// It follows the same rules as the design doc (409 duplicate enrolment, learners
// never see correct answers, max attempts, scoring) so the screens behave the same
// once the real endpoints are wired up. Data lives in sessionStorage per browser tab.
// The caller's role is the one picked on /login (m4DemoRole.ts, ADMIN by default), and the
// role rules match the backend: only learners enrol and take quizzes, only trainers/admins
// build and publish, and learners never see drafts or correct answers. In sample-data mode
// the trainer owns every course and there is one learner.

import { getDemoRole } from "./m4DemoRole";
import { M4ApiError } from "./m4Errors";
import type {
  AssessmentAttemptResponse,
  AssessmentResponse,
  AttemptResultResponse,
  CreateAssessmentRequest,
  EnrolmentResponse,
  AssessmentSummaryResponse,
  PageResponse,
  SubmitAttemptRequest,
} from "./m4Types";

interface MockCourse {
  id: number;
  title: string;
  published: boolean;
}

interface MockState {
  nextId: number;
  enrolments: EnrolmentResponse[];
  /** Stored with correct answers filled in; stripped before being returned. */
  assessments: AssessmentResponse[];
  attempts: AttemptResultResponse[];
}

const COURSES: MockCourse[] = [
  { id: 1, title: "Java Fundamentals", published: true },
  { id: 2, title: "Spring Boot Basics", published: true },
  { id: 3, title: "React Advanced (draft)", published: false },
];

/** The one learner sample-data mode signs in as (same id as the backend demo learner). */
export const MOCK_LEARNER_ID = 9002;
const mine = (e: EnrolmentResponse) => e.learnerId === MOCK_LEARNER_ID;

function seed(): MockState {
  return {
    nextId: 5000,
    enrolments: [
      {
        id: 501,
        learnerId: MOCK_LEARNER_ID,
        courseId: 1,
        courseTitle: "Java Fundamentals",
        status: "ACTIVE",
        enrolledAt: "2026-12-01T14:00:00Z",
        completedAt: null,
      },
      // Other learners on course 1, so the trainer's enrolment list has something to show.
      {
        id: 502, learnerId: 9004, courseId: 1, courseTitle: "Java Fundamentals",
        status: "ACTIVE", enrolledAt: "2026-12-02T09:30:00Z", completedAt: null,
      },
      {
        id: 503, learnerId: 9005, courseId: 1, courseTitle: "Java Fundamentals",
        status: "COMPLETED", enrolledAt: "2026-11-20T10:00:00Z", completedAt: "2026-12-03T16:45:00Z",
      },
    ],
    assessments: [
      {
        id: 77,
        courseId: 1,
        title: "Module 1 Quiz",
        description: "Covers variables and types",
        passMarkPercent: 70,
        timeLimitMinutes: 15,
        maxAttempts: 3,
        status: "PUBLISHED",
        questions: [
          {
            id: 901,
            text: "Which type holds whole numbers?",
            type: "SINGLE_CHOICE",
            points: 2,
            order: 1,
            options: [
              { id: 1, text: "int", order: 1, correct: true },
              { id: 2, text: "String", order: 2, correct: false },
              { id: 3, text: "boolean", order: 3, correct: false },
            ],
          },
          {
            id: 902,
            text: "Java is statically typed.",
            type: "TRUE_FALSE",
            points: 1,
            order: 2,
            options: [
              { id: 4, text: "True", order: 1, correct: true },
              { id: 5, text: "False", order: 2, correct: false },
            ],
          },
        ],
      },
      {
        id: 78,
        courseId: 1,
        title: "Module 2 Quiz",
        description: "Control flow",
        passMarkPercent: 60,
        timeLimitMinutes: null,
        maxAttempts: null,
        status: "DRAFT",
        questions: [
          {
            id: 903,
            text: "A for loop can run zero times.",
            type: "TRUE_FALSE",
            points: 1,
            order: 1,
            options: [
              { id: 6, text: "True", order: 1, correct: true },
              { id: 7, text: "False", order: 2, correct: false },
            ],
          },
        ],
      },
    ],
    attempts: [],
  };
}

const STORAGE_KEY = "m4-mock-state-v2"; // v2: enrolments carry learnerId
let memory: MockState | null = null;

function load(): MockState {
  if (memory) return memory;
  if (typeof window !== "undefined") {
    const saved = window.sessionStorage.getItem(STORAGE_KEY);
    if (saved) {
      memory = JSON.parse(saved) as MockState;
      return memory;
    }
  }
  memory = seed();
  return memory;
}

function save(state: MockState) {
  memory = state;
  if (typeof window !== "undefined") {
    window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  }
}

/** Test helper: start again from the seed data. */
export function resetMockState() {
  memory = seed();
  if (typeof window !== "undefined") window.sessionStorage.removeItem(STORAGE_KEY);
}

const clone = <T,>(v: T): T => JSON.parse(JSON.stringify(v)) as T;
const delay = <T,>(v: T): Promise<T> => new Promise((r) => setTimeout(() => r(clone(v)), 150));

function hideAnswers(a: AssessmentResponse): AssessmentResponse {
  return {
    ...a,
    questions: a.questions.map((q) => ({ ...q, options: q.options.map((o) => ({ ...o, correct: null })) })),
  };
}

function findAssessment(state: MockState, id: number): AssessmentResponse {
  const a = state.assessments.find((x) => x.id === id);
  if (!a) throw new M4ApiError(404, "Assessment not found.", "ASSESSMENT_NOT_FOUND");
  return a;
}

function activeEnrolment(state: MockState, courseId: number): EnrolmentResponse {
  const e = state.enrolments.find((x) => mine(x) && x.courseId === courseId && x.status === "ACTIVE");
  if (!e) throw new M4ApiError(403, "You are not enrolled in this course.", "NOT_ENROLLED");
  return e;
}

const isLearner = () => getDemoRole() === "LEARNER";
const canManage = () => getDemoRole() === "TRAINER" || getDemoRole() === "ADMIN";

function requireLearner(what: string) {
  if (!isLearner()) throw new M4ApiError(403, `Only learners can ${what}.`, "NOT_A_LEARNER");
}

function requireManager() {
  if (!canManage()) throw new M4ApiError(403, "Only the course's trainer or an admin can do this.", "NOT_COURSE_OWNER");
}

function requireEnrolled(state: MockState, courseId: number) {
  const ok = state.enrolments.some((e) => mine(e) && e.courseId === courseId && e.status !== "CANCELLED");
  if (!ok) throw new M4ApiError(403, "You are not enrolled in this course.", "NOT_ENROLLED");
}

export const m4Mock = {
  async enrolInCourse(courseId: number): Promise<EnrolmentResponse> {
    requireLearner("enrol in courses");
    const state = load();
    const course = COURSES.find((c) => c.id === courseId);
    if (!course) throw new M4ApiError(404, "Course not found.", "COURSE_NOT_FOUND");
    if (!course.published) throw new M4ApiError(409, "This course is not open for enrolment yet.", "COURSE_NOT_PUBLISHED");
    if (state.enrolments.some((e) => mine(e) && e.courseId === courseId)) {
      throw new M4ApiError(409, "You are already enrolled in this course.", "ENROLMENT_DUPLICATE");
    }
    const enrolment: EnrolmentResponse = {
      id: state.nextId++,
      learnerId: MOCK_LEARNER_ID,
      courseId,
      courseTitle: course.title,
      status: "ACTIVE",
      enrolledAt: new Date().toISOString(),
      completedAt: null,
    };
    state.enrolments.push(enrolment);
    save(state);
    return delay(enrolment);
  },

  async getMyEnrolments(page: number, size: number): Promise<PageResponse<EnrolmentResponse>> {
    // Only the learner has enrolments; a trainer or admin gets an empty list, like the backend.
    const all = isLearner() ? load().enrolments.filter(mine) : [];
    return delay({
      content: all.slice(page * size, page * size + size),
      totalElements: all.length,
      totalPages: Math.max(1, Math.ceil(all.length / size)),
      page,
      size,
    });
  },

  async getEnrolment(id: number): Promise<EnrolmentResponse> {
    const e = load().enrolments.find((x) => x.id === id);
    if (!e) throw new M4ApiError(404, "Enrolment not found.", "ENROLMENT_NOT_FOUND");
    // The learner sees their own; the trainer (owns every sample course) and admin see any.
    if (isLearner() && !mine(e)) throw new M4ApiError(403, "You cannot view this enrolment.", "FORBIDDEN");
    return delay(e);
  },

  async getCourseEnrolments(courseId: number, page: number, size: number): Promise<PageResponse<EnrolmentResponse>> {
    requireManager();
    if (!COURSES.some((c) => c.id === courseId)) throw new M4ApiError(404, "Course not found.", "COURSE_NOT_FOUND");
    const all = load()
      .enrolments.filter((e) => e.courseId === courseId)
      .sort((a, b) => b.enrolledAt.localeCompare(a.enrolledAt));
    return delay({
      content: all.slice(page * size, page * size + size),
      totalElements: all.length,
      totalPages: Math.max(1, Math.ceil(all.length / size)),
      page,
      size,
    });
  },

  async createAssessment(courseId: number, body: CreateAssessmentRequest): Promise<AssessmentResponse> {
    requireManager();
    const state = load();
    if (!COURSES.some((c) => c.id === courseId)) throw new M4ApiError(404, "Course not found.", "COURSE_NOT_FOUND");
    body.questions.forEach((q, i) => {
      if (q.options.filter((o) => o.correct).length !== 1) {
        throw new M4ApiError(400, "Each question needs exactly one correct option.", "VALIDATION_FAILED", [
          { field: `questions[${i}].options`, message: "exactly one option must be correct" },
        ]);
      }
    });
    const assessment: AssessmentResponse = {
      id: state.nextId++,
      courseId,
      title: body.title,
      description: body.description || null,
      passMarkPercent: body.passMarkPercent,
      timeLimitMinutes: body.timeLimitMinutes,
      maxAttempts: body.maxAttempts,
      status: "DRAFT",
      questions: body.questions.map((q, qi) => ({
        id: state.nextId++,
        text: q.text,
        type: q.type,
        points: q.points,
        order: qi + 1,
        options: q.options.map((o, oi) => ({ id: state.nextId++, text: o.text, order: oi + 1, correct: o.correct })),
      })),
    };
    state.assessments.push(assessment);
    save(state);
    return delay(assessment);
  },

  async publishAssessment(id: number): Promise<AssessmentResponse> {
    requireManager();
    const state = load();
    const a = findAssessment(state, id);
    if (a.status !== "DRAFT") {
      throw new M4ApiError(409, `Only a draft can be published (this one is ${a.status}).`, "INVALID_STATUS_TRANSITION");
    }
    a.status = "PUBLISHED";
    save(state);
    return delay(a);
  },

  async getCourseAssessments(courseId: number): Promise<AssessmentSummaryResponse[]> {
    // Trainer/admin see every status; an enrolled learner sees published ones only.
    const state = load();
    if (!canManage()) requireEnrolled(state, courseId);
    return delay(
      state
        .assessments.filter((a) => a.courseId === courseId && (canManage() || a.status === "PUBLISHED"))
        .map(({ questions, ...rest }) => ({ ...rest, questionCount: questions.length })),
    );
  },

  async getAssessment(id: number): Promise<AssessmentResponse> {
    const state = load();
    const a = findAssessment(state, id);
    if (canManage()) return delay(a);
    requireEnrolled(state, a.courseId);
    if (a.status !== "PUBLISHED") throw new M4ApiError(404, "Assessment not found.", "ASSESSMENT_NOT_FOUND");
    return delay(hideAnswers(a));
  },

  async submitAttempt(assessmentId: number, body: SubmitAttemptRequest): Promise<AttemptResultResponse> {
    requireLearner("submit attempts");
    const state = load();
    const a = findAssessment(state, assessmentId);
    if (a.status !== "PUBLISHED") {
      throw new M4ApiError(409, "This assessment is not open for attempts.", "ASSESSMENT_NOT_PUBLISHED");
    }
    activeEnrolment(state, a.courseId);
    const previous = state.attempts.filter((x) => x.assessmentId === assessmentId);
    if (a.maxAttempts !== null && previous.length >= a.maxAttempts) {
      throw new M4ApiError(409, "You have used all your attempts for this assessment.", "MAX_ATTEMPTS_REACHED");
    }
    const questionResults = a.questions.map((q) => {
      const answer = body.answers.find((x) => x.questionId === q.id);
      if (answer && !q.options.some((o) => o.id === answer.selectedOptionId)) {
        throw new M4ApiError(400, "An answer doesn't belong to its question.", "INVALID_ANSWER");
      }
      const correct = !!answer && q.options.some((o) => o.id === answer.selectedOptionId && o.correct);
      return {
        questionId: q.id,
        selectedOptionId: answer ? answer.selectedOptionId : null,
        correct,
        pointsAwarded: correct ? q.points : 0,
      };
    });
    const score = questionResults.reduce((s, r) => s + r.pointsAwarded, 0);
    const maxScore = a.questions.reduce((s, q) => s + q.points, 0);
    const scorePercent = maxScore === 0 ? 0 : Math.round((score / maxScore) * 10000) / 100;
    const result: AttemptResultResponse = {
      attemptId: state.nextId++,
      assessmentId,
      attemptNumber: previous.length + 1,
      score,
      maxScore,
      scorePercent,
      passed: scorePercent >= a.passMarkPercent,
      submittedAt: new Date().toISOString(),
      questionResults,
    };
    state.attempts.push(result);
    save(state);
    return delay(result);
  },

  async getMyAttempts(assessmentId: number): Promise<AttemptResultResponse[]> {
    requireLearner("have attempt history");
    return delay(load().attempts.filter((x) => x.assessmentId === assessmentId));
  },

  async getAssessmentAttempts(assessmentId: number): Promise<AssessmentAttemptResponse[]> {
    requireManager();
    return delay(
      load()
        .attempts.filter((x) => x.assessmentId === assessmentId)
        .map((x) => ({
          attemptId: x.attemptId,
          assessmentId: x.assessmentId,
          learnerId: 0,
          learnerName: "Sample learner",
          learnerEmail: null,
          attemptNumber: x.attemptNumber,
          score: x.score,
          maxScore: x.maxScore,
          scorePercent: x.scorePercent,
          passed: x.passed,
          submittedAt: x.submittedAt,
        }))
        .reverse(),
    );
  },

  async getAttempt(attemptId: number): Promise<AttemptResultResponse> {
    const r = load().attempts.find((x) => x.attemptId === attemptId);
    if (!r) throw new M4ApiError(404, "Attempt not found.", "ATTEMPT_NOT_FOUND");
    return delay(r);
  },
};
