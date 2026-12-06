import { Suspense } from "react";
import { CreateAssessmentForm } from "@/features/assessments/CreateAssessmentForm";

export default function Page() {
  return (
    <Suspense>
      <CreateAssessmentForm />
    </Suspense>
  );
}
