import Link from "next/link";

export default function NotFound() {
    return (
        <main className="route-status">
            <section>
                <h1>Page not found</h1>
                <p>The page you requested does not exist.</p>
                <Link href="/auth">Return to sign in</Link>
            </section>
        </main>
    );
}
