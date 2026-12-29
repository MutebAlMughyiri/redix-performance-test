// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.UUID;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.ByteArrayBodyPart;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * Invoices kept and opened (UC-021, UC-039): the recorder sends a picture of an invoice, a different one each time, and opens it again; 95% of each request
 * within SteadyLoad.QUICK.
 */
public class AttachmentsSimulation extends SteadyLoad {
    private static final @NotNull String UPLOAD = "send an invoice's picture", DOWNLOAD = "open the picture";

    /** A picture of one pixel, which a picture's reader stops reading at its end. */
    private static final byte @NotNull [] PIXEL = Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

    {
        load(people("invoices kept and opened", exec(Redix.as(Redix.RECORDER))
                        .exec(http(UPLOAD).post("/projects/#{projectId}/attachments").asMultipartForm()
                                .bodyPart(ByteArrayBodyPart("file", session -> different()).fileName("invoice.png").contentType("image/png"))
                                .check(status().is(201), jmesPath("id").saveAs("attachmentId")))
                        .exec(http(DOWNLOAD).get("/projects/#{projectId}/attachments/#{attachmentId}").check(status().is(200)))),
                within(QUICK, UPLOAD, DOWNLOAD));
    }

    /** The pixel followed by sixteen random bytes, so the API, which keeps one copy of a file sent twice, keeps each as new. */
    private static byte @NotNull [] different() {
        final @NotNull UUID random = UUID.randomUUID();
        return ByteBuffer.allocate(PIXEL.length + 16).put(PIXEL).putLong(random.getMostSignificantBits()).putLong(random.getLeastSignificantBits()).array();
    }
}
