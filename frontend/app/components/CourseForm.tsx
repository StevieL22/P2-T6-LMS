
'use client';

import { useEffect, useState, type FormEvent } from 'react';
import type {
    Course,
    CreateCourseRequest,
    EditCourseRequest
} from '../interfaces';

import {
    createCourse,
    editCourse,
    getAllCourses
} from '../courseService';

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
                                       onCancel
                                   }: CourseFormProps) {

    const [courseName, setCourseName] = useState(course?.courseName ?? '');
    const [description, setDescription] = useState(course?.description ?? '');
    const [status, setStatus] = useState(course?.status ?? 'AVAILABLE');
    const [category, setCategory] = useState<number | ''>(
        course?.category ?? ''
    );

    const [allCourses, setAllCourses] = useState<Course[]>([]);
    const [prerequisites, setPrerequisites] = useState<number[]>(
        course?.prerequisites ?? []
    );

    const [loadingCourses, setLoadingCourses] = useState(true);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [prerequisiteError, setPrerequisiteError] = useState('');

    const isEditing = course !== undefined;

    // Load courses for prerequisite selection
    useEffect(() => {

        async function fetchCourses() {
            try {
                const data = await getAllCourses();

                setAllCourses(data);
                setPrerequisiteError('');

            } catch (error) {
                setPrerequisiteError(
                    error instanceof Error
                        ? error.message
                        : 'Unable to load available courses.'
                );

            } finally {
                setLoadingCourses(false);
            }
        }

        fetchCourses();

    }, []);

    // Exclude the current course from its own prerequisites
    const availableCourses = allCourses.filter(
        availableCourse => availableCourse.courseId !== course?.courseId
    );

    // Add or remove a prerequisite
    function handlePrerequisiteChange(courseId: number) {

        setPrerequisites(current => {

            if (current.includes(courseId)) {
                return current.filter(id => id !== courseId);
            }

            return [...current, courseId];
        });
    }

    // Submit create or edit request
    async function handleSubmit(event: FormEvent<HTMLFormElement>) {

        event.preventDefault();

        setLoading(true);
        setError('');

        try {

            if (category === '') {
                throw new Error('Please select a category.');
            }

            if (!status) {
                throw new Error('Please select a course status.');
            }

            if (prerequisiteError) {
                throw new Error(
                    'Unable to load available courses. Please try again before saving.'
                );
            }

            if (loadingCourses) {
                throw new Error('Please wait for courses to load.');
            }

            if (isEditing && course) {

                const request: EditCourseRequest = {
                    courseName,
                    description,
                    status,
                    category,
                    prerequisites
                };

                const updatedCourse = await editCourse(
                    course.courseId,
                    request
                );

                onUpdated(updatedCourse);

                console.log('Course updated successfully:', updatedCourse);

            } else {

                const request: CreateCourseRequest = {
                    courseName,
                    description,
                    status,
                    category,
                    trainerId,
                    prerequisites
                };

                const createdCourse = await createCourse(request);

                onCreated(createdCourse);

                console.log('Course created:', createdCourse);
            }

        } catch (error) {

            setError(
                error instanceof Error
                    ? error.message
                    : 'Unable to save the course.'
            );

        } finally {
            setLoading(false);
        }
    }

    return (

        <form onSubmit={handleSubmit} className="course-form">

            <h2>{isEditing ? 'Edit Course' : 'Create Course'}</h2>

            {error && (
                <p className="form-error" role="alert">
                    {error}
                </p>
            )}

            <label>
                Course Name:

                <input
                    type="text"
                    value={courseName}
                    onChange={e => setCourseName(e.target.value)}
                    placeholder="Enter Course Name"
                    required
                />
            </label>

            <label>
                Description:

                <textarea
                    value={description}
                    onChange={e => setDescription(e.target.value)}
                />
            </label>

            <label>
                Status:

                <select
                    value={status}
                    onChange={e => setStatus(e.target.value)}
                >
                    <option value="AVAILABLE">Available</option>
                    <option value="ARCHIVED">Archived</option>
                    <option value="UNAVAILABLE">Unavailable</option>
                    <option value="DRAFT">Draft</option>
                </select>
            </label>

            <label>
                Category ID:

                <input
                    type="number"
                    min="1"
                    value={category}
                    onChange={e =>
                        setCategory(
                            e.target.value === ''
                                ? ''
                                : Number(e.target.value)
                        )
                    }
                    placeholder="Enter Category ID"
                    required
                />
            </label>

            <section className="prerequisite-section">

                <h3>Course Prerequisites</h3>

                <p>
                    Select any courses that students must complete
                    before taking this course.
                </p>

                {loadingCourses ? (

                    <p>Loading available courses...</p>

                ) : prerequisiteError ? (

                    <p className="form-error" role="alert">
                        {prerequisiteError}
                    </p>

                ) : availableCourses.length === 0 ? (

                    <p>No other courses are currently available.</p>

                ) : (

                    <div className="prerequisite-list">

                        {availableCourses.map(availableCourse => (

                            <label
                                key={availableCourse.courseId}
                                className="prerequisite-option"
                            >

                                <input
                                    type="checkbox"
                                    checked={prerequisites.includes(
                                        availableCourse.courseId
                                    )}
                                    onChange={() =>
                                        handlePrerequisiteChange(
                                            availableCourse.courseId
                                        )
                                    }
                                />

                                <span>
                                    {availableCourse.courseName}
                                    {' '}
                                    (ID: {availableCourse.courseId})
                                </span>

                            </label>

                        ))}

                    </div>
                )}

                <p>
                    Selected prerequisites: {prerequisites.length}
                </p>

            </section>

            <div>

                <button
                    type="submit"
                    disabled={loading || loadingCourses || !!prerequisiteError}
                >
                    {loading
                        ? 'Saving...'
                        : isEditing
                            ? 'Save Changes'
                            : 'Create Course'}
                </button>

                <button
                    type="button"
                    onClick={onCancel}
                    disabled={loading}
                >
                    Cancel
                </button>

            </div>

        </form>
    );
}
