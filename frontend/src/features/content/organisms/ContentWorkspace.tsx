"use client";

import { useParams, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { ActionButton } from "../atoms/ActionButton";
import { contentApi, errorMessage } from "../contentApi";
import type { ContentApi } from "../contentApi";
import type { CourseContent, CourseProgress } from "../types";
import { LearnerCourse } from "./LearnerCourse";
import { TrainerEditor } from "./TrainerEditor";
import { ContentShell } from "../templates/ContentShell";
import { useAuth } from "@/contexts/AuthContext";
import { getDashboardPath } from "@/lib/auth";

type Session = { client: ContentApi; curriculum: CourseContent; progress?: CourseProgress };
type LoadResult = { key: string; session?: Session; error?: string };

export function ContentWorkspace({ trainer }: { trainer: boolean }) {
  const { courseId: rawCourseId } = useParams<{ courseId: string }>();
  return <CourseSession key={rawCourseId} rawCourseId={rawCourseId} trainer={trainer} />;
}

function CourseSession({ rawCourseId, trainer }: { rawCourseId: string; trainer: boolean }) {
  const courseId = Number(rawCourseId);
  const validId = /^[1-9]\d*$/.test(rawCourseId) && Number.isSafeInteger(courseId);
  const { user, accessToken, isAuthenticated, isLoading } = useAuth();
  const router = useRouter();
  const [result, setResult] = useState<LoadResult>();
  const [retry, setRetry] = useState(0);
  const roleAllowed = Boolean(user && (
    trainer
      ? user.role === "TRAINER" || user.role === "ADMIN"
      : user.role === "LEARNER"
  ));
  const requestKey = JSON.stringify([accessToken, courseId, retry, roleAllowed, trainer]);
  const currentResult = result?.key === requestKey ? result : undefined;
  const canLoad = !isLoading && isAuthenticated && Boolean(accessToken) && roleAllowed && validId;
  const busy = canLoad && !currentResult;
  const error = currentResult?.error ?? "";
  const session = currentResult?.session;

  useEffect(() => {
    if (isLoading) return;
    if (!isAuthenticated || !user) {
      router.replace("/auth");
    } else if (!roleAllowed) {
      router.replace(getDashboardPath(user.role));
    }
  }, [isAuthenticated, isLoading, roleAllowed, router, user]);

  useEffect(() => {
    if (!canLoad || !accessToken) return;
    let active = true;
    const client = contentApi(courseId);

    void (async () => {
      const curriculum = await client.load(trainer);
      const progress = trainer ? undefined : await client.progress();
      if (active) setResult({ key: requestKey, session: { client, curriculum, progress } });
    })()
      .catch((failure: unknown) => {
        if (active) setResult({ key: requestKey, error: errorMessage(failure) });
      });

    return () => {
      active = false;
    };
  }, [accessToken, canLoad, courseId, requestKey, trainer]);

  return (
    <ContentShell>
      <header className="mb-7 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-3xl font-bold tracking-tight md:text-4xl">{trainer ? "Trainer content editor" : "Learning workspace"}</h1>
          {validId && <p className="mt-2 text-sm text-muted">Course {courseId}</p>}
        </div>
      </header>
      {!validId && <p role="alert">Enter a valid course ID.</p>}
      {(isLoading || !isAuthenticated || !roleAllowed) && validId && (
        <p role="status">Checking your account access...</p>
      )}
      {busy && <p role="status">Loading course content...</p>}
      {error && (
        <div className="space-y-3">
          <p role="alert" className="text-danger">{error}</p>
          <ActionButton onClick={() => setRetry((value) => value + 1)}>Retry</ActionButton>
        </div>
      )}
      {session && (trainer
        ? <TrainerEditor client={session.client} initial={session.curriculum} />
        : session.progress && <LearnerCourse client={session.client} content={session.curriculum} initialProgress={session.progress} />)}
    </ContentShell>
  );
}
