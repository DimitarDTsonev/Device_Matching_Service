# Device Matching Service

A Spring Boot REST backend that accepts a User-Agent string, extracts the operating-system
and browser characteristics, and either creates a new device profile or matches an existing
profile and atomically increments its hit count.

The service uses Aerospike as its database and Yauaa as its primary User-Agent parser.
Common raw User-Agent formats are also inspected as a fallback so detailed values such as
`Windows NT 10.0` and `Chrome/120.0.0.0` are preserved.

## Features

- Match or create a device from a User-Agent string
- Deterministic device IDs based on OS and browser characteristics
- Atomic hit-count increments
- Race-safe `UPDATE_ONLY` / `CREATE_ONLY` Aerospike operations
- Retrieve a device by ID
- Retrieve all devices for an exact OS name
- Delete one device
- Batch-delete multiple devices
- Pretty-printed JSON responses
- Consistent `400`, `404`, and `503` error responses
- Unit, web-layer, repository, and optional live Aerospike tests
- JaCoCo coverage report
- Generated Javadocs with doclint validation
- IntelliJ HTTP Client examples in `requests.http`

## Matching model

A device profile is uniquely identified by these four normalized values:

1. OS name
2. OS version
3. Browser name
4. Browser version

The values are normalized and hashed with SHA-256 to create a stable `deviceId`. Sending the
same characteristics again therefore targets the same Aerospike record.

The repository performs a bounded race-safe operation:

1. Try to increment an existing record using Aerospike `UPDATE_ONLY`.
2. If the record does not exist, try to create it using `CREATE_ONLY` with `hitCount = 1`.
3. If another request creates it first, retry the update operation.

This avoids duplicate profiles, lost increments, and partial records during concurrent requests.

## Architecture

```text
HTTP request
    |
    v
DeviceController
    |
    v
DeviceService -----> UserAgentParser -----> Yauaa
    |
    v
DeviceRepository
    |
    v
Aerospike
```

| Package | Responsibility |
|---|---|
| `web` | REST controller, validation, DTO mapping, and exception handling |
| `service` | Application use cases and orchestration |
| `repository` | Aerospike persistence and concurrency handling |
| `useragent` | User-Agent parsing abstraction and Yauaa adapter |
| `support` | Deterministic device-key generation |
| `domain` | Immutable domain records |
| `config` | Spring, Aerospike, and Yauaa configuration |

## Technology stack

| Concern | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.1.0 |
| Database | Aerospike Community Edition |
| Aerospike client | `aerospike-client-jdk21` 10.3.0 |
| User-Agent parser | Yauaa 7.32.0 |
| Build | Maven |
| Tests | JUnit 5, Mockito, AssertJ, MockMvc |
| Coverage | JaCoCo |

## Prerequisites

Install the following tools:

- JDK 21 or newer
- Maven 3.9 or newer
- Docker with Docker Compose
- IntelliJ IDEA with Java, Maven, Docker Compose, and HTTP Client support

Verify the command-line tools:

```bash
java -version
mvn -version
docker --version
docker compose version
```

---

# Using the application through IntelliJ IDEA

## 1. Open the Maven project

1. Extract the project archive.
2. Open IntelliJ IDEA.
3. Select **File → Open**.
4. Select the `device-matching-service` folder that contains `pom.xml`.
5. Trust the project when IntelliJ asks.
6. Wait for Maven dependencies to finish importing.

If dependencies are not imported automatically:

1. Open the **Maven** tool window.
2. Click **Reload All Maven Projects**.

## 2. Configure Java 21

Open:

```text
File → Project Structure → Project
```

Set:

```text
Project SDK: 21 or newer
Language level: SDK default
```

Also verify the Maven importer JDK under:

```text
Settings → Build, Execution, Deployment → Build Tools → Maven → Importing
```

## 3. Start Aerospike

### Option A: IntelliJ terminal

Open the **Terminal** tool window in IntelliJ and run:

```bash
docker compose up -d
```

Check that the container is running:

```bash
docker compose ps
```

View its logs when troubleshooting:

```bash
docker compose logs -f aerospike
```

### Option B: Docker Compose from the Project view

When IntelliJ Docker support is configured, right-click `docker-compose.yml` and select
**Run**. The Aerospike service should appear in the **Services** tool window.

## 4. Start the Spring Boot application

Open:

```text
src/main/java/com/example/devicematch/DeviceMatchingApplication.java
```

Click the green run icon beside the class or its `main` method, then select:

```text
Run 'DeviceMatchingApplication'
```

You can also press `Ctrl+Shift+F10` while the class is open.

The application starts on:

```text
http://localhost:8080
```

There is intentionally no web page at `/`. Opening `http://localhost:8080` in a browser may
return `404`; the application exposes REST endpoints under `/api/v1/devices`.

