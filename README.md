# Task 3 - Dynamic Surge-Pricing & Slot Allocation Engine

A Java console application for an airport shuttle and intercity cab aggregator. It prices every ride
dynamically from distance, time of day, weather, flight delays and live driver demand, applies hard
price caps, and automatically allocates the least-loaded driver without ever double-booking a slot.

Built for the MindMatrix Task 3 brief with **plain Java 21 and zero external dependencies** (JDK 17+
is sufficient). Everything runs from the console: no database, no build tool and no internet needed.

---

## Deliverables

| Deliverable | Where |
|---|---|
| Complete Java source code | `src/com/mindmatrix/surge/` (21 files) |
| Dependency-free self-test suite | `test/com/mindmatrix/surge/EngineSelfTest.java` (335 checks) |
| Project report (PDF, 3 pages, with console screenshots) | `docs/report/Task3_Report.pdf` |
| Screenshots used in the report | `docs/report/images/` |
| Captured console transcripts (real runs) | `docs/samples/` |
| Source ZIP for portal upload | `dist/mindmatrix-task3-surge-pricing.zip` |
| Public GitHub repository | **Not published yet** - follow `docs/SUBMISSION_CHECKLIST.md` to push and add the link |

> The GitHub repository has to be created with your GitHub account. The local repository is already
> initialised with a commit, so pushing is one `git remote add` + `git push` away.

---

## Features mapped to the brief

| # | Requirement | How this project satisfies it |
|---|---|---|
| 1 | Accept ride requests and driver availability through console input | Menu options **1** (add driver with vehicle type and duty status), **2** (switch a driver on/off duty) and **3** (ride request prompts with validation and clear error messages) |
| 2 | Dynamic surge pricing based on distance, time of day, weather / flight delay and driver-to-request ratio | `SurgePricingEngine` combines **five independent factors** - distance band, time-of-day band, weather, flight-delay band and demand ratio - into one multiplier |
| 3 | Maximum price cap | Two protections: surge multiplier clamped at **x3.00** and final fare capped at **Rs. 2,000** per ride (`PricingPolicy`) |
| 4 | Automatic driver allocation | `RideDispatchService` allocates the least-loaded free on-duty driver the moment a request is priced |
| 5 | Prevent overlapping rides for the same driver | Every driver is busy for a half-open slot `[pickup, pickup + travel + 10 min buffer)`. A candidate must have no overlapping assigned ride, so a driver can never be double-booked (touching slots are allowed) |
| 6 | Clear explanation of final ride price and surge multiplier | Every request prints a **Pricing Explanation**: base-fare components, each factor with its band and multiplier, raw multiplier, cap checks, final fare, and the allocation outcome with its reason |

Extras that make the demo complete:

- Rejecting requests when no on-duty driver is free (with the reason and a quoted - but not charged - fare).
- Cancelling an assigned ride releases the driver's slot for a later request.
- Duty-status toggle (off-duty drivers are never allocated; existing rides are kept).
- Driver roster, ride board, per-driver schedule, pricing-rule sheet and a scripted 8-request built-in demo.
- Monospace, ASCII-only output designed to be readable in any terminal and in screenshots.

---

## Quick start (Windows)

**Prerequisite:** JDK 17 or newer on `PATH` (`javac -version`). Developed and tested on OpenJDK 21.

```bat
build.bat        :: compile everything into out\
run.bat          :: start the interactive console
test.bat         :: compile and run all 335 self-test checks
demo.bat         :: run the built-in demo scenario (option 8) non-interactively
```

Or run the commands manually (the batch files do exactly this):

```bat
javac -encoding UTF-8 -d out -sourcepath src src\com\mindmatrix\surge\Main.java
java -cp out com.mindmatrix.surge.Main
```

**macOS / Linux**

```bash
mkdir -p out
javac -encoding UTF-8 -d out -sourcepath src src/com/mindmatrix/surge/Main.java
java -cp out com.mindmatrix.surge.Main
# tests
mkdir -p out-test
javac -encoding UTF-8 -d out-test -sourcepath "src:test" test/com/mindmatrix/surge/EngineSelfTest.java
java -cp out-test com.mindmatrix.surge.EngineSelfTest
```

