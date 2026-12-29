// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * People at a day's work in a project of Redix.ENTRIES entries: the recorder opens it as the app does, records an entry and sends it for approval,
 * and the manager approves it; 95% of each request within SteadyLoad.QUICK.
 */
public class DailyWorkSimulation extends SteadyLoad {
    private static final @NotNull String SYNC = "read the project", SUMMARY = "open the summary", RECORD = "record an entry", SUBMIT = "send it for approval",
            APPROVE = "approve it";

    {
        load(people("people at their day's work", exec(Redix.as(Redix.RECORDER)).exec(http(SYNC).get("/projects/#{projectId}/sync"))
                    .exec(http(SUMMARY).get("/projects/#{projectId}/summary"))
                    .exec(http(RECORD).post("/projects/#{projectId}/entries").body(StringBody(Redix.ENTRY)).asJson().check(status().is(201), jmesPath("id").saveAs("entryId")))
                    .exec(http(SUBMIT).post("/projects/#{projectId}/entries/#{entryId}/submit"))
                    .exec(Redix.as(Redix.MANAGER)).exec(http(APPROVE).post("/projects/#{projectId}/entries/approve").body(StringBody("""
                            {"entryIds": ["#{entryId}"]}""")).asJson().check(jmesPath("approved[0]").isEL("#{entryId}")))),
                within(QUICK, SYNC, SUMMARY, RECORD, SUBMIT, APPROVE));
    }
}
