import { Suspense } from "react";
import { AttemptHistory } from "@/features/assessments/AttemptHistory";

export default function Page() {
  return (
    <Suspense>
      <AttemptHistory />
    </Suspense>
  );
}