---

## Console menu

```
  1. Add a driver
  2. Change a driver's duty status
  3. Request a ride (calculate fare + auto-allocate a driver)
  4. View drivers
  5. View ride requests / full pricing breakdown
  6. View a driver's schedule
  7. Cancel a ride (release the driver's slot)
  8. Run built-in demo scenario
  9. View pricing rules and caps
  0. Exit
```

- Invalid input aborts only the current action with a specific `[!] ...` message and returns to the menu.
- Option **5** lists every ride, then lets you enter a ride ID (for example `R1`) to print its full pricing
  and allocation breakdown again; press Enter to skip.
- Option **8** runs the demo on a separate copy of the dispatcher, so your own drivers and rides are untouched.

### Built-in demo scenario (`8`) - "Rainy Friday evening at the airport"

5 drivers are registered, of which D5 is OFF DUTY. Eight requests then arrive:

| Ride | Rider | Trip | Pickup | Weather / delay | Outcome | Raw multiplier | Final fare |
|---|---|---|---|---|---|---|---|
| R1 | Meera Iyer | 8.0 km | 06:15 | Clear / 0 min | D1 | x1.08 | Rs. 181 |
| R2 | Rahul Verma | 35.0 km | 08:00 | Rain / 0 min | D2 | x1.875 | Rs. 1,125 |
| R3 | Aarav Mehta | 24.5 km | 18:30 | Heavy rain / 45 min | D3 | x2.2317 | Rs. 964 |
| R4 | Sneha Reddy | 15.5 km | 18:40 | Rain / 20 min | D4 | x2.0493 | Rs. 590 |
| R5 | Vikram Singh | 42.0 km | 18:50 | Storm / 90 min | D1 | x3.6563 -> **x3.00 cap** | **Rs. 2,000** (base x3 = Rs. 2,136; fare cap saves Rs. 136) |
| R6 | Kavya Rao | 9.0 km | 19:00 | Rain / 0 min | D2, later cancelled | x2.511 | Rs. 462 |
| R7 | Nikhil Jain | 18.0 km | 19:10 | Rain / 0 min | **REJECTED** - all on-duty drivers busy | x3.1913 -> **x3.00 cap** | Rs. 984 quoted (not charged) |
| R8 | Farhan Ali | 12.0 km | 19:20 | Rain / 0 min | D2 (freed by R6 cancellation) | x2.511 | Rs. 583 |

**Demo summary:** 8 requests -> 6 assigned (active), 1 rejected, 1 cancelled. R5 demonstrates both caps
at once; R7 demonstrates conflict prevention; R8 proves that cancelling R6 genuinely releases D2's slot.

---

## Pricing model

All constants live in `pricing/PricingPolicy.java`.

### Base fare

```
estimated travel minutes = ceil(distance_km / 30 km/h x 60), minimum 1 minute
base fare = Rs. 40 flag-fall + distance_km x Rs. 13.00 + travel_minutes x Rs. 1.50
```

### Surge factors (multiplied together)

| Factor | Band | Multiplier |
|---|---|---|
| **1. Distance** | up to 5 km | x1.00 |
| | more than 5 km, up to 15 km | x1.08 |
| | more than 15 km, up to 30 km | x1.15 |
| | more than 30 km | x1.25 |
| **2. Time of day** (pickup) | 07:00 - 09:59 morning peak | x1.25 |
| | 17:00 - 20:59 evening peak | x1.25 |
| | 22:00 - 04:59 late night (wraps midnight) | x1.20 |
| | all other times | x1.00 |
| **3. Weather** | Clear / Rain / Heavy rain / Storm | x1.00 / x1.20 / x1.35 / x1.50 |
| **4. Flight delay** | 0 / 1-30 / 31-60 / more than 60 minutes | x1.00 / x1.08 / x1.15 / x1.20 |
| **5. Demand ratio** | 2.00 or higher | x1.00 |
| | 1.00 - 1.99 | x1.10 |
| | 0.50 - 0.99 | x1.30 |
| | 0.25 - 0.49 | x1.55 |
| | below 0.25 (including 0 free drivers) | x1.85 |

