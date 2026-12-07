//creating interface for course selection
export interface Course{
  courseId: number;
  trainerId: number;
  category: number;
  categoryName: string;
  courseName: string;
  description: string;
  status: string;
  prerequisites: number[];
}
// creating interface for course selection
export interface CourseSelection{
    heading: string;
    subheading: string;
    courses: Course[];
}

export interface CreateCourseRequest{
    courseName : string;
    description : string;
    status : string;
    category: number;
    trainerId: number;
    prerequisites: number[];

}

export interface EditCourseRequest{
    courseName: string;
    description: string;
    status : string;
    category: number;
    prerequisites: number[];
}