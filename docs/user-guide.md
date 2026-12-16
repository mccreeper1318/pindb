# PinDB user guide

Starting with 0.5.0 Beta 5, official installers and updates are available only for Windows x64 and Apple Silicon macOS. Earlier Intel Mac and Linux packages remain available on GitHub Releases. Existing databases are not removed by this support change.

## Launcher

Use **Create New Database** for the guided field setup. **Database Templates** starts the same wizard with common fields already added. **Open Database** loads an existing `.pindb` file. **Import CSV** creates a new `.pindb` file from the CSV header and rows. **Restore Backup** opens a database's internal snapshot list.

## Entries

The **+** button opens a separate entry window. Double-click an entry or select it and use **Edit** to change it. The **−** button moves the selected entry to Recently Deleted. The confirmation can be disabled independently for each database.

## Views and finding information

Table view displays fields as columns. Record view displays each entry as a vertical field list. The selected view is remembered inside the database. Search checks every field. Filter supports date ranges, numeric ranges, dropdowns, and Yes/No values.\n\nUse **Saved Views** to store a frequently used search, filter, and sort setup inside the current database. Saved views can be applied again later, renamed, updated from the current view, or deleted. If a saved view references a field that was removed or changed to an incompatible type, PinDB warns you instead of applying a broken view and opens the manager so you can update or remove it.

## Fields and summaries

Use **Fields…** to add, edit, reorder, or delete fields after creation. Deleting a field removes all current values for that field and requires confirmation. One summary may be selected per field in version 0.1.

## Backups and trash

PinDB automatically creates timestamped snapshots before data-changing operations and retains 10 by default. Snapshots are kept inside the `.pindb` file. Recently Deleted entries may be restored or permanently removed.

## Printing and CSV

Printing can arrange fields as columns or rows, use portrait or landscape orientation, repeat headings, select fields, reorder those fields specifically for the report, and include a report title, print date, page numbers, and summaries. Enable **Report title in header** and enter an optional **Custom title** (up to 160 characters), or leave it blank to use the database name. The title appears on all report pages, including summary pages, without renaming the database. In column layout, each selected field also has a relative **Width** setting from 1–10; for example, width 2 receives about twice the horizontal share of width 1. PinDB normalizes the configured widths to the printable page so columns remain inside the page when orientation or printer size changes. Report field ordering and print widths do not change the database's normal field definitions. Set **Page margins** to Narrow (0.5 in), Normal (1 in, default), or Wide (1.5 in), or edit the four sides independently in inches. The selected printer may require larger minimum margins. PinDB applies those minimums separately to each side and recalculates the report's available width and height. The preview displays the full sheet and the effective margins; a small internal report inset remains for cell and border spacing. If the margins leave insufficient space, PinDB asks you to adjust the settings rather than printing a clipped report. After printer/page setup, PinDB displays an on-demand preview of the generated report pages. Moving between pages or resizing the preview window does not change the printable origin, dimensions, or column widths. Choose **Back to Settings** to adjust formatting and preview again before printing; the selected margin values are retained. New print jobs start with Normal margins. CSV export uses the entries currently visible after search and filters.
