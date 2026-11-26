# Narrekappe Academy

A local cybersecurity training PoC. The portal offers anonymous Student and Admin modes. Students browse published assignments, submit theory answers for server-side grading and review their progress. Admin mode manages assignment content, questions, publication, student progress, and the Orchestrator monitoring and alerts feeds.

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

Both modes are open to the visitor, and Admin Mode exposes answer keys and lab controls. Keep this guest-mode PoC on loopback or behind infrastructure that restricts access to trusted PoC participants. Session cookies identify a browser session and preserve progress when the same browser returns.

## Content and progress

In Admin Mode select **Create Assignment**, fill in the details, and select **Add Question** for theory content. Pick multiple choice or short answer, set the correct answer and points, and select **Publish to student catalog** when the assignment is ready. The catalog starts empty. Manage an existing assignment to add, edit or remove questions, or to unpublish the assignment. Question changes are saved with the assignment.

The API saves each edit as a new revision. Active and completed attempts retain the revision the student started. A student resumes or reviews their existing attempt for the same assignment. Evidence from unpublished assignments stays in progress history. Short-answer grading trims leading and trailing whitespace and compares text case-sensitively. Practical completion is recorded manually after Orchestrator confirms the lab has stopped.

## Connect Orchestrator

Set `ORCHESTRATOR_BASE_URL` to the HTTPS origin supplied by the infrastructure team, including their port, and set `ORCHESTRATOR_API_TOKEN` to their bearer token. `ORCHESTRATOR_TIMEOUT` controls connection and request timeout. The backend must be able to reach that address, and the Java trust store must trust the server certificate. Add a practical assignment using a real template ID issued by the infrastructure team.

The backend calls exactly `POST /labs`, `GET /labs/{attemptId}`, `POST /labs/{attemptId}/stop`, `POST /labs/{attemptId}/reset`, `GET /monitoring` and `GET /alerts`. The browser calls the backend's `/api/v1` endpoints. Monitoring and alerts display independent connection states. The portal enables Connect only when the lab is ready, both VMs report running and the response contains an HTTPS URL. A command with an ambiguous transport result is held for status reconciliation to avoid issuing the same operation twice. The infrastructure team supplies VM provisioning, network isolation, traffic filtering and capacity.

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

The script verifies 30 concurrent guest sessions and five simultaneous theory attempts. Validating practical lab capacity, network isolation and permitted traffic requires the live infrastructure.


## API Contracts

The [Orchestrator API contract](contracts/orchestrator-api.yaml) is the shared OpenAPI 3.1.0 specification. The Backend consumes the API and the Orchestrator provides it. Both services must comply with this contract. Changes require review from both service owners before merging.

## Push size limits

Run `git config --local core.hooksPath .githooks` once after cloning. The versioned pre-push hook uses Node.js and checks the combined outgoing history across all refs in a push. It allows up to 10,000,000 bytes per file object and 20,000,000 bytes of new file content per push. It counts uncompressed Git blobs, including file versions added or modified in intermediate commits, and counts identical content once.

GitHub Actions checks each updated ref after GitHub accepts the push. The local hook provides the pre-push block and the combined limit when a single push updates multiple refs.
