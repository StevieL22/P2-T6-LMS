import { getApiErrorMessage } from "@/lib/api-error";
import api from "@/services/api";
import type {
    Course,
    CourseCategory,
    CreateCourseRequest,
    EditCourseRequest,
} from "@/types/course";

async function request<T>(operation: Promise<{ data: T }>): Promise<T> {
    try {
        const response = await operation;
        return response.data;
    } catch (error) {
        throw new Error(getApiErrorMessage(error, "Unable to complete the course request."));
    }
}

export function getAllCourses(): Promise<Course[]> {
    return request(api.get<Course[]>("/api/courses"));
}

export function getCourseById(courseId: number): Promise<Course> {
    return request(api.get<Course>(`/api/courses/${courseId}`));
}

export function getCourseCategories(): Promise<CourseCategory[]> {
    return request(api.get<CourseCategory[]>("/api/categories"));
}

export function getCoursesByTrainer(trainerId: number): Promise<Course[]> {
    return request(api.get<Course[]>(`/api/courses/trainer/${trainerId}`));
}

export function createCourse(course: CreateCourseRequest): Promise<Course> {
    return request(api.post<Course>("/api/courses", course));
}

export function editCourse(
    courseId: number,
    course: EditCourseRequest,
): Promise<Course> {
    return request(api.put<Course>(`/api/courses/${courseId}`, course));
}

export function deleteCourse(courseId: number): Promise<void> {
    return request(api.delete<void>(`/api/courses/${courseId}`));
}
