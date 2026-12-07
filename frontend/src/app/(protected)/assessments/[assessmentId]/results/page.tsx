import { Suspense } from "react";
import { QuizResults } from "@/features/assessments/QuizResults";

export default function Page() {
  return (
    <Suspense>
      <QuizResults />
    </Suspense>
  );
}
