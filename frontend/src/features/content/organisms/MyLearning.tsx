"use client";

import axios from "axios";
import Link from "next/link";
import { useEffect, useState } from "react";

import { ActionButton } from "../atoms/ActionButton";
import { contentApi } from "../contentApi";
import { CourseProgressMeter } from "../molecules/CourseProgressMeter";
import { learningAction } from "../progress";
import type { CourseProgress } from "../types";
import { loadMyLearningPage } from "../enrollmentApi";
import { learnerContentPath } from "../paths";

type LearningPage = Awaited<ReturnType<typeof loadMyLearningPage>>;
type CourseCard = LearningPage["content"][number] & { progress?: CourseProgress };
type CardPage = { courses: CourseCard[]; totalPages: number };

async function loadCourseCards(page: number, signal: AbortSignal): Promise<CardPage> {
  const enrollmentPage = await loadMyLearningPage(page, signal);
  const cards = await Promise.all(enrollmentPage.content.map(async (enrollment) => {
    try {
      return { ...enrollment, progress: await contentApi(enrollment.courseId).progress(signal) };
    } catch (error) {
      const status = axios.isAxiosError(error) ? error.response?.status : undefined;
      // M3 also checks course publication and active state, which M4's list does not expose.
      if (status === 403 || status === 404) return null;
      return enrollment;
    }
  }));
  return { courses: cards.filter((card) => card !== null), totalPages: enrollmentPage.totalPages };
}

export function MyLearning() {
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<{ page: number; data: CardPage } | { page: number; error: string }>();
  const current = result?.page === page ? result : undefined;

  useEffect(() => {
    const request = new AbortController();
    void loadCourseCards(page, request.signal).then(
      (data) => { if (!request.signal.aborted) setResult({ page, data }); },
      (error: Error) => { if (!request.signal.aborted) setResult({ page, error: error.message }); },
    );
    return () => request.abort();
  }, [page]);

  return (
    <main className="space-y-5">
      <header>
        <h1 className="page-title">My Learning</h1>
        <p className="text-muted">Open a course from your enrollments.</p>
      </header>
      {!current ? <p role="status">Loading your enrollments...</p>
        : "error" in current ? <p className="text-danger" role="alert">{current.error}</p>
          : <>
            {current.data.courses.length === 0 ? <p>No eligible enrollments on this page.</p>
              : <ul className="grid gap-4 sm:grid-cols-2">
                {current.data.courses.map((enrollment) => (
                  <li key={enrollment.courseId} className="ui-card space-y-3 p-5">
                    <h2 className="text-lg font-semibold">{enrollment.courseTitle}</h2>
                    <p className="text-muted">{enrollment.courseDescription || "No description provided."}</p>
                    <p className="text-muted">
                      Enrollment: {enrollment.status === "COMPLETED" ? "Completed" : "Active"}
                      {enrollment.courseStatus ? ` · Course: ${enrollment.courseStatus}` : ""}
                    </p>
                    {enrollment.progress ? (
                      <>
                        <CourseProgressMeter progress={enrollment.progress} label={`${enrollment.courseTitle} progress`} />
                        <Link className="ui-button ui-button--primary" href={learnerContentPath(enrollment.courseId)}>
                          {learningAction(enrollment.progress)}
                        </Link>
                      </>
                    ) : (
                      <>
                        <p className="text-muted">Course progress is temporarily unavailable.</p>
                        <Link className="ui-button" href={learnerContentPath(enrollment.courseId)}>Open course</Link>
                      </>
                    )}
                  </li>
                ))}
              </ul>}
            {(current.data.totalPages > 1 || page > 0) && (
              <nav aria-label="Enrollment pages" className="flex gap-3">
                <ActionButton disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</ActionButton>
                <ActionButton disabled={page + 1 >= current.data.totalPages} onClick={() => setPage(page + 1)}>Next</ActionButton>
              </nav>
            )}
          </>}
    </main>
  );
}
