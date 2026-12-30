// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/** People issuing the periodic report of a project of Redix.ENTRIES entries and downloading its PDF, generated within five seconds (BRS NFR-05). */
public class PeriodicReportSimulation extends SteadyLoad {
    private static final @NotNull String GENERATE = "generate the periodic report";

    {
        load(people("people issuing the periodic report", group(GENERATE).on(
                        exec(http("issue the next report").post("/projects/#{projectId}/periodic-reports").check(jmesPath("number").saveAs("number")))
                                .exec(http("download its PDF").get("/projects/#{projectId}/periodic-reports/#{number}/pdf")))),
                togetherWithin(5_000, GENERATE));
    }
}
