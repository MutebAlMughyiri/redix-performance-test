// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.Session;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import org.jetbrains.annotations.NotNull;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

/**
 * The REDIX API a run loads, and what every simulation starts with. Only a server on this PC: prod, qa and dev share one small server, so a load on
 * any of them slows prod too (redix-api #189 R4). The data a run needs it makes itself, a project of its own on a server started empty (R6).
 */
final class Redix {
    /** How many people the load holds, each at work for the whole run: -Dusers. */
    static final int USERS = Integer.getInteger("users", 5);

    /** How long each of them works: -Dseconds, five minutes unless told (redix-api #232 R20). */
    static final @NotNull Duration TIME = Duration.ofSeconds(Long.getLong("seconds", 300));

    /** The steady rate the load is held to, -Drate requests a second (redix-api #232 R20). */
    static final int RATE = Integer.getInteger("rate", 5);

    /** How many approved entries the run's project holds: -Dentries (redix-api #225 row 666). */
    static final int ENTRIES = Integer.getInteger("entries", 1_000);

    /**
     * Every request asks for JSON, gzipped as the app's own client asks for it (redix-api #232), as the signed-in person: anonymous requests carry an
     * empty token, which they never read.
     */
    static final @NotNull HttpProtocolBuilder PROTOCOL = http.baseUrl(onThisComputer(System.getProperty("redix.api", "http://127.0.0.1:5030")))
            .acceptHeader("application/json").acceptEncodingHeader("gzip").header("Authorization", "Bearer #{token}");

    /**
     * The session's keys of the run's two people's tokens: the admin, who starts the project and manages it, approving its entries, and a member who
     * records them, so each request goes as the person the app sends it as (redix-api #232, the checklists' Workflow).
     */
    static final @NotNull String MANAGER = "managerToken", RECORDER = "recorderToken";

    /** Today in Riyadh, the day every entry, transfer and report of a run is dated. */
    static final @NotNull String TODAY = LocalDate.now(ZoneId.of("Asia/Riyadh")).toString();

    private static final @NotNull String ADMIN = System.getProperty("redix.admin", "admin@redix.test"), RECORDER_EMAIL = "recorder@redix.test";
    /** The server's dev's API port; prod's is 8443 and qa's 8444 (redix-api go-backend/README.md, Deploying). */
    private static final int DEV_PORT = 8445;
    private static final @NotNull String INSTALL = "performance-test";
    private static final @NotNull String ACCOUNT = "Bank", CASH = "Cash", PAYMENT_METHOD = "شبكة";

    /** What the recorder holds: what every member holds (redix-api #208 R5), and recording and sending entries charged to any account. */
    private static final @NotNull String RECORDING = """
            ["seeSummary", "seeOthersEntries", "seeAccounts", "seeAccountHistory", "seeSuppliers", "seeContracts", "seeDocuments", "recordEntries", "sendEntries",
             "chargeAnyAccount", "attachInvoices"]""";

    /** The four columns a contract's table ticks, as Add table ticks them (redix-api #193 R24, #196 R3). */
    private static final @NotNull List<String> CONTRACT_COLUMNS = List.of("نوع الحركة", "الاتفاق", "طريقة الدفع", "المرفق");

    /** A purchase of 200 into the project's one table, paid from its bank, kept as a draft: the entry the app sends when one records it. */
    static final @NotNull String ENTRY = entry("\"id\": \"#{randomUuid()}\", \"submit\": false");

    /** The same purchase sent for approval as it is recorded, as Send does on Add entry. */
    static final @NotNull String SENT = entry("\"id\": \"#{randomUuid()}\", \"submit\": true");

    /** The entry #{entryId} changed and sent again, as Send does on an opened entry, with the last change it was read at (#{lastChange}). */
    static final @NotNull String CHANGED = entry("\"id\": \"#{entryId}\", \"submit\": true, \"lastChange\": #{lastChange}");

    /** A contract of 10,000 on the item, its table ticking a contract's columns: what Add table sends for one (redix-api #193 R24). */
    static final @NotNull String CONTRACT = """
            {"name": "Contract #{randomUuid()}", "columns": #{contractColumns}, "isContract": true, "value": 10000}""";

    private Redix() {
    }

