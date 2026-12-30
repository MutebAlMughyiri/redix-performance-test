// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * The manager adding suppliers and contracts (UC-017, UC-018, UC-020): Suppliers opens, one is added and searched for, then Contracts opens with its filters'
 * counts, a contract is added on the item and the contracts an entry offers are read, each list a page at a time (redix-api #235); 95% of each request within
 * SteadyLoad.QUICK.
 */
public class SuppliersAndContractsSimulation extends SteadyLoad {
    private static final @NotNull String SUPPLIERS = "open Suppliers", ADD_SUPPLIER = "add a supplier", SEARCH = "search the suppliers", CONTRACTS = "open Contracts",
            COUNTED = "Contracts' counts", ADD_CONTRACT = "add a contract", OFFERED = "the contracts an entry offers";

    {
        load(people("the manager adding suppliers and contracts", exec(Redix.as(Redix.MANAGER))
                        .exec(http(SUPPLIERS).get("/projects/#{projectId}/suppliers"))
                        .exec(http(ADD_SUPPLIER).post("/projects/#{projectId}/suppliers").body(StringBody("""
                                {"name": "Supplier #{randomUuid()}"}""")).asJson().check(status().is(201)))
                        .exec(http(SEARCH).get("/projects/#{projectId}/suppliers?text=Supplier").check(jmesPath("length(@)").ofInt().gt(0)))
                        .exec(http(CONTRACTS).get("/projects/#{projectId}/contracts"))
                        .exec(http(COUNTED).get("/projects/#{projectId}/contracts/count"))
                        .exec(http(ADD_CONTRACT).post("/projects/#{projectId}/items/#{itemId}/tables").body(StringBody(Redix.CONTRACT)).asJson().check(status().is(201)))
                        .exec(http(OFFERED).get("/projects/#{projectId}/contracts/standing"))),
                within(QUICK, SUPPLIERS, ADD_SUPPLIER, SEARCH, CONTRACTS, COUNTED, ADD_CONTRACT, OFFERED));
    }
}
