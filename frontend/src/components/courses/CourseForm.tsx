"use client";

import { useEffect, useState } from "react";
import type { FormEvent } from "react";

import {
    createCourse,
    editCourse,
    getAllCourses,
    getCourseCategories,
} from "@/services/course-service";
import type {
    Course,
    CourseCategory,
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
    const [categories, setCategories] = useState<CourseCategory[]>([]);
    const [categoriesLoading, setCategoriesLoading] = useState(true);
    const [categoriesError, setCategoriesError] = useState("");
    const [availableCourses, setAvailableCourses] = useState<Course[]>([]);
    const [coursesLoading, setCoursesLoading] = useState(true);
    const [coursesError, setCoursesError] = useState("");
    const [prerequisites, setPrerequisites] = useState<number[]>(
        course?.prerequisites ?? [],
    );
    const isEditing = course !== undefined;

    useEffect(() => {
        let active = true;
        void getCourseCategories()
            .then((result) => {
                if (active) setCategories(result);
            })
            .catch((requestError: unknown) => {
                if (active) {
                    setCategoriesError(
                        requestError instanceof Error
                            ? requestError.message
                            : "Unable to load course categories.",
                    );
                }
            })
            .finally(() => {
                if (active) setCategoriesLoading(false);
            });
        return () => {
            active = false;
        };
    }, []);

    useEffect(() => {
        let active = true;
        void getAllCourses()
            .then((result) => {
                if (active) setAvailableCourses(result);
            })
            .catch((requestError: unknown) => {
                if (active) {
                    setCoursesError(
                        requestError instanceof Error
                            ? requestError.message
                            : "Unable to load prerequisite courses.",
                    );
                }
            })
            .finally(() => {
                if (active) setCoursesLoading(false);
            });
        return () => {
            active = false;
        };
    }, []);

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
                    prerequisites,
                };
                onUpdated(await editCourse(course.courseId, request));
            } else {
                const request: CreateCourseRequest = {
                    courseName,
                    description,
                    status,
                    category,
                    trainerId,
                    prerequisites,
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
                    Category
                    <select
                        value={category}
                        onChange={(event) =>
                            setCategory(event.target.value === "" ? "" : Number(event.target.value))
                        }
                        required
                        disabled={categoriesLoading || Boolean(categoriesError)}
                    >
                        <option value="">
                            {categoriesLoading ? "Loading categories..." : "Select a category"}
                        </option>
                        {categories.map((item) => (
                            <option key={item.categoryId} value={item.categoryId}>{item.name}</option>
                        ))}
                    </select>
                </label>
                {categoriesError && <p className="course-form-error" role="alert">{categoriesError}</p>}
                {!categoriesLoading && !categoriesError && categories.length === 0 && (
                    <p className="course-form-hint">No course categories are configured. Ask an administrator to add them.</p>
                )}

                <fieldset disabled={coursesLoading || Boolean(coursesError)}>
                    <legend>Course prerequisites</legend>
                    {coursesLoading ? (
                        <p>Loading courses...</p>
                    ) : coursesError ? (
                        <p className="course-form-error" role="alert">{coursesError}</p>
                    ) : availableCourses.filter((item) => item.courseId !== course?.courseId).length === 0 ? (
                        <p>No other courses are available.</p>
                    ) : (
                        availableCourses
                            .filter((item) => item.courseId !== course?.courseId)
                            .map((item) => (
                                <label key={item.courseId}>
                                    <input
                                        type="checkbox"
                                        checked={prerequisites.includes(item.courseId)}
                                        onChange={() => {
                                            setPrerequisites((current) =>
                                                current.includes(item.courseId)
                                                    ? current.filter((id) => id !== item.courseId)
                                                    : [...current, item.courseId],
                                            );
                                        }}
                                    />
                                    {item.courseName}
                                </label>
                            ))
                    )}
                </fieldset>

                <div className="course-form-actions">
                    <button
                        type="submit"
                        className="save-button"
                        disabled={loading || categoriesLoading || Boolean(categoriesError) || categories.length === 0 || coursesLoading || Boolean(coursesError)}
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
