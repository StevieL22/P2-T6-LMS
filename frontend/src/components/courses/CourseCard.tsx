import Link from "next/link";
import type { Course } from "@/types/course";

interface CourseCardProps {
    course: Course;
}

export default function CourseCard({ course }: CourseCardProps) {
    const isAvailable = course.status === "AVAILABLE";

    return (
        <article className="course-card">
            <h3>{course.courseName}</h3>
            <p>{course.description || "No description provided."}</p>
            <div className="course-meta">
                <span>Status: {course.status}</span>
            </div>
            <details className="course-details">
                <summary>Details</summary>
                <p>Category: {course.categoryName ?? "Uncategorized"}</p>
            </details>
            <Link
                href={`/courses/${course.courseId}`}
                className={`ui-button${isAvailable ? " ui-button--primary" : ""}`}
            >
                {isAvailable ? "View course" : "View course details"}
            </Link>
        </article>
    );
}
