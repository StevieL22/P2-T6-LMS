"use client";

import { useState } from "react";

import PageHeader from "@/components/molecules/PageHeader/PageHeader";
import ViewAsToggle from "@/components/molecules/ViewAsToggle/ViewAsToggle";
import AssessmentList from "@/components/organisms/AssessmentList/AssessmentList";
import AssessmentPageShell from "@/components/templates/AssessmentPageShell/AssessmentPageShell";
import { DEV_COURSES } from "@/services/assessment-session";
import { ui } from "@/styles/assessment-ui";

/** /assessments - pick a course and see its quizzes (as the trainer or the learner). */
export default function AssessmentsPage() {
    const [courseId, setCourseId] = useState(DEV_COURSES[0].courseId);

    return (
        <AssessmentPageShell width="wide">
            <PageHeader title="Assessments" subtitle="Create, publish and take course quizzes." />
            <div className={`flex flex-wrap items-end justify-between gap-4 ${ui.card}`}>
                <label className="block min-w-64">
                    <span className={ui.label}>Course</span>
                    <select aria-label="Course" value={courseId} onChange={(e) => setCourseId(Number(e.target.value))}
                            className={`mt-1 ${ui.input}`}>
                        {DEV_COURSES.map((course) => (
                            <option key={course.courseId} value={course.courseId}>{course.name}</option>
                        ))}
                    </select>
                </label>
                <ViewAsToggle />
            </div>
            <AssessmentList key={courseId} courseId={courseId} />
        </AssessmentPageShell>
    );
}
