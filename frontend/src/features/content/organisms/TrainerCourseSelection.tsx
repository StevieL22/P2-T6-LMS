"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { getAllCourses, getCoursesByTrainer } from "@/services/course-service";
import type { Course } from "@/types/course";
import { trainerContentPath } from "../paths";

export function TrainerCourseSelection({ userId, admin }: { userId: number; admin: boolean }) {
  const [result, setResult] = useState<{ courses: Course[] } | { error: string }>();

  useEffect(() => {
    let active = true;
    const request = admin ? getAllCourses() : getCoursesByTrainer(userId);
    void request.then(
      (courses) => { if (active) setResult({ courses: courses.filter((course) => course.status !== "ARCHIVED") }); },
      (error: unknown) => {
        if (active) setResult({ error: error instanceof Error ? error.message : "Unable to load courses." });
      },
    );
    return () => { active = false; };
  }, [admin, userId]);

  return (
    <section className="space-y-5">
      <header>
        <h1 className="page-title">Learning content</h1>
        <p className="text-muted">Choose a course to manage its modules and lessons.</p>
      </header>
      {!result ? <p role="status">Loading courses...</p>
        : "error" in result ? <p className="text-danger" role="alert">{result.error}</p>
          : result.courses.length === 0 ? <p>No courses are available to manage.</p>
            : <ul className="grid gap-4 sm:grid-cols-2">
              {result.courses.map((course) => (
                <li key={course.courseId} className="ui-card flex flex-col items-start gap-3 p-5">
                  <h2 className="text-lg font-semibold">{course.courseName}</h2>
                  {course.description && <p className="text-muted">{course.description}</p>}
                  <Link className="ui-button ui-button--primary mt-auto" href={trainerContentPath(course.courseId)}>
                    Manage Content
                  </Link>
                </li>
              ))}
            </ul>}
    </section>
  );
}
