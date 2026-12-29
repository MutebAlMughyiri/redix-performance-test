// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;

/**
 * The manager reading the item's report, the contract's report and the year's VAT statement (UC-049, UC-053, UC-047); 95% of each within the
 * five seconds BRS NFR-05 gives a report.
 */
public class ItemContractVatReportsSimulation extends SteadyLoad {
    private static final @NotNull String ITEM = "the item's report", CONTRACT = "the contract's report", VAT = "the VAT statement";

    {
        load(people("the manager reading reports", exec(Redix.as(Redix.MANAGER))
                        .exec(http(ITEM).get("/projects/#{projectId}/reports/items/#{itemId}"))
                        .exec(http(CONTRACT).get("/projects/#{projectId}/reports/contracts/#{contractId}"))
                        .exec(http(VAT).get("/projects/#{projectId}/vat-statement?from=" + Redix.TODAY.substring(0, 4) + "-01-01&to=" + Redix.TODAY))),
                within(5_000, ITEM, CONTRACT, VAT));
    }
}
