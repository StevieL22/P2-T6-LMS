import { completionPercentage } from "../progress";
import type { CourseProgress } from "../types";

export function CourseProgressMeter({ progress, label = "Required lesson progress" }: {
  progress: CourseProgress;
  label?: string;
}) {
  const percentage = completionPercentage(progress);
  return (
    <div className="space-y-2">
      <p className="text-sm font-semibold text-success" role="status">
        {percentage}% complete
        {" · "}
        {progress.completedRequiredLessonCount} of {progress.requiredLessonCount} required lessons complete
        {progress.contentComplete && " · Course content complete"}
      </p>
      <progress className="block h-2 w-full accent-emerald-400" aria-label={label} max={100} value={percentage} />
    </div>
  );
}
