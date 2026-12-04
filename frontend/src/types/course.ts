export type CourseStatus = "DRAFT" | "AVAILABLE" | "ARCHIVED" | "UNAVAILABLE";

export interface Course {
    courseId: number;
    trainerId: number;
    category: number;
    categoryName: string;
    courseName: string;
    description: string;
    status: CourseStatus;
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
}

export interface EditCourseRequest {
    courseName: string;
    description: string;
    status: CourseStatus;
    category: number;
}
