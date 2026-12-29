// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/**
 * The manager opening the project's home (UC-049): the summary, with the figures waiting, the newest entries and the accounts read together, as the
 * home reads them; 95% of each request within SteadyLoad.QUICK.
 */
public class SummarySimulation extends SteadyLoad {
    private static final @NotNull String SUMMARY = "open the summary";

    {
        load(people("the manager opening the home", exec(Redix.as(Redix.MANAGER))
                        .exec(http(SUMMARY).get("/projects/#{projectId}/summary").check(jmesPath("surplus").exists()).resources(
                                http("the figures waiting").get("/projects/#{projectId}/waiting"),
                                http("the newest entries").get("/projects/#{projectId}/entries"),
                                http("the accounts on the home").get("/projects/#{projectId}/accounts/offered")))),
                within(QUICK, SUMMARY, "the figures waiting", "the newest entries", "the accounts on the home"));
    }
}
