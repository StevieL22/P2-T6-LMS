import { Suspense } from "react";
import { MyEnrolments } from "@/features/enrolments/MyEnrolments";

export default function Page() {
  return (
    <Suspense>
      <MyEnrolments />
    </Suspense>
  );
}
