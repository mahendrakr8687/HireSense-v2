# HireSense v2

HireSense v2 is a full-stack job portal and applicant tracking system (ATS) built with Spring Boot microservices, Netflix Eureka, Spring Cloud Gateway, OpenFeign, MySQL 8.0+, and React/Vite.

The platform supports separate candidate, employer, and administrator experiences. It includes OTP registration, JWT authentication, job discovery and management, PDF resume uploads, resume parsing, deterministic ATS skill matching, application status workflows, and email notifications.

## Features

- Candidate registration through email OTP and JWT login
- Job seeker resume upload, parsing, profile editing, and PDF download
- Job search, filtering, creation, editing, activation, and deletion
- Candidate applications with duplicate prevention
- Employer applicant review and status updates
- Admin user and job management
- Deterministic ATS score, matched/missing skills, and staleness detection
- Optional local Ollama analysis with rule-based fallback
- Offline email mode or Gmail SMTP email delivery
- Windows DPAPI protection for database and application secrets

## Technology Stack

| Area | Technology |
| --- | --- |
| Backend | Java 17, Spring Boot 4.0.9, Spring Security, Spring Data JPA, Spring Cloud 2025.1.4 |
| Infrastructure | Netflix Eureka, Spring Cloud Gateway WebFlux, OpenFeign, Spring Actuator |
| Database | MySQL 8.0+, Hibernate |
| Authentication | JJWT 0.12.7, HS256 JWT, BCrypt passwords, email OTP |
| Resume Processing | Apache PDFBox, Ollama REST client, deterministic rule-based parser |
| Frontend | React 18, React Router 7, Axios, Vite 6, Tailwind CSS 3, Framer Motion |
| Build and Testing | Maven Wrapper, JUnit, Spring Test, MockMvc, H2 |
| Local Security | Windows DPAPI `CurrentUser` encrypted `.secrets/*.dpapi` vault |

## Architecture

```text
React Frontend (:3000)
        |
        | /api via Vite proxy
        v
API Gateway (:8090)
        |
        +--> Auth Service (:8081)       --> hiresense_auth_db
        +--> Job Service (:8082)        --> hiresense_jobs_db
        +--> Application Service (:8083) --> hiresense_application_db
        +--> Resume Service (:8084)      --> hiresense_resume_db

All backend services register with Eureka (:8761).
OpenFeign calls are used for synchronous cross-service communication.
```

The API gateway validates JWTs, injects trusted identity headers, and prevents external access to `/internal/` routes. Downstream services validate the shared internal service key and enforce Spring Security role checks.

## Services and Ports

| Component | Directory | Port | Database |
| --- | --- | ---: | --- |
| Eureka Server | `eureka-server` | 8761 | None |
| API Gateway | `api-gateway` | 8090 | None |
| Auth Service | `auth-service` | 8081 | `hiresense_auth_db` |
| Job Service | `job-service` | 8082 | `hiresense_jobs_db` |
| Application Service | `application-service` | 8083 | `hiresense_application_db` |
| Resume Service | `resume-service` | 8084 | `hiresense_resume_db` |
| React Frontend | `frontend` | 3000 | None |

Legacy `hiresense_db` is not used or modified by this implementation.

## Project Structure

```text
v2/
├── api-gateway/          JWT filtering, CORS, route forwarding
├── auth-service/         Registration, login, OTP, users, JWT
├── job-service/          Job CRUD, search, filtering, ownership
├── application-service/  Applications, status, ATS integration, email
├── resume-service/       PDF storage, parsing, profile, match scoring
├── eureka-server/        Service discovery
├── frontend/             React/Vite user interface
├── scripts/              Setup, start, stop, and verification scripts
├── docs/                 Detailed technical documentation
├── .env.example          Container/non-DPAPI environment template
├── pom.xml               Maven parent project
└── mvnw.cmd              Maven wrapper for Windows
```

## Prerequisites

- Windows 10/11
- JDK 17
- Node.js and npm
- MySQL 8.0+
- MySQL `mysql.exe` available on `PATH` or in the standard MySQL installation directory
- PowerShell

Optional:

- Ollama at `http://localhost:11434` with the `mistral` model
- Gmail account with a 16-character App Password for live SMTP

## Quick Start

Run from the `v2/` directory:

```powershell
.\setup-env.ps1
.\start-all.ps1
.\verify-all.ps1
```

`setup-env.ps1` validates Java and Node.js, secures secrets in DPAPI, prompts for the MySQL root password, creates the four HireSense databases, configures upload storage, and chooses offline or SMTP email mode.

`start-all.ps1` starts Eureka, four core microservices, the gateway, and the Vite frontend. It also writes process information to `.hiresense-pids.json` and opens the browser.

`verify-all.ps1` checks ports, actuator health, Eureka registration, and gateway/frontend routing.

Stop every tracked process with:

