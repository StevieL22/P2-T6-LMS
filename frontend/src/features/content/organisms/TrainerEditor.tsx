"use client";

import { useEffect, useRef, useState } from "react";
import type { FormEvent } from "react";
import { ActionButton } from "../atoms/ActionButton";
import { errorMessage } from "../contentApi";
import type { ContentApi } from "../contentApi";
import { Field, inputStyle } from "../molecules/Field";
import { OrderControls } from "../molecules/OrderControls";
import { lessonTypes, resourceTypes } from "../types";
import type { CourseContent, CourseModule, Lesson, LessonType, Resource, ResourceType } from "../types";

type EditTarget =
  | { kind: "module"; existing?: CourseModule; position: number }
  | { kind: "lesson"; moduleId: number; existing?: Lesson; position: number }
  | { kind: "resource"; moduleId: number; lessonId: number; existing?: Resource; position: number };

function nextPosition(items: { position: number }[]) {
  return items.reduce((largest, item) => Math.max(largest, item.position), 0) + 1;
}

export function TrainerEditor({ client, initial }: { client: ContentApi; initial: CourseContent }) {
  const [content, setContent] = useState(initial);
  const [editing, setEditing] = useState<EditTarget>();
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");

  // Always reload from PostgreSQL after a change. The server owns order and active flags.
  async function change(action: () => Promise<unknown>, message: string) {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await action();
      setEditing(undefined);
      try {
        setContent(await client.load(true));
        setNotice(message);
      } catch {
        setError(`${message} Refresh the editor to see the latest content.`);
      }
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setBusy(false);
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!editing) return;
    const fields = new FormData(event.currentTarget);
    const title = String(fields.get("title"));
    const position = Number(fields.get("position"));
    if (editing.kind === "module") {
      await change(() => client.saveModule({ title, position, description: String(fields.get("description")) || null },
        editing.existing?.id), "Module saved.");
    } else if (editing.kind === "lesson") {
      await change(() => client.saveLesson(editing.moduleId, { title, position,
        content: String(fields.get("content")) || null,
        lessonType: fields.get("lessonType") as LessonType, required: fields.has("required") },
      editing.existing?.id), "Lesson saved.");
    } else {
      await change(() => client.saveResource(editing.moduleId, editing.lessonId, { title, position,
        resourceUrl: String(fields.get("resourceUrl")), resourceType: fields.get("resourceType") as ResourceType },
      editing.existing?.id), "Resource saved.");
    }
  }

  const activeModuleIds = content.modules.filter((module) => module.active).map((module) => module.id);

  return (
    <section aria-label="Curriculum">
      <div className="mb-4 flex flex-wrap gap-2">
        <ActionButton primary disabled={busy} onClick={() => setEditing({ kind: "module", position: nextPosition(content.modules) })}>Add module</ActionButton>
        <ActionButton disabled={busy} onClick={() => change(() => Promise.resolve(), "Curriculum refreshed.")}>Refresh</ActionButton>
      </div>
      {error && !editing && <p role="alert" className="mb-3 text-rose-300">{error}</p>}
      {notice && <p role="status" className="mb-3 text-emerald-200">{notice}</p>}
      {editing && (
        <EditorForm key={JSON.stringify(editing)} target={editing} busy={busy} error={error}
          submit={submit} cancel={() => { setEditing(undefined); setError(""); }} />
      )}
      {content.modules.length === 0 && <p>No modules yet. Add a module to start the curriculum.</p>}
      {content.modules.map((module) => (
        <article key={module.id} className="mb-4 rounded-xl border border-[#364260] bg-[#222b46] p-5">
          <h2 className="text-xl font-semibold">{module.title}{!module.active && " (Inactive)"}</h2>
          {module.description && <p className="mt-1 text-sm text-[#b7c2e3]">{module.description}</p>}
          {module.active && (
            <div className="my-3 flex flex-wrap gap-2">
              <ActionButton disabled={busy} onClick={() => setEditing({ kind: "module", existing: module, position: module.position })}>Edit module</ActionButton>
              <ActionButton disabled={busy} onClick={() => setEditing({ kind: "lesson", moduleId: module.id, position: nextPosition(module.lessons) })}>Add lesson</ActionButton>
              <OrderControls ids={activeModuleIds} id={module.id} title={module.title} disabled={busy}
                onReorder={(ids) => change(() => client.reorderModules(ids), "Modules reordered.")} />
              <ActionButton disabled={busy} onClick={() => {
                if (window.confirm(`Deactivate ${module.title} and hide its lessons?`)) {
                  void change(() => client.deactivateModule(module.id), "Module deactivated.");
                }
              }}>Deactivate module</ActionButton>
            </div>
          )}
          {module.lessons.map((lesson) => (
            <section key={lesson.id} className="mt-3 border-t border-[#364260] pt-3">
              <h3 className="font-semibold">{lesson.title}{!lesson.active && " (Inactive)"}</h3>
              <p className="text-sm text-[#b7c2e3]">{lesson.required ? "Required" : "Optional"} · {lesson.lessonType}</p>
              {module.active && lesson.active && (
                <div className="my-2 flex flex-wrap gap-2">
                  <ActionButton disabled={busy} onClick={() => setEditing({ kind: "lesson", moduleId: module.id, existing: lesson, position: lesson.position })}>Edit lesson</ActionButton>
                  <ActionButton disabled={busy} onClick={() => setEditing({ kind: "resource", moduleId: module.id, lessonId: lesson.id, position: nextPosition(lesson.resources) })}>Add resource</ActionButton>
                  <OrderControls ids={module.lessons.filter((item) => item.active).map((item) => item.id)}
                    id={lesson.id} title={lesson.title} disabled={busy}
                    onReorder={(ids) => change(() => client.reorderLessons(module.id, ids), "Lessons reordered.")} />
                  <ActionButton disabled={busy} onClick={() => {
                    if (window.confirm(`Deactivate ${lesson.title}?`)) {
                      void change(() => client.deactivateLesson(module.id, lesson.id), "Lesson deactivated.");
                    }
                  }}>Deactivate lesson</ActionButton>
                </div>
              )}
              {lesson.resources.length > 0 && (
                <ul className="mt-2 space-y-1">
                  {lesson.resources.map((resource) => (
                    <li key={resource.id} className="flex flex-wrap items-center gap-2 text-sm">
                      <span>{resource.title} · {resource.resourceType}</span>
                      {module.active && lesson.active && <ActionButton disabled={busy} onClick={() => setEditing({
                        kind: "resource", moduleId: module.id, lessonId: lesson.id, existing: resource, position: resource.position,
                      })}>Edit resource</ActionButton>}
                    </li>
                  ))}
                </ul>
              )}
            </section>
          ))}
        </article>
      ))}
    </section>
  );
}

