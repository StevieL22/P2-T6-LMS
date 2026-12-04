import { afterEach, expect, jest, test } from "@jest/globals";
import { AxiosError } from "axios";
import api from "../services/api";
import { contentApi, errorMessage } from "../features/content/contentApi";

afterEach(() => { jest.restoreAllMocks(); });

test("Axios adds the authorization header and keeps edits scoped to one course", async () => {
  jest.spyOn(api, "get").mockResolvedValue({ data: { courseId: 7 } });
  jest.spyOn(api, "put").mockResolvedValue({ data: { status: "COMPLETED" } });
  jest.spyOn(api, "post").mockResolvedValue({});
  jest.spyOn(api, "delete").mockResolvedValue({});
  const client = contentApi(7, "Bearer example");
  const config = { headers: { Authorization: "Bearer example" } };
  const root = "/api/v1/courses/7/content";
  const lesson = `${root}/modules/2/lessons/3`;
  const moduleFields = { title: "Module", position: 1, description: null };
  const lessonFields = { title: "Lesson", position: 1, content: null, lessonType: "TEXT", required: true } as const;
  const resourceFields = { title: "Resource", position: 1, resourceType: "LINK", resourceUrl: "https://example.test" } as const;

  await expect(client.load(true)).resolves.toEqual({ courseId: 7 });
  await client.load(false);
  await client.progress();
  await client.saveModule(moduleFields);
  await client.saveModule(moduleFields, 2);
  await client.deactivateModule(2);
  await client.reorderModules([2]);
  await client.saveLesson(2, lessonFields);
  await client.saveLesson(2, lessonFields, 3);
  await client.deactivateLesson(2, 3);
  await client.reorderLessons(2, [3]);
  await client.saveResource(2, 3, resourceFields);
  await client.saveResource(2, 3, resourceFields, 4);
  await expect(client.updateProgress(2, 3, "COMPLETED")).resolves.toEqual({ status: "COMPLETED" });

  expect(api.get).toHaveBeenCalledWith(`${root}/editor`, config);
  expect(api.get).toHaveBeenCalledWith(root, config);
  expect(api.get).toHaveBeenCalledWith(`${root}/progress`, config);
  expect(api.post).toHaveBeenCalledWith(`${root}/modules`, moduleFields, config);
  expect(api.put).toHaveBeenCalledWith(`${root}/modules/2`, moduleFields, config);
  expect(api.delete).toHaveBeenCalledWith(`${root}/modules/2`, config);
  expect(api.put).toHaveBeenCalledWith(`${root}/modules/order`, { orderedIds: [2] }, config);
  expect(api.post).toHaveBeenCalledWith(`${root}/modules/2/lessons`, lessonFields, config);
  expect(api.put).toHaveBeenCalledWith(lesson, lessonFields, config);
  expect(api.delete).toHaveBeenCalledWith(lesson, config);
  expect(api.put).toHaveBeenCalledWith(`${root}/modules/2/lessons/order`, { orderedIds: [3] }, config);
  expect(api.post).toHaveBeenCalledWith(`${lesson}/resources`, resourceFields, config);
  expect(api.put).toHaveBeenCalledWith(`${lesson}/resources/4`, resourceFields, config);
  expect(api.put).toHaveBeenCalledWith(`${lesson}/progress`, { status: "COMPLETED" }, config);
});

test("connection, access and field errors have readable messages", () => {
  function response(status: number, data: object = {}) {
    return Object.assign(new AxiosError("Request failed"), { response: { status, data } });
  }
  expect(errorMessage(new AxiosError("offline"))).toContain("unreachable");
  expect(errorMessage(response(401))).toContain("Sign in");
  expect(errorMessage(response(403))).toContain("do not have access");
  expect(errorMessage(response(400, { fieldErrors: { title: "must not be blank" } }))).toBe("title must not be blank");
  expect(errorMessage(response(409, { message: "Position already occupied" }))).toBe("Position already occupied");
  expect(errorMessage(response(503))).toContain("503");
});
