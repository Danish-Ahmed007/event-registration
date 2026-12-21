# Q1 – Event Registration System

Build and run:

```
mvn clean package                                              (compile, test, package)
java -cp target/event-registration-1.0.jar com.conference.Main  (demo)
```

---

## a) System Design and Development

The project is a Maven project ([pom.xml](pom.xml)). Each module is its own package.

| Module | Package | Classes | Job |
|---|---|---|---|
| Participant registration | `com.conference.registration` | `Participant`, `RegistrationRequest`, `RegistrationService` | Accepts requests and processes them concurrently |
| Session management | `com.conference.session` | `Session`, `SessionManager`, `SessionFullException`, `DuplicateRegistrationException` | Stores sessions and enforces capacity and duplicate rules |
| Registration records | `com.conference.records` | `RegistrationRecord`, `RecordStore` | Stores confirmed registrations |
| Demo | `com.conference` | `Main` | Shows every requirement in order |

- **Modularity:** each package can be changed on its own. For example, `RecordStore` could save to a file without touching `Session`.
- **High cohesion:** each class has one job. `Session` only knows its own seats. `RecordStore` only keeps records. `RegistrationService` only moves requests through the queue.
- **Low coupling:** `RegistrationService` uses only the public methods of `SessionManager`, `Session` and `RecordStore`. The session and records modules do not depend on the registration module.

---

## b) Concurrency and Asynchronous Programming

| Requirement | Where | How |
|---|---|---|
| ExecutorService / thread pool | `RegistrationService` constructor | `Executors.newFixedThreadPool(consumerCount)` runs the consumer threads. `shutdown()` calls `shutdown()` and `awaitTermination()`. |
| CompletableFuture | `RegistrationRequest.result`, `RegistrationService.submit()`, `Main.printOutcome()` | `submit()` returns a `CompletableFuture<RegistrationRecord>` straight away. A consumer later calls `complete(record)` or `completeExceptionally(e)`. `Main` uses `thenAccept`, `exceptionally` and `allOf(...).join()`. |
| Producer-Consumer | `RegistrationService.submit()` (producer), `RegistrationService.consume()` (consumer) | The producer puts a `RegistrationRequest` on a bounded `ArrayBlockingQueue` (capacity 100). Consumer threads `poll()` requests off the queue and call `process()`. |
| Lock to protect capacity | `Session.register()` | A `ReentrantLock` makes the duplicate check, the capacity check and the add a single step. Two threads can never both see the last free seat. |

**Why a lock and not only a semaphore:** a semaphore can count seats, but it cannot also stop the same participant registering twice in one atomic step. The lock covers both checks.

**Brief demonstration** (from [docs/demo-output.txt](docs/demo-output.txt)): 12 participants each ask for session AI (capacity 5) and session CLOUD (capacity 3). There are 3 consumer threads, plus one duplicate request.

```
  [log] pool-1-thread-1 registered P2 (Participant2) -> AI
  [log] pool-1-thread-2 registered P1 (Participant1) -> AI
  [log] pool-1-thread-3 registered P1 (Participant1) -> CLOUD
  ...
  [log] pool-1-thread-3 rejected P6: Session AI is full
  [log] pool-1-thread-1 rejected P5: Session CLOUD is full
  ...
  [log] pool-1-thread-3 rejected P1: P1 already registered for AI

=== 3) Session capacity check (lock prevents overbooking) ===
AI    : 5 / 5
CLOUD : 3 / 3
```

Three different pool threads process requests at the same time. Neither session goes over capacity.

---

## c) Developer Testing, TDD and Code Quality

### Red-Green-Refactor (feature: session registration rules in `Session.register()`)

Each phase's code and Maven output is saved in [docs/tdd/](docs/tdd/). Each phase is also its own commit on branch `feature/session-tdd`.

| Phase | Code | Result |
|---|---|---|
| RED | [docs/tdd/1-red/](docs/tdd/1-red/): `SessionTest` written first. `Session` is a stub (`register` does nothing, count returns 0). | `Tests run: 6, Failures: 6` – BUILD FAILURE |
| GREEN | [docs/tdd/2-green/](docs/tdd/2-green/): simplest code. A `synchronized` method with the checks written inline. | `Tests run: 6, Failures: 0` – BUILD SUCCESS |
| REFACTOR | [docs/tdd/3-refactor/](docs/tdd/3-refactor/): explicit `ReentrantLock` with `try/finally`, helper methods `isRegistered()` and `isFull()`, id validation. | `Tests run: 6, Failures: 0` – BUILD SUCCESS |

RED output excerpt:

```
[ERROR] Tests run: 6, Failures: 6, Errors: 0, Skipped: 0 <<< FAILURE! -- in com.conference.session.SessionTest
[ERROR] SessionTest.duplicateRegistrationIsRejected  Expected DuplicateRegistrationException to be thrown, but nothing was thrown.
[ERROR] SessionTest.concurrentRegistrationsNeverExceedCapacity  expected: <10> but was: <0>
[ERROR] SessionTest.validRegistrationIncreasesCount  expected: <1> but was: <0>
```

### Equivalence partitions and boundary values (capacity rule, capacity = 3)

