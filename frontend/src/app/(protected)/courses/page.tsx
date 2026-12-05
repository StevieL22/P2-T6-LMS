"use client";

import { useEffect, useState } from "react";

import CourseCard from "@/components/courses/CourseCard";
import { getAllCourses } from "@/services/course-service";
import type { Course, CourseSelection } from "@/types/course";

export default function CoursesPage() {
    const [courseSelections, setCourseSelections] = useState<CourseSelection[]>([]);
    const [selectedCourses, setSelectedCourses] = useState<number[]>([]);
    const [searchQuery, setSearchQuery] = useState("");
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        let active = true;

        void getAllCourses()
            .then((courses) => {
                if (!active) return;
                const grouped = courses.reduce<Record<string, CourseSelection>>(
                    (groups, course) => {
                        const categoryKey = course.category == null
                            ? "uncategorized"
                            : String(course.category);
                        if (!groups[categoryKey]) {
                            groups[categoryKey] = {
                                heading: course.categoryName ?? "Uncategorized",
                                subheading: "",
                                courses: [],
                            };
                        }
                        groups[categoryKey].courses.push(course);
                        return groups;
                    },
                    {},
                );
                setCourseSelections(Object.values(grouped));
            })
            .catch((requestError: unknown) => {
                if (active) {
                    setError(
                        requestError instanceof Error
                            ? requestError.message
                            : "Unable to load courses.",
                    );
                }
            })
            .finally(() => {
                if (active) setLoading(false);
            });

        return () => {
            active = false;
        };
    }, []);

    function handleSelect(courseId: number) {
        setSelectedCourses((current) =>
            current.includes(courseId)
                ? current.filter((selectedId) => selectedId !== courseId)
                : [...current, courseId],
        );
    }

    const normalizedQuery = searchQuery.trim().toLowerCase();
    const filteredSections = courseSelections
        .map((section) => ({
            ...section,
            courses: section.courses.filter((course: Course) =>
                course.courseName.toLowerCase().includes(normalizedQuery) ||
                (course.description ?? "").toLowerCase().includes(normalizedQuery) ||
                section.heading.toLowerCase().includes(normalizedQuery),
            ),
        }))
        .filter((section) => section.courses.length > 0);

    if (loading) {
        return <main className="course-page-status" role="status">Loading courses...</main>;
    }

    if (error) {
        return <main className="course-page-status" role="alert">{error}</main>;
    }

    return (
        <main className="homepage">
            <header className="hero">
                <h1 className="fadeIn">Courses</h1>
                <p className="tagline">
                    Explore available training options and choose courses for your learning journey.
                </p>
            </header>

            <div className="search-container">
                <label className="sr-only" htmlFor="course-search">Search courses</label>
                <input
                    id="course-search"
                    type="search"
                    placeholder="Search courses..."
                    value={searchQuery}
                    onChange={(event) => setSearchQuery(event.target.value)}
                />
            </div>

            {filteredSections.map((section) => (
                <section key={section.heading} className="course-section">
                    <h2>{section.heading}</h2>
                    {section.subheading && (
                        <h3 className="subheading">{section.subheading}</h3>
                    )}
                    <div className="course-grid">
                        {section.courses.map((course) => (
                            <CourseCard
                                key={course.courseId}
                                course={course}
                                isSelected={selectedCourses.includes(course.courseId)}
                                onSelect={handleSelect}
                            />
                        ))}
                    </div>
                </section>
            ))}

            {filteredSections.length === 0 && (
                <p className="no-results">
                    No courses found{normalizedQuery ? ` for "${searchQuery}"` : ""}.
                </p>
            )}

            {selectedCourses.length > 0 && (
                <aside className="enrollment-bar" role="status">
                    <p>
                        {selectedCourses.length} course{selectedCourses.length === 1 ? "" : "s"} selected.
                        Enrollment is not available because the backend has no enrollment endpoint.
                    </p>
                </aside>
            )}
        </main>
    );
}
