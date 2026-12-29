// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * Members recording entries as the app does (UC-022, UC-028): Add entry opens with the tables, contracts, accounts, payment methods and columns it offers,
 * read together, the entry is kept as a draft, and the home reads its figures again, without what waits for approval, whose card a recorder does not
 * see; 95% of each request within SteadyLoad.QUICK.
 */
public class RecordAnEntrySimulation extends SteadyLoad {
    private static final @NotNull String OPEN = "open Add entry", RECORD = "record the entry", HOME = "back on the home";

    {
        load(people("members recording entries", exec(Redix.as(Redix.RECORDER))
                        .exec(http(OPEN).get("/projects/#{projectId}/entry-tables").resources(
                                http("the contracts it offers").get("/projects/#{projectId}/contracts/standing"),
                                http("the accounts it offers").get("/projects/#{projectId}/accounts/offered"),
                                http("the revenue accounts it offers").get("/projects/#{projectId}/accounts/offered/revenue"),
                                http("the payment methods it offers").get("/projects/#{projectId}/payment-methods/offered"),
                                http("the columns").get("/projects/#{projectId}/columns")))
                        .exec(http(RECORD).post("/projects/#{projectId}/entries").body(StringBody(Redix.ENTRY)).asJson().check(status().is(201)))
                        .exec(http(HOME).get("/projects/#{projectId}/summary").resources(
                                http("the newest entries").get("/projects/#{projectId}/entries"),
                                http("the accounts on the home").get("/projects/#{projectId}/accounts/offered")))),
                within(QUICK, OPEN, "the contracts it offers", "the accounts it offers", "the revenue accounts it offers", "the payment methods it offers", "the columns",
                        RECORD, HOME, "the newest entries", "the accounts on the home"));
    }
}
