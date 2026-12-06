"use client";

import Link from "next/link";
import { useState } from "react";
import { btn, Card, ErrorAlert, formatDate, Loading, PageShell, StatusBadge } from "@/components/m4/Ui";
import { useAsync } from "@/hooks/useAsync";
import { useIsLearner } from "@/hooks/useAuth";
import { getMyEnrolments } from "@/services/m4Api";

const PAGE_SIZE = 10;

/** /enrolments — the signed-in learner's enrolments (GET /enrolments/me). */
export function MyEnrolments() {
  const [page, setPage] = useState(0);
  const isLearner = useIsLearner();
  const { data, error, loading } = useAsync(() => getMyEnrolments(page, PAGE_SIZE), [page]);

  return (
    <PageShell title="My enrolments">
      {error && <ErrorAlert error={error} />}
      {loading && !data && <Loading />}
      {data && data.content.length === 0 && (
        <Card>
          <p className="text-sm text-gray-700">
            {isLearner
              ? "You haven't enrolled in any courses yet. Browse the course catalogue to find one."
              : "Only learners have their own enrolments. To see who is enrolled in a course, open the course page."}
          </p>
        </Card>
      )}
      {data && data.content.length > 0 && (
        <>
          <ul className="space-y-3">
            {data.content.map((e) => (
              <li key={e.id}>
                <Card className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <div className="flex items-center gap-2">
                      <h2 className="text-lg font-semibold text-gray-900">{e.courseTitle}</h2>
                      <StatusBadge status={e.status} />
                    </div>
                    <p className="mt-1 text-xs text-gray-500">
                      Enrolled {formatDate(e.enrolledAt)}
                      {e.completedAt && ` · Completed ${formatDate(e.completedAt)}`}
                    </p>
                  </div>
                  <div className="flex gap-2">
                    <Link className={btn.secondary} href={`/enrolments/${e.id}`}>Details</Link>
                    {e.status !== "CANCELLED" && (
                      <Link className={btn.secondary} href={`/courses/${e.courseId}/assessments`}>Assessments</Link>
                    )}
                  </div>
                </Card>
              </li>
            ))}
          </ul>
          {data.totalPages > 1 && (
            <div className="mt-4 flex items-center gap-3 text-sm">
              <button className={btn.secondary} disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
                Previous
              </button>
              <span>Page {data.page + 1} of {data.totalPages}</span>
              <button className={btn.secondary} disabled={page + 1 >= data.totalPages} onClick={() => setPage((p) => p + 1)}>
                Next
              </button>
            </div>
          )}
        </>
      )}
    </PageShell>
  );
}
