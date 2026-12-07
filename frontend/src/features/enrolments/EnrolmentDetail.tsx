"use client";

import Link from "next/link";
import { btn, Card, ErrorAlert, formatDate, InvalidId, Loading, PageShell, StatusBadge } from "@/components/m4/Ui";
import { useAsync } from "@/hooks/useAsync";
import { useNumericParam } from "@/hooks/useNumericParam";
import { getEnrolment } from "@/services/m4Api";

/** /enrolments/[enrolmentId] — one enrolment (GET /enrolments/{id}). */
export function EnrolmentDetail() {
  const id = useNumericParam("enrolmentId");
  const { data, error, loading } = useAsync(
    () => (Number.isNaN(id) ? Promise.resolve(null) : getEnrolment(id)),
    [id],
  );

  if (Number.isNaN(id)) return <PageShell title="Enrolment"><InvalidId what="enrolment" /></PageShell>;

  return (
    <PageShell title={data ? data.courseTitle : "Enrolment"} back={{ href: "/enrolments", label: "My enrolments" }}>
      {error && <ErrorAlert error={error} />}
      {loading && !data && <Loading />}
      {data && (
        <Card>
          <dl className="grid gap-4 text-sm sm:grid-cols-2">
            <div><dt className="text-gray-500">Status</dt><dd className="mt-1"><StatusBadge status={data.status} /></dd></div>
            <div><dt className="text-gray-500">Enrolment ID</dt><dd className="mt-1 font-semibold">#{data.id}</dd></div>
            <div><dt className="text-gray-500">Learner</dt><dd className="mt-1 font-semibold">User #{data.learnerId}</dd></div>
            <div><dt className="text-gray-500">Enrolled</dt><dd className="mt-1 font-semibold">{formatDate(data.enrolledAt)}</dd></div>
            <div><dt className="text-gray-500">Completed</dt><dd className="mt-1 font-semibold">{formatDate(data.completedAt)}</dd></div>
          </dl>
          <div className="mt-5 flex flex-wrap gap-3">
            <Link className={btn.primary} href={`/courses/${data.courseId}/assessments`}>Assessments</Link>
            <Link className={btn.secondary} href={`/courses/${data.courseId}`}>Course page</Link>
          </div>
        </Card>
      )}
    </PageShell>
  );
}