## 5. Use `requests.http`

Open the root-level file:

```text
requests.http
```

Each request has a green run icon in the editor gutter. Click it to send that specific request.
The response appears inside IntelliJ and is saved in the IDE's HTTP request history.

Run the requests in the numbered order for the clearest demonstration. Response-handler scripts:

- verify expected status codes and important response fields;
- save returned IDs such as `windowsDeviceId`;
- reuse those IDs in later GET and DELETE requests;
- verify that the second identical match increments `hitCount`;
- log useful information in the **Response Handler** tab.

The saved global variables remain available for the current IntelliJ session. If a request says
that a variable cannot be resolved, run the earlier device-creation request first.

## Recommended IntelliJ demonstration sequence

Run these requests from `requests.http`:

1. Match Chrome on Windows.
2. Match the same device again and confirm the same ID with a larger hit count.
3. Demonstrate that the JSON body takes precedence over the `User-Agent` header.
4. Create Edge/Windows, Safari/macOS, Firefox/Linux, Chrome/Android, and Safari/iOS profiles.
5. Retrieve a device by ID.
6. Query all devices with `osName=Windows NT`.
7. Query an OS with no matches and receive an empty list.
8. Batch-delete devices, including duplicate and nonexistent IDs.
9. Confirm a deleted device returns `404`.
10. Demonstrate idempotent single deletion.
11. Run invalid-input requests and inspect the `400` responses.

---

# Running from a terminal

## Start Aerospike

```bash
docker compose up -d
```

The Compose file uses the pinned image `aerospike/aerospike-server:8.1.1.0`, exposes ports
`3000-3002`, disables telemetry, and stores data in the `aerospike-data` Docker volume.

## Start with Maven

```bash
mvn spring-boot:run
```

## Build and run the executable JAR

```bash
mvn clean package
java -jar target/device-matching-service-1.0.0.jar
```

## Stop the environment

Keep persisted database data:

```bash
docker compose down
```

Remove the container and all stored Aerospike data:

```bash
docker compose down -v
```

Use `down -v` when you want every demonstration to start with an empty database.

---

# API reference

Base URL:

```text
http://localhost:8080/api/v1/devices
```

| Operation | Method and path | Success response |
|---|---|---|
| Match or create | `POST /api/v1/devices/match` | `201` for new, `200` for existing |
| Get by ID | `GET /api/v1/devices/{id}` | `200` |
| Find by OS | `GET /api/v1/devices?osName={name}` | `200` with JSON array |
| Delete one | `DELETE /api/v1/devices/{id}` | `204` |
| Delete many | `DELETE /api/v1/devices?ids={id1},{id2}` | `200` with summary |

## Match or create a device

### JSON-body form

```http
POST /api/v1/devices/match
Content-Type: application/json

{
  "userAgent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
}
```

Equivalent `curl` request:

```bash
curl -i -X POST http://localhost:8080/api/v1/devices/match \
  -H "Content-Type: application/json" \
  -d '{"userAgent":"Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"}'
```

### Header form

```bash
curl -i -X POST http://localhost:8080/api/v1/devices/match \
  -H "User-Agent: Mozilla/5.0 (X11; Linux x86_64; rv:121.0) Gecko/20100101 Firefox/121.0"
```

When both sources are present, a non-blank JSON-body value takes precedence over the header.
The accepted User-Agent length is limited to 2048 characters.

### New-device response

```http
HTTP/1.1 201 Created
Location: /api/v1/devices/{deviceId}
```

```json
{
  "deviceId" : "273e53deef2e69afaffbb5e4eef099c2ba7e82a1c26b4db3722db1d3ccfaf671",
  "hitCount" : 1,
  "osName" : "Windows NT",
  "osVersion" : "10.0",
  "browserName" : "Chrome",
  "browserVersion" : "120.0.0.0"
}
```

Sending the same matching characteristics again returns `200 OK`, the same `deviceId`, and an
incremented `hitCount`.

## Get a device by ID

```bash
curl http://localhost:8080/api/v1/devices/DEVICE_ID
```

Returns:

- `200 OK` when the device exists;
- `404 Not Found` when it does not exist.

## Find devices by OS name

```bash
curl "http://localhost:8080/api/v1/devices?osName=Windows%20NT"
```

The OS name is trimmed but otherwise matched exactly against the parser's stored value. The
response is a JSON array and may be empty.

## Delete one device

```bash
curl -i -X DELETE http://localhost:8080/api/v1/devices/DEVICE_ID
```

The operation is idempotent and returns `204 No Content` even if the record is already absent.

## Delete multiple devices

```bash
curl -i -X DELETE \
  "http://localhost:8080/api/v1/devices?ids=DEVICE_ID_1,DEVICE_ID_2,DEVICE_ID_3"
```

