package org.pindb.model;

import java.util.List;

/** Settings resolved against the current database fields, without modifying the saved preset. */
public record PrintPreset(PrintOptions options, List<String> warnings) {
    public PrintPreset {
        warnings = List.copyOf(warnings);
    }
}
