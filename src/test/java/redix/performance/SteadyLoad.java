// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.core.Slo;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.stream.Stream;

import static io.gatling.javaapi.core.CoreDsl.*;

/**
 * A simulation under the load every run holds (redix-api #232 R20): one person prepares a project of Redix.ENTRIES entries, then Redix.USERS people
 * work through their round for Redix.TIME without pausing, held together to a steady Redix.RATE requests a second, and no request may fail.
 */
abstract class SteadyLoad extends Simulation {
    /** How long 95% of a request the app waits on may take where the BRS names no time: half a second, DailyWorkSimulation's mark since 27 Dec 2026. */
    static final int QUICK = 500;

    /** The longest the preparing person may take, added to the run so the load keeps its whole time. */
    private static final @NotNull Duration PREPARING = Duration.ofMinutes(2);

    private final @NotNull Prepared prepared = new Prepared();

    /** People named name, each handed what was prepared and doing round again and again for the whole run. */
    @NotNull ScenarioBuilder people(final @NotNull String name, final @NotNull ChainBuilder round) {
        return scenario(name).exec(prepared.give()).during(Redix.TIME).on(round);
    }

    /** 95% of each of requests within milliseconds. */
    static @NotNull Slo[] within(final int milliseconds, final @NotNull String... requests) {
        return Stream.of(requests).map(request -> slo.request(request).responseTime().percentile(95).lt(milliseconds)).toArray(Slo[]::new);
    }

    /** 95% of the requests of group, taken together, within milliseconds. */
    static @NotNull Slo[] togetherWithin(final int milliseconds, final @NotNull String group) {
        return new Slo[]{slo.group(group).activeTime().percentile(95).lt(milliseconds)};
    }

    /** Runs people under the steady load, the run failing unless each of marks is met. */
    void load(final @NotNull ScenarioBuilder people, final @NotNull Slo[]... marks) {
        final @NotNull Duration longest = Redix.TIME.plus(PREPARING);
        setUp(prepared.project(Redix.ENTRIES).injectOpen(atOnceUsers(1)).andThen(people.injectOpen(atOnceUsers(Redix.USERS)))).protocols(Redix.PROTOCOL)
                .throttle(reachRps(Redix.RATE).in(Duration.ofSeconds(1)), holdFor(longest)).maxDuration(longest)
                .slos(Stream.concat(Stream.of(slo.requests().errorCount().is(0)), Stream.of(marks).flatMap(Stream::of)).toList());
    }
}
