import type { Course } from "@/types/course";

interface CourseCardProps {
    course: Course;
    isSelected: boolean;
    onSelect: (courseId: number) => void;
}

export default function CourseCard({
    course,
    isSelected,
    onSelect,
}: CourseCardProps) {
    const isAvailable = course.status === "AVAILABLE";

    return (
        <article className={`course-card${isSelected ? " selected" : ""}`}>
            <h3>{course.courseName}</h3>
            <p>{course.description || "No description provided."}</p>
            <div className="course-meta">
                <span>Status: {course.status}</span>
            </div>
            <details className="course-details">
                <summary>Details</summary>
                <p>Category: {course.categoryName ?? "Uncategorized"}</p>
            </details>
            <button
                type="button"
                disabled={!isAvailable}
                onClick={() => onSelect(course.courseId)}
                className={`ui-button${isAvailable ? " ui-button--primary" : ""}`}
            >
                {!isAvailable
                    ? "Unavailable"
                    : isSelected
                      ? "Deselect Course"
                      : "Select Course"}
            </button>
            {isSelected && <p className="selected-overlay">Selected</p>}
        </article>
    );
}
