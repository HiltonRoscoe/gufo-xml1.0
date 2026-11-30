package com.hiltonroscoe.gufo.xml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Camille text is the Event-B source. This generates the Rodin save the
 * checker reads, and it rejects a development directory that already
 * contains that save.
 */
final class CamilleProject {

    private static final List<String> SAVE_EXTENSIONS = List.of(
            ".buc", ".bum", ".bpr", ".bps", ".bpo", ".bcm", ".bcc");

    private CamilleProject() {
    }

    static Path generate(Path source) throws Exception {
        try (var paths = Files.list(source)) {
            for (Path path : paths.toList()) {
                String name = path.getFileName().toString();
                for (String extension : SAVE_EXTENSIONS) {
                    if (name.endsWith(extension)) {
                        throw new IllegalStateException(
                                path + " is a Rodin save; Camille text is the source");
                    }
                }
            }
        }
        Path dest = Files.createTempDirectory("rodin-save");
        CamilleToRodin.translate(source, dest);
        return dest;
    }
}
