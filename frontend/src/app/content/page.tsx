"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuth } from "@/contexts/AuthContext";
import { ContentShell } from "../../features/content/templates/ContentShell";
import { Field, inputStyle } from "../../features/content/molecules/Field";

export default function ContentLandingPage() {
  const [courseId, setCourseId] = useState("");
  const { user, isAuthenticated, isLoading } = useAuth();
  const router = useRouter();
  const standaloneDemo = process.env.NEXT_PUBLIC_M3_DEMO === "true";
  const valid = /^[1-9]\d*$/.test(courseId) && Number.isSafeInteger(Number(courseId));

  useEffect(() => {
    if (!standaloneDemo && !isLoading && !isAuthenticated) {
      router.replace("/auth");
    }
  }, [isAuthenticated, isLoading, router, standaloneDemo]);

  if (!standaloneDemo && (isLoading || !isAuthenticated || !user)) {
    return <ContentShell><p role="status">Restoring your session...</p></ContentShell>;
  }

  const canEdit = standaloneDemo || user?.role === "ADMIN" || user?.role === "TRAINER";
  const canLearn = standaloneDemo || user?.role === "LEARNER";

  return (
    <ContentShell>
      <section className="ui-card mx-auto max-w-xl space-y-5 p-6 md:p-8">
        <h1 className="page-title">Learning content</h1>
        <Field label="Course ID">
          <input className={inputStyle} inputMode="numeric" value={courseId} onChange={(event) => setCourseId(event.target.value)} />
        </Field>
        {valid && (
          <nav className="flex flex-wrap gap-4" aria-label="Course workspaces">
            {canEdit && <Link className="ui-button ui-button--primary" href={`/trainer/courses/${courseId}/content`}>Trainer editor</Link>}
            {canLearn && <Link className="ui-button" href={`/learn/courses/${courseId}`}>Learner workspace</Link>}
          </nav>
        )}
      </section>
    </ContentShell>
  );
}
