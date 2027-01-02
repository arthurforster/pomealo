# Animation rules

This is how Pomealo moves. The file is meant as a template for other projects too: first the rules, then all values, then the building blocks with their source files.
Paths without further detail are relative to `app/src/main/kotlin/app/mealie/client/ui/`.

Role models: ColorOS 17 (frosted glass, overshoot at list edges, dark upper edge) and Family (windows grow out of the button that opens them).

## 1. The basic rules

1. **Everything is a spring.** Fixed durations only where nothing hangs on the finger: circular reveal, confetti, endless loops.
2. **Interruptible at any time.** When the finger steps in, it takes over exactly at the visible position. New motions take over the position *and* the speed of the old ones. Nothing jumps, nothing blocks input.
3. **1:1 under the finger, then a spring.** As long as the finger drags, the value follows at once, without animation. Only on release does the spring take over, with the speed of the finger.
4. **Everything comes from somewhere and returns there.** A recipe grows out of its card, a window out of its button. Exception: what gets swiped away flies on in the direction of the swipe and does not return to the button.
5. **Transform instead of swapping.** What stays the same glides to its new place, digits roll, surfaces reshape themselves.
6. **Overshoot is a reward, not the default.** Only small or celebrated things may visibly bounce. Large areas, opacity, colours and progress bars never overshoot.
7. **Gentle before flashy.** Glow, blur and shadows so faint that you only notice them once they are gone. When in doubt, less.
8. **No in-between state.** Numbers and titles only change once the new result is there. No brief "Searching …" between two hit counts.
9. **One touch, one reaction.** Never two effects on top of each other, above all not Android's default ripple in addition to the app's own effect.
10. **Only draw, do not rebuild.** Per frame, only translation, scale, rotation, opacity and clipping change.

## 2. The springs

Source: `motion/Springs.kt`. Mass is always 1. Damping = 2 · damping ratio · √stiffness.

| Name | Damping ratio | Stiffness | Damping | Used for |
|---|---|---|---|---|
| `snappy` | 0.80 | 900 | 48.0 | direct response to the finger |
| `smooth` | 0.86 | 380 | 33.5 | default for position and size |
| `bouncy` | 0.52 | 420 | 21.3 | reward, buttons springing back |
| `calm` | 1.00 | 260 | 32.2 | large areas |
| `fade` | 1.00 | 700 | 52.9 | opacity and colour |
| `size` | 0.88 | 420 | 36.1 | containers changing their size |
| `shared` | 0.84 | 340 | 31.0 | card becomes page |
| List edge | 1.00 | 210 | 29.0 | way back after overscrolling |

Translated to other environments:

- **Compose:** `spring(dampingRatio, stiffness)`
- **Motion / Framer Motion:** `{ type: "spring", stiffness: 380, damping: 33.5, mass: 1 }`
- **SwiftUI:** `.spring(response: 2π/√stiffness, dampingFraction: dampingRatio)`. That gives 0.21 s for `snappy`, 0.32 s for `smooth`, 0.31 s for `bouncy`, 0.39 s for `calm`, 0.24 s for `fade` and 0.43 s for the list edge.
- **CSS:** only for motion that is never interrupted. Otherwise use a library with real springs.

## 3. The building blocks

### Tapping · `motion/Press.kt`
- The size shrinks while pressed: 0.955 by default, round buttons 0.84 to 0.90, list rows 0.975 to 0.985. The larger the area, the less.
- In with `snappy`, back with `bouncy`. Even a very short tap visibly sinks in first.
- A soft glow appears under the finger and follows it (15 % in light mode, 17 % in dark mode). The surface leans at most 2 to 5 dp towards it.
- The system's default ripple is off everywhere. In the dock the glow is off as well; there the marker responds.
- Vibration is the exception. Taps, page changes and pickers stay silent. The phone only speaks up when the finger could not know otherwise: picked up after a long press, pulled or swiped far enough, finished, failed.

