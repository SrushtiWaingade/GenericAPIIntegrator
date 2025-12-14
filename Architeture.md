# Architecture

This doc explains how the AI API Integrator is structured, how requests flow through the system, and where to extend it.

## Runtime flow
1) `UserFetchController` receives `GET /fetch/users/{systemName}`.
2) `UserFetchService` loads the API config and field mappings for `systemName` from Mongo.
3) `GenericApiClient` builds an HTTP request from the config (URL, headers, query/body params, pagination) and calls the provider via Nango.
4) Responses are parsed with JSONPath (`responseItemsPath`) into per-user `JsonNode` objects.
5) Each `JsonNode` is mapped into a `TempUser` using configured `FieldMapping` rules.
6) `TempUser` documents are stored in Mongo `temp_users`; the API returns a count summary.

## Components
- `UserFetchController`: HTTP entrypoint; converts domain exceptions to HTTP responses.
- `UserFetchService`: Orchestrates config lookup, calls the generic client, maps users, persists batch, returns `FetchUsersResponse`.
- `GenericApiClient`: Stateless OkHttp-based client that:
    - Validates config.
    - Builds URLs with static query params and pagination params when pagination is not body-based.
    - Builds request bodies (for POST/PUT/PATCH) including pagination tokens when pagination is body-based.
    - Executes HTTP calls with configured headers (expects Nango credentials/connection info to already be present).
    - Extracts records using JSONPath (`responseItemsPath`), with fallback handling for array/root objects.
    - Handles cursor and offset pagination loops until completion.
- `CalendlySeedInitializer`: On startup, seeds a Calendly config + field mappings if none exist, reading Nango-related env vars.
- Data model (Mongo):
    - `ApiConfig`: request definition (baseUrl, endpointPath, httpMethod, headers, queryParams, bodyTemplate, pagination, responseItemsPath, connectionId, providerKey, enabled).
    - `FieldMapping`: JSONPath mapping per system (sourceField → targetField such as externalId/name/email).
    - `TempUser`: normalized user record with raw payload for auditing/debugging.
- Repositories: Spring Data Mongo repositories for the above documents.

## Pagination handling
- Types: `NONE`, `CURSOR`, `OFFSET`.
- Locations: `QUERY` (default) or `BODY`.
- Cursor: reads the next cursor from `pagination.cursorField`; parameter name defaults to `cursorParam` or falls back to `cursorField`.
- Offset: advances by `pageSize`; stops when a page returns fewer than `pageSize` items.
- Limit parameter: when provided, `limitParam` is sent with `pageSize` for both cursor and offset modes.

## Error handling and logging
- Known issues are surfaced as `400/404` from the controller; unexpected errors return `500`.
- `GenericApiClient` throws on non-2xx responses with a short response snippet to aid debugging.
- Logging is `DEBUG` for project packages by default (see `application.yml`).

## Configuration and secrets
- Outbound calls assume Nango headers are present in `ApiConfig.headers` (typically `Authorization: Bearer <NANGO_SECRET_KEY>`, `Connection-Id`, and `Provider-Config-Key`).
- Prefer supplying secrets via environment variables or an externalized `application.yml`; avoid committing real keys.
- Mongo connection and port are configurable via Spring properties.

## Extensibility
- To add a provider: create `api_configs` + `field_mappings` documents; no code changes required.
- Additional data domains (beyond users) can reuse `GenericApiClient` by supplying different `responseItemsPath` and mappings.
- Pagination/location/type can be extended by adding new enum values and handling in `GenericApiClient`.

## Dependencies
- Spring Boot 3, Spring Web, Spring Data MongoDB
- OkHttp for HTTP client
- Jackson for JSON serialization
- JsonPath for response traversal


