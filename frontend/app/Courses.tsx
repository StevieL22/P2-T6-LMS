'use client';

import { useState } from 'react';
import CourseCard from './CourseCard';
import type { CourseSelection } from './types';

const courseSelections: CourseSelection[] = [
    {
        heading: 'Programming',
        subheading: 'Learn coding basics',
        courses: [
            {
                course_id: 1,
                trainer_id: 101,
                category_id: 1,
                name: 'Introduction to Programming(Python)',
                description: 'Learn the basics of programming with Python.',
                status: 'Available',

                objectives: [
                    'Understand basic structure of python elements',
                    'Example'
                ],

                prerequisites: []
            },
            {
                course_id: 2,
                trainer_id: 102,
                category_id: 1,
                name: 'Introduction to Programming(Java)',
                description: 'Learn the basics of programming with Java.',
                status: 'Unavailable',

                objectives: [
                    'Understand basic structure of Java elements',
                    'Understand OOP Concepts'
                ],

                prerequisites: []
            },

            {
                course_id: 3,
                trainer_id: 102,
                category_id: 1,
                name: 'Intermediate Programming(Python)',
                description: 'Learn the basics of programming with Python.',
                status: 'Unavailable',

                objectives: [
                    'Understand basic structure of python elements',
                    'Example'
                ],

                prerequisites: [1]
            },
            {
                course_id: 4,
                trainer_id: 102,
                category_id: 1,
                name: 'Intermediate Programming(Java)',
                description: 'Intermediate Programing topics in Java.',
                status: 'Unavailable',

                objectives: [
                    'Understand basic structure of python elements',
                    'Example'
                ],

                prerequisites: [2]
            }
        ],
    },
    {
        heading: 'Web Development',
        subheading: 'Build websites and web apps',
        courses: [
            {
                course_id: 5,
                trainer_id: 103,
                category_id: 2,
                name: 'HTML & CSS Basics',
                description: 'Learn how to create websites using HTML and CSS.',
                status: 'Available',

                objectives: [
                    'Understand basic structure of python elements',
                    'Example'
                ],

                prerequisites: []
            }
        ]
    }
];

const allCourses = courseSelections.flatMap(
    section => section.courses
);


const CoursePage: React.FC = () => {

    const [selectedCourses, setSelectedCourses] = useState<number[]>([]);
    const [searchQuery, setSearchQuery] = useState('');
    const handleEnroll = () => {
        if (selectedCourses.length === 0) {
            return;
        }

        console.log("Courses selected for enrollment:", selectedCourses);
    }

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
                course.name.toLowerCase().includes(searchQuery.toLowerCase()) ||
                course.description.toLowerCase().includes(searchQuery.toLowerCase()) ||
                section.heading.toLowerCase().includes(searchQuery.toLowerCase())
            )
        }))
        .filter((section) => section.courses.length > 0);

    console.log(
        "All courses:",
        allCourses.map(course => ({
            id: course.course_id,
            name: course.name,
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
                            const prerequisiteNames = course.prerequisites
                                .map((id) =>
                                    allCourses.find((item) => item.course_id === id)?.name
                                )
                                .filter((name): name is string => name !== undefined);

                            return (
                                <CourseCard
                                    key={course.course_id}
                                    course={course}
                                    isSelected={selectedCourses.includes(course.course_id)}
                                    prereqNames={prerequisiteNames}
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