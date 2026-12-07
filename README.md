# DealShield

**Payment Request Coordination and Transaction Tracking**

DealShield is a full-stack web application that coordinates payment requests between customers and business owners. Both sides see one shared status, notifications and a per-request chat, instead of scattered messages.

> **Important: payments are simulated.** DealShield does not charge cards, hold or transfer funds, or send email. The workflow tracking is real software behavior; the money side is a simulation.

Course project for **CSE 3220: Software Engineering and Project Management Laboratory**.

---

## Table of Contents

- [Features](#features)
- [User Roles](#user-roles)
- [Workflow](#workflow)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Data Model](#data-model)
- [Getting Started](#getting-started)
- [Testing](#testing)
- [Continuous Integration](#continuous-integration)
- [Deployment and Observability](#deployment-and-observability)
- [Security](#security)
- [Limitations](#limitations)
- [Team](#team)

---

## Features

- Create, send and cancel payment requests (owners can send to an email address, even if the customer has not registered yet)
- Accept or decline requests (customers)
- Record delivery (owner) and release (customer)
- Transaction tracking with amount, commission handling, currency, payment method and status
- Two commission modes: added to the customer amount, or deducted from the owner payout
- In-app notifications with unread counts; mark one or all as read
- Per-request chat (the UI refreshes every 5 seconds; this is polling, not instant real-time messaging)
- Role-based dashboards and route guarding
- Profile and password management for customers and owners

## User Roles

| Role | Capabilities |
|---|---|
| `CUSTOMER` | Review requests, accept or decline, record release, view transactions, manage profile |
| `BUSINESS_OWNER` | Send and cancel requests, record delivery, track requests, manage profile |
| `ADMIN` | Read-only view of users, requests and transactions |

## Workflow

```
1. Request sent  →  2. Review  →  3. Delivery  →  4. Release  →  5. Tracked
   (owner)          (customer      (owner          (customer      (transaction
                    accepts or      records)        records)       status)
                    declines)
```

Owners can also cancel a request. Every step updates the shared status.

## Tech Stack

**Frontend:** React 19, TypeScript 5.9, Vite 7, React Router 7

**Backend:** Java 25, Spring Boot, Spring Data JPA, REST API with validation and DTOs

**Database:** PostgreSQL

**Security:** JWT (stateless authentication), role-based authorization, BCrypt password encoding

**Tooling:** Maven Wrapper, Docker Compose, GitHub Actions, Actuator and Micrometer (Prometheus metrics)

## Architecture

```
React frontend → Controllers → Services → Repositories → PostgreSQL
                  (Spring Boot    (business   (Spring Data
                   REST, JWT)      workflows)   JPA)
                                      │
                                      └→ PaymentGateway (disabled or sandbox)
```

Design patterns in use:

| Pattern | Where |
|---|---|
| Layered / MVC-style | Controllers handle HTTP, services hold workflows, repositories persist |
| Repository | JPA interfaces isolate data access from service logic |
| DTO | API payloads are separate from JPA entities |
| Dependency injection | Constructor injection allows test substitutes |
| State-transition logic | Status enums plus service checks guard allowed transitions |
| Context / Provider | `AuthProvider` shares session state; `RequireRole` guards routes |
| Strategy (GoF) | `PaymentGateway` (disabled or sandbox), selected by `PaymentGatewayConfiguration` |

Only Strategy is a formal GoF pattern here; the rest are architectural or framework patterns. Guarded transitions are state-transition logic, not the full GoF State pattern.

## Data Model

Core entities: users, payment requests, transactions, notifications and chat messages.

<!-- Add your ER diagram image here, for example: -->
<!-- ![ER Diagram](docs/er-diagram.png) -->

## Getting Started

### Prerequisites

- Java 25 (JDK)
- Node.js 20+
- PostgreSQL (or Docker)
- Docker and Docker Compose (optional, for the all-in-one setup)

### Clone

```bash
git clone https://github.com/<your-username>/<your-repo>.git
cd <your-repo>
```

### Option 1: Docker Compose (frontend, backend, PostgreSQL)

```bash
docker compose up --build
```

### Option 2: Run locally

**Backend**

```bash
cd <backend-folder>
./mvnw spring-boot:run
```

**Frontend**

```bash
cd <frontend-folder>
npm ci
npm run dev
```

### Configuration

Set your database connection, JWT secret and payment gateway mode through environment variables or `application.properties`. Do not commit real secrets.

<!-- List your actual variable names here, for example: -->
<!-- SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME, SPRING_DATASOURCE_PASSWORD, JWT_SECRET -->

## Testing

```bash
cd <backend-folder>
./mvnw test
```

Current backend test suite (from source):

- 22 Java test files, 134 test methods
- About 92 unit-focused and 42 integration-context-focused methods (a practical classification; tests are not formally tagged)
- Integration-style classes include `AuthFlowIntegrationTest`, `SecurityConfigurationTest`, `RegistrationAuthenticationIntegrationTest` and `DealshieldApplicationTests`
- Some tests use mocks; they are not full end-to-end tests
- There are no frontend unit tests, and no pass rate is claimed

## Continuous Integration

GitHub Actions runs on every push and pull request:

| Job | Steps |
|---|---|
| Backend | Ubuntu, PostgreSQL 16, Temurin Java 25, Maven cache, `./mvnw test` |
| Frontend | Ubuntu, Node 20, `npm ci`, `npm run build` |

CI validates tests and builds only. It does not auto-deploy.

## Deployment and Observability

- **Local:** Docker Compose runs the frontend, backend and PostgreSQL.
- **Render:** used for backend deployment.
- **Metrics:** Actuator and Micrometer expose `/actuator/prometheus`, protected by HTTP Basic credentials. No Grafana dashboard or scrape job is provisioned automatically; it must be configured separately.

## Security

- JWT stateless authentication
- Role-based authorization
- BCrypt-encoded passwords
- Input validation on requests
- Metrics endpoint uses separate HTTP Basic credentials; the rest of the app uses JWT
- No real money is processed: no charges, custody or transfers. No certifications are claimed.

## Limitations

- Payments are simulated (disabled or sandbox gateway)
- Chat uses 5-second polling, not WebSockets
- No frontend unit tests
- No auto-deploy pipeline
- Admin role is read-only

## Team

| Name | Roll |
|---|---|
| Sabyasachi Sadhu Turjo | 2207093 |
| Md Abutaleb Islam | 2207108 |
| Sheikh MD Ahad Al Nabil | 2207120 |

CSE 3220: Software Engineering and Project Management Laboratory
