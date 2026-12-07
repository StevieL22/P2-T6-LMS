"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import CourseForm from "@/components/courses/CourseForm";
import { trainerContentPath } from "@/features/content/paths";
import { useAuth } from "@/contexts/AuthContext";
import { getCoursesByTrainer } from "@/services/course-service";
import type { Course } from "@/types/course";

export default function TrainerCoursesPage() {
    const { user } = useAuth();
    const [courses, setCourses] = useState<Course[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [selectedCourse, setSelectedCourse] = useState<Course | null>(null);
    const [showCreateForm, setShowCreateForm] = useState(false);

    useEffect(() => {
        let active = true;

        if (user) {
            getCoursesByTrainer(user.userId)
                .then((data) => {
                    if (active) setCourses(data);
                })
                .catch((requestError: unknown) => {
                    if (active) {
                        setError(
                            requestError instanceof Error
                                ? requestError.message
                                : "Unable to load your courses.",
                        );
                    }
                })
                .finally(() => {
                    if (active) setLoading(false);
                });
        }

        return () => {
            active = false;
        };
    }, [user]);

    function handleCourseUpdated(updatedCourse: Course) {
        setCourses((current) =>
            current.map((course) =>
                course.courseId === updatedCourse.courseId
                    ? updatedCourse
                    : course,
            ),
        );
        setSelectedCourse(null);
    }

    function handleCourseCreated(newCourse: Course) {
        setCourses((current) => [...current, newCourse]);
        setShowCreateForm(false);
    }

    if (loading) {
        return <main className="course-page-status" role="status">Loading your courses...</main>;
    }

    return (
        <main className="trainer-courses">
            <header>
                <h1>My Courses</h1>
                <p>Courses assigned to your trainer account.</p>
            </header>

            {error && <p className="course-form-error" role="alert">{error}</p>}

            {selectedCourse && user ? (
                <CourseForm
                    key={selectedCourse.courseId}
                    course={selectedCourse}
                    trainerId={user.userId}
                    onUpdated={handleCourseUpdated}
                    onCreated={handleCourseCreated}
                    onCancel={() => setSelectedCourse(null)}
                />
            ) : showCreateForm && user ? (
                <CourseForm
                    key="new-course"
                    trainerId={user.userId}
                    onCreated={handleCourseCreated}
                    onUpdated={handleCourseUpdated}
                    onCancel={() => setShowCreateForm(false)}
                />
            ) : null}

            {courses.length === 0 ? (
                <p>You currently have no assigned courses.</p>
            ) : (
                <div className="course-grid">
                    {courses.map((course) => (
                        <article key={course.courseId} className="course-card">
                            <h2>{course.courseName}</h2>
                            <p>{course.description || "No description provided."}</p>
                            <p>Category: {course.categoryName ?? "Uncategorized"}</p>
                            <p>Status: {course.status}</p>
                            <div className="trainer-course-actions flex flex-wrap gap-2">
                                <Link className="ui-button" href={`/courses/${course.courseId}`}>
                                    View Course
                                </Link>
                                <button
                                    type="button"
                                    className="ui-button"
                                    onClick={() => {
                                        setShowCreateForm(false);
                                        setSelectedCourse(course);
                                    }}
                                >
                                    Edit Course
                                </button>
                                <Link className="ui-button ui-button--primary" href={trainerContentPath(course.courseId)}>
                                    Manage Content
                                </Link>
                            </div>
                        </article>
                    ))}
                </div>
            )}

            <button
                className="course-create-button"
                type="button"
                onClick={() => {
                    setSelectedCourse(null);
                    setShowCreateForm(true);
                }}
            >
                Create Course
            </button>
        </main>
    );
}
