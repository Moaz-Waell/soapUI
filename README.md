# SoapUI Demo · Campus Enrollment API

Course project for **Software Validation and Verification** (12th Project: Learn & Demo a Testing Tool).
We test a small but realistic Java REST API with **SoapUI Open Source 5.10**, using Equivalence Partitioning, Boundary Value Analysis and a Decision Table, and we catch a real boundary bug.

**Report and Quick Start Guide (D4):** submitted separately as a document.

**Presentation (D1):** open `presentation/index.html` in Chrome or Edge (works offline). Press F for fullscreen, N for speaker notes, O for an overview.

## What you need (check before you start)

| Tool | Version | How to check |
|---|---|---|
| Windows 10/11 (Mac and Linux also work) | | |
| JDK | 11 or newer | `java -version` in Command Prompt |
| SoapUI Open Source | 5.10 or newer | Download from https://www.soapui.org/downloads/latest-release/, run the installer with the defaults (Java is bundled) |

No internet, Maven, Spring or extra libraries needed. Everything runs on `localhost`.

## Reproduce the whole demo in under 15 minutes

### Step 1 · Get the code (1 min)
Download this repository as a ZIP and extract it, for example to `C:\soapui-demo`. Avoid very long folder paths.

### Step 2 · Start the API (1 min)
1. Open the `sut` folder and double click **`start-sut.bat`** (Mac/Linux: `./start-sut.sh`).
2. A black window says `Campus Enrollment API is running on http://localhost:8080`. **Leave it open.**
3. Check it in your browser at http://localhost:8080/health. You should see `{"status":"UP"}`.

### Step 3 · Open the tests in SoapUI (2 min)
1. Open SoapUI.
2. **File → Import Project**, choose `soapui-tests\CampusEnrollment-soapui-project.xml`.
3. The left panel now shows **Campus Enrollment API Tests** with 1 REST service and 5 TestSuites.

### Step 4 · Run the tests in SoapUI (3 min)
1. Double click the project name **Campus Enrollment API Tests**. A Project window opens.
2. Click the green **▶** at its top left. All 5 suites run one after another.
3. Expected result: **13 test cases pass, 1 fails** (`03 Boundary Value Analysis`). That red one is the bug we planted on purpose.
4. To see why, double click the red TestCase **BVA rows from bva_boundaries.csv**, run it, then double click the red **POST row** entry in the log at the bottom. The message reads
   `BVA20 overload edge gpa 3.00 with 19 credits: expected HTTP 201 but got 422`.

### Step 5 · Run from the command line and get an HTML report (2 min)
1. Keep the API running.
2. Double click **`soapui-tests\run-tests.bat`**. It finds any SoapUI version installed under `C:\Program Files\SmartBear` by itself. If yours is somewhere else, set `SOAPUI_HOME` at the top of the file.
3. It runs every suite without the GUI, writes JUnit XML into `soapui-tests\reports`, builds `report.html` and opens it. You will see 14 test cases with 1 failure and the reason.

### Step 6 · Fix the bug and rerun (2 min)
1. Open `sut\EnrollmentApi.java` and find rule **R5** (search for `OVERLOAD_MIN_GPA) {`).
2. Change `gpa <= OVERLOAD_MIN_GPA` to `gpa < OVERLOAD_MIN_GPA`.
3. In the API window press **Ctrl + C**, then start it again with `start-sut.bat`.
4. Run the tests again (Step 4 or Step 5). Everything is green, 14 out of 14.
5. **Change it back** to `<=` before the next rehearsal so the bug is there for the demo.

## What the API does

| Method | Path | Purpose |
|---|---|---|
| GET | `/health` | Is the API alive |
| POST | `/api/enrollments` | Request an enrollment, body like `{"studentId":"20231234","semester":"FALL2026","gpa":3.6,"creditHours":15}` |
| GET | `/api/enrollments/{id}` | Read one enrollment |
| GET | `/api/enrollments?studentId=...` | List a student's enrollments |
| DELETE | `/api/enrollments/{id}` | Cancel an enrollment |

