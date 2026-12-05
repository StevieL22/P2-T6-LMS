import { Suspense } from "react";
import { ContentWorkspace } from "../../../../features/content/organisms/ContentWorkspace";

export default function LearnerContentPage() {
  return <Suspense fallback={<p>Loading course…</p>}><ContentWorkspace trainer={false} /></Suspense>;
}
