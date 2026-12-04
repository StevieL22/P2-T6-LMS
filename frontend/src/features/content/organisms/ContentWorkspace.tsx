"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import type { FormEvent } from "react";
import { ActionButton } from "../atoms/ActionButton";
import { contentApi, errorMessage } from "../contentApi";
import type { ContentApi } from "../contentApi";
import { Field, inputStyle } from "../molecules/Field";
import type { CourseContent, CourseProgress } from "../types";
import { LearnerCourse } from "./LearnerCourse";
import { TrainerEditor } from "./TrainerEditor";
import { ContentShell } from "../templates/ContentShell";

type Session = { client: ContentApi; curriculum: CourseContent; progress?: CourseProgress };

export function ContentWorkspace({ trainer }: { trainer: boolean }) {
  const { courseId: rawCourseId } = useParams<{ courseId: string }>();
  return <CourseSession key={rawCourseId} rawCourseId={rawCourseId} trainer={trainer} />;
}

function CourseSession({ rawCourseId, trainer }: { rawCourseId: string; trainer: boolean }) {
  const courseId = Number(rawCourseId);
  const validId = /^[1-9]\d*$/.test(rawCourseId) && Number.isSafeInteger(courseId);
  const demo = process.env.NEXT_PUBLIC_M3_DEMO === "true";
  const demoUser = trainer ? "m3-trainer" : "m3-learner";
  const [session, setSession] = useState<Session>();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function connect(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const secret = String(new FormData(form).get("secret") ?? "");
    setBusy(true);
    setError("");
    try {
      const authorization = demo ? demoAuthorization(demoUser, secret) : `Bearer ${secret.trim()}`;
      const client = contentApi(courseId, authorization);
      const curriculum = await client.load(trainer);
      const progress = trainer ? undefined : await client.progress();
      // Keep credentials only in this mounted view. Connecting again uses a fresh client.
      form.reset();
      setSession({ client, curriculum, progress });
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setBusy(false);
    }
  }

  return (
    <ContentShell>
      <header className="mb-7 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-3xl font-bold tracking-tight md:text-4xl">{trainer ? "Trainer content editor" : "Learning workspace"}</h1>
          {validId && <p className="mt-2 text-sm text-[#b7c2e3]">Course {courseId}</p>}
        </div>
        {session && <ActionButton onClick={() => setSession(undefined)}>Disconnect</ActionButton>}
      </header>
      {!validId && <p role="alert">Enter a valid course ID.</p>}
      {validId && !session && (
        <form className="mx-auto grid max-w-md gap-4 rounded-2xl border border-[#35415f] bg-[#222b46] p-6 shadow-xl md:p-8" onSubmit={connect}>
          {demo && <p className="text-sm text-[#b7c2e3]">Local demo account <strong>{demoUser}</strong></p>}
          <Field label={demo ? "Demo password" : "Access token"}>
            <input className={inputStyle} name="secret" type="password" required autoComplete={demo ? "current-password" : "off"} />
          </Field>
          <ActionButton type="submit" primary disabled={busy}>{busy ? "Connecting…" : "Open course"}</ActionButton>
          {error && <p role="alert" className="text-rose-300">{error}</p>}
        </form>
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
