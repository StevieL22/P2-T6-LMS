'use client';

import {useState, type FormEvent} from 'react';
import type {Course, CreateCourseRequest, EditCourseRequest} from "../interfaces";
import {createCourse, editCourse} from '../courseService';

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
    const [category, setCategory] = useState<number | ''>(course?.category ?? '');

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const isEditing = course !== undefined;

    async function handleSubmit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();

        setLoading(true);
        setError('');


        try {
            if (category === '') {
                throw new Error('Please select a category');
            }
            if (!status) {
                throw new Error('Please select a course status');
            }
            if (isEditing) {
                const request: EditCourseRequest = {
                    courseName,
                    description,
                    status,
                    category
                };
                const updatedCourse = await editCourse(course.courseId, request);

                onUpdated(updatedCourse);
                console.log("Course updated Successfully", updatedCourse);

            } else {
                const request: CreateCourseRequest = {
                    courseName,
                    description,
                    status,
                    category,
                    trainerId
                };

                const createdCourse = await createCourse(request);

                onCreated(createdCourse);
                console.log("Course created:", createdCourse);
            }


        } catch (error) {
            setError(error instanceof Error
                ? error.message
                : "Unable to save the course.");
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


            <label>Course Name:
                <input
                    type="text"
                    value={courseName}
                    onChange={e => setCourseName(e.target.value)}
                    placeholder="Enter Course Name"
                    required/>
            </label>

            <label>
                Description
                <textarea
                    value={description}
                    onChange={e => setDescription(e.target.value)}
                />
            </label>

            <label>
                Status
                <select
                    value={status}
                    onChange={e => setStatus(e.target.value)}
                >
                    <option value="AVAILABLE">Available</option>
                    <option value="ARCHIVED">Archived</option>
                </select>
            </label>

            <label>
                Category ID
                <input
                    type="number"
                    value={category}
                    onChange={e => setCategory(e.target.value === '' ? `` : Number(e.target.value))}
                    placeholder="Enter Category ID"
                    required
                />
            </label>

            {
                error && <p>{error}</p>
            }

            <div>
                <button type="submit" disabled={loading}>
                    {loading ? 'Saving...' : isEditing ? 'Save Changes' : 'Create Course'}
                </button>

                <button type="button" onClick={onCancel}> Cancel</button>
            </div>
        </form>


    );
}