### List edges · `motion/Overshoot.kt`
- Dragging past the edge: the content follows at 52 % and gives less and less, with a soft limit at 36 % of the area. Formula: `distance · 0.52 · (1 − t)²`, `t = displacement / (0.36 · height)`.
- Momentum past the edge: exactly one overshoot, at most 22 % of the area, no trembling.
- Dragging back relaxes the rubber band first, then moves the list.
- The same for every scrollable area.

### Card becomes recipe · `Locals.kt`, `screens/DishScreen.kt`
- Photo and page are *one* element that grows out of the card (`shared`). The page underneath stands still and is not tinted.
- On the way only the flying photo is visible. The photo of the card stays off and is back shortly before landing (last 2 %). So there is no gap, no flash and no jump in size.
- Buttons, gradient and corners depend on the same progress as the flight. They fade along softly and never vanish all at once.
- The photo scrolls more slowly than the text (42 % of the way).

### Dragging down closes the page · `motion/Stretch.kt`
- If the finger starts at the very top, it pulls the page shut, and the back animation runs along to the same degree.
- Closes from 24 % of the photo height or with a momentum above 1800 px/s, otherwise springs back.
- Once the page is on its way out, it no longer reacts to the finger. A pull always ends: if the page disappears underneath it, the back animation is cancelled.
- If the list only reaches the top with momentum, just the photo stretches. Never show an empty area.

### Windows · `components/Tray.kt`
- A window grows out of the button that opens it, in the button's colour, and turns into glass on the way. The corners go from round to 30 dp.
- Opens with `smooth`, closes with `snappy`. The content only fades in from 35 % of the way and grows from 94 to 100 %.
- Downwards it follows the finger 1:1. Released beyond 28 % of its height or above 1400 px/s it glides out at the bottom, with the momentum of the finger.
- Upwards it gives like rubber, at most 64 dp, and returns without leftover momentum.
- The background darkens to 34 % and brightens to the same degree while the window is dragged.

### Dock · `Dock.kt`, `DockIcons.kt`
- A quiet grey area marks the current tab, without a glow. On a change its front edge hurries ahead (`snappy`) and the back edge follows (`smooth`). That stretches it for a moment.
- You can slide across it with a finger: front edge 0.9 / 2400, back edge 0.9 / 1000 (damping ratio / stiffness). The name floats above, there is a subtle tick per tab, and letting go opens the tab.
- Outline and filled icon are **the same drawing**. When activated it fills up, and inner lines turn into cut-outs.
- Every icon gets a small nudge in its own way: the book closes a little, the calendar rings hop, the basket bends its knees, the person nods. Spring 0.38 / 260 with an initial speed of 24, displacement only 5 to 15 %.
- Tapping the marked icon plays its motion once more, a little stronger (initial speed 34). The swing always runs to its end, even when the marker has already moved on, and a new nudge is weaker the further out the icon already is. So quick sliding never leaves an icon deformed.

### Text and numbers · `motion/MorphText.kt`
- Words change as a whole: the old one leaves upwards, the new one follows from below, each by 0.9 of the line height (`snappy`). Letters are not shuffled around.
- Whole words that both texts share at the beginning or the end stay and glide to their new place.
- The width glides along, so the surroundings make room smoothly.
- If only a number inside the text changes, the words stay and just the digits move. Pure counters roll their digits with `smooth`: upwards when the number grows, downwards otherwise.
- If a new change interrupts the old one, the leaving word starts where it currently is, and the width goes on from what is on screen.

### Lists · `motion/Reveal.kt`, `motion/Collapse.kt`
- First entrance: rises by 36 dp, from 94 to 100 %, each item 38 ms later, at most 14 items. Never repeated when scrolling back.
- Removing from the planner: the row folds shut on the spot like a sheet of paper, with a crease across the middle (`motion/Fold.kt`, 1 / 300). It keeps its width, never shrinks into the distance and only fades out below 15 % of its height. The neighbours move up at the same time.
- Swipe to delete: the row flies out in the direction of the swipe, then the gap closes. Every gesture always finishes, no row gets stuck.
- Changes appear at once, the server is asked in the background.

