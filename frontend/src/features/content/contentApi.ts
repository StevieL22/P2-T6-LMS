import axios from "axios";
import api from "../../services/api";
import type {
  CourseContent, CourseProgress, LessonInput, LessonProgress, ModuleInput, ProgressStatus, ResourceInput,
} from "./types";

/** Every request stays under one course and uses the current user's authorization header. */
export function contentApi(courseId: number) {
  const root = `/api/v1/courses/${courseId}/content`;
  const modules = `${root}/modules`;
  const lessons = (moduleId: number) => `${modules}/${moduleId}/lessons`;
  const lesson = (moduleId: number, lessonId: number) => `${lessons(moduleId)}/${lessonId}`;
  const resources = (moduleId: number, lessonId: number) => `${lesson(moduleId, lessonId)}/resources`;

  return {
    load: async (editor: boolean) =>
      (await api.get<CourseContent>(editor ? `${root}/editor` : root)).data,
    progress: async (signal?: AbortSignal) =>
      (await api.get<CourseProgress>(`${root}/progress`, signal ? { signal } : undefined)).data,
    saveModule: (input: ModuleInput, id?: number) =>
      id === undefined ? api.post(modules, input) : api.put(`${modules}/${id}`, input),
    deactivateModule: (id: number) => api.delete(`${modules}/${id}`),
    reorderModules: (orderedIds: number[]) => api.put(`${modules}/order`, { orderedIds }),
    saveLesson: (moduleId: number, input: LessonInput, id?: number) =>
      id === undefined ? api.post(lessons(moduleId), input) : api.put(lesson(moduleId, id), input),
    deactivateLesson: (moduleId: number, lessonId: number) => api.delete(lesson(moduleId, lessonId)),
    reorderLessons: (moduleId: number, orderedIds: number[]) =>
      api.put(`${lessons(moduleId)}/order`, { orderedIds }),
    saveResource: (moduleId: number, lessonId: number, input: ResourceInput, id?: number) =>
      id === undefined ? api.post(resources(moduleId, lessonId), input)
        : api.put(`${resources(moduleId, lessonId)}/${id}`, input),
    updateProgress: async (moduleId: number, lessonId: number, status: Exclude<ProgressStatus, "NOT_STARTED">) =>
      (await api.put<LessonProgress>(`${lesson(moduleId, lessonId)}/progress`, { status })).data,
  };
}

export type ContentApi = ReturnType<typeof contentApi>;

export function errorMessage(error: unknown) {
  if (!axios.isAxiosError<{ message?: string; fieldErrors?: Record<string, string> }>(error)) {
    return "Something went wrong. Please try again.";
  }
  if (!error.response) return "The content server is unreachable. Check the API URL and that the backend is running.";
  if (error.response.status === 401) return "Sign in again to access course content.";
  if (error.response.status === 403) return "You do not have access to this course. Check ownership or enrollment.";
  const fields = Object.entries(error.response.data?.fieldErrors ?? {});
  if (fields.length > 0) return fields.map(([field, message]) => `${field} ${message}`).join(". ");
  return error.response.data?.message ?? `The server rejected this request (${error.response.status}).`;
}
