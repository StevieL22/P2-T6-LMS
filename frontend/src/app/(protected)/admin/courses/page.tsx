"use client";

import { useEffect, useState } from "react";

import CourseForm from "@/components/courses/CourseForm";
import { deleteCourse, getAllCourses } from "@/services/course-service";
import type { Course } from "@/types/course";

export default function AdminCoursesPage() {
    const [courses, setCourses] = useState<Course[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [selectedCourse, setSelectedCourse] = useState<Course | null>(null);
    const [showCreateForm, setShowCreateForm] = useState(false);
    const [newTrainerId, setNewTrainerId] = useState<number | "">("");

    useEffect(() => {
        let active = true;
        void getAllCourses()
            .then((result) => {
                if (active) setCourses(result);
            })
            .catch((requestError: unknown) => {
                if (active) {
                    setError(
                        requestError instanceof Error
                            ? requestError.message
                            : "Unable to load courses.",
                    );
                }
            })
            .finally(() => {
                if (active) setLoading(false);
            });
        return () => {
            active = false;
        };
    }, []);

    function handleCourseUpdated(updatedCourse: Course) {
        setCourses((current) =>
            current.map((course) =>
                course.courseId === updatedCourse.courseId ? updatedCourse : course,
            ),
        );
        setSelectedCourse(null);
    }

    function handleCourseCreated(newCourse: Course) {
        setCourses((current) => [...current, newCourse]);
        setShowCreateForm(false);
        setNewTrainerId("");
    }

    async function handleDelete(course: Course) {
        if (!window.confirm(`Are you sure you want to delete ${course.courseName}?`)) {
            return;
        }

        try {
            await deleteCourse(course.courseId);
            setCourses((current) =>
                current.filter((item) => item.courseId !== course.courseId),
            );
            setError(null);
        } catch (requestError) {
            setError(
                requestError instanceof Error
                    ? requestError.message
                    : "Unable to delete course.",
            );
        }
    }

    if (loading) {
        return <main className="course-page-status" role="status">Loading courses...</main>;
    }

    const coursesByTrainer = courses.reduce<Record<number, Course[]>>(
        (groups, course) => {
            (groups[course.trainerId] ??= []).push(course);
            return groups;
        },
        {},
    );

    return (
        <main className="trainer-dashboard">
            <h1>Course Management</h1>
            <p>Manage courses across all trainers.</p>
            {error && <p className="course-form-error" role="alert">{error}</p>}

            {selectedCourse ? (
                <CourseForm
                    key={selectedCourse.courseId}
                    course={selectedCourse}
                    trainerId={selectedCourse.trainerId}
                    onUpdated={handleCourseUpdated}
                    onCreated={handleCourseCreated}
                    onCancel={() => setSelectedCourse(null)}
                />
            ) : showCreateForm && newTrainerId !== "" ? (
                <CourseForm
                    key="new-course"
                    trainerId={newTrainerId}
                    onCreated={handleCourseCreated}
                    onUpdated={handleCourseUpdated}
                    onCancel={() => {
                        setShowCreateForm(false);
                        setNewTrainerId("");
                    }}
                />
            ) : null}

            {!selectedCourse && showCreateForm && (
                <label>
                    Trainer ID
                    <input
                        type="number"
                        min="1"
                        step="1"
                        value={newTrainerId}
                        onChange={(event) =>
                            setNewTrainerId(
                                event.target.value === "" ? "" : Number(event.target.value),
                            )
                        }
                    />
                </label>
            )}

            {courses.length === 0 ? (
                <p>No courses currently exist.</p>
            ) : (
                Object.entries(coursesByTrainer).map(([trainerId, trainerCourses]) => (
                    <section key={trainerId}>
                        <h2>Trainer ID: {trainerId}</h2>
                        <div className="course-grid">
                            {trainerCourses.map((course) => (
                                <article key={course.courseId} className="course-card">
                                    <h3>{course.courseName}</h3>
                                    <p>{course.description}</p>
                                    <p>Category: {course.categoryName ?? "Uncategorized"}</p>
                                    <p>Status: {course.status}</p>
                                    <p>Prerequisites: {course.prerequisites?.length ?? 0}</p>
                                    <button
                                        type="button"
                                        onClick={() => {
                                            setShowCreateForm(false);
                                            setSelectedCourse(course);
                                        }}
                                    >
                                        Edit course
                                    </button>
                                    <button type="button" onClick={() => void handleDelete(course)}>
                                        Delete course
                                    </button>
                                </article>
                            ))}
                        </div>
                    </section>
                ))
            )}

            <button
                type="button"
                onClick={() => {
                    setSelectedCourse(null);
                    setShowCreateForm(true);
                }}
            >
                Create course
            </button>
        </main>
    );
}
