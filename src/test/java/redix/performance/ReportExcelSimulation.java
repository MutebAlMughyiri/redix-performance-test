// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/**
 * The manager downloading a periodic report's Excel (UC-053): each issues one report once, then opens the reports and downloads its workbook again
 * and again; 95% of the downloads within the five seconds BRS NFR-05 gives the periodic report.
 */
public class ReportExcelSimulation extends SteadyLoad {
    private static final @NotNull String LIST = "open the reports", EXCEL = "download a report's Excel";

    {
        load(people("the manager downloading Excel", exec(Redix.as(Redix.MANAGER))
                        .doIf(session -> !session.contains("number")).then(exec(http("issue a report").post("/projects/#{projectId}/periodic-reports")
                                .check(jmesPath("number").saveAs("number"))))
                        .exec(http(LIST).get("/projects/#{projectId}/periodic-reports"))
                        .exec(http(EXCEL).get("/projects/#{projectId}/periodic-reports/#{number}/xlsx"))),
                within(QUICK, LIST), within(5_000, EXCEL));
    }
}
