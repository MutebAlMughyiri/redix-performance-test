// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.OpenInjectionStep;
import io.gatling.javaapi.core.Session;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import org.jetbrains.annotations.NotNull;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

/**
 * The REDIX API a run loads, and what every simulation starts with. Only a server on this PC: prod, qa and dev share one small server, so a load on
 * any of them slows prod too (redix-api #189 R4). The data a run needs it makes itself, a project of its own on a server started empty (R6).
 */
final class Redix {
    /** How many people the load holds, each at work for the whole run: -Dusers. */
    static final int USERS = Integer.getInteger("users", 5);

    /** How long each of them works: -Dseconds. */
    static final @NotNull Duration TIME = Duration.ofSeconds(Long.getLong("seconds", 60));

    /** How many approved entries the run's project holds: -Dentries (redix-api #225 row 666). */
    static final int ENTRIES = Integer.getInteger("entries", 1_000);

    /** Every request asks for JSON, as the signed-in person: anonymous requests carry an empty token, which they never read. */
    static final @NotNull HttpProtocolBuilder PROTOCOL = http.baseUrl(onThisComputer(System.getProperty("redix.api", "http://127.0.0.1:5030")))
            .acceptHeader("application/json").header("Authorization", "Bearer #{token}");

    private static final @NotNull String ADMIN = System.getProperty("redix.admin", "admin@redix.test");
    private static final @NotNull String INSTALL = "performance-test";
    private static final @NotNull String TODAY = LocalDate.now(ZoneId.of("Asia/Riyadh")).toString();
    private static final @NotNull String ACCOUNT = "Bank", PAYMENT_METHOD = "شبكة";

    /** A purchase of 200 into the project's one table, paid from its bank, kept as a draft: the entry the app sends when one records it. */
    static final @NotNull String ENTRY = """
            {"id": "#{randomUuid()}", "itemId": "#{itemId}", "tableId": "#{tableId}", "accountId": "#{accountId}", "paymentMethodId": "#{paymentMethodId}",
             "date": "%s", "description": "Cement", "amount": 200, "columnValues": {}, "submit": false}""".formatted(TODAY);

    private Redix() {
    }

    /** The load's people arriving over ten seconds. */
    static @NotNull OpenInjectionStep everyone() {
        return rampUsers(USERS).during(Duration.ofSeconds(10));
    }

    /** The admin the server was started with, signed in by the code mailed to them (redix-api #190); the whole run stops here when they are not. */
    static @NotNull ChainBuilder signInAsAdmin() {
        return exec(session -> session.setAll(Map.of("token", "", "emailsBefore", Emails.last())))
                .exec(http("ask for a sign-in code").post("/auth/sign-in-code").body(StringBody("""
                        {"login": "%s"}""".formatted(ADMIN))).asJson().check(status().is(202)))
                .asLongAsDuring(session -> Emails.codeAfter(session.getString("emailsBefore"), ADMIN).isEmpty(), Duration.ofSeconds(10))
                .on(pause(Duration.ofMillis(100)))
                .exec(session -> session.set("code", Emails.codeAfter(session.getString("emailsBefore"), ADMIN)))
                .exec(http("sign in with the code").post("/auth/sign-in-code/finish").body(StringBody("""
                        {"login": "%s", "install": "%s", "code": "#{code}"}""".formatted(ADMIN, INSTALL))).asJson().check(jmesPath("accessToken").saveAs("token")))
                .exec(stopLoadGeneratorIf("the admin could not sign in", Session::isFailed));
    }

    /**
     * A project the admin starts and approves, whose one item, Iron, holds entries approved purchases imported from a project file, and the ids an
     * entry is recorded with: its item, table, account and payment method. The whole run stops here when any step fails.
     */
    static @NotNull ChainBuilder projectOf(final int entries) {
        return exec(http("start a project").post("/projects").body(StringBody("""
                {"name": "Performance #{randomUuid()}", "startDate": "%s", "units": ["A1"], "description": ""}""".formatted(TODAY))).asJson()
                .check(status().is(201), jmesPath("id").saveAs("projectId")))
                .exec(http("approve the project").post("/projects/#{projectId}/approve"))
                .exec(http("add a payment method").post("/projects/#{projectId}/payment-methods").body(StringBody("""
                        {"name": "%s"}""".formatted(PAYMENT_METHOD))).asJson())
                .exec(http("import the project file").post("/projects/#{projectId}/project-file").asMultipartForm()
                        .bodyPart(StringBodyPart("file", projectFile(entries)).fileName("project.json").contentType("application/json")))
                .exec(http("list the project's tables").get("/projects/#{projectId}/entry-tables")
                        .check(jmesPath("[0].items[0].id").saveAs("itemId"), jmesPath("[0].items[0].tables[0].id").saveAs("tableId")))
                .exec(http("list its accounts").get("/projects/#{projectId}/accounts").check(jmesPath("[0].id").saveAs("accountId")))
                .exec(http("list its payment methods").get("/projects/#{projectId}/payment-methods").check(jmesPath("[0].id").saveAs("paymentMethodId")))
                .exec(stopLoadGeneratorIf("the project could not be made", Session::isFailed));
    }

    /**
     * A project file of one category and one item, Iron, whose table holds count purchases of 100 paid from Bank, as redix-api-automation's
     * Entries.many writes it, and the two columns of that table a new project does not hold.
     */
    private static @NotNull String projectFile(final int count) {
        final @NotNull String row = """
                {"الوصف": "", "التاريخ": "%s", "نوع القيد": "شراء", "الحساب": "%s", "طريقة الدفع": "%s", "المبلغ": 100}"""
                .formatted(TODAY, ACCOUNT, PAYMENT_METHOD);
        return """
                {"format": "redix.project", "version": 6, "columns": [{"name": "نوع القيد", "holds": "list", "choices": [{"name": "شراء"}]},
                 {"name": "طريقة الدفع", "holds": "paymentMethod"}], "accounts": [{"name": "%s", "type": "bank"}], "categories": [{"name": "العظم", "isRevenue": false,
                 "items": [{"name": "الحديد", "side": "expenses", "tables": [{"name": "الحديد", "columns": [{"name": "نوع القيد"}, {"name": "طريقة الدفع"}],
                 "rows": [%s]}]}]}]}""".formatted(ACCOUNT, String.join(", ", Collections.nCopies(count, row)));
    }

    /** The API's address when it is on this computer; any other host is refused, prod's, qa's and dev's among them (redix-api #189 R4). */
    private static @NotNull String onThisComputer(final @NotNull String address) {
        if (!Set.of("127.0.0.1", "localhost", "[::1]").contains(URI.create(address).getHost())) {
            throw new IllegalArgumentException("-Dredix.api must be a server on this computer, never prod, qa or dev: " + address);
        }
        return address;
    }
}
