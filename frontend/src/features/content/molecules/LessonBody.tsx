import type { Lesson } from "../types";

/** Validate stored links again before putting them into browser navigation. */
function webUrl(value: string | null) {
  if (!value) return null;
  try {
    const url = new URL(value);
    return ["http:", "https:"].includes(url.protocol) && !url.username && !url.password ? url.href : null;
  } catch {
    return null;
  }
}

export function LessonBody({ lesson }: { lesson: Lesson }) {
  const url = lesson.lessonType === "TEXT" ? null : webUrl(lesson.content);
  return (
    <div className="space-y-4">
      {lesson.lessonType === "TEXT"
        ? <p className="whitespace-pre-wrap rounded-lg bg-surface-subtle p-4 leading-relaxed text-text">{lesson.content || "This lesson has no text yet."}</p>
        : url
          ? <a className="text-primary underline hover:text-primary-hover" href={url} target="_blank" rel="noreferrer">
              {lesson.lessonType === "VIDEO" ? "Open lesson video" : "Open lesson link"}
            </a>
          : <p>Lesson media is unavailable.</p>}
      {lesson.resources.length > 0 && (
        <section className="border-t border-border pt-4">
          <h3 className="font-semibold">Supplementary resources</h3>
          <ul className="ml-5 list-disc">
            {lesson.resources.map((resource) => {
              const link = webUrl(resource.resourceUrl);
              return (
                <li key={resource.id}>
                  {link ? <a className="text-primary underline hover:text-primary-hover" href={link} target="_blank" rel="noreferrer">{resource.title}</a>
                    : <span>{resource.title} (unavailable)</span>}
                </li>
              );
            })}
          </ul>
        </section>
      )}
    </div>
  );
}
