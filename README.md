# REDIX performance test

REDIX's performance tests (redix-api #189): Gatling 3.16.1's Java DSL on Java 21, built with Maven through its wrapper. Each simulation loads
the API over HTTP as the app does and ends in a pass or a fail: every simulation fails on any failed request, and each holds its pass mark
from the BRS.

## The simulations

| Simulation | What the people do | Pass mark |
| --- | --- | --- |
| `EntriesListSimulation` | Open a project's list of 1,000 entries | 95% of openings within 2 s (BRS NFR-05) |
| `PeriodicReportSimulation` | Issue the next periodic report of a project of 1,000 entries and download its PDF | 95% of the two together within 5 s (BRS NFR-05) |
| `DailyWorkSimulation` | Read the project as the app does, open the summary, record an entry, send it for approval and approve it | 95% of each request within 500 ms |

Each simulation begins with one person preparing it: the admin signs in by the code mailed to them, starts a project, approves it and imports
a project file holding its 1,000 approved entries. When that fails the whole run stops. Then the load's people arrive over ten seconds, each
working for the whole run with a pause of one to three seconds between rounds.

## Running one

```powershell
.\run.ps1 EntriesListSimulation -Users 5 -Seconds 60
```

`run.ps1` builds redix-api's `go-backend` from the checkout beside this one and starts it on `127.0.0.1:5030` with an empty database, its
emails kept in a folder the simulation reads the sign-in code from. It runs the simulation, then stops the server and deletes its folder,
so a run leaves nothing behind. It needs PowerShell 7.4 or later and Go on the path; Maven comes with the wrapper. The report is
`target\gatling\<simulation>-<time>\index.html`, and a failed request is printed with its answer.

| Setting | What | Default |
| --- | --- | --- |
| `-Users` (`-Dusers`) | How many people the load holds | 5 |
| `-Seconds` (`-Dseconds`) | How long each of them works | 60 |
| `-Dredix.api` | The API, which must be on this computer | `http://127.0.0.1:5030` |
| `-Dredix.admin` | The admin's email, the server's `REDIX_Admin__Email` | `admin@redix.test` |
| `-Dredix.emails` | The server's email folder, its `REDIX_Email__Folder` | `emails` |

**Never against prod, qa or dev.** The three share one small server, so a load on any of them slows prod too. `Redix` refuses any API that
is not on this computer.
