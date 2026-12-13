# Tablets and foldables

Momentum uses the space the app actually has. A tablet in a narrow split-screen window gets the same layout as a phone cover. A flat, wide window gets two pages once each has room for 320 dp and the gap between them. A tall window keeps one readable column. Jetpack WindowManager can place the division at an actual fold, including an off-centre hinge.

On a day screen, the calendar or chart sits on the left and the entry on the right. Pinning Home replaces the left page with the tracker list. The open tracker keeps its editor and history together on the right. Closing the book hides the pin until it opens again. Returning to Home ends that visit.

In tabletop posture the history sits above the hinge and the editor below it. The keyboard can take the lower half, so the editor moves up while typing. The running timer keeps Done at the bottom, away from the fold. A book puts Mo on the left and the elapsed minutes on the right. On a large flat tablet they stay together in the centre.

Settings keeps its list beside an open editor. The list switches between editors and guards unsaved work. The switches that control Home stay on the main Settings screen. A reminder clock that cannot fit on one page uses hour and minute fields. Once those fields appear, they stay until the picker closes.

For a new tracker, pass the history and editor to `MomentumPanes` with `detailFirst = true`. Keep the draft in the screen, keyed to its record. Resizing changes where the two parts are measured and placed. It must never save an entry, discard one or select a different day. `SupportingPane` handles a navigation list beside an existing screen and prevents a second split inside it.

To try this on the shared emulator, use the normal hold and save procedure in [the emulator script](../scripts/emulator.py). While holding a run, change the window in place with `look --size 466x678` and `look --size 890x626`. These sample Android sizes use the [outer and inner display proportions of the iPhone Duo](https://support.apple.com/en-us/148588). Try `744x1080` and `1080x744` for a tablet. Use `scroll down --pane right` to scroll only one side.

The debug gallery's Book and Tabletop examples supply a simulated fold on an ordinary emulator. The timer examples hold the count at 18 minutes. From the Care examples, use Back to try Home, other trackers and Settings in the same posture. For a live timer, launch the debug app and start a session. Finish with `look --reset`, restore the saved installation and release the run.
