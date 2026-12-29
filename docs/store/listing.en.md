# Store listing, English (en-GB)

Limits from Play Console Help: app name 30, short description 80, full description 4000 characters ([Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152)). The counts below are of the text inside each block, counted by script.

The wording follows the [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842): no emoji, no capitals for emphasis, no "best", "#1", "free" or calls to action in the name or the short description.

## App name

Chosen by the owner on 2026-11-15, 16 of 30 characters. He does not want "Habit Tracker" in the title: the app is one, but that is not what it should be called.

```text
Momentum with Mo
```

Not taken, 23 of 30 characters. It would be found by people who search for "habit tracker"; the short description has to carry that word now.

```text
Momentum: Habit Tracker
```

Alternative, 8 of 30 characters:

```text
Momentum
```

Several other apps on Google Play are called Momentum, so the plain name is harder to find.

## Short description

78 of 80 characters. The owner approved it on 2026-12-29 with the pictures below. It sells Mo first and still holds "habit tracker", which people search for and the app name leaves out:

```text
A habit tracker with a tiny flame who lives on your home screen and needs you.
```

## Full description

2959 of 4000 characters:

```text
Momentum is a habit tracker for the things you decide to keep up: training, a daily measurement, a checklist, a few questions about your day, minutes of reading, or staying away from alcohol or nicotine.

You choose what matters to you. Mo helps you keep at it.

Mo

Mo is a small flame who lives in the app and in a widget for your home screen. He burns brightly when you keep your routines and cools down when you let them slide. He never goes out for good: one finished task warms him again. He nudges you only while something is overdue. He may sulk about an open task, but never about you, your weight or your answers.

Your first day

Pick what you want to track or choose parts of an example to get started.

- Checklist: tick off tasks such as brushing your teeth. You can split the list into morning and evening.
- Measurement: one number a day with your own unit, such as your weight. A chart shows your records and a trend line.
- Questions: your own multiple-choice questions, each answered with one tap.
- Timer: minutes toward a weekly goal, such as reading, meditating or practising an instrument.
- Activity: log workouts and sports. An activity can have a routine with days, exercises, sets, reps and weights.
- Substances: choose what you track, log a use or "None today", and decide what you want to stay away from. Amounts are optional. Rewards never depend on them.

Start recording right away or pick your own answers, look and reminders first. New trackers count toward your streak unless you turn that off. Add more from Home or Settings with “Track something new”.

What else it does

- Reminders at the times you set.
- Do Not Disturb while a timer runs, if you allow it.
- Streak: kept days in a row, with levels from 7 to 365 days.
- Tokens and Freezes: a Token covers one missed task, a Freeze covers a whole missed day. A covered day keeps your streak, and it still shows as missed in your records. Rewards never change what you recorded.
- Holidays and sick days.
- Statistics, and an export of your whole history as a text file that you can share with an app you choose.
- A day runs from 04:00 to 04:00, so a late evening still counts.
- English and German. Dark design.

Your data

- No account, no ads, no analytics, no in-app purchases.
- The app goes online only for the map under a route you recorded with GPS, from the developer's own server. It never sends your records to anyone, including its developer.
- Your records are stored on your phone. You can let Momentum write readable backup files into a folder you choose, and restore from them.
- If Android's own backup is switched on, Android includes Momentum's data in the backup to your Google account, as it does for other apps.

Good to know

Momentum is made by one person. It records what you do and shows you patterns. It is not a medical device and does not diagnose, treat, cure, or prevent any medical condition. For medical advice, including about weight, medication or substance use, please talk to a healthcare professional.
```

## Pictures and video

`scripts/store_graphics.py` draws them; its captions are the text on them. The rules are in Play Console Help: [preview assets](https://support.google.com/googleplay/android-developer/answer/9866151). Descriptions for screen readers, at most 140 characters each:

- Feature graphic: Split in two. Left, Mo the flame cheers: "All habits ticked." Right, he is grey and in tears: "I'll do it tomorrow."
- 1: The home screen with four finished habits. Mo burns brightly and waves; the streak counts 75 days.
- 2: The home screen with four open habits. Mo is small, grey and in tears, hugging his last ember.
- 3: The same day after one finished checklist. Mo burns again and cheers.
- 4: Mo waits inside a block of ice. The streak still stands at 72 days, and one of two freezes is used.
- 5: A bench press with its weight and three sets to choose on number wheels, and a button to finish.
- 6: Statistics: a calendar of kept days and one row each for activity, mornings, weight and reading.

## What each claim rests on

- Kinds to track and their examples: `app/src/main/res/values/strings_settings.xml` (`settings_new_*_description`, `settings_activity_description`, `settings_substances_description`) and `docs/glossary.md`.
- The promise comes from `docs/welcome-and-positioning.md`.
- "Lives on your home screen": the widget, `mo_widget_description`. "One task warms him up again": from cold, one finished task brings his flame back; from burnt out, it takes more than one.
- Mo: `docs/mo.md` ("He never dies, and one completed action always warms him", "Guilt, not contempt"); nudges "only while something is overdue": `settings_timing_mo`; widget: `mo_widget_description`.
- Tokens, Freezes, levels, protected days: `docs/glossary.md`, game words.
- Do Not Disturb: `time_focus_message` in `strings_time.xml`.
- Export: `app/StatisticsExportShare.kt`. Backups: `settings_backup_explanation`.
- No ads, no analytics, no purchases, and the internet for the route map alone: the merged release manifest, `gradle/libs.versions.toml` and `BuildConfig.MAP_TILES_URL`, the one address the app loads from.
- The disclaimer is the wording the [Health Content and Services policy](https://support.google.com/googleplay/android-developer/answer/16679511) asks health apps to put in their description.