### Final price pipeline

```
demand ratio        = free on-duty drivers in the slot / active requests competing for the slot
raw multiplier      = product of the five factors (rounded to 4 decimal places)
applied multiplier  = min(raw multiplier, x3.00)            <- multiplier cap
surged fare         = base fare x applied multiplier
final ride price    = min(round(surged fare to nearest rupee), Rs. 2,000)   <- maximum price cap
```

The multiplier product and the cap arithmetic use `BigDecimal` (half-up rounding) to avoid floating-point
drift. Every intermediate value is kept in an immutable `FareBreakdown`, which is what the console prints.

---

## Driver allocation and conflict prevention

For a new request the dispatcher (`service/RideDispatchService.java`):

1. Computes **travel minutes** from distance at 30 km/h (`TimeUtil.travelMinutes`).
2. Builds the **driver slot** `[pickup, pickup + travel minutes + 10 min pickup/handover buffer)` as a
   half-open `TimeSlot`. Times are minutes from midnight; a late ride can run past midnight (`endMinute`
   above 1440, printed as `00:01 (+1d)`).
3. Snapshots demand for that slot:
   - `availableDrivers` = on-duty drivers with **no** assigned ride overlapping the slot;
   - `activeRequests` = already-assigned rides overlapping the slot **plus this new request**.
   The ratio `availableDrivers / activeRequests` feeds the demand surge factor.
4. Queries the fare with that snapshot and records the request.
5. If no free on-duty driver exists, the request is saved as **REJECTED** with the reason. Its fare is
   shown as a *quoted* price and marked "not charged". Rejected requests hold no slot, do not count as
   active demand for later requests, and are not auto-queued.
6. Otherwise the **least-loaded free driver** is chosen:
   - fewest currently assigned rides first,
   - then fewest total scheduled minutes,
   - then registration order (D1 before D2 ...).

The overlap rule is `startA < endB && startB < endA`, so touching slots (`10:00-10:30` and `10:30-11:00`)
do **not** conflict and a driver can take back-to-back rides. A candidate with any overlapping assigned ride
is never considered, which makes double-booking impossible. Cancelling an assigned ride changes its status
to `CANCELLED`; because only `ASSIGNED` rides hold slots, the driver's capacity is released immediately.
Switching a driver off duty keeps existing rides but removes the driver from future allocation.

Worked example (demo R5): 42 km, 18:50, Storm, 90-minute flight delay, 2 free drivers and 3 active requests.
Base fare `40 + 546 + 126 = 712`; factors `1.25 x 1.25 x 1.50 x 1.20 x 1.30 = 3.65625 -> x3.6563`;
multiplier capped to `x3.00`; surged fare `712 x 3.00 = 2,136`; fare capped to `Rs. 2,000` (saving `Rs. 136`).

---

## Project structure

```
mindmatrix/
|-- build.bat / run.bat / test.bat / demo.bat
|-- README.md
|-- .gitignore
|-- src/com/mindmatrix/surge/
|   |-- Main.java                     entry point
|   |-- model/
|   |   |-- Driver.java               id, name, vehicle, duty status
|   |   |-- DriverStatus.java         ON_DUTY / OFF_DUTY
|   |   |-- VehicleType.java          Hatchback / Sedan / SUV / Tempo Traveller
|   |   |-- WeatherCondition.java     Clear / Rain / Heavy rain / Storm
|   |   |-- RideInput.java            validated ride request input
|   |   |-- TimeSlot.java             half-open window with overlap check
|   |   |-- RideRequest.java          request + fare + allocation outcome
|   |   `-- RideStatus.java           ASSIGNED / CANCELLED / REJECTED
|   |-- pricing/
|   |   |-- PricingPolicy.java        every fare, band and cap constant
|   |   |-- DemandSnapshot.java       available drivers, active requests, ratio
|   |   |-- PricingFactor.java        factor name, detail, multiplier
|   |   |-- FareBreakdown.java        immutable full pricing result
|   |   `-- SurgePricingEngine.java   base fare + five factors + caps
|   |-- service/
|   |   |-- RideDispatchService.java  demand snapshot, allocation, cancellation, schedules
|   |   `-- DemoScenario.java         scripted 8-request demo
|   |-- ui/
|   |   |-- ConsoleApp.java           menu-driven console interface
|   |   `-- ConsoleFormatter.java     pricing explanation, tables, rule sheet
|   `-- util/
|       |-- TimeUtil.java             clock parsing/formatting, travel time
|       |-- Parsers.java              validated input parsing
|       `-- Format.java               rupee formatting, Indian grouping, padding
|-- test/com/mindmatrix/surge/EngineSelfTest.java
|-- docs/
|   |-- report/Task3_Report.pdf       project documentation (3 pages, screenshots)
|   |-- report/build_report.py        regenerates screenshots + PDF (Pillow, reportlab)
|   |-- report/images/                console screenshots embedded in the report
|   |-- samples/                      full captured transcripts of real runs
|   `-- SUBMISSION_CHECKLIST.md       steps to publish and submit
`-- dist/mindmatrix-task3-surge-pricing.zip   source ZIP for the portal
```

