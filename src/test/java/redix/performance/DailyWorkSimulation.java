// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.stream.Stream;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * People at a day's work in a project of Redix.ENTRIES entries: each opens it as the app does, records an entry, sends it for approval and approves it;
 * none of it takes longer than MARK.
 */
public class DailyWorkSimulation extends Simulation {
    private static final int MARK = 500;
    private static final @NotNull String SYNC = "read the project", SUMMARY = "open the summary", RECORD = "record an entry", SUBMIT = "send it for approval",
            APPROVE = "approve it";

    private final @NotNull Prepared prepared = new Prepared();

    private final @NotNull ScenarioBuilder people = scenario("people at their day's work").exec(prepared.give()).during(Redix.TIME).on(
            exec(http(SYNC).get("/projects/#{projectId}/sync"))
                    .exec(http(SUMMARY).get("/projects/#{projectId}/summary"))
                    .exec(http(RECORD).post("/projects/#{projectId}/entries").body(StringBody(Redix.ENTRY)).asJson().check(status().is(201), jmesPath("id").saveAs("entryId")))
                    .exec(http(SUBMIT).post("/projects/#{projectId}/entries/#{entryId}/submit"))
                    .exec(http(APPROVE).post("/projects/#{projectId}/entries/approve").body(StringBody("""
                            {"entryIds": ["#{entryId}"]}""")).asJson().check(jmesPath("approved[0]").isEL("#{entryId}")))
                    .pause(Duration.ofSeconds(1), Duration.ofSeconds(3)));

    {
        setUp(prepared.project(Redix.ENTRIES).injectOpen(atOnceUsers(1)).andThen(people.injectOpen(Redix.everyone()))).protocols(Redix.PROTOCOL).assertions(Stream.concat(
                Stream.of(global().failedRequests().count().is(0L)), Stream.of(SYNC, SUMMARY, RECORD, SUBMIT, APPROVE).map(request -> details(request).responseTime().percentile(95.0).lt(MARK)))
                .toList());
    }
}
