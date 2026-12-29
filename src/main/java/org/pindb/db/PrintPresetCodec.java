package org.pindb.db;

import org.pindb.model.FieldDefinition;
import org.pindb.model.FieldType;
import org.pindb.model.PrintArrangement;
import org.pindb.model.PrintMargins;
import org.pindb.model.PrintOptions;
import org.pindb.model.PrintPreset;
import org.pindb.util.MiniJson;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class PrintPresetCodec {
    private PrintPresetCodec() {
    }

    static String encode(PrintOptions options, List<FieldDefinition> fields) {
        Map<Long, FieldType> types = fieldTypes(fields);
        var columns = new ArrayList<Map<String, Object>>();
        var seen = new HashSet<Long>();
        for (long id : options.fieldIds()) {
            if (!types.containsKey(id) || !seen.add(id)) {
                throw new DatabaseException("Check the selected fields before saving the preset.");
            }
            columns.add(Map.of("id", id, "type", types.get(id).name(), "width", options.columnWidthWeight(id)));
        }
        if (columns.isEmpty()) {
            throw new DatabaseException("Select at least one field to save a preset.");
        }
        Long group = options.groupFieldId();
        if (group != null && (!types.containsKey(group) || types.get(group) == FieldType.DOCUMENT)) {
            throw new DatabaseException("Choose an available grouping field before saving the preset.");
        }

        var data = new LinkedHashMap<String, Object>();
        data.put("version", 1);
        data.put("columns", columns);
        data.put("arrangement", options.arrangement().name());
        data.put("landscape", options.landscape());
        data.put("showDatabaseName", options.showDatabaseName());
        data.put("reportTitle", options.reportTitle());
        data.put("showPrintDate", options.showPrintDate());
        data.put("showPageNumbers", options.showPageNumbers());
        data.put("repeatHeadings", options.repeatHeadings());
        data.put("includeSummaries", options.includeSummaries());
        data.put("groupFieldId", group);
        data.put("includeGroupSummaries", options.includeGroupSummaries());
        PrintMargins margins = options.margins();
        data.put("margins", List.of(margins.top(), margins.bottom(), margins.left(), margins.right()));
        return MiniJson.stringify(data);
    }

    static PrintPreset decode(String json, List<FieldDefinition> fields) {
        try {
            Map<String, Object> data = MiniJson.object(MiniJson.parse(json));
            if (!Long.valueOf(1).equals(data.get("version"))) {
                throw new IllegalArgumentException("Unknown preset format.");
            }
            List<Object> margins = MiniJson.array(data.get("margins"));
            List<Object> columns = MiniJson.array(data.get("columns"));
            if (margins.size() != 4 || columns.isEmpty()) {
                throw new IllegalArgumentException("Missing margins or fields.");
            }

            Map<Long, FieldType> types = fieldTypes(fields);
            Map<Long, Double> widths = new LinkedHashMap<>();
            boolean changedType = false;
            for (Object item : columns) {
                Map<String, Object> column = MiniJson.object(item);
                long id = required(column, "id", Long.class);
                if (!types.containsKey(id)) continue;
                changedType |= !types.get(id).name().equals(required(column, "type", String.class));
                double width = required(column, "width", Number.class).doubleValue();
                if (widths.put(id, width) != null) {
                    throw new IllegalArgumentException("Duplicate print field.");
                }
            }
            List<String> warnings = new ArrayList<>();
            if (widths.isEmpty()) {
                warnings.add("All saved fields were removed. Select fields to print.");
            } else if (widths.size() != columns.size()) {
                warnings.add("Removed fields were skipped.");
            }
            if (changedType) warnings.add("Some field types changed. Review the report and summaries.");
            Long group = (Long) data.get("groupFieldId");
            if (group != null && (!types.containsKey(group) || types.get(group) == FieldType.DOCUMENT)) {
                group = null;
                warnings.add("The grouping field is unavailable. Grouping and subtotals were turned off.");
            }
            PrintOptions options = new PrintOptions(
                    PrintArrangement.valueOf(required(data, "arrangement", String.class)),
                    required(data, "landscape", Boolean.class), required(data, "showDatabaseName", Boolean.class),
                    required(data, "showPrintDate", Boolean.class), required(data, "showPageNumbers", Boolean.class),
                    required(data, "repeatHeadings", Boolean.class), required(data, "includeSummaries", Boolean.class),
                    List.copyOf(widths.keySet()), widths, required(data, "reportTitle", String.class),
                    new PrintMargins(points(margins, 0), points(margins, 1), points(margins, 2), points(margins, 3)),
                    group, required(data, "includeGroupSummaries", Boolean.class));
            return new PrintPreset(options, warnings);
        } catch (IllegalArgumentException | ClassCastException exception) {
            throw new DatabaseException("This preset could not be read. Use Update to replace it with "
                    + "the current settings, or Delete to remove it.", exception);
        }
    }

    private static double points(List<Object> margins, int index) {
        if (margins.get(index) instanceof Number number) return number.doubleValue();
        throw new IllegalArgumentException("Invalid print margin.");
    }

    private static <T> T required(Map<String, Object> data, String key, Class<T> type) {
        Object value = data.get(key);
        if (!type.isInstance(value)) throw new IllegalArgumentException("Invalid preset setting: " + key);
        return type.cast(value);
    }

    private static Map<Long, FieldType> fieldTypes(List<FieldDefinition> fields) {
        return fields.stream().collect(Collectors.toMap(FieldDefinition::id, FieldDefinition::type));
    }
}
