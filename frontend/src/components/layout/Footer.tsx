import { CodeIcon, DatabaseIcon, LayersIcon, ShieldIcon } from "@/components/Icons";
import { LogoMark } from "./Logo";

const MODULES = [
  "M1: Identity, Users & Roles",
  "M2: Course & Curriculum",
  "M3: Learning Content & Delivery",
  "M4: Enrolment & Assessment",
  "M5: Reviews & Learner Feedback",
  "M6: Notifications & Reporting",
];

const DATABASES = [
  { label: "H2 In-Memory (Test)", colour: "text-sky-400" },
  { label: "SQLite JDBC (Dev)", colour: "text-emerald-400" },
  { label: "PostgreSQL (Stage/Prod)", colour: "text-sky-400" },
  { label: "MySQL 8.x Compatible", colour: "text-amber-400" },
];

const BACKEND_URL = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";

export function Footer() {
  return (
    <footer className="border-t border-white/10 bg-slate-950/40">
      <div className="mx-auto grid max-w-7xl gap-10 px-6 py-12 sm:grid-cols-2 lg:grid-cols-4">
        <div>
          <div className="mb-3 flex items-center gap-2">
            <LogoMark size="sm" />
            <span className="text-lg font-extrabold text-white">Enterprise LMS</span>
          </div>
          <p className="text-sm text-slate-400">
            Enterprise Modular Monolith Learning Management System adhering to Project P2 HLD &amp; LLD blueprints.
          </p>
          <p className="mt-3 text-xs text-slate-500">6 Teams × 6 Associates Model • Single Relational Database</p>
        </div>

        <div>
          <h3 className="mb-3 text-sm font-bold uppercase tracking-wide text-white">6 Core Modules</h3>
          <ul className="space-y-1.5 text-sm text-slate-300">
            {MODULES.map((m) => <li key={m}>{m}</li>)}
          </ul>
        </div>

        <div>
          <h3 className="mb-3 text-sm font-bold uppercase tracking-wide text-white">Multi-DB Support</h3>
          <ul className="space-y-1.5 text-sm text-slate-300">
            {DATABASES.map((d) => (
              <li key={d.label} className="flex items-center gap-2">
                <DatabaseIcon className={`h-4 w-4 ${d.colour}`} />
                {d.label}
              </li>
            ))}
          </ul>
        </div>

        <div>
          <h3 className="mb-3 text-sm font-bold uppercase tracking-wide text-white">Standards &amp; Quality</h3>
          <ul className="space-y-1.5 text-sm text-slate-300">
            <li className="flex items-center gap-2"><ShieldIcon className="h-4 w-4 text-rose-400" />JWT &amp; Role-Based Access Control</li>
            <li className="flex items-center gap-2"><CodeIcon className="h-4 w-4 text-slate-300" />96%+ Test Coverage (JUnit 5/Mockito)</li>
            <li className="flex items-center gap-2"><LayersIcon className="h-4 w-4 text-emerald-400" />Actuator &amp; Swagger UI OpenAPI 3</li>
          </ul>
        </div>
      </div>

      <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 border-t border-white/10 px-6 py-6 text-xs text-slate-500">
        <p>© 2026 LMS Enterprise Monolith. Released for Project P2 Cohort Delivery.</p>
        <div className="flex gap-6 text-slate-400">
          <a href={`${BACKEND_URL}/swagger-ui/index.html`} className="hover:text-white">Swagger Docs</a>
          <a href={`${BACKEND_URL}/actuator/health`} className="hover:text-white">Actuator Health</a>
        </div>
      </div>
    </footer>
  );
}
