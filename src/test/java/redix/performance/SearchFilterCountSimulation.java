// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/**
 * The manager searching the entries as the Entries screen does (UC-028): a typed search, a filter by status and kind, and a period, each read as the
 * list's first page with its count beside it; 95% of each within the two seconds BRS NFR-05 gives a list of entries.
 */
public class SearchFilterCountSimulation extends SteadyLoad {
    private static final @NotNull String SEARCH = "search the entries", SEARCHED = "count what the search finds", FILTER = "filter the entries",
            FILTERED = "count what the filter keeps", PERIOD = "the entries of a period", PERIOD_COUNTED = "count the period's entries";
    private static final @NotNull String TYPED = "text=100", CHOSEN = "statuses=approved&kinds=purchase", DAYS = "from=" + Redix.TODAY + "&to=" + Redix.TODAY;

    {
        load(people("the manager searching entries", exec(Redix.as(Redix.MANAGER))
                        .exec(http(SEARCH).get("/projects/#{projectId}/entries?" + TYPED).check(jmesPath("length(@)").ofInt().gt(0)))
                        .exec(http(SEARCHED).get("/projects/#{projectId}/entries/count?" + TYPED).check(jmesPath("shown").ofInt().gt(0)))
                        .exec(http(FILTER).get("/projects/#{projectId}/entries?" + CHOSEN).check(jmesPath("length(@)").ofInt().gt(0)))
                        .exec(http(FILTERED).get("/projects/#{projectId}/entries/count?" + CHOSEN).check(jmesPath("shown").ofInt().gt(0)))
                        .exec(http(PERIOD).get("/projects/#{projectId}/entries?" + DAYS).check(jmesPath("length(@)").ofInt().gt(0)))
                        .exec(http(PERIOD_COUNTED).get("/projects/#{projectId}/entries/count?" + DAYS).check(jmesPath("shown").ofInt().gt(0)))),
                within(2_000, SEARCH, SEARCHED, FILTER, FILTERED, PERIOD, PERIOD_COUNTED));
    }
}
