// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * Notifications read and history opened (UC-036, UC-069, UC-031): the recorder sends an entry, the manager's bell reads how many are unread, the manager opens
 * Notifications, their first page (redix-api #235), and the notification the entry brought, which marks it read, then the project's history and the approvals'
 * history; 95% of each request within SteadyLoad.QUICK.
 */
public class NotificationsAndHistorySimulation extends SteadyLoad {
    private static final @NotNull String SEND = "record and send an entry", UNREAD = "the bell's unread count", NOTIFICATIONS = "open Notifications",
            READ = "open the notification",
            HISTORY = "open the project's history", APPROVALS = "open the approvals' history";

    {
        load(people("notifications and history", exec(Redix.as(Redix.RECORDER))
                        .exec(http(SEND).post("/projects/#{projectId}/entries").body(StringBody(Redix.SENT)).asJson().check(status().is(201)))
                        .exec(Redix.as(Redix.MANAGER))
                        .exec(http(UNREAD).get("/notifications/unread"))
                        .exec(http(NOTIFICATIONS).get("/notifications").check(jmesPath("[0].id").saveAs("notificationId")))
                        .exec(http(READ).post("/notifications/#{notificationId}/read"))
                        .exec(http(HISTORY).get("/projects/#{projectId}/history"))
                        .exec(http(APPROVALS).get("/projects/#{projectId}/approvals/history"))),
                within(QUICK, SEND, UNREAD, NOTIFICATIONS, READ, HISTORY, APPROVALS));
    }
}
