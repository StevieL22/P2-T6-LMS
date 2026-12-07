"use client";

import Link from "next/link";
import { useState } from "react";
import { btn, ErrorAlert, formatDate, Loading, StatusBadge } from "@/components/m4/Ui";
import { useAsync } from "@/hooks/useAsync";
import { getCourseEnrolments } from "@/services/m4Api";

const PAGE_SIZE = 10;

/**
 * Everyone enrolled in a course (GET /courses/{courseId}/enrolments).
 * Shown to the course's trainer and to admins on the course page.
 */
export function CourseEnrolments({ courseId }: { courseId: number }) {
  const [page, setPage] = useState(0);
  const { data, error, loading } = useAsync(() => getCourseEnrolments(courseId, page, PAGE_SIZE), [courseId, page]);

  if (error) return <ErrorAlert error={error} />;
  if (loading && !data) return <Loading />;
  if (!data || data.content.length === 0) {
    return <p className="text-sm text-gray-600">No one has enrolled in this course yet.</p>;
  }

  const active = data.content.filter((e) => e.status === "ACTIVE").length;
  const completed = data.content.filter((e) => e.status === "COMPLETED").length;

  return (
    <div>
      <p className="mb-3 text-sm text-gray-600">
        {data.totalElements} enrolled{data.totalPages === 1 && ` · ${active} active · ${completed} completed`}
      </p>
      <div className="overflow-x-auto rounded-md border border-gray-200">
        <table className="w-full text-left text-sm">
          <thead className="bg-gray-50 text-xs uppercase text-gray-500">
            <tr>
              <th className="px-3 py-2">Learner</th>
              <th className="px-3 py-2">Status</th>
              <th className="px-3 py-2">Enrolled</th>
              <th className="px-3 py-2">Completed</th>
              <th className="px-3 py-2"><span className="sr-only">Details</span></th>
            </tr>
          </thead>
          <tbody>
            {data.content.map((e) => (
              <tr key={e.id} className="border-t border-gray-100">
                <td className="px-3 py-2 font-medium">User #{e.learnerId}</td>
                <td className="px-3 py-2"><StatusBadge status={e.status} /></td>
                <td className="px-3 py-2">{formatDate(e.enrolledAt)}</td>
                <td className="px-3 py-2">{formatDate(e.completedAt)}</td>
                <td className="px-3 py-2 text-right">
                  <Link className="text-blue-700 hover:underline" href={`/enrolments/${e.id}`}>View</Link>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {data.totalPages > 1 && (
        <div className="mt-3 flex items-center gap-3 text-sm">
          <button type="button" className={btn.secondary} disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Previous</button>
          <span>Page {page + 1} of {data.totalPages}</span>
          <button type="button" className={btn.secondary} disabled={page + 1 >= data.totalPages} onClick={() => setPage((p) => p + 1)}>Next</button>
        </div>
      )}
    </div>
  );
}