```powershell
.\stop-all.ps1
```

## Manual Startup

Start each backend process from `v2/`:

```powershell
.\mvnw.cmd spring-boot:run -pl eureka-server
.\mvnw.cmd spring-boot:run -pl auth-service
.\mvnw.cmd spring-boot:run -pl job-service
.\mvnw.cmd spring-boot:run -pl application-service
.\mvnw.cmd spring-boot:run -pl resume-service
.\mvnw.cmd spring-boot:run -pl api-gateway
```

Start the frontend:

```powershell
cd frontend
npm install
npm run dev
```

The development URLs are:

- Frontend: `http://localhost:3000`
- Gateway: `http://localhost:8090`
- Eureka: `http://localhost:8761`

## Configuration

Non-sensitive defaults are loaded by the scripts or Spring configuration. Secrets are stored in `.secrets/*.dpapi` and decrypted into process memory when the launcher runs.

| Variable | Purpose |
| --- | --- |
| `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD` | MySQL connection |
| `EUREKA_HOST`, `EUREKA_PORT`, `EUREKA_URL` | Eureka discovery |
| `JWT_SECRET`, `JWT_EXPIRATION_MS` | JWT signing and lifetime |
| `INTERNAL_SERVICE_KEY` | Shared gateway-to-service and Feign authentication |
| `EMAIL_MODE` | `OFFLINE` or `SMTP` |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP credentials |
| `SMTP_HOST`, `SMTP_PORT` | SMTP provider |
| `FILE_UPLOAD_DIR` | Stored resume PDF directory |
| `CORS_ALLOWED_ORIGINS` | Allowed frontend origin |
| `VITE_API_BASE_URL` | Optional frontend API override |

Do not commit real passwords or secret values. Use `.env.example` as a deployment reference, but note that Windows automation is designed around the DPAPI vault.

## Main Workflows

### Candidate

1. Register and verify email OTP.
2. Log in and receive a JWT.
3. Upload a PDF resume.
4. Review or edit the generated resume profile.
5. Search jobs and apply.
6. Track applications and ATS match details.

### Employer

1. Register with the `EMPLOYER` role.
2. Create, edit, activate, deactivate, or delete jobs.
3. Review candidate applications.
4. View matched and missing skills.
5. Shortlist or reject candidates.

### Administrator

1. View all users and jobs.
2. Search and filter users.
3. Block or unblock accounts.

## API Entry Points

All external requests use the gateway:

- `http://localhost:8090/api/auth/**`
- `http://localhost:8090/api/jobs/**`
- `http://localhost:8090/api/applications/**`
- `http://localhost:8090/api/resumes/**`

The Vite proxy exposes the same API namespace at `http://localhost:3000/api/**`.

Protected endpoints require:

```http
Authorization: Bearer <jwt>
```

Internal `/api/**/internal/**` routes are blocked at the public gateway and are only used by trusted service-to-service calls.

See [API_REFERENCE.md](docs/API_REFERENCE.md) for endpoint details.

## Testing

Backend tests run against H2 databases with Eureka disabled:

```powershell
.\mvnw.cmd test
.\mvnw.cmd test -pl auth-service
.\mvnw.cmd test -pl job-service
.\mvnw.cmd test -pl application-service
.\mvnw.cmd test -pl resume-service
```

Existing Surefire reports cover 264 backend test cases, including unit and MockMvc integration tests. Live SMTP, live Ollama, live MySQL, and frontend browser tests are not fully automated.

See [TESTING.md](docs/TESTING.md) for the test inventory and [KNOWN_GAPS.md](docs/KNOWN_GAPS.md) for implementation limitations.

## Documentation

| Document | Purpose |
| --- | --- |
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | Topology, security, communication, and future interview service |
| [BACKEND.md](docs/BACKEND.md) | Backend package and request-flow details |
| [FRONTEND.md](docs/FRONTEND.md) | React structure, routes, contexts, and API usage |
| [DATABASE.md](docs/DATABASE.md) | Database-per-service schema documentation |
| [API_REFERENCE.md](docs/API_REFERENCE.md) | Public, authenticated, and internal REST endpoints |
| [USER_FLOWS.md](docs/USER_FLOWS.md) | End-to-end role workflows |
| [SETUP_AND_RUN.md](docs/SETUP_AND_RUN.md) | Environment setup and operational commands |
| [TESTING.md](docs/TESTING.md) | Automated test scope and verification |
| [KNOWN_GAPS.md](docs/KNOWN_GAPS.md) | Current gaps, inconsistencies, and technical debt |

## Repository Notes

- Run commands from `v2/`, not the legacy repository root.
- The legacy top-level `auth-service/` and `eureka-server/` modules are separate artifacts and are not part of the active `v2` Maven reactor.
- The repository may contain `target/`, `node_modules/`, generated `.secrets/`, and local resume data. Do not commit runtime secrets or generated dependencies.