| Rule | Meaning | If broken |
|---|---|---|
| R1 | `studentId` is exactly 8 digits | 400 |
| R2 | `gpa` is a number 0.00 to 4.00 | 400 |
| R3 | `creditHours` is a whole number 3 to 21 | 400 |
| R4 | GPA below 2.00 (probation) allows at most 12 hours | 422 REJECTED |
| R5 | 19 to 21 hours (overload) needs GPA 3.00 or higher | 422 REJECTED |
| R6 | One enrollment per student per semester | 409 CONFLICT |
| R7 | Tuition is 1,500 EGP per credit hour | |
| R8 | GPA 3.50 or higher gets 20% off | |

**Planted defect:** R5 is coded as `gpa <= 3.00` (reject) instead of `gpa < 3.00`, so a student with exactly 3.00 asking for 19 hours is wrongly rejected. Only the BVA test sitting on that boundary catches it.

## The SoapUI test suites

| Suite | Test cases | Technique | Expected (with bug) |
|---|---|---|---|
| 01 Smoke | Health is UP (status, contains, response time). Valid enrollment with tuition math checked by a Groovy Script Assertion | Basic functional | Pass |
| 02 Equivalence Partitioning | 1 data driven TestCase looping over 17 rows of `data/ep_partitions.csv` | EP | Pass |
| 03 Boundary Value Analysis | 1 data driven TestCase looping over 22 rows of `data/bva_boundaries.csv` | BVA | **Fail on row BVA20** |
| 04 Decision Table | 9 TestCases, one per rule DT1 to DT9 | Decision table | Pass (it uses GPA 3.50, the middle of the band, so it misses the edge) |
| 05 Enrollment Flow | Create → save id → read back → duplicate blocked (409) → cancel → 404 | End to end flow, properties | Pass |

## Repository layout

```
soapui-demo/
├── README.md                     you are here
├── .gitignore                    keeps generated test reports out of Git
├── sut/
│   ├── EnrollmentApi.java        the API (one file, JDK only)
│   ├── start-sut.bat             start it on Windows
│   └── start-sut.sh              start it on Mac/Linux
├── soapui-tests/
│   ├── CampusEnrollment-soapui-project.xml   the SoapUI project (all 5 suites)
│   ├── data/ep_partitions.csv    EP test data
│   ├── data/bva_boundaries.csv   BVA test data
│   ├── tools/JUnitToHtml.java    turns JUnit XML into report.html
│   ├── run-tests.bat             command line run plus report (Windows)
│   └── run-tests.sh              same for Mac/Linux
└── presentation/
    ├── index.html                interactive slide deck (one file, offline)
    └── screenshots/              PNGs from the dry run, shown in the slides
```

## Troubleshooting

| Problem | Fix |
|---|---|
| `java` is not recognized | Install a JDK (11+) and reopen Command Prompt |
| `Could not find or load main class EnrollmentApi.java` | Your Java is version 8. Install JDK 11 or newer |
| `Address already in use` when starting the API | The API is already running in another window, or another app uses port 8080. Close it, or run `java EnrollmentApi.java 8081` and change the project property `baseUrl` to `http://localhost:8081` |
| SoapUI tests all fail with "Connection refused" | The API window is closed. Start `start-sut.bat` again |
| Every rerun of Flow fails with 409 | Should not happen, each run makes a unique semester name. Restart the API to clear its memory |
| `run-tests.bat` says it cannot find testrunner | Edit `SOAPUI_HOME` at the top of the file to your SoapUI folder |
| Import Project shows an error | Make sure you picked `soapui-tests/CampusEnrollment-soapui-project.xml` (not a file from `reports`). As a fallback, create a REST project from `http://localhost:8080/api/enrollments` and add the tests by hand |

### References
1. SoapUI Open Source download, https://www.soapui.org/downloads/latest-release/
2. SoapUI release notes, https://www.soapui.org/docs/downloads/release-notes/
3. TestRunner command line arguments, https://www.soapui.org/docs/automation/cli/functional-tests/
4. Running functional tests from the command line, https://www.soapui.org/docs/automation/running-functional-tests/
5. Property expansion, https://www.soapui.org/docs/scripting-and-properties/property-expansion/
6. Working with properties, https://www.soapui.org/docs/functional-testing/working-with-properties/
7. Scripting tips and tricks, https://www.soapui.org/docs/scripting-and-properties/tips-tricks/
8. SoapUI on Wikipedia (license EUPL, history), https://en.wikipedia.org/wiki/SoapUI
9. JDK HttpServer API, https://docs.oracle.com/en/java/javase/17/docs/api/jdk.httpserver/com/sun/net/httpserver/HttpServer.html
