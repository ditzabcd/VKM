# VKM 2.1 UI and control fixes

The dashboard now groups key telemetry into four metric cells. Shared cards,
headings, category navigation, badges and dropdowns use the dark slate and blue
palette with a matching light theme. Text contrast is covered by
`ThemeContrastTest`; controls have accessible names. System-bar and display
cutout insets are applied to the activity.

## Refresh and navigation

- Unchanged text and dropdown values are not assigned every tick. Dropdown
  refresh no longer moves the cursor or replaces an open selection popup.
- Polling does not move a slider while it is being dragged. Keyboard and
  accessibility slider changes also invoke the existing apply confirmation.
- The page root takes initial focus ahead of selectable telemetry. Tab reselection
  does not recreate the active page.
- Activity recreation saves the selected tab, secondary page and fragment state;
  BasePage saves its scroll offset. Root authorization still happens before
  restoring a hardware page.
- Read failures release the refresh guard. Results from a destroyed page cannot
  clear a newer page's in-flight guard.
- Hardware rescan recreates the activity so discovery runs through the existing
  background authorization flow rather than a subsequent main-thread page build.

## Kernel controls

- CPU discovery and write validation share a sorted, deduplicated driver table,
  falling back to the frequency column of `stats/time_in_state`. Current clocks
  are no longer invented as table entries. Missing optional cpuinfo limits do
  not reject frequencies offered by the driver. Min/max ordering stays enforced.
- GPU writes preserve the raw units from the selected control interface. Display
  tables from GED or GPUFreq cannot replace that interface's write choices.
  Legacy `/sys/kernel/gpu` controls use their own driver table and governor list.
- Devfreq's zero/unlimited limit can be validated and restored. CPU and legacy
  GPU limits still require positive frequencies from their tables.
- TCP and I/O scheduler choices continue to use the driver's available list;
  bracketed scheduler output is normalized to the selected value for the control.
- Read-ahead can be changed and restored when its initial value is zero.
- Backlight choices start at the minimum positive value accepted by the existing
  safety policy. Zero is not presented as an applicable brightness value.
- Controls start disabled, then become READY only after their current value and
  write access pass the shared policy. Unsupported contracts stay read-only.

`CoreTest` adds regressions for frequency parsing, CPU fallback tables, TCP,
schedulers, raw GPU units, min/max checks and zero read-ahead. Transactional
write verification and rollback remain in SafeConfig.

## Validation state

Build, unit tests and lint run through GitHub Actions. Final run details will be
recorded after completion. No runtime device test or cross-kernel compatibility
percentage has been established. No boot-time apply or background service added.
