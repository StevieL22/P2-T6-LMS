import Link from "next/link";

// Course used for the M4 demo link: 1 in sample-data mode, 9001 with the seeded backend.
const DEMO_COURSE_ID = process.env.NEXT_PUBLIC_M4_DEMO_COURSE_ID || "1";

export default function Home() {
  return (
    <main>
      <h1 className="mb-2 text-2xl font-bold">Team 6 Learning Management System</h1>
      <p>Module 4 Student Management screens:</p>
      <ul className="list-disc pl-6 text-blue-700 underline">
        <li><Link href="/auth">Sign in</Link></li>
        <li><Link href="/enrolments">My enrolments</Link></li>
        <li><Link href={`/courses/${DEMO_COURSE_ID}`}>Course {DEMO_COURSE_ID}: enrol and assessments</Link></li>
      </ul>
    </main>
  );
}
