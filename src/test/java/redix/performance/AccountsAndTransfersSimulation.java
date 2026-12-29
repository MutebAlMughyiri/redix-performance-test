// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/**
 * The manager moving money between accounts (UC-015, UC-040): Accounts opens, 10 moves from Cash to the bank, and the accounts' history shows it;
 * 95% of each request within SteadyLoad.QUICK.
 */
public class AccountsAndTransfersSimulation extends SteadyLoad {
    private static final @NotNull String ACCOUNTS = "open Accounts", TRANSFER = "transfer between accounts", HISTORY = "open the accounts' history";

    {
        load(people("the manager moving money", exec(Redix.as(Redix.MANAGER))
                        .exec(http(ACCOUNTS).get("/projects/#{projectId}/accounts").check(jmesPath("length(@)").ofInt().is(2)))
                        .exec(http(TRANSFER).post("/projects/#{projectId}/transfers").body(StringBody("""
                                {"fromAccountId": "#{cashAccountId}", "toAccountId": "#{accountId}", "amount": 10, "date": "%s", "notes": ""}""".formatted(Redix.TODAY)))
                                .asJson())
                        .exec(http(HISTORY).get("/projects/#{projectId}/accounts/history"))),
                within(QUICK, ACCOUNTS, TRANSFER, HISTORY));
    }
}
