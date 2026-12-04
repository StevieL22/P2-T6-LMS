"use client";

import Link from "next/link";
import { btn, Card, InvalidId, PageShell } from "@/components/m4/Ui";
import { useCanManage } from "@/hooks/useAuth";
import { useNumericParam } from "@/hooks/useNumericParam";
import { EnrolButton } from "./EnrolButton";

/**
 * /courses/[courseId] — bare-bones stand-in for M2's course page, hosting the M4 pieces:
 * the enrol button (learners) and links to the course's assessments / quiz builder.
 */
export function CoursePage() {
  const courseId = useNumericParam("courseId");
  const canManage = useCanManage();

  if (Number.isNaN(courseId)) return <PageShell title="Course"><InvalidId what="course" /></PageShell>;

  return (
    <PageShell title={`Course #${courseId}`} back={{ href: "/enrolments", label: "My enrolments" }}>
      <p className="mb-4 text-sm text-gray-500">Course details come from M2. This page only shows the M4 parts.</p>
      <Card className="mb-4">
        <h2 className="mb-3 font-semibold">Enrolment</h2>
        <EnrolButton courseId={courseId} />
      </Card>
      <Card>
        <h2 className="mb-3 font-semibold">Assessments</h2>
        <div className="flex flex-wrap gap-3">
          <Link className={btn.secondary} href={`/courses/${courseId}/assessments`}>View assessments</Link>
          {canManage && (
            <Link className={btn.secondary} href={`/courses/${courseId}/assessments/new`}>Create a quiz</Link>
          )}
        </div>
      </Card>
    </PageShell>
  );
}
