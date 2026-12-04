import type { Course } from '../interfaces';

interface CourseCardProps {
  course: Course;
  prereqNames: string[];
  isSelected: boolean;
  onSelect: (courseId: number) => void;
}


const CourseCard: React.FC<CourseCardProps> = ({ course, isSelected, prereqNames, onSelect }) => {
  const isAvailable = course.status.toLowerCase() === "available";
  return (
    <div

      className={`course-card ${isSelected ? 'selected' : ''}${!isAvailable ? 'unavailable' : ''}`}
    >
      <h3>{course.courseName}</h3>
      <p>{course.description}</p>
      <div className="course-meta">
        <span>Status: {course.status}</span>
      </div>
      <details className="course-details">
        <summary>Details</summary>
        {/*<div>*/}
        {/*  <h4>Objectives</h4>*/}
        {/*  {course.objectives.length > 0 ? (*/}
        {/*    <ul>*/}
        {/*      {course.objectives.map((objective, index) => (*/}
        {/*        <li key={index}>{objective}</li>*/}
        {/*      ))}*/}
        {/*    </ul>*/}
        {/*  ) : (*/}
        {/*    <p>No objectives listed.</p>*/}
        {/*  )}*/}
        {/*</div>*/}

        <div>
          <h4>Prerequisites</h4>
          {prereqNames.length > 0 ? (
            <ul>
              {prereqNames.map((name, index) => (
                <li key={index}>{name}</li>
              ))}
            </ul>
          ) : (
            <p>No prerequisites.</p>
          )}
        </div>
      </details>

      <button
        type="button"
        disabled={!isAvailable}
        onClick={() => onSelect(course.courseId)}
      >
        {!isAvailable
          ? "Unavailable"
          : isSelected
            ? "Deselect Course"
            : "Select Course"}
      </button>

      {isSelected && <p className="selected-overlay">Selected</p>}

    </div>
  );
};

export default CourseCard;









