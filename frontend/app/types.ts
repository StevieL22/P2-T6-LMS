//creating interface for course selection
export interface Course{
  course_id: number;
  trainer_id: number;
  category_id: number;
  name: string;
  description: string;
  status: string;
  objectives: string[];
  prerequisites: number[];
}
// creating interface for course selection
export interface CourseSelection{
    heading: string;
    subheading: string;
    courses: Course[];
}