| Partition | Registered before the request | Expected | Test |
|---|---|---|---|
| Seats free | 0 | Accepted | `validRegistrationIncreasesCount` |
| Boundary: last seat | 2, so the 3rd is accepted | Accepted (count = 3) | `registrationUpToCapacityIsAccepted` |
| Boundary: first over capacity | 3, so the 4th is rejected | `SessionFullException` | `registrationBeyondCapacityIsRejected` |
| Invalid capacity | capacity = 0 | `IllegalArgumentException` | `zeroCapacityIsRejected` |
| Already registered | same id again | `DuplicateRegistrationException` | `duplicateRegistrationIsRejected` |

### JUnit test cases

| Requirement | Test class | Test |
|---|---|---|
| Valid registration | `SessionTest` | `validRegistrationIncreasesCount`, `registrationUpToCapacityIsAccepted` |
| | `RegistrationServiceTest` | `validRegistrationCreatesRecord` |
| Duplicate registration | `SessionTest` | `duplicateRegistrationIsRejected` |
| | `RegistrationServiceTest` | `duplicateRegistrationIsRejected` |
| Session capacity limit | `SessionTest` | `registrationBeyondCapacityIsRejected`, `zeroCapacityIsRejected`, `concurrentRegistrationsNeverExceedCapacity` (100 threads, capacity 10) |
| | `RegistrationServiceTest` | `registrationWhenSessionFullIsRejected`, `concurrentRequestsNeverExceedCapacity` (50 requests, capacity 10, so exactly 10 accepted and 40 rejected) |

Test execution result (full log in [docs/test-results.txt](docs/test-results.txt)):

```
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in com.conference.registration.RegistrationServiceTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in com.conference.session.SessionTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Code quality

SonarQube is not installed on the lab machine, so two command-line tools did the same job:

- `javac -Xlint:all` (compiler warnings)
- `mvn checkstyle:check` with `google_checks.xml` and `-Dcheckstyle.violationSeverity=warning`. google_checks only gives warnings, so without that flag nothing is reported.

Before and after outputs are in [docs/quality/](docs/quality/).

| Code | Problem | Why it matters | Fix |
|---|---|---|---|
| `Main`: `new CompletableFuture[0]` | Raw type (`-Xlint:rawtypes`) | Turns off generic type checking | `new CompletableFuture<?>[0]` |
| `SessionFullException`, `DuplicateRegistrationException` | No `serialVersionUID` (`-Xlint:serial`) | Exceptions are `Serializable`, so the version could mismatch | Added `serialVersionUID = 1L` |
| `Session`, `RegistrationService`, `Main` | 11 lines over 100 characters (`LineLength`) | Hard to read and review | Wrapped the lines |
| `Main`, `RegistrationService`, `RegistrationRequest` | Import order (`CustomImportOrder`, 16) | Inconsistent style | Imports put in one sorted group |
| `Main.main()`: `service` | Declared 5 lines before first use (`VariableDeclarationUsageDistance`) | Reader has to keep it in mind too long | Moved the declaration next to `service.start()` |
| All classes | `Indentation` (245) | Google style wants 2 spaces. The project uses 4, the normal Java and lab convention. | Kept on purpose |
| All classes | `MissingJavadocMethod` / `MissingJavadocType` (23) | Asks for Javadoc on public members | Kept on purpose: each class has a short comment saying its job |

Result: `javac -Xlint:all` went from 3 warnings to 0. Checkstyle went from 297 warnings to 270. The 270 left are only the two style rules kept on purpose.

---

## d) Build Automation, CI/CD and Version Control

### Maven

`mvn clean package` runs compile, test (Surefire 3.2.5 + JUnit 5.10.2), then package. The result is `target/event-registration-1.0.jar`. If any test fails, the jar is not built.

### GitHub Actions – [.github/workflows/maven.yml](.github/workflows/maven.yml)

| Step | Meaning |
|---|---|
| `on: push (all branches)`, `pull_request (main)` | Runs whenever changes are pushed to any branch, or a pull request is opened against main |
| `runs-on: ubuntu-latest` | A fresh Linux machine from GitHub for each run |
| `actions/checkout@v4` | Downloads the repository code |
| `actions/setup-java@v4` (Temurin 17, `cache: maven`) | Installs Java 17 and caches downloaded dependencies so later runs are faster |
| `mvn -B clean package` | Compiles, runs all JUnit tests and builds the jar. A failing test makes the run fail (red ✗). |

### Git branches and commits

Each feature was built on its own branch and merged into `main` with `--no-ff`, so the history shows every branch:

```
*   Merge feature/ci-workflow
| * Add GitHub Actions workflow to build and test on every push
*   Merge fix/code-quality
| * Fix code-quality issues found by javac -Xlint and Checkstyle
*   Merge feature/registration-service
| * Add producer-consumer RegistrationService with CompletableFuture results
*   Merge feature/records-module
| * Add registration records module (RegistrationRecord, RecordStore)
*   Merge feature/session-manager
| * Add SessionManager to store and look up sessions
*   Merge feature/session-tdd: session module built with TDD
| * REFACTOR: use ReentrantLock and extract isRegistered/isFull helpers
| * GREEN: implement Session register with capacity and duplicate checks
| * RED: add failing Session tests for capacity and duplicate rules
* Set up Maven project with JUnit 5 and Surefire
```

To publish (gives the repository link and the pipeline run):

```
git remote add origin https://github.com/<user>/event-registration.git
git push -u origin --all
```

Then open the repository's **Actions** tab and take a screenshot of the green run.
