"use client";

import { useState } from "react";
import Link from "next/link";
import { ContentShell } from "../../features/content/templates/ContentShell";
import { Field, inputStyle } from "../../features/content/molecules/Field";

export default function ContentLandingPage() {
  const [courseId, setCourseId] = useState("");
  const valid = /^[1-9]\d*$/.test(courseId) && Number.isSafeInteger(Number(courseId));
  return (
    <ContentShell>
    <section className="mx-auto max-w-xl space-y-5 rounded-2xl border border-[#364260] bg-[#222b46] p-6 shadow-xl md:p-8">
      <h1 className="text-3xl font-bold tracking-tight">Learning content</h1>
      <Field label="Course ID">
        <input className={inputStyle} inputMode="numeric" value={courseId} onChange={(event) => setCourseId(event.target.value)} />
      </Field>
      {valid && (
        <nav className="flex flex-wrap gap-4" aria-label="Course workspaces">
          <Link className="rounded-lg bg-[#5546e5] px-4 py-2 text-sm font-semibold text-white hover:bg-[#6759ef]" href={`/trainer/courses/${courseId}/content`}>Trainer editor</Link>
          <Link className="rounded-lg border border-[#465272] bg-[#26314f] px-4 py-2 text-sm font-semibold text-indigo-100 hover:bg-[#344264]" href={`/learn/courses/${courseId}`}>Learner workspace</Link>
        </nav>
      )}
    </section>
    </ContentShell>
  );
}
