import { Suspense } from "react";
import { EnrolmentDetail } from "@/features/enrolments/EnrolmentDetail";

export default function Page() {
  return (
    <Suspense>
      <EnrolmentDetail />
    </Suspense>
  );
}
