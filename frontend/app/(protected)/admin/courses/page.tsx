
'use client';

import { useEffect, useState } from 'react';
import type { Course } from '../../interfaces';
import CourseForm from '../../../components/CourseForm';
import {
    getAllCourses,
    deleteCourse
} from '@/app/courseService';

export default function AdminCoursesPage() {

    const [courses, setCourses] = useState<Course[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    const [selectedCourse, setSelectedCourse] = useState<Course | null>(null);
    const [showCreateForm, setShowCreateForm] = useState(false);
    const [newTrainerId, setNewTrainerId] = useState<number | ''>('');

    useEffect(() => {
        async function fetchCourses() {
            try {
                const data = await getAllCourses();
                setCourses(data);
            } catch (error) {
                setError(
                    error instanceof Error
                        ? error.message
                        : 'Unable to load courses.'
                );
            } finally {
                setLoading(false);
            }
        }

        fetchCourses();
    }, []);

    function handleCourseUpdated(updatedCourse: Course) {
        setCourses(current =>
            current.map(course =>
                course.courseId === updatedCourse.courseId
                    ? updatedCourse
                    : course
            )
        );
        setError(null);
        setSelectedCourse(null);
    }

    function handleCourseCreated(newCourse: Course) {
        setCourses(current => [...current, newCourse]);
        setError(null);
        setShowCreateForm(false);
        setNewTrainerId('');
    }

    async function handleDelete(course: Course) {

        const confirmed = window.confirm(
            `Are you sure you want to delete ${course.courseName}?`
        );

        if (!confirmed) return;

        try {
            await deleteCourse(course.courseId);

            setCourses(current =>
                current.filter(
                    item => item.courseId !== course.courseId
                )
            );

            setError(null);
        } catch (error) {
            setError(
                error instanceof Error
                    ? error.message
                    : 'Unable to delete course.'
            );
        }
    }

    if (loading) {
        return <p>Loading Courses...</p>;
    }

    if (error && courses.length === 0) {
        return <p>{error}</p>;
    }

    const coursesByTrainer = courses.reduce<Record<number, Course[]>>(
        (groups, course) => {
            if (!groups[course.trainerId]) {
                groups[course.trainerId] = [];
            }

            groups[course.trainerId].push(course);
            return groups;
        },
        {}
    );

    return (
        <div className="trainer-dashboard">

            <h1>Course Management</h1>

            <p>Manage courses across all trainers.</p>

            <div className="admin-course-stats">
                <h3>Total Courses: {courses.length}</h3>
                <h3>Total Trainers: {Object.keys(coursesByTrainer).length}</h3>
            </div>

            {error && (
                <p className="form-error" role="alert">
                    {error}
                </p>
            )}

            {selectedCourse ? (

                <CourseForm
                    key={selectedCourse.courseId}
                    course={selectedCourse}
                    trainerId={selectedCourse.trainerId}
                    onUpdated={handleCourseUpdated}
                    onCreated={handleCourseCreated}
                    onCancel={() => setSelectedCourse(null)}
                />

            ) : showCreateForm ? (

                <div>
                    <label>
                        Trainer ID:
                        <input
                            type="number"
                            min="1"
                            step="1"
                            value={newTrainerId}
                            onChange={e =>
                                setNewTrainerId(
                                    e.target.value === ''
                                        ? ''
                                        : Number(e.target.value)
                                )
                            }
                            placeholder="Enter trainer ID"
                        />
                    </label>

                    {newTrainerId !== '' && newTrainerId > 0 && Number.isInteger(newTrainerId) && (
                        <CourseForm
                            key="new-course"
                            trainerId={newTrainerId}
                            onCreated={handleCourseCreated}
                            onUpdated={handleCourseUpdated}
                            onCancel={() => {
                                setShowCreateForm(false);
                                setNewTrainerId('');
                            }}
                        />
                    )}

                    <button
                        type="button"
                        onClick={() => {
                            setShowCreateForm(false);
                            setNewTrainerId('');
                        }}
                    >
                        Cancel
                    </button>
                </div>

            ) : null}

            {courses.length === 0 ? (

                <p>No courses currently exist.</p>

            ) : (

                Object.entries(coursesByTrainer).map(
                    ([trainerId, trainerCourses]) => (

                        <section key={trainerId}>

                            <h2>Trainer ID: {trainerId}</h2>

                            <div className="course-grid">

                                {trainerCourses.map(course => (

                                    <div
                                        key={course.courseId}
                                        className="course-card"
                                    >

                                        <h3>{course.courseName}</h3>

                                        <p>{course.description}</p>

                                        <p>
                                            Category: {course.categoryName}
                                        </p>

                                        <p>Status: {course.status}</p>

                                        <p>Course ID: {course.courseId}</p>

                                        <p>
                                            Prerequisites:{' '}
                                            {course.prerequisites?.length ?? 0}
                                        </p>

                                        <button
                                            onClick={() => {
                                                setShowCreateForm(false);
                                                setSelectedCourse(course);
                                            }}
                                        >
                                            Edit Course
                                        </button>

                                        <button
                                            onClick={() => handleDelete(course)}
                                        >
                                            Delete Course
                                        </button>

                                    </div>

                                ))}

                            </div>

                        </section>
                    )
                )

            )}

            <footer className="course-button">

                <button
                    onClick={() => {
                        setSelectedCourse(null);
                        setShowCreateForm(true);
                    }}
                >
                    Create Course
                </button>

            </footer>

        </div>
    );
}