---

## Testing

`test.bat` compiles `EngineSelfTest` into `out-test\` and runs it with plain `main` (no JUnit download).
Latest result: **335 checks run, 0 failed, `RESULT: ALL TESTS PASSED`**.

Coverage includes:

- `TimeSlot` overlap/touching/wrap-past-midnight and validation; `TimeUtil` clock parsing, formatting and
  travel-time rounding.
- Every boundary of the distance, time-of-day, weather, flight-delay and demand-ratio bands.
- Full fare pipeline for demo rides R1, R2, R3 and R5, multiplier-cap-only case, fare-cap saving and a
  sweep proving neither the x3.00 multiplier cap nor the Rs. 2,000 fare cap is ever exceeded.
- Indian rupee grouping and formatting, multiplier formatting, parser and model validation.
- Driver registration/normalisation, least-loaded selection and minute tie-breaking, touching slots,
  overlapping rejection, duty-status toggle, cancellation and re-booking.
- Built-in demo counts and key output lines.
- Console flows through injected `StringReader`/`StringWriter`: adding drivers, booking with pricing
  explanation, schedules, cancellation, pricing rules, invalid input recovery and EOF handling.

---

## Design assumptions

- **One service day per run.** Pickup times are entered as `HH:mm`; all requests are planned against the
  same day. A ride that runs past midnight is still tracked with real minute values above 1440.
- **In-memory state.** The app is a console demonstration; data resets on exit. No files or database are
  modified.
- **Time bands are half-open** (`[start, end)`), e.g. 10:00 is off-peak, 20:59 is evening peak.
- **Demand ratio is slot-specific.** Only assigned rides overlapping the requested slot count as active
  requests, so unrelated rides earlier or later in the day do not inflate the surge.
- **Least-loaded policy.** Counting all assigned rides held by a driver (not just overlapping ones) spreads
  work fairly across the day; tie-breaks are deterministic.
- **Rejected rides are audited but inactive.** They appear on the ride board with their quoted fare, never
  hold a driver slot, and are not automatically retried.
- **Rounding:** travel minutes round up (minimum 1); money uses half-up rounding to 2 decimals for base
  components and to the nearest rupee for the final fare; multipliers are rounded to 4 decimals before
  clamping and display.

---

## Documentation

- `docs/report/Task3_Report.pdf` - 3-page project report: overview, approach, features, working logic,
  worked example, console screenshots and repository link.
- `docs/report/images/` - PNG console screenshots embedded in the report.
- `docs/samples/manual_session.txt` - full interactive session with prompts and typed input echoed.
- `docs/samples/demo_session.txt` - full built-in demo run.
- `docs/report/build_report.py` - regenerates the screenshots and the PDF report from the captured
  transcripts (`pip install pillow reportlab`, then `python docs/report/build_report.py`). Put the
  public GitHub URL in `GITHUB_LINK` before the final rebuild.
- `docs/SUBMISSION_CHECKLIST.md` - how to publish the GitHub repository, add its link to the report and
  upload the deliverables.
