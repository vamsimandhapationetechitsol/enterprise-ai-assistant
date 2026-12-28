# API Documentation

## Overview

This document defines the API contracts and endpoint specifications for BankingAI Assistant. The document endpoints are now backed by the Document Service implementation.

---

## Authentication Service

**Base Path:** `/api/auth`

### Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/register` | Register a new user account |
| POST | `/login` | Authenticate a user and return a JWT token |
| POST | `/logout` | End a user session and invalidate the token |
| GET | `/me` | Return the current authenticated user profile and roles |

### Request/Response Examples

**POST /login**
```json
{
  "email": "user@example.com",
  "password": "********"
}
```

**Response:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIs...",
  "expiresIn": 3600
}
```

---

## Document Service

**Base Path:** `/api/documents`

### Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/` | Create document metadata |
| GET | `/?status={status}&category={category}` | List document metadata, optionally filtered by lifecycle status and category |
| GET | `/active` | List document metadata that has not been archived |
| GET | `/active/categories` | Get active document counts grouped by category |
| GET | `/archived/categories` | Get archived document counts grouped by category |
| GET | `/archived/owners` | Get archived document counts grouped by owner email |
| GET | `/archived/types` | Get archived document counts grouped by document type |
| GET | `/active/owners` | Get active document counts grouped by owner email |
| GET | `/active/types` | Get active document counts grouped by document type |
| GET | `/recent?limit={limit}` | List recently updated active document metadata; default limit is 10 |
| GET | `/archived/recent?limit={limit}` | List recently archived document metadata; default limit is 10 |
| GET | `/active/tags` | Count active documents per tag |
| GET | `/archived/tags` | Count archived documents per tag |
| GET | `/tags` | Return active and archived document counts together per tag |
| GET | `/tag/{tag}` | List document metadata matching a tag |
| GET | `/owner/{ownerEmail}` | List document metadata matching an owner email |
| GET | `/type/{documentType}` | List document metadata matching a document type |
| GET | `/page?page={page}&size={size}&sortBy={field}&descending={boolean}` | List sorted document metadata in pages; supported sort fields are `TITLE` and `UPDATED_DATE` |
| GET | `/{id}` | Retrieve document metadata |
| PUT | `/{id}` | Update document metadata |
| DELETE | `/{id}` | Archive document metadata |
| PUT | `/{id}/restore` | Restore an archived document to `INDEXED` status |
| POST | `/search` | Search documents by content or metadata |
| GET | `/summary` | Get document counts by lifecycle status |

### Document pagination

`GET /api/documents/page` uses zero-based pages. The default page size is 20
and the supported range is 1–100. Equal titles (ignoring case) or equal update
timestamps use ascending document ID as a tie-breaker in both sort directions.

For example, with two matching documents, `GET /api/documents/page?page=2&size=1`
returns an empty list and preserves the filtered totals:

```json
{"documents":[],"page":2,"size":1,"totalElements":2,"totalPages":2}
```

### Document counts by tag

Each document contributes once per distinct tag. Reports strip surrounding whitespace,
lowercase tags with `Locale.ROOT`, ignore null and blank values, and sort by tag.
For example, one indexed document tagged `["Risk", " risk "]` and one archived
document tagged `["RISK"]` produce this response from `GET /api/documents/tags`:

```json
[{"tag":"risk","activeCount":1,"archivedCount":1}]
```

### Document Upload Format

```json
{
  "title": "Quarterly Report",
  "type": "PDF",
  "ownerEmail": "manager@bankingai.local",
  "summary": "Quarterly financial performance summary",
  "category": "financial",
  "tags": ["quarterly", "finance", "2026"]
}
```

---

## Chat Service

**Base Path:** `/api/chat`

### Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/sessions` | Create a new chat session |
| GET | `/sessions/{id}` | Retrieve a chat session history |
| POST | `/sessions/{id}/messages` | Submit a user question and receive an AI response |
| DELETE | `/sessions/{id}` | Delete a chat session |

### Chat Message Format

**Request:**
```json
{
  "message": "Summarize the quarterly report",
  "context": ["doc_123", "doc_456"]
}
```

**Response:**
```json
{
  "response": "The quarterly report shows...",
  "sources": [
    {"docId": "doc_123", "title": "Quarterly Report"},
    {"docId": "doc_456", "title": "Financial Summary"}
  ]
}
```

---

## Audit and Observability

**Base Path:** `/api`

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/audit/events` | Review user and system activity logs |
| GET | `/health` | Service health check endpoint |
| GET | `/metrics` | Service metrics for monitoring (Prometheus format) |

---

## Security

- All endpoints except health require JWT authentication
- Tokens are passed via Authorization header: `Bearer <token>`
- Role-based access control applied to document and admin endpoints
- All API communication over HTTPS

---

## Notes

- OpenAPI/Swagger documentation will be generated from the codebase
- All timestamps returned in ISO 8601 format
