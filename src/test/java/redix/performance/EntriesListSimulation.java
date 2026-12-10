// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/** People opening a project's list of 1,000 entries, which opens within two seconds (BRS NFR-05). */
public class EntriesListSimulation extends Simulation {
    private static final int ENTRIES = 1_000;
    private static final @NotNull String OPEN = "open a list of 1,000 entries";

    private final @NotNull Prepared prepared = new Prepared();

    private final @NotNull ScenarioBuilder people = scenario("people opening the entries list").exec(prepared.give()).during(Redix.TIME).on(
            exec(http(OPEN).get("/projects/#{projectId}/entries").queryParam("take", ENTRIES).check(jmesPath("length(@)").ofInt().is(ENTRIES)))
                    .pause(Duration.ofSeconds(1), Duration.ofSeconds(3)));

    {
        setUp(prepared.project(ENTRIES).injectOpen(atOnceUsers(1)).andThen(people.injectOpen(Redix.everyone()))).protocols(Redix.PROTOCOL)
                .assertions(global().failedRequests().count().is(0L), details(OPEN).responseTime().percentile(95.0).lt(2_000));
    }
}
