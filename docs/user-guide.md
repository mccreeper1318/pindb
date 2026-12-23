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

**Print presets** let you reuse report settings in the current database. Set up your report, choose **Save As…** next to **Print preset**, and give it a unique name. To reuse it, select the name and choose **Load**. The preset remembers your layout, margins, field selection, order, widths, header, page numbers, headings, grouping, and summaries. It uses the records currently visible after searching and filtering.

Use **Update** to replace the selected preset with the current settings, **Rename…** to change its name, or **Delete** to remove it. Changes to presets take effect immediately, even if you cancel printing. Previewing or printing a one-time change leaves the saved preset alone.

Renamed fields keep their place. PinDB warns about changed types, skips removed fields, and turns off grouping if the grouping field is unavailable. If all saved fields are gone, select at least one field before continuing. Review the settings and choose **Update** to save a repair. If a preset cannot be read, you can still replace or delete it.

Printing can arrange fields as columns or rows, use portrait or landscape orientation, repeat headings, select fields, reorder those fields specifically for the report, and include a report title, print date, page numbers, and summaries. Enable **Report title in header** and enter an optional **Custom title** (up to 160 characters), or leave it blank to use the database name. The title appears on all report pages, including summary pages, without renaming the database. In column layout, each selected field also has a relative **Width** setting from 1–10; for example, width 2 receives about twice the horizontal share of width 1. PinDB normalizes the configured widths to the printable page so columns remain inside the page when orientation or printer size changes. Report field ordering and print widths do not change the database's normal field definitions. Set **Page margins** to Narrow (0.5 in, default), Normal (1 in), or Wide (1.5 in), or edit the four sides independently in inches. The selected printer may require larger minimum margins. PinDB applies those minimums separately to each side and recalculates the report's available width and height. The preview displays the full sheet and the effective margins; a small internal report inset remains for cell and border spacing. If the margins leave insufficient space, PinDB asks you to adjust the settings rather than printing a clipped report. After printer/page setup, PinDB displays an on-demand preview of the generated report pages. Moving between pages or resizing the preview window does not change the printable origin, dimensions, or column widths. Choose **Back to Settings** to adjust formatting and preview again before printing; the selected margin values are retained. New print jobs start with Narrow margins. 

Choose **Group by** to organize visible records by a field's value, or **None** for an ordinary report. The grouping field does not have to be included in the printed fields. Groups follow the first appearance of each value in the current sorted and filtered records, and records keep their existing order within each group. Blank or missing values are grouped under **(No value)**. Equivalent numeric values such as 1 and 1.00 share a group. Date fields group by their stored value, not by automatic month or year buckets; use a dedicated month or year field for those reports. Document fields are not grouping choices. Small complete groups can share a page; larger groups continue on subsequent pages with a repeated group heading. Enable **Include group subtotals / summaries** to apply the selected printed fields' existing summary operations to each group's records. These summaries are independent of **Include field summaries for visible entries**, which adds overall report summaries. Groups without configured summary operations do not produce empty subtotal blocks. Grouping and subtotal choices are retained when returning from preview; new jobs start ungrouped.

CSV export uses the entries currently visible after search and filters.