### Empty pages · `components/Basics.kt`
- The icon of an empty page is simply there when the page opens, without bouncing or turning. Only where an empty state might flash up while something is still loading does it wait briefly and then fade in with `fade`.

### Refreshing · `motion/Pull.kt`
- The circle follows the finger and is full after 132 dp. Loading starts **at that very moment**, still under the finger, with a short vibration. Exactly once per pull.
- In the recipe list the indicator stays for at least 650 ms so that nothing flickers.

### Light and dark · `ThemeSwitch.kt`
- Circular reveal from the point that was touched, 460 ms, easing in and out. Every tap counts, even in the middle of the reveal.

### Upper and lower edge · `components/Pinned.kt`
- Upper: blur of at most 5.6 dp, fading out downwards, plus a dark gradient from 53 to 0 %. Title and clock turn white. Measured from the Photos app of ColorOS 17.
- Only visible once something has really been scrolled (from 14 dp), softly faded in with `calm`.
- Lower: just a light veil of up to 52 %, no blur.

### Glass, glow and shadow · `theme/Surfaces.kt`
- Frosted glass: blur 24 dp, opacity 60 to 68 %, in the dock 80 to 86 % for good readability. A fine edge of light, **no distortion** of the background.
- Coloured buttons: coloured shadow 15 %, at most 9 % brighter inside.
- Corners with continuous curvature instead of a quarter circle.

### Special moments · `motion/Blob.kt`, `motion/Particles.kt`, `motion/Liquid.kt`
- AI at work: a breathing orb of light made of overlaid waves that never visibly repeats.
- Favourite: a small ring of sparks. Finished cooking: confetti.
- Timer: liquid in a pot that follows the tilt of the phone and keeps sloshing.
- Signing in: fruit and vegetables float and tumble to new places when the step changes.

### Floating fruit · `art/FloatingFruit.kt`, `art/FruitPhysics.kt`
- **At rest:** two slow oscillations with an odd ratio in each direction, up to 12 dp far. That way nothing ever visibly repeats. In addition every fruit breathes by 1.2 %, and about every four seconds one of them wobbles briefly.
- **Grabbing:** the fruit follows the finger on a tight spring (stiffness 620, damping ratio 0.8), leans into the curve and pushes others away. Once released it swings back on a soft spring (52, 0.36) and takes the momentum along.
- **Tapping:** it squashes, hops away from the finger and throws eleven drops in its own colour. Round fruit rolls over once.
- The simulation runs in fixed steps of at most 1/240 second and knows nothing about the interface. That keeps it the same at any frame rate and makes it testable.

## 4. Vibration
Sparingly, always at the exact moment of the effect: light for taps, ticks when sliding across tabs, a little stronger when crossing a threshold, long only for a long press.

## 5. Keeping it smooth
- Read animated values only while drawing (`graphicsLayer`, `drawBehind`), never while composing the interface. On the web the equivalent is `transform` and `opacity`.
- Set drag values directly, not through a task that lags behind. Otherwise a late move cancels the spring after the release. See `motion/Slide.kt`.
- Reuse paths, brushes and lists, allocate nothing new per frame.
- Explicitly request the highest refresh rate of the device (120 Hz).
- Stop endless loops as soon as nothing is visible any more or everything has settled.

## 6. Checklist
- [ ] Grab it in the middle of the motion: does it follow without a jump?
- [ ] Drag slowly, fling fast, reverse, tap: does every gesture end cleanly?
- [ ] Tap ten times quickly: does every tap count exactly once?
- [ ] Look at the first and the last frame on their own: does anything flash, jump or overlap?
- [ ] Light and dark, with and without a photo, first and last entry?
- [ ] Would it feel better with less?
