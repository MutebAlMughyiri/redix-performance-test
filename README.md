# REDIX performance test

REDIX's performance tests (redix-api #189): Gatling 3.17.0's Java DSL on Java 21, built with Maven through its wrapper. Each simulation loads
the API over HTTP as the app does, each request sent as the person the app sends it as, and ends in a pass or a fail: every simulation fails
on any failed request, and each holds its pass mark from the BRS, or half a second (`SteadyLoad.QUICK`) for a request the BRS names no time for.

## The simulations

| Simulation | What the people do | Pass mark |
| --- | --- | --- |
| `EntriesListSimulation` | Open a project's list of `-Entries` entries (1,000 by default) | 95% of openings within 2 s (BRS NFR-05) |
| `PeriodicReportSimulation` | Issue the next periodic report of a project of `-Entries` entries and download its PDF | 95% of the two together within 5 s (BRS NFR-05) |
| `DailyWorkSimulation` | The recorder reads the project as the app does, opens the summary, records an entry and sends it for approval; the manager approves it | 95% of each request within 500 ms |
| `RecordAnEntrySimulation` | The recorder opens Add entry with all it offers, keeps an entry as a draft, and is back on the home | 95% of each request within 500 ms |
| `SubmitAndApproveSimulation` | The recorder sends an entry as it is recorded; the manager finds it in Approvals and approves it | 95% of each request within 500 ms |
| `EditAndRejectSimulation` | The recorder sends an entry; the manager rejects it; the recorder opens it, changes it and sends it again | 95% of each request within 500 ms |
| `SearchFilterCountSimulation` | The manager searches the entries by text, by status and kind, and by period, each with its count | 95% of each within 2 s (BRS NFR-05) |
| `AppSyncSimulation` | The recorder's phone reads the whole project, then what changed since | 95% of each request within 500 ms |
| `SummarySimulation` | The manager opens the home: the summary, what waits, the newest entries and the accounts | 95% of each request within 500 ms |
| `ReportExcelSimulation` | The manager issues one periodic report, then opens the reports and downloads its Excel again and again | Excel 95% within 5 s (BRS NFR-05), the list within 500 ms |
| `ItemContractVatReportsSimulation` | The manager reads the item's report, the contract's report and the year's VAT statement | 95% of each within 5 s (BRS NFR-05) |
| `AccountsAndTransfersSimulation` | The manager opens Accounts, moves 10 from Cash to the bank, and opens the accounts' history | 95% of each request within 500 ms |
| `SuppliersAndContractsSimulation` | The manager adds a supplier, searches for it, and adds a contract on the item | 95% of each request within 500 ms |
| `AttachmentsSimulation` | The recorder sends a picture of an invoice, a different one each time, and opens it again | 95% of each request within 500 ms |
| `NotificationsAndHistorySimulation` | The recorder sends an entry; the manager opens its notification, then the project's and the approvals' history | 95% of each request within 500 ms |

Each simulation begins with one person preparing it: the admin signs in by the code mailed to them, starts a project, approves it, imports
a project file holding its `-Entries` approved entries and a revenue of 1,000,000 into a second account, Cash, adds a contract on the item, and
adds the recorder, a member who records and sends entries, signed in the same way. When that fails the whole run stops. The admin is the
project's manager, who approves; the recorder holds what every member holds and the right to record and send entries charged to any account. Then the load's `-Users` people work through their
round again and again for the whole run without pausing, held together to a steady `-Rate` requests a second (`SteadyLoad`, redix-api #232 R20).

## Running one

```powershell
.\run.ps1 EntriesListSimulation -Users 5 -Seconds 300 -Rate 5
```

`run.ps1` builds redix-api's `go-backend` from the checkout beside this one and starts it on `127.0.0.1:5030` with an empty database, its
emails kept in a folder the simulation reads the sign-in code from. It runs the simulation, then stops the server and deletes its folder,
so a run leaves nothing behind. It needs PowerShell 7.4 or later and Go on the path; Maven comes with the wrapper. The report is
`target\gatling\<simulation>-<time>\index.html`, and a failed request is printed with its answer.

The server's profiler, Go's pprof, watches the whole run on `127.0.0.1:5032` (the owner, 27 Dec 2026), and the run keeps three profiles in
`target\pprof\<simulation>-<time>\`, each with its top 40 beside it as text:

| Profile | Holds | Read with |
| --- | --- | --- |
| `cpu.pb.gz`, `cpu.txt` | Where the processor went, taken ten seconds at a time through the run and merged | `go tool pprof -http=:8080 cpu.pb.gz` |
| `allocs.pb.gz`, `allocs.txt` | Everything the server allocated since it started, by bytes: what the garbage collector had to clean | `go tool pprof -sample_index=alloc_space -http=:8080 allocs.pb.gz` |
| `heap.pb.gz`, `heap.txt` | What the server still holds at the end, after a collection | `go tool pprof -sample_index=inuse_space -http=:8080 heap.pb.gz` |
| `block.pb.gz`, `block.txt` | How long goroutines waited and where: for a database connection under `database/sql.(*DB).conn`, the write pool's one or the read pool's four | `go tool pprof -sample_index=delay -http=:8080 block.pb.gz` |

The processor's profile costs the server a few percent while it runs, so a pass mark met with it is met without it.

| Setting | What | Default |
| --- | --- | --- |
| `-Users` (`-Dusers`) | How many people the load holds | 5 |
| `-Seconds` (`-Dseconds`) | How long each of them works | 300 |
| `-Rate` (`-Drate`) | The steady rate the people are held to, in requests a second | 5 |
| `-Entries` (`-Dentries`) | How many approved entries the run's project holds, imported from a project file | 1,000 |
| `-Dredix.api` | The API, which must be on this computer | `http://127.0.0.1:5030` |
| `-Dredix.admin` | The admin's email, the server's `REDIX_Admin__Email` | `admin@redix.test` |
| `-Dredix.emails` | The server's email folder, its `REDIX_Email__Folder` | `emails` |

**Never against prod, qa or dev.** The three share one small server, so a load on any of them slows prod too. `Redix` refuses any API that
is not on this computer.
