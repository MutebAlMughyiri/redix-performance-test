// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/** People opening a project's list of Redix.ENTRIES entries, read a page at a time, whose first page opens within two seconds (BRS NFR-05, redix-api #212). */
public class EntriesListSimulation extends SteadyLoad {
    private static final @NotNull String OPEN = "open the first page of the entries";

    {
        load(people("people opening the entries list", exec(http(OPEN).get("/projects/#{projectId}/entries").check(jmesPath("length(@)").ofInt().gt(0)))),
                within(2_000, OPEN));
    }
}
