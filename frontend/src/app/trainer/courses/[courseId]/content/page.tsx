import { Suspense } from "react";
import { ContentWorkspace } from "../../../../../features/content/organisms/ContentWorkspace";

export default function TrainerContentPage() {
  return <Suspense fallback={<p>Loading course…</p>}><ContentWorkspace trainer /></Suspense>;
}
