export type CourseStatus = "DRAFT" | "AVAILABLE" | "ARCHIVED" | "UNAVAILABLE";

export interface Course {
    courseId: number;
    trainerId: number;
    category: number | null;
    categoryName: string | null;
    courseName: string;
    description: string | null;
    status: CourseStatus;
    prerequisites?: number[];
}

export interface CourseCategory {
    categoryId: number;
    name: string;
    description: string | null;
}

export interface CourseSelection {
    heading: string;
    subheading: string;
    courses: Course[];
}

export interface CreateCourseRequest {
    courseName: string;
    description: string;
    status: CourseStatus;
    category: number;
    trainerId: number;
    prerequisites?: number[];
}

export interface EditCourseRequest {
    courseName: string;
    description: string;
    status: CourseStatus;
    category: number;
    prerequisites?: number[];
}
