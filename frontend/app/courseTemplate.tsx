export default function MyCourse(props: { course_id: number, name: string, description: string, status: string, objectives: string[] }) {
    const isAvailable = props.status.toLowerCase() === "available";

    return (
        <div>
            <p>Course ID: {props.course_id}</p>
            <h2>{props.name}</h2>
            <p>{props.description}</p>
            <p>Status: {props.status}</p>
            <ul>
                {props.objectives.map((objective, index) => (
                    <li key={index}>{objective}</li>
                ))}
            </ul>

            <button disabled={!isAvailable}>
                {isAvailable ? "Enroll Now" : "Unavailable"}
            </button>
        </div>
    );
}
