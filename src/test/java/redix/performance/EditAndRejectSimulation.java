// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * Entries rejected and fixed (UC-032, UC-033): the recorder sends an entry, the manager rejects it with a reason, and the recorder opens it, changes it and
 * sends it again; 95% of each request within SteadyLoad.QUICK.
 */
public class EditAndRejectSimulation extends SteadyLoad {
    private static final @NotNull String SEND = "record and send an entry", REJECT = "reject it", OPEN = "open the rejected entry", CHANGE = "change it and send it again";

    {
        load(people("entries rejected and fixed", exec(Redix.as(Redix.RECORDER))
                        .exec(http(SEND).post("/projects/#{projectId}/entries").body(StringBody(Redix.SENT)).asJson().check(status().is(201), jmesPath("id").saveAs("entryId")))
                        .exec(Redix.as(Redix.MANAGER))
                        .exec(http(REJECT).post("/projects/#{projectId}/entries/#{entryId}/reject").body(StringBody("""
                                {"reason": "Wrong amount"}""")).asJson().check(status().is(200)))
                        .exec(Redix.as(Redix.RECORDER))
                        .exec(http(OPEN).get("/projects/#{projectId}/entries/#{entryId}").check(jmesPath("entry.status").is("rejected"), jmesPath("lastChange").saveAs("lastChange")))
                        .exec(http(CHANGE).put("/projects/#{projectId}/entries/#{entryId}").body(StringBody(Redix.CHANGED)).asJson().check(status().is(200)))),
                within(QUICK, SEND, REJECT, OPEN, CHANGE));
    }
}
