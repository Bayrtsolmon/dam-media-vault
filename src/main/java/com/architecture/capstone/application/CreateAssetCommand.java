package com.architecture.capstone.application;

import java.util.List;

/** Input of the "create asset" use case (plain strings; validated by value objects). */
public record CreateAssetCommand(String ownerId, String title, String mediaType, List<String> tags) {
    public CreateAssetCommand {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
