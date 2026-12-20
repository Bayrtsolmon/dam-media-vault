package com.architecture.capstone.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ValueObjectTest {

    @Test
    void contentTypeAcceptsOnlyAllowListAndKnowsItsFamily() {
        assertEquals(MediaType.IMAGE, new ContentType(" Image/PNG ").mediaType());
        assertEquals(MediaType.VIDEO, new ContentType("video/mp4").mediaType());
        assertThrows(IllegalArgumentException.class, () -> new ContentType("application/x-msdownload"));
        assertThrows(IllegalArgumentException.class, () -> new ContentType("text/html"));
    }

    @Test
    void fileSizeMustBePositiveAndAtMost500MiB() {
        assertEquals(FileSize.MAX_BYTES, new FileSize(FileSize.MAX_BYTES).bytes());
        assertThrows(IllegalArgumentException.class, () -> new FileSize(0));
        assertThrows(IllegalArgumentException.class, () -> new FileSize(FileSize.MAX_BYTES + 1));
    }

    @Test
    void checksumIsNormalisedSha256Hex() {
        assertEquals("a".repeat(64), new Checksum("A".repeat(64)).sha256());
        assertThrows(IllegalArgumentException.class, () -> new Checksum("abc"));
        assertThrows(IllegalArgumentException.class, () -> new Checksum("z".repeat(64)));
    }

    @Test
    void equalValuesAreEqualObjects() {
        assertEquals(new Checksum("A".repeat(64)), new Checksum("a".repeat(64)));
        assertEquals(new OwnerId(" designer-07 "), new OwnerId("designer-07"));
    }

    @Test
    void titleAndOwnerAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> new AssetTitle("ab"));
        assertThrows(IllegalArgumentException.class, () -> new AssetTitle("x".repeat(121)));
        assertThrows(IllegalArgumentException.class, () -> new OwnerId("  "));
    }

    @Test
    void storageKeyRejectsPathTraversal() {
        assertThrows(IllegalArgumentException.class, () -> new StorageKey("assets/../../etc/passwd"));
        AssetId id = AssetId.newId();
        assertEquals("assets/" + id + "/v3", StorageKey.forVersion(id, 3).value());
    }
}
