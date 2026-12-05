"use client";

import { useState } from "react";
import type { FormEvent } from "react";

import { createCourse, editCourse } from "@/services/course-service";
import type {
    Course,
    CourseStatus,
    CreateCourseRequest,
    EditCourseRequest,
} from "@/types/course";

interface CourseFormProps {
    course?: Course;
    trainerId: number;
    onCreated: (course: Course) => void;
    onUpdated: (course: Course) => void;
    onCancel: () => void;
}

export default function CourseForm({
    course,
    trainerId,
    onCreated,
    onUpdated,
    onCancel,
}: CourseFormProps) {
    const [courseName, setCourseName] = useState(course?.courseName ?? "");
    const [description, setDescription] = useState(course?.description ?? "");
    const [status, setStatus] = useState<CourseStatus>(
        course?.status ?? "AVAILABLE",
    );
    const [category, setCategory] = useState<number | "">(
        course?.category ?? "",
    );
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const isEditing = course !== undefined;

    async function handleSubmit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        setError("");

        if (category === "") {
            setError("Enter a category ID.");
            return;
        }

        setLoading(true);

        try {
            if (isEditing) {
                const request: EditCourseRequest = {
                    courseName,
                    description,
                    status,
                    category,
                };
                onUpdated(await editCourse(course.courseId, request));
            } else {
                const request: CreateCourseRequest = {
                    courseName,
                    description,
                    status,
                    category,
                    trainerId,
                };
                onCreated(await createCourse(request));
            }
        } catch (requestError) {
            setError(
                requestError instanceof Error
                    ? requestError.message
                    : "Unable to save the course.",
            );
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="course-form-container">
            <form onSubmit={handleSubmit} className="course-form">
                <h2>{isEditing ? "Edit Course" : "Create Course"}</h2>
                {error && <p className="course-form-error" role="alert">{error}</p>}

                <label>
                    Course Name
                    <input
                        type="text"
                        value={courseName}
                        onChange={(event) => setCourseName(event.target.value)}
                        required
                    />
                </label>

                <label>
                    Description
                    <textarea
                        value={description}
                        onChange={(event) => setDescription(event.target.value)}
                    />
                </label>

                <label>
                    Status
                    <select
                        value={status}
                        onChange={(event) =>
                            setStatus(event.target.value as CourseStatus)
                        }
                    >
                        <option value="DRAFT">Draft</option>
                        <option value="AVAILABLE">Available</option>
                        <option value="ARCHIVED">Archived</option>
                        <option value="UNAVAILABLE">Unavailable</option>
                    </select>
                </label>

                <label>
                    Category ID
                    <input
                        type="number"
                        min="1"
                        value={category}
                        onChange={(event) =>
                            setCategory(
                                event.target.value === ""
                                    ? ""
                                    : Number(event.target.value),
                            )
                        }
                        required
                    />
                </label>
                <p className="course-form-hint">
                    The backend does not currently provide a category list.
                </p>

                <div className="course-form-actions">
                    <button
                        type="submit"
                        className="save-button"
                        disabled={loading}
                    >
                        {loading
                            ? "Saving..."
                            : isEditing
                              ? "Save Changes"
                              : "Create Course"}
                    </button>
                    <button
                        type="button"
                        className="cancel-button"
                        onClick={onCancel}
                    >
                        Cancel
                    </button>
                </div>
            </form>
        </div>
    );
}
