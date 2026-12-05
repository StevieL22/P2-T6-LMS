# M3 persistence and data contracts

This note records the choices made when mapping M3 to the 17-table PostgreSQL schema. See the [M3 guide](M3-guide.md) for the completed workflow, startup instructions, and API reference.

M3 maps four tables in the PostgreSQL `monolith` schema. Spring Data JPA reads modules, lessons and resources by their parent IDs and sorts them by position. Active curriculum reads exclude inactive modules and lessons. The repository also reads occupied positions because the database uniqueness rules still count inactive rows.

Progress belongs to an enrollment and lesson pair. An absent row appears as `NOT_STARTED` in a response. Completion counts active required lessons in active modules. M4 owns the overall enrollment state, including assessment requirements.

V1 uses varchar columns for types and progress states. The project requirements and available branch fixtures leave these stored values open. The provisional M3 values are:

| Column | Values |
| --- | --- |
| lesson_type | TEXT, VIDEO, LINK |
| resource_type | LINK, DOCUMENT, VIDEO |
| lesson_progress.status | IN_PROGRESS, COMPLETED |

Trainer write DTOs share a shape between creation and full updates. Bean Validation checks input shape. Services check ownership, enrollment, allowed resource URLs, progress transitions, and sibling membership during reordering.

Resource metadata supports creation and editing. The resource table has no active flag and the project calls for soft deletion, so resource removal needs a team decision. M1 supplies identity and role, M2 supplies course ownership and publication status, and M4 supplies enrollment eligibility. M3 uses scalar foreign-key IDs and provides a service contract for these facts.
