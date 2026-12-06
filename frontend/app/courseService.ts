import type {Course, CreateCourseRequest, EditCourseRequest} from './interfaces';

export async function getAllCourses():Promise<Course[]> {

    const response = await fetch(
        "http://localhost:8080/api/courses"
    );
    console.log("API response status:", response.status);
    if (!response.ok) {
        throw new Error("Failed to retrieve courses");
    }
    const data = await response.json();

    console.log("Courses received from backend:", data);
    return data;
}
//-------------------------------------------------------------------------------------------
export async function getCoursesByTrainer(trainerId:number):Promise<Course[]>{
    const response = await fetch(
        `http://localhost:8080/api/courses/trainer/${trainerId}`
    );
    if (!response.ok) {
        throw new Error("Failed to retrieve trainer courses");
    }
    const data:Course[] = await response.json();

    console.log("Courses received from backend:", data);
    return data;
}

//-------------------------------------------------------------------------------------------
export async function createCourse(course:CreateCourseRequest):Promise<Course> {
    const response = await fetch(
        "http://localhost:8080/api/courses",
        {
            method: "POST",
            headers:{
                "Content-Type": "application/json"
            },
            body:JSON.stringify(course)
        }
    );
    return handleResponse<Course>(response);
}
//-------------------------------------------------------------------------------------------
async function handleResponse<T>(response: Response): Promise<T> {
    const data = await response.json().catch(() => null);

    if (!response.ok) {
        throw new Error(
            data?.message ?? "Something went wrong."
        );
    }

    return data as T;
}
//-------------------------------------------------------------------------------------------
export async function editCourse(courseId:number, course:EditCourseRequest):Promise<Course>{
    const response = await fetch(
        `http://localhost:8080/api/courses/${courseId}`,
        {
            method: "PUT",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify(course)
        }
    );
    return handleResponse<Course>(response);
}

//-------------------------------------------------------------------------------------------
export async function deleteCourse(courseId:number):Promise<void> {
    const response = await fetch(
        `http://localhost:8080/api/courses/${courseId}`,
        {
            method: "DELETE",
        }
    );

    if(!response.ok){
        const data = await response.json().catch(() => null);

        throw new Error(
            data?.message ?? "Failed to delete course."
        )
    }
}