IDs are trimmed and deduplicated before an Aerospike batch-delete operation.

Example response:

```json
{
  "requested" : 3,
  "deleted" : 2
}
```

---

# Error responses

Errors use a consistent body:

```json
{
  "status" : 400,
  "error" : "Bad Request",
  "message" : "Description of the problem"
}
```

| Status | Meaning |
|---|---|
| `400 Bad Request` | Missing, blank, oversized, or malformed input |
| `404 Not Found` | Requested device ID does not exist |
| `503 Service Unavailable` | Aerospike is unavailable |

Aerospike details are logged by the server but are not exposed to API clients.

---

# Tests and quality checks

## Run all tests

Start Aerospike first so the live tests run instead of being skipped:

```bash
docker compose up -d
mvn clean test
```

## Run the complete final verification

```bash
mvn clean verify
```

This command:

- enforces Java 21+ and Maven 3.9+;
- compiles the project;
- runs unit and controller tests;
- runs live repository tests when Aerospike is available;
- generates the JaCoCo report;
- generates Javadocs;
- validates Javadocs using doclint;
- packages the executable JAR.

Expected final output:

```text
BUILD SUCCESS
```

## Run tests through IntelliJ

- Run one test: open the test class and click the green icon beside the test method.
- Run a test class: click the green icon beside the class declaration.
- Run all tests: right-click `src/test/java` and select **Run 'All Tests'**.
- Run Maven verification: open the Maven tool window and execute **Lifecycle → verify**.

## Test coverage

Open:

```text
target/site/jacoco/index.html
```

From Git Bash on Windows:

```bash
start target/site/jacoco/index.html
```

## Javadocs

Generate separately with:

```bash
mvn javadoc:javadoc
```

Open:

```text
target/site/apidocs/index.html
```

From Git Bash on Windows:

```bash
start target/site/apidocs/index.html
```

## Test scopes

| Test class | Scope |
|---|---|
| `DeviceKeyTest` | Stable hashing and normalization |
| `YauaaUserAgentParserTest` | Real parsing and detailed-version fallback |
| `DeviceServiceTest` | Service orchestration and repository delegation |
| `AerospikeDeviceRepositoryTest` | Policies and race-retry behavior with mocked Aerospike |
| `DeviceControllerWebTest` | HTTP statuses, JSON, headers, validation, and errors |
| `AerospikeDeviceRepositoryLiveTest` | Live CRUD, OS query, batch delete, and concurrency |

The live tests use an isolated set, clear their data, and do not depend on execution order.
They skip automatically when Aerospike cannot be reached.

---

# Configuration

Default configuration is stored in:

```text
src/main/resources/application.yml
```

| Environment variable | Default |
|---|---|
| `AEROSPIKE_HOSTS` | `localhost:3000` |
| `AEROSPIKE_NAMESPACE` | `test` |
| `AEROSPIKE_SET` | `devices` |
| `AEROSPIKE_OS_INDEX` | `idx_devices_os_name` |

Example with multiple seed nodes:

```bash
export AEROSPIKE_HOSTS=node1:3000,node2:3000
mvn spring-boot:run
```

The application creates the secondary index required by the OS-name query during startup.
Only Aerospike's expected `INDEX_ALREADY_EXISTS` result is ignored; other index or connection
failures stop startup.

---

# Project structure

```text
src/
  main/
    java/com/example/devicematch/
      config/
      domain/
      repository/
      service/
      support/
      useragent/
      web/
    resources/application.yml
  test/java/com/example/devicematch/
    config/
    repository/
    service/
    support/
    useragent/
    web/
docker-compose.yml
pom.xml
requests.http
README.md
```

---

# Troubleshooting

## IntelliJ shows unresolved Maven imports

- Open the Maven tool window.
- Click **Reload All Maven Projects**.
- Confirm that the project and Maven importer both use JDK 21+.

## Application cannot connect to Aerospike

Run:

```bash
docker compose ps
docker compose logs aerospike
```

Confirm that port `3000` is available and that the container is healthy/running.

## Port 8080 is already in use

Stop the other process or start this service on another port:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
```

Then change the first line of `requests.http` to:

```http
@host = http://localhost:8081
```

## `{{windowsDeviceId}}` cannot be resolved

Run request **1** in `requests.http` first. It saves the ID in an IntelliJ HTTP Client global
variable for the current IDE session.

## A first match returns `200` instead of `201`

The profile already exists in the persisted Aerospike volume. This is valid behavior. Reset all
local data with:

```bash
docker compose down -v
docker compose up -d
```

## Opening `/` returns 404

This is expected. Use the REST endpoints under:

```text
http://localhost:8080/api/v1/devices
```
---