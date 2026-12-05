"use client";

import { useParams } from "next/navigation";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { ActionButton } from "../atoms/ActionButton";
import { contentApi, errorMessage } from "../contentApi";
import type { ContentApi } from "../contentApi";
import { Field, inputStyle } from "../molecules/Field";
import type { CourseContent, CourseProgress } from "../types";
import { LearnerCourse } from "./LearnerCourse";
import { TrainerEditor } from "./TrainerEditor";
import { ContentShell } from "../templates/ContentShell";
import { useAuth } from "@/contexts/AuthContext";
import { getDashboardPath } from "@/lib/auth";

type Session = { client: ContentApi; curriculum: CourseContent; progress?: CourseProgress };
type NormalResult = { key: string; session?: Session; error?: string };

export function ContentWorkspace({ trainer }: { trainer: boolean }) {
  const { courseId: rawCourseId } = useParams<{ courseId: string }>();
  return <CourseSession key={rawCourseId} rawCourseId={rawCourseId} trainer={trainer} />;
}

function CourseSession({ rawCourseId, trainer }: { rawCourseId: string; trainer: boolean }) {
  const courseId = Number(rawCourseId);
  const validId = /^[1-9]\d*$/.test(rawCourseId) && Number.isSafeInteger(courseId);
  const demo = process.env.NEXT_PUBLIC_M3_DEMO === "true";
  const demoUser = trainer ? "m3-trainer" : "m3-learner";
  const { user, accessToken, isAuthenticated, isLoading } = useAuth();
  const router = useRouter();
  const [demoSession, setDemoSession] = useState<Session>();
  const [demoBusy, setDemoBusy] = useState(false);
  const [demoError, setDemoError] = useState("");
  const [normalResult, setNormalResult] = useState<NormalResult>();
  const [retry, setRetry] = useState(0);
  const roleAllowed = Boolean(user && (
    trainer
      ? user.role === "TRAINER" || user.role === "ADMIN"
      : user.role === "LEARNER"
  ));
  const requestKey = JSON.stringify([accessToken, courseId, retry, roleAllowed, trainer]);
  const currentResult = normalResult?.key === requestKey ? normalResult : undefined;
  const canLoad = !demo && !isLoading && isAuthenticated && Boolean(accessToken) && roleAllowed && validId;
  const normalBusy = canLoad && !currentResult;
  const normalError = currentResult?.error ?? "";
  const normalSession = currentResult?.session;

  useEffect(() => {
    if (demo || isLoading) return;
    if (!isAuthenticated || !user) {
      router.replace("/auth");
    } else if (!roleAllowed) {
      router.replace(getDashboardPath(user.role));
    }
  }, [demo, isAuthenticated, isLoading, roleAllowed, router, user]);

  useEffect(() => {
    if (!canLoad || !accessToken) return;
    let active = true;
    const client = contentApi(courseId);

    void (async () => {
      const curriculum = await client.load(trainer);
      const progress = trainer ? undefined : await client.progress();
      if (active) setNormalResult({ key: requestKey, session: { client, curriculum, progress } });
    })()
      .catch((failure: unknown) => {
        if (active) setNormalResult({ key: requestKey, error: errorMessage(failure) });
      });

    return () => {
      active = false;
    };
  }, [accessToken, canLoad, courseId, requestKey, trainer]);

  async function connect(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const secret = String(new FormData(form).get("secret") ?? "");
    setDemoBusy(true);
    setDemoError("");
    try {
      const authorization = demoAuthorization(demoUser, secret);
      const client = contentApi(courseId, authorization);
      const curriculum = await client.load(trainer);
      const progress = trainer ? undefined : await client.progress();
      form.reset();
      setDemoSession({ client, curriculum, progress });
    } catch (failure) {
      setDemoError(errorMessage(failure));
    } finally {
      setDemoBusy(false);
    }
  }

  const session = demo ? demoSession : normalSession;
  const busy = demo ? demoBusy : normalBusy;
  const error = demo ? demoError : normalError;

  return (
    <ContentShell>
      <header className="mb-7 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-3xl font-bold tracking-tight md:text-4xl">{trainer ? "Trainer content editor" : "Learning workspace"}</h1>
          {validId && <p className="mt-2 text-sm text-muted">Course {courseId}</p>}
        </div>
        {demo && session && <ActionButton onClick={() => setDemoSession(undefined)}>Disconnect</ActionButton>}
      </header>
      {!validId && <p role="alert">Enter a valid course ID.</p>}
      {demo && validId && !session && (
        <form className="ui-card mx-auto grid max-w-md gap-4 p-6 md:p-8" onSubmit={connect}>
          <p className="text-sm text-muted">Local demo account <strong>{demoUser}</strong></p>
          <Field label="Demo password">
            <input className={inputStyle} name="secret" type="password" required autoComplete="current-password" />
          </Field>
          <ActionButton type="submit" primary disabled={busy}>{busy ? "Connecting…" : "Open course"}</ActionButton>
          {error && <p role="alert" className="text-danger">{error}</p>}
        </form>
      )}
      {!demo && (isLoading || !isAuthenticated || !roleAllowed) && validId && (
        <p role="status">Checking your account access...</p>
      )}
      {!demo && busy && <p role="status">Loading course content...</p>}
      {!demo && error && (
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

function demoAuthorization(username: string, password: string) {
  const bytes = new TextEncoder().encode(`${username}:${password}`);
  const encoded = btoa(Array.from(bytes, (byte) => String.fromCharCode(byte)).join(""));
  return `Basic ${encoded}`;
}
