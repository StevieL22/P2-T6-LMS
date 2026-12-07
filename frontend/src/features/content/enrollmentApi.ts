import axios from "axios";

import { getApiErrorMessage } from "@/lib/api-error";
import api from "@/services/api";

interface Enrollment {
  courseId: number;
  courseTitle: string;
  courseDescription?: string | null;
  courseStatus?: string | null;
  status: "ACTIVE" | "COMPLETED" | "CANCELLED";
}

interface EnrollmentPage {
  content: Enrollment[];
  totalPages: number;
}

/** M4's documented signed-in learner endpoint. The shared client supplies the M1 bearer token. */
export async function loadMyLearningPage(page: number, signal: AbortSignal) {
  try {
    const { data } = await api.get<EnrollmentPage>("/api/v1/enrolments/me", {
      params: { page, size: 20 },
      signal,
    });
    return { ...data, content: data.content.filter(({ status }) => status === "ACTIVE" || status === "COMPLETED") };
  } catch (error) {
    const status = axios.isAxiosError(error) ? error.response?.status : undefined;
    if (status === 404 || status === 501) {
      throw new Error("My Learning is unavailable. The M4 enrollment service is not connected.");
    }
    if (status && status >= 500) {
      throw new Error("Unable to load your courses from the M4 enrollment service.");
    }
    throw new Error(getApiErrorMessage(error, "Unable to load your enrollments."));
  }
}
