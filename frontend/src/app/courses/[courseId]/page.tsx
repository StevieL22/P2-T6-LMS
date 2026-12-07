import { Suspense } from "react";
import { CoursePage } from "@/features/enrolments/CoursePage";

export default function Page() {
  return (
    <Suspense>
      <CoursePage />
    </Suspense>
  );
}
