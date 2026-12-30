// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static io.gatling.javaapi.core.CoreDsl.exec;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.http.HttpDsl.http;

/** What a simulation's first person made before its load, handed to every person of the load: the two people's tokens and the project's ids. */
final class Prepared {
    private static final @NotNull List<String> NAMES = List.of("token", Redix.MANAGER, Redix.RECORDER, "projectId", "itemId", "tableId", "accountId", "cashAccountId",
            "paymentMethodId", "contractId", "contractColumns");

    private final @NotNull Map<String, Object> values = new ConcurrentHashMap<>();

    /** The one person who prepares the run: the admin signs in, makes a project of entries entries and adds its recorder, all kept for the load. */
    @NotNull ScenarioBuilder project(final int entries) {
        return scenario("prepare a project of " + entries + " entries").exec(Redix.signInAsAdmin(), Redix.projectOf(entries), Redix.recorderIn()).exec(session -> {
            NAMES.forEach(name -> values.put(name, session.getString(name)));
            return session;
        });
    }

    /**
     * Hands what was kept to the session, and opens the person's connection with a request no report counts, so no measured request of theirs pays for
     * their first one (redix-api #232 step 4).
     */
    @NotNull ChainBuilder give() {
        return exec(session -> session.setAll(values)).exec(http("connect").get("/health").silent());
    }
}
