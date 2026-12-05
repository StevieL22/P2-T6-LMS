export const myLearningPath = "/learner/learning";

export function trainerContentPath(courseId: number | string) {
  return `/trainer/courses/${courseId}/content`;
}

export function learnerContentPath(courseId: number | string) {
  return `/learn/courses/${courseId}`;
}
