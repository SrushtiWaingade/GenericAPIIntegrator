# AI API Integrator

Spring Boot 3 (Java 21) service that fetches users from third-party SaaS APIs through Nango. API definitions (base URL, headers, pagination rules, JSON paths, and field mappings) live in MongoDB so new providers can be onboarded without redeploying.

## Overview
- DB-driven config for API requests, pagination, and response parsing.
- Generic HTTP client (OkHttp + JSONPath) that builds requests from config.
- User fetch pipeline stores normalized users in Mongo `temp_users`.
- Extensible: add a provider by inserting documents; no code change required.

## Prerequisites
- Java 21
- MongoDB (default `mongodb://localhost:27017/ai-api-integrator`)
- Nango account + connection IDs for each provider

## Quick start
```bash
# from repo root
./mvnw spring-boot:run
```
Environment overrides (preferred):
- `SPRING_DATA_MONGODB_URI` to point at your Mongo
- `NANGO_SECRET_KEY` for outbound proxy auth
- `NANGO_CALENDLY_CONNECTION_ID` and `NANGO_CALENDLY_PROVIDER_CONFIG_KEY` for the seeded Calendly example

[]: # (> Note: `src/main/resources/application.yml` contains sample keys; use environment variables or external config for real deployments.)

## REST API
- `GET /fetch/users/{systemName}`
    - Loads the API and field mappings for `{systemName}` from Mongo, calls the provider via Nango, persists users to `temp_users`, and returns:
      ```json
      {"systemName": "calendly", "usersFetched": 12}
      ```

## Data model (Mongo)
- `api_configs`: request definition per system (baseUrl, endpointPath, httpMethod, headers, queryParams, bodyTemplate, pagination, responseItemsPath, connectionId, providerKey, enabled).
- `field_mappings`: per-system mappings (`sourceField` JSONPath → `targetField` such as externalId/name/email).
- `temp_users`: normalized users {externalSystem, externalUserId, name, email, rawPayload, fetchedAt}.

## Adding a provider
1) Insert an `api_configs` document with Nango endpoint, headers (including Connection-Id/Provider-Config-Key), pagination rules, and `responseItemsPath` pointing to the array of users.
2) Insert `field_mappings` rows that map provider fields to `externalId`, `name`, and `email`.
3) Call `GET /fetch/users/<systemName>` to fetch and persist users.

## Calendly seed (example)
On startup, `CalendlySeedInitializer` seeds a Calendly config if none exists. It reads:
- `NANGO_SECRET_KEY`
- `NANGO_CALENDLY_CONNECTION_ID`
- `NANGO_CALENDLY_PROVIDER_CONFIG_KEY`

The seed targets `https://api.nango.dev/v1/users` and maps `$.id`, `$.firstName`, `$.email`.

## Development
- Run app: `./mvnw spring-boot:run`
- Logging defaults to `DEBUG` for `com.ai.integrator`.

## Useful references
- Generic client: `GenericApiClient`
- User ingestion: `UserFetchService`
- REST entrypoint: `UserFetchController`
- Seed data: `CalendlySeedInitializer`

For deeper design notes, see `ARCHITECTURE.md`.
