package com.roomix.api;

import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class MigrationVersionsTest {
    @Test
    void migrationVersionsAreUnique() throws Exception {
        var versions = new HashSet<MigrationVersion>();
        var files = new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/V*.sql");
        assertTrue(files.length > 0);
        for (var file : files) {
            String name = file.getFilename();
            var version = MigrationVersion.fromVersion(name.substring(1, name.indexOf("__")));
            assertTrue(versions.add(version), "Versión duplicada en " + name);
        }
    }
}
