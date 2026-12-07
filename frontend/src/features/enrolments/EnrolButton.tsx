"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { btn } from "@/components/m4/Ui";
import { enrolInCourse, getMyEnrolments, toM4ApiError } from "@/services/m4Api";
import type { EnrolmentResponse } from "@/services/m4Types";

type State =
  | { kind: "checking" }
  | { kind: "idle" }
  | { kind: "saving" }
  | { kind: "enrolled"; enrolment: EnrolmentResponse; justNow: boolean }
  | { kind: "error"; message: string };

/** Finds the learner's enrolment for a course, if any (reads GET /enrolments/me). */
async function findEnrolment(courseId: number): Promise<EnrolmentResponse | null> {
  let page = 0;
  for (;;) {
    const res = await getMyEnrolments(page, 100);
    const match = res.content.find((e) => e.courseId === courseId && e.status !== "CANCELLED");
    if (match) return match;
    page += 1;
    if (page >= res.totalPages) return null;
  }
}

/**
 * Enrol button for a course. M2's course page can use it as:
 *   <EnrolButton courseId={course.id} />
 * On load it checks whether the learner is already enrolled. On click it handles
 * 201 (enrolled), 409 ENROLMENT_DUPLICATE (already enrolled) and every other error.
 */
export function EnrolButton({ courseId, onEnrolled }: {
  courseId: number;
  onEnrolled?: (enrolment: EnrolmentResponse) => void;
}) {
  const [state, setState] = useState<State>({ kind: "checking" });

  useEffect(() => {
    let cancelled = false;
    findEnrolment(courseId)
      .then((e) => {
        if (!cancelled) setState(e ? { kind: "enrolled", enrolment: e, justNow: false } : { kind: "idle" });
      })
      // Not signed in as a learner, or backend down: still show the button; clicking gives the real error.
      .catch(() => !cancelled && setState({ kind: "idle" }));
    return () => {
      cancelled = true;
    };
  }, [courseId]);

  async function handleClick() {
    setState({ kind: "saving" });
    try {
      const enrolment = await enrolInCourse(courseId);
      setState({ kind: "enrolled", enrolment, justNow: true });
      onEnrolled?.(enrolment);
    } catch (err) {
      const e = toM4ApiError(err);
      if (e.code === "ENROLMENT_DUPLICATE") {
        const existing = await findEnrolment(courseId).catch(() => null);
        if (existing) {
          setState({ kind: "enrolled", enrolment: existing, justNow: false });
          return;
        }
      }
      setState({ kind: "error", message: e.message });
    }
  }

  if (state.kind === "checking") {
    return <p className="text-sm text-gray-500">Checking your enrolment…</p>;
  }

  if (state.kind === "enrolled") {
    return (
      <div role="status" className="rounded-md border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-900">
        <p className="font-semibold">
          {state.justNow ? `You're enrolled in ${state.enrolment.courseTitle}.` : "You're already enrolled in this course."}
        </p>
        <p className="mt-2 flex gap-4">
          <Link className="text-blue-700 hover:underline" href={`/courses/${courseId}/assessments`}>View assessments</Link>
          <Link className="text-blue-700 hover:underline" href={`/enrolments/${state.enrolment.id}`}>Enrolment details</Link>
        </p>
      </div>
    );
  }

  return (
    <div>
      {state.kind === "error" && (
        <p role="alert" className="mb-3 rounded-md border border-red-200 bg-red-50 px-4 py-2 text-sm text-red-800">
          {state.message}
        </p>
      )}
      <button type="button" className={btn.primary} onClick={handleClick} disabled={state.kind === "saving"}>
        {state.kind === "saving" ? "Enrolling…" : "Enrol in this course"}
      </button>
    </div>
  );
}
