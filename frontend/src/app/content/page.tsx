"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/contexts/AuthContext";
import { ContentShell } from "../../features/content/templates/ContentShell";
import { TrainerCourseSelection } from "../../features/content/organisms/TrainerCourseSelection";
import { myLearningPath } from "../../features/content/paths";

export default function ContentLandingPage() {
  const { user, isAuthenticated, isLoading } = useAuth();
  const router = useRouter();
  useEffect(() => {
    if (isLoading) return;
    if (!isAuthenticated || !user) {
      router.replace("/auth");
    } else if (user.role === "LEARNER") {
      router.replace(myLearningPath);
    }
  }, [isAuthenticated, isLoading, router, user]);

  if (isLoading || !isAuthenticated || !user || user.role === "LEARNER") {
    return <ContentShell><p role="status">{user?.role === "LEARNER" && isAuthenticated
      ? "Opening My Learning..." : "Restoring your session..."}</p></ContentShell>;
  }
  return <ContentShell><TrainerCourseSelection key={user.userId} userId={user.userId}
    admin={user.role === "ADMIN"} /></ContentShell>;
}
