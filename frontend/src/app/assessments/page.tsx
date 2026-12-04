"use client";

import { useState } from "react";

import ViewAsToggle from "@/components/molecules/ViewAsToggle/ViewAsToggle";
import AssessmentList from "@/components/organisms/AssessmentList/AssessmentList";
import { DEV_COURSES } from "@/services/assessment-session";

/** /assessments - pick a course and see its quizzes (as the trainer or the learner). */
export default function AssessmentsPage() {
    const [courseId, setCourseId] = useState(DEV_COURSES[0].courseId);

    return (
        <main className="mx-auto max-w-3xl space-y-6 p-4">
            <h1 className="text-2xl font-bold">Assessments</h1>
            <ViewAsToggle />
            <label className="block">
                <span className="mr-2 font-medium">Course:</span>
                <select aria-label="Course" value={courseId} onChange={(e) => setCourseId(Number(e.target.value))}
                        className="rounded border border-gray-300 p-2">
                    {DEV_COURSES.map((course) => (
                        <option key={course.courseId} value={course.courseId}>{course.name}</option>
                    ))}
                </select>
            </label>
            <AssessmentList key={courseId} courseId={courseId} />
        </main>
    );
}
