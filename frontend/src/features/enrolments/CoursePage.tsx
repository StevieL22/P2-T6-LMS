"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { btn, Card, ErrorAlert, InvalidId, PageShell, StatusBadge } from "@/components/m4/Ui";
import { useCanManage, useIsLearner, useRoles } from "@/hooks/useAuth";
import { useNumericParam } from "@/hooks/useNumericParam";
import { getCourseById } from "@/services/course-service";
import type { Course } from "@/types/course";
import { CourseEnrolments } from "./CourseEnrolments";
import { EnrolButton } from "./EnrolButton";

export function CoursePage() {
  const courseId = useNumericParam("courseId");
  const canManage = useCanManage();
  const isLearner = useIsLearner();
  const roles = useRoles();
  const [result, setResult] = useState<
    { courseId: number; course: Course } |
    { courseId: number; error: string }
  >();

  useEffect(() => {
    if (Number.isNaN(courseId)) return;

    let active = true;
    void getCourseById(courseId)
      .then((result) => {
        if (active) setResult({ courseId, course: result });
      })
      .catch((requestError: unknown) => {
        if (active) {
          setResult({
            courseId,
            error: requestError instanceof Error ? requestError.message : "Unable to load this course.",
          });
        }
      });

    return () => {
      active = false;
    };
  }, [courseId]);

  if (Number.isNaN(courseId)) {
    return <PageShell title="Course"><InvalidId what="course" /></PageShell>;
  }

  const current = result?.courseId === courseId ? result : undefined;
  const course = current && "course" in current ? current.course : null;
  const loading = current === undefined;
  const error = current && "error" in current ? current.error : null;

  return (
    <PageShell
      title={course?.courseName ?? "Course"}
      back={{ href: "/courses", label: "All courses" }}
    >
      {loading ? (
        <p role="status">Loading course details...</p>
      ) : error ? (
        <ErrorAlert error={error} />
      ) : !course ? (
        <ErrorAlert error="Course not found." />
      ) : (
        <>
          <Card className="mb-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-lg font-semibold">Course details</h2>
              <StatusBadge status={course.status} />
            </div>
            <p>{course.description || "No description provided."}</p>
            <dl className="grid gap-2 text-sm sm:grid-cols-2">
              <div><dt className="font-semibold">Category</dt><dd>{course.categoryName ?? "Uncategorized"}</dd></div>
              <div><dt className="font-semibold">Trainer</dt><dd>{course.trainerId}</dd></div>
            </dl>
          </Card>

          <Card className="mb-4">
            <h2 className="mb-3 font-semibold">Course access</h2>
            {isLearner ? (
              course.status === "AVAILABLE"
                ? <EnrolButton courseId={courseId} />
                : <p className="text-sm text-gray-600">This course is not currently open for enrolment.</p>
            ) : (
              <p className="text-sm text-gray-600">
                {roles.length > 0
                  ? `You're signed in as ${roles.join(", ")}. Only learners can enrol.`
                  : "Sign in as a learner to enrol."}
              </p>
            )}
          </Card>

          {canManage && (
            <Card className="mb-4">
              <h2 className="mb-3 font-semibold">Enrolled learners</h2>
              <CourseEnrolments courseId={courseId} />
            </Card>
          )}

          <Card>
            <h2 className="mb-3 font-semibold">Learning and assessments</h2>
            <div className="flex flex-wrap gap-3">
              <Link className={btn.secondary} href={`/courses/${courseId}/assessments`}>View assessments</Link>
              {canManage && (
                <>
                  <Link className={btn.secondary} href={`/courses/${courseId}/assessments/new`}>Create an assessment</Link>
                  {roles.includes("TRAINER") && (
                    <Link className={btn.secondary} href={`/trainer/courses/${courseId}/content`}>Manage course content</Link>
                  )}
                  {roles.includes("ADMIN") && (
                    <Link className={btn.secondary} href="/content">Manage learning content</Link>
                  )}
                </>
              )}
            </div>
          </Card>
        </>
      )}
    </PageShell>
  );
}
