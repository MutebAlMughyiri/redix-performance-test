// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/** People issuing the periodic report of a project of Redix.ENTRIES entries and downloading its PDF, generated within five seconds (BRS NFR-05). */
public class PeriodicReportSimulation extends Simulation {
    private static final @NotNull String GENERATE = "generate the periodic report";

    private final @NotNull Prepared prepared = new Prepared();

    private final @NotNull ScenarioBuilder people = scenario("people issuing the periodic report").exec(prepared.give()).during(Redix.TIME).on(
            group(GENERATE).on(
                    exec(http("issue the next report").post("/projects/#{projectId}/periodic-reports").check(jmesPath("number").saveAs("number")))
                            .exec(http("download its PDF").get("/projects/#{projectId}/periodic-reports/#{number}/pdf")))
                    .pause(Duration.ofSeconds(1), Duration.ofSeconds(3)));

    {
        setUp(prepared.project(Redix.ENTRIES).injectOpen(atOnceUsers(1)).andThen(people.injectOpen(Redix.everyone()))).protocols(Redix.PROTOCOL)
                .assertions(global().failedRequests().count().is(0L), details(GENERATE).responseTime().percentile(95.0).lt(5_000));
    }
}
