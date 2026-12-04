'use client';

import {useState, useEffect} from 'react';
import CourseCard from './components/CourseCard';
import type { Course, CourseSelection } from './interfaces';
import { getAllCourses } from './courseService';




const CoursePage= () => {
    const [courseSelections, setCourseSelections]= useState<CourseSelection[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const allCourses = courseSelections.flatMap(
        section => section.courses
    );

    const [selectedCourses, setSelectedCourses] = useState<number[]>([]);
    const [searchQuery, setSearchQuery] = useState('');
    const handleEnroll = () => {
        if (selectedCourses.length === 0) {
            return;
        }

        console.log("Courses selected for enrollment:", selectedCourses);
    }
    useEffect(() => {
        async function fetchCourses(){

            try {
                const courses = await getAllCourses();

                const groupedCourses: CourseSelection[] = Object.values(
                    courses.reduce((groups, course) => {

                        if (!groups[course.category]) {

                            groups[course.category] = {
                                heading: course.categoryName,
                                subheading: "",
                                courses: []
                            };

                        }

                        groups[course.category].courses.push(course);

                        return groups;

                    }, {} as Record<number, CourseSelection>));
                setCourseSelections(groupedCourses);
            }catch(error){
                    console.error("Course fetch error:", error);

                    setError(
                        error instanceof Error
                            ? error.message
                            : "Unable to load Courses."
                    );
                } finally{
                setLoading(false);
            }
        }

        fetchCourses();
    }, []);
    const handleSelect = (id: number) => {
        setSelectedCourses((prev) =>
            prev.includes(id)
                ? prev.filter((courseId) => courseId !== id)
                : [...prev, id]
        );
    };

    const filteredSections = courseSelections
        .map((section) => ({
            ...section,
            courses: section.courses.filter((course) =>
                course.courseName.toLowerCase().includes(searchQuery.toLowerCase()) ||
                course.description.toLowerCase().includes(searchQuery.toLowerCase()) ||
                section.heading.toLowerCase().includes(searchQuery.toLowerCase())
            )
        }))
        .filter((section) => section.courses.length > 0);
    if(loading) {
        return <p> Loading Courses...</p>;
    }

    if(error){
        return <p>{error}</p>
    }

    console.log(
        "All courses:",
        allCourses.map(course => ({
            id: course.courseId,
            name: course.courseName,
            description: course.description
        }))
    );
    return (
        <div className="homepage">
            <button className="menu">
                Menu
            </button>

            <header className="hero">
                <h1 style={{ fontSize: "80px" }} className="fadeIn">

                    Courses
                </h1>

                <p className="tagline">
                    &quot;Welcome to Ultimate Training! Here you will be able to explore a variety of training options that suit your needs.&quot;
                </p>
            </header>
            <div className="search-container">
                <input
                    type="text"
                    placeholder="Search courses..."
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                />
            </div>

            {filteredSections.map((section) => (
                <section key={section.heading} className="course-section">
                    <h2>{section.heading}</h2>
                    <h3 className="subheading">{section.subheading}</h3>


                    <div className="course-grid">
                        {section.courses.map((course) => {
                            //const prerequisiteNames = course.prerequisites
                            //     .map((id) =>
                            //         allCourses.find((item) => item.courseId === id)?.courseName
                            //     )
                            //     .filter((name): name is string => name !== undefined);

                            return (
                                <CourseCard
                                    key={course.courseId}
                                    course={course}
                                    isSelected={selectedCourses.includes(course.courseId)}
                                    prereqNames={["null", "mull"]}
                                    onSelect={handleSelect}
                                />
                            );
                        })}
                    </div>

                </section>
            ))}
            {filteredSections.length === 0 && (
                <p className="no-results">
                    No courses found matching &quot;{searchQuery}&quot;.
                </p>
            )}

            {selectedCourses.length > 0 && (
                <footer className="enrollment-bar">
                    <p>
                        {selectedCourses.length} course{selectedCourses.length > 1 ? 's' : ''} selected.
                    </p>
                    <button onClick={handleEnroll}>Enroll Now</button>
                </footer>
            )}
        </div>

    );

};

export default CoursePage;