// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/**
 * Phones keeping their copy of the project (UC-030, FR-16): the recorder's app reads the whole project, as a phone does the first time, then what changed since,
 * as it does every time after; 95% of each request within SteadyLoad.QUICK.
 */
public class AppSyncSimulation extends SteadyLoad {
    private static final @NotNull String FIRST = "read the whole project", SINCE = "read what changed since";

    {
        load(people("phones keeping their copy", exec(Redix.as(Redix.RECORDER))
                        .exec(http(FIRST).get("/projects/#{projectId}/sync?since=").check(jmesPath("stamp").saveAs("stamp")))
                        .exec(http(SINCE).get("/projects/#{projectId}/sync?since=#{stamp}").check(jmesPath("stamp").exists()))),
                within(QUICK, FIRST, SINCE));
    }
}
