# Changelog

What changed in each version of Pomealo, newest first. Version numbers follow the pattern major.minor.patch: large rebuilds, new features, improvements.

## 1.3.1 – 2027-01-01

Recipes close reliably again.

### Changed
- Planner: a removed meal folds shut instead of shrinking into the distance

### Fixed
- Touching a recipe while it was closing could block the way back: the next recipe stayed hanging in front of an empty page when pulled down, and the back gesture did nothing

## 1.3.0 – 2026-12-29

Gets Pomealo ready for Google Play.

### Added
- “Delete account” in the profile: prepares a message to the admin of your server, because Mealie only lets admins delete accounts
- Privacy policy, in English and German, linked under “More”

### Changed
- Timers ring to the second while the app is running, without any permission. For timers that ring on time when the app is closed, Pomealo now asks once to be allowed to set alarms. The permission used so far is reserved for alarm clocks on Google Play

## 1.2.1 – 2026-12-29

### Changed
- Far less vibration: tapping, sliding and scrolling through pages and pickers stay silent. The phone still vibrates when you pick something up with a long press, when a pull refreshes, when a swipe is far enough to delete, when you finish cooking, when signing in fails and when a timer rings

## 1.2.0 – 2026-12-29

Pomealo now speaks 22 languages.

### Added
- English as the main language, German, and 20 more: Arabic, Chinese (simplified and traditional), Czech, Danish, Dutch, French, Hindi, Indonesian, Italian, Japanese, Korean, Norwegian, Polish, Portuguese, Russian, Spanish, Swedish, Turkish and Ukrainian
- From Android 13 on, the app can use a different language than the phone
- Dates, times, numbers and plurals follow the language; Arabic runs from right to left, animations included
- Tapping the section you are already in plays its icon animation

### Changed
- When a word changes, the old one leaves upwards and the new one follows from below, while the space around it adjusts smoothly; numbers still roll
- Empty pages show their icon right away instead of animating it

### Fixed
- Icons in the bottom bar no longer stay deformed after sliding across it repeatedly
- Planner: the app no longer freezes when you drag a meal to another day, and the meal lands exactly in its place
- Calories with a decimal point were shown ten times too high
- Closing a panel or page while it is loading no longer shows an error
- Recipes that scroll away quickly no longer stay without their colour
- Pull to refresh: the ring stays until loading has finished

## 1.1.0 – 2026-12-29

Everything you do in Mealie's web interface as a signed-in user moves into the app.

### Added
- Recipes: edit everything, including nutrition, notes, tools, sections, attachments and settings, and link ingredients to steps
- Recipes: "cooked it" with note and photo, timeline, share links, export, print and PDF
- Recipes: import from an archive, page source or many links at once
- Cookbooks, categories, tags, tools, foods and units: create, edit, merge and tidy up; change several recipes at once
- Planner: rules for the dice, entries for the whole week, first day of the week, calendar subscription
- Shopping: all item fields and your own order of categories
- Profile, password, photo and API keys; household members, permissions, invitations and preferences
- Sign up with an invitation and reset a forgotten password
- Notifications, webhooks, recipe actions and moving in from other apps
- For admins: users, households, groups, backups, maintenance and AI prompts
- Edit and delete comments; check and edit AI providers
- Say thanks with a coffee on Ko-fi, if you like; nothing is locked behind it

### Changed
- Flat app icon in plain colors
- When you remove something, its panel slides away downwards instead of returning to a button that is gone

### Fixed
- Taps right after scrolling past the end of a list register immediately
- Shopping: the row of lists starts at the left edge
- Dark mode: the selected list, filter or category stands out clearly

## 1.0.3 – 2026-12-29

The app is now called **Pomealo** and has a new app ID. It therefore installs next to the old one: sign in once, then remove the old "Mealie" app.

### Added
- New name and new icon: a steaming bowl made from half a pomelo
- Sign-in screen: the fruit sways on its own, can be grabbed, pushed and thrown, and splashes when tapped
- Shopping: rename, recolour and delete categories
- Planner: tapping a day highlights it, and every day shows its date
- Planner: a "Today" button jumps back to the current week
- Planner: the dice asks which meal to pick
- Bottom bar: slide your finger across to switch sections
- Tapping "Recipes" again opens search with the keyboard
- Sign-in accepts the address with or without https://
- Features adapt to the version of your Mealie server; Mealie 3.0 is the minimum

### Changed
- Sign-in screen with a sliced pomelo and a tomato; the avocado stone is centred
- Pull to refresh starts as soon as the circle is full
- Planner entries collapse when removed
- Buttons glow more softly, and the bottom bar no longer shows a ripple
- The shopping basket has the same shape outlined and filled

### Fixed
- Swiping a recipe down closes it without a jump or a white area
- Shopping: swiping an item away no longer gets stuck, and the title no longer jumps after the last item
- Search: the number of results no longer jumps while typing
- Sheets no longer fly back when swiped down or jump when pulled up
- The clock stays readable after the splash screen

## 1.0.2 – 2026-12-29

### Added
- Pull a recipe down from the top to close it

### Changed
- The top edge darkens with a subtle blur, the bottom only has a light veil
- New shopping items appear in the list right away
- The bottom bar is easier to read and has a calm grey marker

### Fixed
- The appearance setting reacts to every tap
- The check mark stays round while ticking items off

## 1.0.1 – 2026-12-29

### Added
- Fruit and vegetables on the sign-in screen
- Timers as live notifications

### Fixed
- Connecting to servers in the home network on Android 17
- Clearer messages for connection and import errors

## 1.0.0 – 2026-12-29

First version: recipes, search, cooking mode, planner and shopping list, recipes read by AI from links, videos, photos, documents or text, permanent sign-in, and a design inspired by ColorOS.
