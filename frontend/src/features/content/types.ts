export const lessonTypes = ["TEXT", "VIDEO", "LINK"] as const;
export const resourceTypes = ["LINK", "DOCUMENT", "VIDEO"] as const;

export type LessonType = (typeof lessonTypes)[number];
export type ResourceType = (typeof resourceTypes)[number];
export type ProgressStatus = "NOT_STARTED" | "IN_PROGRESS" | "COMPLETED";

export interface ModuleInput {
  title: string;
  description: string | null;
  position: number;
}

export interface LessonInput {
  title: string;
  content: string | null;
  lessonType: LessonType;
  position: number;
  required: boolean;
}

export interface ResourceInput {
  title: string;
  resourceType: ResourceType;
  resourceUrl: string;
  position: number;
}

export interface Resource extends ResourceInput {
  id: number;
  lessonId: number;
}

export interface Lesson extends LessonInput {
  id: number;
  moduleId: number;
  active: boolean;
  resources: Resource[];
}

export interface CourseModule extends ModuleInput {
  id: number;
  courseId: number;
  active: boolean;
  lessons: Lesson[];
}

export interface CourseContent {
  courseId: number;
  modules: CourseModule[];
}

export interface LessonProgress {
  lessonId: number;
  status: ProgressStatus;
  startedAt: string | null;
  completedAt: string | null;
}

export interface CourseProgress {
  courseId: number;
  requiredLessonCount: number;
  completedRequiredLessonCount: number;
  contentComplete: boolean;
  lessons: LessonProgress[];
}
