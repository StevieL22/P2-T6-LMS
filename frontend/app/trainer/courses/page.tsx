'use client';

import {useEffect, useState} from 'react';
import type {Course} from '../../interfaces';
import CourseForm from '../../components/CourseForm'
import {getCoursesByTrainer} from "@/app/courseService";

export default function TrainerCoursesPage() {
    const trainerId = 21;
    //used as sample test

    const [courses, setCourses] = useState<Course[]>([]);
    const [loading, setLoading] = useState<boolean>(true);
    const [error, setError] = useState<string | null>(null);
    const [selectedCourse, setSelectedCourse] = useState<Course | null>(null);
    const [showCreateForm, setShowCreateForm] = useState(false);

    function handleCourseUpdated(updatedCourse: Course) {
        setCourses(currentCourses =>
            currentCourses.map(course =>
                course.courseId === updatedCourse.courseId ? updatedCourse : course));

        setSelectedCourse(null);
    }

    function handleCourseCreated(newCourse: Course) {
        setCourses(currentCourses => [
            ...currentCourses,
            newCourse
        ]);
        setShowCreateForm(false);
        setSelectedCourse(null);
    }

    function handleCancelEdit() {
        setSelectedCourse(null);
    }

    useEffect(() => {
        async function fetchTrainerCourses() {
            try {
                const data = await getCoursesByTrainer(trainerId);
                setCourses(data);
            } catch (error) {
                setError(
                    error instanceof Error ? error.message : "Unable to load trainer courses.");
            } finally {
                setLoading(false);
            }
        }

        fetchTrainerCourses();
    }, [trainerId]);

    if (loading) return <p>Loading Courses...</p>;

    if (error) return <p>{error}</p>;

    return (
        <div className="trainer-dashboard">
            <h1>My Courses</h1>

            <p>
                Courses assigned to trainer ID: {trainerId}
            </p>
            {selectedCourse !== null ? (
                <CourseForm
                    key={selectedCourse.courseId}
                    course={selectedCourse}
                    trainerId={trainerId}
                    onUpdated={handleCourseUpdated}
                    onCreated={handleCourseCreated}
                    onCancel={handleCancelEdit}
                />
            ) : showCreateForm ? (
                <CourseForm
                    key="new-course"
                    trainerId={trainerId}
                    onCreated={handleCourseCreated}
                    onUpdated={handleCourseUpdated}
                    onCancel={() => setShowCreateForm(false)}
                />
            ) : null}

            {courses.length === 0 ? (

                <p>You currently have no assigned courses.</p>

            ) : (


                <div className="course-grid">

                    {courses.map(course => (

                        <div key={course.courseId} className="course-card">

                            <h2>{course.courseName}</h2>

                            <p>{course.description}</p>

                            <p>Category: {course.categoryName}</p>

                            <p>Status: {course.status}</p>

                            <button onClick={() =>{
                                setShowCreateForm(false);
                                setSelectedCourse(course);}}>Edit Course
                            </button>

                        </div>

                    ))}

                </div>

            )}
            <footer className="course-button">
                <button onClick={() => {
                    setSelectedCourse(null);
                    setShowCreateForm(true);
                }}>
                    Create Course
                </button>
            </footer>
        </div>
    );

}