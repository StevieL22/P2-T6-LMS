import { Suspense } from "react";
import { CourseAssessments } from "@/features/assessments/CourseAssessments";

export default function Page() {
  return (
    <Suspense>
      <CourseAssessments />
    </Suspense>
  );
}