    /** A purchase of 200 into the project's one table, paid from its bank, its id and whether it is sent written by which. */
    private static @NotNull String entry(final @NotNull String which) {
        return """
                {%s, "itemId": "#{itemId}", "tableId": "#{tableId}", "accountId": "#{accountId}", "paymentMethodId": "#{paymentMethodId}",
                 "date": "%s", "description": "Cement", "amount": 200, "columnValues": {}}""".formatted(which, TODAY);
    }

    /** Sends the next requests as person, MANAGER or RECORDER. */
    static @NotNull ChainBuilder as(final @NotNull String person) {
        return exec(session -> session.set("token", session.getString(person)));
    }

    /** The admin the server was started with, signed in by the code mailed to them (redix-api #190), the next requests going as them. */
    static @NotNull ChainBuilder signInAsAdmin() {
        return signIn(ADMIN, MANAGER).exec(as(MANAGER));
    }

    /** The project's recorder, added by the admin as a manager adds a person and signed in; the next requests go as the admin again. */
    static @NotNull ChainBuilder recorderIn() {
        return exec(http("add the recorder").post("/projects/#{projectId}/users").body(StringBody("""
                {"displayName": "Recorder", "mobile": "0512345678", "email": "%s", "permissions": %s, "roleName": ""}""".formatted(RECORDER_EMAIL, RECORDING)))
                .asJson().check(status().is(201)))
                .exec(signIn(RECORDER_EMAIL, RECORDER)).exec(as(MANAGER));
    }

    /** login signed in by the code mailed to them, their token kept under person; the whole run stops here when they are not. */
    private static @NotNull ChainBuilder signIn(final @NotNull String login, final @NotNull String person) {
        return exec(session -> session.setAll(Map.of("token", "", "emailsBefore", Emails.last())))
                .exec(http("ask for a sign-in code").post("/auth/sign-in-code").body(StringBody("""
                        {"login": "%s"}""".formatted(login))).asJson().check(status().is(202)))
                .asLongAsDuring(session -> Emails.codeAfter(session.getString("emailsBefore"), login).isEmpty(), Duration.ofSeconds(10))
                .on(pause(Duration.ofMillis(100)))
                .exec(session -> session.set("code", Emails.codeAfter(session.getString("emailsBefore"), login)))
                .exec(http("sign in with the code").post("/auth/sign-in-code/finish").body(StringBody("""
                        {"login": "%s", "install": "%s", "code": "#{code}"}""".formatted(login, INSTALL))).asJson().check(jmesPath("accessToken").saveAs(person)))
                .exec(stopLoadGeneratorIf(login + " could not sign in", Session::isFailed));
    }

    /**
     * A project the admin starts and approves, whose one item, Iron, holds entries approved purchases imported from a project file and a contract,
     * and the ids an entry is recorded with: its item, table, account and payment method, with the second account, Cash, and the contract. The whole
     * run stops here when any step fails.
     */
    static @NotNull ChainBuilder projectOf(final int entries) {
        return exec(newProject(), importOf(entries, "import the project file", ""))
                .exec(http("list the project's tables").get("/projects/#{projectId}/entry-tables")
                        .check(jmesPath("[0].items[0].id").saveAs("itemId"), jmesPath("[0].items[0].tables[0].id").saveAs("tableId")))
                .exec(http("list its accounts").get("/projects/#{projectId}/accounts").check(jmesPath("[?name=='%s'].id | [0]".formatted(ACCOUNT)).saveAs("accountId"),
                        jmesPath("[?name=='%s'].id | [0]".formatted(CASH)).saveAs("cashAccountId")))
                .exec(http("list its payment methods").get("/projects/#{projectId}/payment-methods").check(jmesPath("[0].id").saveAs("paymentMethodId")))
                .exec(http("list its columns").get("/projects/#{projectId}/columns").check(jmesPath("[?contains(`%s`, name)].id".formatted(json(CONTRACT_COLUMNS)))
                        .ofList().saveAs("contractColumnIds")))
                .exec(session -> session.set("contractColumns", session.getList("contractColumnIds").stream()
                        .map(id -> "{\"columnId\": \"" + id + "\", \"isRequired\": false}").collect(Collectors.joining(", ", "[", "]"))))
                .exec(http("add a contract").post("/projects/#{projectId}/items/#{itemId}/tables").body(StringBody(CONTRACT)).asJson()
                        .check(status().is(201), jmesPath("id").saveAs("contractId")))
                .exec(stopLoadGeneratorIf("the project could not be made", Session::isFailed));
    }