function EditorForm({ target, busy, error, submit, cancel }: {
  target: EditTarget;
  busy: boolean;
  error: string;
  submit: (event: FormEvent<HTMLFormElement>) => void;
  cancel: () => void;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const element = dialog.current;
    if (!element || element.open) return;
    if (typeof element.showModal === "function") element.showModal();
    else element.setAttribute("open", "");
  }, []);
  const [lessonType, setLessonType] = useState(target.kind === "lesson" ? target.existing?.lessonType ?? "TEXT" : "TEXT");
  return (
    <dialog ref={dialog} aria-labelledby="m3-editor-title"
      onCancel={(event) => { event.preventDefault(); if (!busy) cancel(); }}
      className="fixed inset-0 m-auto max-h-[90svh] w-[min(32rem,calc(100vw-2rem))] overflow-auto rounded-2xl border border-[#465272] bg-[#222b46] p-5 text-[#eef1ff] shadow-2xl backdrop:bg-[#070b19]/80 md:p-7">
    <form onSubmit={submit} className="grid gap-4">
      <h2 id="m3-editor-title" className="text-lg font-semibold">{target.existing ? "Edit" : "Add"} {target.kind}</h2>
      <Field label="Title"><input className={inputStyle} name="title" required maxLength={target.kind === "module" ? 50 : undefined} defaultValue={target.existing?.title} autoFocus /></Field>
      <Field label="Position"><input className={inputStyle} name="position" type="number" min={1} max={Number.MAX_SAFE_INTEGER} required defaultValue={target.position} /></Field>
      {target.kind === "module" && <Field label="Description"><textarea className={inputStyle} name="description" defaultValue={target.existing?.description ?? ""} /></Field>}
      {target.kind === "lesson" && (
        <>
          <Field label="Lesson type"><select className={inputStyle} name="lessonType" value={lessonType}
            onChange={(event) => setLessonType(event.target.value as LessonType)}>
            {lessonTypes.map((type) => <option key={type}>{type}</option>)}
          </select></Field>
          {lessonType === "TEXT"
            ? <Field label="Lesson content"><textarea className={inputStyle} name="content" defaultValue={target.existing?.content ?? ""} /></Field>
            : <Field label="Lesson URL"><input className={inputStyle} name="content" type="url" required defaultValue={target.existing?.content ?? ""} /></Field>}
          <label className="flex gap-2"><input name="required" type="checkbox" defaultChecked={target.existing?.required ?? true} /> Required lesson</label>
        </>
      )}
      {target.kind === "resource" && (
        <>
          <Field label="Resource type"><select className={inputStyle} name="resourceType" defaultValue={target.existing?.resourceType ?? "LINK"}>
            {resourceTypes.map((type) => <option key={type}>{type}</option>)}
          </select></Field>
          <Field label="Resource URL"><input className={inputStyle} type="url" name="resourceUrl" required defaultValue={target.existing?.resourceUrl} /></Field>
        </>
      )}
      {error && <p role="alert" className="text-rose-300">{error}</p>}
      <div className="flex justify-end gap-2">
        <ActionButton disabled={busy} onClick={cancel}>Cancel</ActionButton>
        <ActionButton type="submit" primary disabled={busy}>Save {target.kind}</ActionButton>
      </div>
    </form>
    </dialog>
  );
}
