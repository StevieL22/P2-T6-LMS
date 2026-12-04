import { Suspense } from "react";
import { TakeAssessment } from "@/features/assessments/TakeAssessment";

export default function Page() {
  return (
    <Suspense>
      <TakeAssessment />
    </Suspense>
  );
}