    /** A project the admin starts and approves, its id kept as projectId, with the payment method a project file's rows are paid by. */
    static @NotNull ChainBuilder newProject() {
        return exec(http("start a project").post("/projects").body(StringBody("""
                {"name": "Performance #{randomUuid()}", "startDate": "%s", "units": ["A1"], "description": ""}""".formatted(TODAY))).asJson()
                .check(status().is(201), jmesPath("id").saveAs("projectId")))
                .exec(http("approve the project").post("/projects/#{projectId}/approve"))
                .exec(http("add a payment method").post("/projects/#{projectId}/payment-methods").body(StringBody("""
                        {"name": "%s"}""".formatted(PAYMENT_METHOD))).asJson());
    }

    /**
     * The project file of entries purchases sent to the project, named request, query after its path: "?preview=true" only asks what it would add, as
     * the app asks before it imports (UC-071). Its form goes gzipped, as the app and the web page send a body over 1 KB (the owner, 30 Dec 2026,
     * redix-api #232): Gatling's own gzipBody compresses a body set whole, not a form built of parts, so the form is written whole here.
     */
    static @NotNull ChainBuilder importOf(final int entries, final @NotNull String request, final @NotNull String query) {
        final @NotNull String boundary = "redix-project-file";
        final @NotNull String form = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"project.json\"\r\nContent-Type: application/json\r\n\r\n"
                + projectFile(entries) + "\r\n--" + boundary + "--\r\n";
        return exec(http(request).post("/projects/#{projectId}/project-file" + query).header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("Content-Encoding", "gzip").body(StringBody(form)).processRequestBody(gzipBody));
    }

    /**
     * A project file of one category and one item, Iron, whose table holds count purchases of 100 paid from Bank, as redix-api-automation's
     * Entries.many writes it, the two columns of that table a new project does not hold, and a revenue of 1,000,000 into Cash, which transfers move,
     * with the movement and attachment columns its table ticks.
     */
    private static @NotNull String projectFile(final int count) {
        final @NotNull String row = """
                {"الوصف": "", "التاريخ": "%s", "نوع القيد": "شراء", "الحساب": "%s", "طريقة الدفع": "%s", "المبلغ": 100}"""
                .formatted(TODAY, ACCOUNT, PAYMENT_METHOD);
        return """
                {"format": "redix.project", "version": 6, "columns": [{"name": "نوع القيد", "holds": "list", "choices": [{"name": "شراء"}]},
                 {"name": "طريقة الدفع", "holds": "paymentMethod"}, {"name": "نوع الحركة", "holds": "movement"}, {"name": "المرفق", "holds": "file"}], "accounts": [{"name": "%s", "type": "bank"}, {"name": "%s", "type": "bank"}],
                 "categories": [{"name": "العظم", "isRevenue": false, "items": [{"name": "الحديد", "side": "expenses", "tables": [{"name": "الحديد",
                 "columns": [{"name": "نوع القيد"}, {"name": "طريقة الدفع"}], "rows": [%s]}]}]}, {"name": "دخل المشروع", "isRevenue": true, "items": [{"name": "دخل",
                 "side": "revenue", "tables": [{"name": "دخل", "columns": [{"name": "نوع الحركة", "isRequired": true}, {"name": "المرفق"}], "rows": [{"الوصف": "",
                 "التاريخ": "%s", "نوع الحركة": "إضافة مبلغ", "الحساب": "%s", "المبلغ": 1000000}]}]}]}]}"""
                .formatted(ACCOUNT, CASH, String.join(", ", Collections.nCopies(count, row)), TODAY, CASH);
    }

    /** names as a JSON array of strings. */
    private static @NotNull String json(final @NotNull List<String> names) {
        return names.stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(", ", "[", "]"));
    }

    /**
     * The API's address when it is on this computer, or the server's dev, on its own API port, for the runs on dev (the owner, 29 Dec 2026,
     * redix-api #232 R47); any other is refused, prod's and qa's among them (redix-api #189 R4).
     */
    private static @NotNull String onThisComputer(final @NotNull String address) {
        final @NotNull URI api = URI.create(address);
        if (!Set.of("127.0.0.1", "localhost", "[::1]").contains(api.getHost()) && !(api.getScheme().equals("https") && api.getPort() == DEV_PORT)) {
            throw new IllegalArgumentException("-Dredix.api must be a server on this computer or the server's dev, never prod or qa: " + address);
        }
        return address;
    }
}
