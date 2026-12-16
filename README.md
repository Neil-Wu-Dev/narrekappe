# Narrekappe Academy

Narrekappe Academy is a cybersecurity learning platform with administrator-owned workspaces. Students use one account to join multiple learning spaces, complete assignments and review their progress. Administrators manage content, members and labs in their workspace.

## Run locally

Use Java 17 and Node.js 20.19+ or 22.12+. The repository includes a Gradle wrapper. Use the Compose PostgreSQL service or point the backend at an existing PostgreSQL database. Flyway creates the schema on startup and Hibernate validates it.

From the repository root, copy `.env.example` to `.env`, set `DB_PASSWORD`, then start PostgreSQL.

```powershell
Copy-Item .env.example .env
# Set DB_PASSWORD in .env before starting PostgreSQL.
docker compose up -d --wait
```

Export the database and Orchestrator settings into the backend terminal. The following PowerShell snippet loads the repository's simple, unquoted `KEY=value` file. Run it from the repository root.

```powershell
Get-Content .env | ForEach-Object {
    if ($_ -match '^([A-Z][A-Z0-9_]*)=(.*)$') {
        [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
    }
}
Set-Location backend
.\gradlew.bat bootRun
```

From a second terminal at the repository root:

```powershell
Set-Location frontend
npm ci
npm run dev
```

Open [Narrekappe Academy](http://127.0.0.1:5173). Vite proxies `/api` to the loopback backend. If the backend runs on a different port, set `BACKEND_URL` in the frontend terminal before starting Vite. A hosted build should serve `frontend/dist` and forward `/api` on the same HTTPS origin. Set `SECURE_COOKIE=true` when serving the portal over HTTPS.

## Accounts and workspaces

Register an **Administrator** account and sign in to open its automatically created workspace. Use **New Workspace** to create another and the workspace menu to switch. **Workspace Settings** lets you rename or delete the current workspace. Deletion revokes access and retains its records. Stop active labs and wait for pending lab cleanup before deleting.

Register a **Student** account separately, then add its registered email from **Student Management**. Search by name or email and select multiple students to remove them from the workspace together. Students can switch between their memberships after signing in. Both account types can change their display name under **Profile**. The current deployment supports self-registration without an email verification service, so run the PoC in a trusted environment where email addresses can be confirmed independently.

Passwords use salted PBKDF2-HMAC-SHA256 through Spring Security. Login and registration are rate-limited in PostgreSQL. The server stores the hash of the opaque session token, and the browser receives an HttpOnly, SameSite=Strict cookie. Sessions expire after eight hours and are revoked on sign-out. For hosting, serve the portal and API on the same HTTPS origin with `SECURE_COOKIE=true`.

Removing a student revokes access to that workspace immediately. The worker reconciles and stops known labs through the Orchestrator. When cleanup is pending, the administrator can see its status and re-add the student after confirmation. The existing Orchestrator API provides lab stop and status operations. Any already-issued external connection remains dependent on the Orchestrator and connection gateway ending that lab.

Flyway retains existing anonymous assignment, attempt, answer and lab records. They remain unassigned and cannot be claimed by a self-registered account. Assignments created after the migration have a workspace. An attempt derives its workspace through its assignment, and membership history stays in the database after removal and reactivation.

## Content and progress

Open **Assignment Management** in your administrator workspace. Add reusable topics there, then choose one from the topic dropdown in **Create Assignment**. New topic names use 1–20 characters and are stored in uppercase. A topic can be deleted after all current assignments using it have been reassigned or deleted. Flyway registers the current topics from existing workspace assignments and preserves their prior revision labels.

Use **Add Question** for theory content. Pick multiple choice or short answer, set the correct answer and points, and select **Publish to student catalog** when the assignment is ready. The API saves each edit as a new revision. Active and completed attempts retain the revision the student started, even after an assignment is unpublished or deleted. Short-answer grading trims leading and trailing whitespace and compares text case-sensitively. Practical completion is recorded manually after Orchestrator confirms the lab has stopped.

**Completed Assignments** tracks completed work against the available catalog and assignment history. **Learning Performance** uses earned points divided by the available points on completed, graded assignments. Manual practical completions count toward completion. **View Assignment Grades** shows completed, in-progress and not-started work. Completed work links to the submitted assignment, where students and the workspace administrator can see scores, incorrect answers and the correct answers for those questions.

## Connect Orchestrator

Set `ORCHESTRATOR_BASE_URL` to the HTTPS origin supplied by the infrastructure team, including their port, and set `ORCHESTRATOR_API_TOKEN` to their bearer token. `ORCHESTRATOR_TIMEOUT` controls connection and request timeout. The backend must be able to reach that address, and the Java trust store must trust the server certificate. Add a practical assignment using a real template ID issued by the infrastructure team.

The backend calls exactly `POST /labs`, `GET /labs/{attemptId}`, `POST /labs/{attemptId}/stop`, `POST /labs/{attemptId}/reset`, `GET /monitoring` and `GET /alerts`. The browser calls the backend's `/api/v1` endpoints. Monitoring and alerts display independent connection states. Administrators see only lab records and alerts associated with their workspace. The platform keeps shared server and slot capacity telemetry internal. The portal enables Connect only when the lab is ready, both VMs report running and the response contains an HTTPS URL. A command with an ambiguous transport result is held for status reconciliation to avoid issuing the same operation twice. The infrastructure team supplies VM provisioning, network isolation, traffic filtering and capacity.

## Verify

```powershell
# Backend, with DB_URL, DB_USER and DB_PASSWORD pointing to a local test database
.\gradlew.bat test bootJar

# Frontend
npm run build
```

With both servers running against a dedicated test PostgreSQL database, run this from the repository root. The script creates test records and exercises the API through the frontend proxy. Add `--without-orchestrator` when testing an unconfigured Orchestrator.

```powershell
node scripts/verify-platform.mjs http://127.0.0.1:5173 --test-database --without-orchestrator
```

The script verifies account and session behavior, workspace isolation and deletion, topic validation and references, revision-aware grading and review, progress, atomic bulk offboarding, and lab authorization. Validating actual VM provisioning, lab cleanup and network isolation requires the live infrastructure.


## API Contracts

Browser workspace routes call existing assignment, attempt and progress endpoints with `X-Workspace-Id`. The backend validates account, ownership or active membership and resource scope on each request. Use `GET /api/v1/workspaces` to discover accessible spaces. Account operations are under `/api/v1/session`. Workspace administrators manage membership through `/api/v1/admin/students`.

The [Orchestrator API contract](contracts/orchestrator-api.yaml) is the shared OpenAPI 3.1.0 specification. The Backend consumes the API and the Orchestrator provides it. Both services must comply with this contract. Changes require review from both service owners before merging.

## Push size limits

Run `git config --local core.hooksPath .githooks` once after cloning. The versioned pre-push hook uses Node.js and checks the combined outgoing history across all refs in a push. It allows up to 10,000,000 bytes per file object and 20,000,000 bytes of new file content per push. It counts uncompressed Git blobs, including file versions added or modified in intermediate commits, and counts identical content once.

GitHub Actions checks each updated ref after GitHub accepts the push. The local hook provides the pre-push block and the combined limit when a single push updates multiple refs.
