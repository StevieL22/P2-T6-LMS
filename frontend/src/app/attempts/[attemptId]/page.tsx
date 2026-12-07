import { Suspense } from "react";
import { AttemptResult } from "@/features/assessments/AttemptResult";

export default function Page() {
  return (
    <Suspense>
      <AttemptResult />
    </Suspense>
  );
}
