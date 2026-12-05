interface CourseTemplateProps {
    courseId: number;
    name: string;
    description: string;
    status: string;
    objectives: string[];
}

export default function CourseTemplate({
    courseId,
    name,
    description,
    status,
    objectives,
}: CourseTemplateProps) {
    const isAvailable = status.toLowerCase() === "available";

    return (
        <article className="course-template">
            <p>Course ID: {courseId}</p>
            <h2>{name}</h2>
            <p>{description}</p>
            <p>Status: {status}</p>
            <ul>
                {objectives.map((objective) => (
                    <li key={objective}>{objective}</li>
                ))}
            </ul>
            <button type="button" disabled>
                {isAvailable ? "Enrollment unavailable" : "Unavailable"}
            </button>
        </article>
    );
}
