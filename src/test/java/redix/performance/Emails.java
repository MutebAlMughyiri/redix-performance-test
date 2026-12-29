// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The emails the run's server keeps in a folder instead of sending them, -Dredix.emails, which is its REDIX_Email__Folder: each a file named
 * in the order sent, beginning "To: " and its address, as redix-api-automation reads them.
 */
final class Emails {
    /** The code's own line, as redix-api-automation's Emails reads it: any other four digits, a year in a welcome among them, are not a code. */
    private static final @NotNull Pattern CODE = Pattern.compile("^CODE: (\\d{4})$", Pattern.MULTILINE);
    private static final @NotNull Path FOLDER = Path.of(System.getProperty("redix.emails", "emails"));

    private Emails() {
    }

    /** The name of the last email kept, which every later one's comes after; "" for an empty folder. */
    static @NotNull String last() {
        final @NotNull List<String> names = names();
        return names.isEmpty() ? "" : names.getLast();
    }

    /** The code in the first email to address kept after the one named last; "" until it arrives. */
    static @NotNull String codeAfter(final @NotNull String last, final @NotNull String address) {
        return names().stream().filter(name -> name.compareTo(last) > 0).map(name -> read(FOLDER.resolve(name)))
                .filter(text -> text.startsWith("To: " + address + "\n")).map(CODE::matcher).filter(Matcher::find).map(code -> code.group(1)).findFirst()
                .orElse("");
    }

    private static @NotNull List<String> names() {
        try (final Stream<Path> files = Files.list(FOLDER)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        } catch (final IOException listing) {
            throw new UncheckedIOException(listing);
        }
    }

    private static @NotNull String read(final @NotNull Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (final IOException reading) {
            throw new UncheckedIOException(reading);
        }
    }
}
