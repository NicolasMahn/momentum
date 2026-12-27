# Tablets and foldables

Momentum uses the space the app actually has. Phones and closed covers keep portrait orientation. An unfolded device, a tablet or a multi-window session follows the display orientation. A tablet in a narrow split-screen window gets the same layout as a phone cover. A flat, wide window gets two pages once each has room for 320 dp and the gap between them. A tall window keeps one readable column. Jetpack WindowManager can place the division at an actual fold, including an off-centre hinge.

On a day screen, the calendar or chart sits on the left and the entry on the right. Tap the pin next to Settings at the bottom of Home to keep the tracker list on the left. The first tracker opens on the right with its editor and history together. The pin fills in and stays on Home as you switch trackers. Tap it again to give the current tracker both pages. Closing the book hides the list until it opens again. Returning to Home ends that visit.

Short covers use tighter spacing between checklist items and keep their touch targets. Switching days with unsaved minutes asks before discarding them, just like an unsaved checklist.

During GPS recording, the map and live numbers sit to the left of the controls or above the hinge. The map refits the route when the window changes size, even if the recording is paused or finished.

In tabletop posture the history sits above the hinge and the editor below it. The keyboard can take the lower half, so the editor moves up while typing. The running timer keeps Done at the bottom, away from the fold. A book puts Mo on the left and the elapsed minutes on the right. On a large flat tablet they stay together in the centre.

Settings uses a scrolling sidebar from 640 dp of safe width, including in portrait. The sidebar takes 32% of the width, with a minimum of 264 dp and a maximum of 304 dp. Its size stays independent of the crease. The header stays above the list, and each form scrolls above the actions. Choosing another page still guards unsaved work. The switches that control Home stay on the main Settings screen. The selected row has the same outline and ledge as a selected card. Save fills the row beside the trash can and takes the tracker’s colour when an edit is ready. Tapping the trash can asks before deleting the tracker.

Dialogs stay on one side of the hinge, including in Settings. A reminder clock that cannot fit on one page uses hour and minute fields. Once those fields appear, they stay until the picker closes.

First start keeps Mo beside the examples on a wide display. The overview, each draft editor and the final selection stay together on the other page. An example keeps its own edits while you compare it to another. Only **Save selection** commits the enabled entries. The question for notifications that comes before Home keeps Mo on the same side.

For a new tracker, pass the history and editor to `MomentumPanes` with `detailFirst = true`. Keep the draft in the screen, keyed to its record. Resizing changes where the two parts are measured and placed. It must never save an entry, discard one or select a different day. `SupportingPane` handles a navigation list beside an existing screen and prevents a second split inside it.

To try this on the shared emulator, use the normal hold and save procedure in [the emulator script](../scripts/emulator.py). While holding a run, change the window in place with `look --size 466x678` and `look --size 890x626`. These sample Android sizes use the [outer and inner display proportions of the iPhone Duo](https://support.apple.com/en-us/148588). Try `744x1080` and `1080x744` for a tablet. Use `scroll down --pane right` to scroll only one side.

The debug gallery's Book and Tabletop examples supply a simulated fold on an ordinary emulator. Book · Settings opens the Settings sidebar directly. The timer examples hold the count at 18 minutes. From the Care examples, use Back to try Home, other trackers and Settings in the same posture. For a live timer, launch the debug app and start a session. Finish with `look --reset`, restore the saved installation and release the run.
