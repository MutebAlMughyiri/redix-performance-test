// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * Entries sent and approved (UC-028, UC-031, UC-032): the recorder sends an entry as it is recorded, and the manager opens Approvals, its first page and its
 * filters' counts (redix-api #235), opens the entry its notification names, waiting, and approves it; 95% of each request within SteadyLoad.QUICK.
 */
public class SubmitAndApproveSimulation extends SteadyLoad {
    private static final @NotNull String SEND = "record and send an entry", WAITING = "open Approvals", COUNTED = "Approvals' counts",
            NOTIFIED = "the entry its notification opens", APPROVE = "approve it";

    {
        load(people("entries sent and approved", exec(Redix.as(Redix.RECORDER))
                        .exec(http(SEND).post("/projects/#{projectId}/entries").body(StringBody(Redix.SENT)).asJson().check(status().is(201), jmesPath("id").saveAs("entryId")))
                        .exec(Redix.as(Redix.MANAGER))
                        .exec(http(WAITING).get("/projects/#{projectId}/entries/pending"))
                        .exec(http(COUNTED).get("/projects/#{projectId}/entries/pending/count"))
                        .exec(http(NOTIFIED).get("/projects/#{projectId}/entries/pending?entry=#{entryId}").check(jmesPath("length([?id=='#{entryId}'])").ofInt().is(1)))
                        .exec(http(APPROVE).post("/projects/#{projectId}/entries/approve").body(StringBody("""
                                {"entryIds": ["#{entryId}"]}""")).asJson().check(jmesPath("approved[0]").isEL("#{entryId}")))),
                within(QUICK, SEND, WAITING, COUNTED, NOTIFIED, APPROVE));
    }
}
