# Drawing & Fun

A small offline Android drawing app built with Kotlin and a custom Canvas view. Draw with coloured brushes, undo and redo strokes, add an image background, erase marks, and save the finished page as a PNG.

## Purpose

This project explores Android touch handling, custom View rendering, brush paths, image loading, local draft storage, and image export. The refinement keeps the original drawing idea and native Android approach while correcting storage, input, and lifecycle issues.

## Features

- A clean drawing canvas with a compact teal interface.
- Ten colours in a horizontally scrolling palette.
- Small, medium, and large brushes.
- Single-tap dots as well as freehand strokes.
- Undo and redo, with redo cleared when you start a new branch.
- An eraser that removes brush marks and reveals the image underneath.
- Permission-free image selection through Android's document picker.
- A locally stored draft containing strokes, undo/redo history, brush settings, and an imported image.
- PNG export at **1200 × 1600 pixels**.
- New-canvas confirmation and inline progress/error messages.

There is no account, network client, analytics, advertising, or API key. There are no help buttons, promotional captions, or app-generated toast popups.

## Real app screenshots

These captures show this project's running Android UI on an API 37 emulator. The drawings are made through touch events in the app. The imported sample background is an invented test image, not a personal photo. Images are stored in the repository and rendered below.

### Empty canvas

<img src="docs/screenshots/canvas.png" width="280" alt="Empty canvas in Drawing and Fun">

### Drawing

<img src="docs/screenshots/drawing.png" width="280" alt="Drawing in Drawing and Fun">

### Brush sizes

<img src="docs/screenshots/brush-size.png" width="280" alt="Brush sizes in Drawing and Fun">

### Eraser

<img src="docs/screenshots/eraser.png" width="280" alt="Eraser in Drawing and Fun">

### Image background

<img src="docs/screenshots/image-background.png" width="280" alt="Image background in Drawing and Fun">

### Saved PNG

<img src="docs/screenshots/saved-image.png" width="280" alt="Saved PNG in Drawing and Fun">

### New canvas confirmation

<img src="docs/screenshots/new-confirmation.png" width="280" alt="New canvas confirmation in Drawing and Fun">

### Import failure

<img src="docs/screenshots/import-error.png" width="280" alt="Import failure in Drawing and Fun">

## How to use

1. Tap a colour. The check mark indicates the selected brush colour.
2. Tap **Brush** and choose Small, Medium, or Large.
3. Draw on the white page. Tap once to place a dot.
4. Use **Undo** and **Redo** to move through your stroke history.
5. Tap **Eraser** to remove brush marks. Tap it again, pick a colour, or choose a brush to return to painting.
6. Tap **Import image** to select a background. The whole selected image is fitted inside the page instead of cropped or covered by a translucent white overlay.
7. Tap **Save PNG** to export.
8. Tap **New** and confirm when you want to replace the current draft with a blank page.

The palette and tool rows scroll horizontally if they do not fit on a narrow screen. The grey-green area outside the white page is not part of the drawing. A fixed 3:4 document is fitted into the available view so rotating or resizing does not stretch or crop your strokes.

### Eraser versus white paint

The eraser removes marks from the stroke layer and reveals the existing background. White is still a normal paint colour: it paints over an image instead of erasing the image. Undo/redo applies to brush and eraser strokes. Changing the background itself is not an undoable stroke operation.

### Saving and importing

On Android 10 / API 29 or later, Save PNG writes a new image to **Pictures/DrawingAndFun** through MediaStore. A pending row is published only after the PNG finishes writing. Existing images are not overwritten. The app shows an inline success or failure message.

On Android 7–9 / API 24–28, Save PNG opens Android's create-document picker so you can choose the destination. No broad storage permission is requested.

Import uses the document picker on all supported Android versions. The app decodes only the selected image, bounds the loaded image to at most 1,600 pixels on its longest side, and stores a private PNG copy for the draft. Orientation is handled with ImageDecoder on newer devices and platform EXIF handling on older devices. Extremely large source images are rejected rather than decoded without bounds. Cancelling selection leaves the drawing unchanged; a failed import keeps the previous drawing and background.

The exported PNG contains the drawing page and background, not the toolbar or status messages. It is a flattened image; importing a previously exported PNG does not recreate its individual editable strokes.

## Draft behavior

The app keeps one local editable draft. Committed strokes, undone strokes, selected colour, brush width, eraser state, and the imported background are restored when the draft is reopened.

The ViewModel retains the current session during activity recreation. Draft writes are queued after changes and flushed when the activity stops. JSON is written through AtomicFile, and background files are referenced only after they have been saved. A failed read shows an error instead of silently replacing the draft. Start a new canvas only if you deliberately want to discard it.

Autosave is best effort: sudden process termination, force-stop, storage failure, or device failure before a queued write completes can lose the newest changes. Export a PNG when you want a separate copy. Only completed strokes are committed; an interrupted gesture is discarded.

New clears the active draft, imported background, and undo/redo history after confirmation. It does not remove exported gallery images. Clearing app storage or uninstalling removes the private draft. Exported images remain wherever you saved them.

## Fixes and improvements

- Replaced direct writes to the public Pictures path with scoped MediaStore export on modern Android and a document-picker fallback on older versions.
- Removed unnecessary media/storage permissions and an unused file provider.
- Removed timing-based gallery scan success checks and fixed progress/error cleanup.
- Moved image decoding and PNG writes off the UI thread.
- Bounded imported image dimensions and handled decoding/memory failures.
- Added real single-tap dots, safe cancellation, and primary-pointer tracking.
- Fixed initial selected colour matching the actual brush colour.
- Preserved brush width and colour on each completed stroke.
- Kept undo/redo history consistent when drawing after an undo.
- Added a real eraser that clears only the stroke layer.
- Replaced view-size-based output with a fixed-size page that preserves its proportions.
- Removed the white overlay that washed out imported photos.
- Added an atomic local draft and state restoration instead of losing all work on recreation.
- Added explicit new-canvas confirmation.
- Used readable text buttons, larger colour targets, and disabled unavailable actions.
- Removed unused Compose/Material UI dependencies. The app still uses native Android views and Canvas.
- Removed ordinary source/configuration comments; retained Gradle wrapper licence notices and its interpreter directive.

## Components

| File | Role |
| --- | --- |
| `MainActivity.kt` | Builds the interface, handles system picker results, brush selection, and new-canvas confirmation. |
| `DrawingView.kt` | Fits the page, handles touch gestures, caches paths, and displays the current strokes. |
| `DrawingModel.kt` | Pure Kotlin stroke state, limits, brush settings, undo, redo, and clear. |
| `DrawingRenderer.kt` | Shared page/background/stroke rendering for the screen and PNG export. |
| `DrawingViewModel.kt` | Session state, background work, draft scheduling, and import/export status. |
| `DrawingStore.kt` | Validated versioned JSON, atomic draft writes, and private image files. |
| `DrawingFiles.kt` | Bounded image loading, orientation handling, MediaStore export, and PNG stream writing. |
| `scripts/capture_screenshots.py` | Development-only screenshot collection while emulator tests run. |

Data flows from a touch gesture to the model, then to the rendered view and queued draft storage. PNG export uses an immutable snapshot so the file represents one consistent drawing state.

Runtime libraries are AndroidX AppCompat, core, activity, and lifecycle. No drawing SDK, image-loading SDK, expression engine, or dependency-injection framework is included. Espresso Intents is used only in tests to supply controlled picker results; it is not packaged as an app feature.

## Build and run

Requirements:

- Android Studio or the Android command-line SDK tools.
- **JDK 17** for Gradle.
- Android SDK Platform **34**, Build Tools, and Platform Tools.
- Android 7.0 / API 24 or later on an emulator or device.

Open this folder in Android Studio, select JDK 17 as the Gradle JDK, sync, and run `app` on your emulator. A physical phone is not required.

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest lintDebug
```

The normal APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Keep your machine's SDK path in the ignored `local.properties` file. The toolchain is Gradle 8.2, Android Gradle Plugin 8.2.2, Kotlin 1.9.10, compile/target SDK 34, and minimum SDK 24.

### Optional fresh build directories

If copied/generated Gradle folders cannot be written on your machine, the project supports building into fresh directories without changing the source:

```sh
./gradlew --project-cache-dir /tmp/drawing-gradle -PbuildRoot=/tmp/drawing-build assembleDebug
```

With that option, the APK is under `/tmp/drawing-build/outputs/apk/debug/`. Omit the flags for the normal project-local output.

## Verification and screenshots

Debug assembly, **6 JVM unit tests**, **6 emulator tests**, and Android lint completed successfully. Lint warnings remain.

The checks cover:

- Dots, stroke bounds, invalid points, immutable snapshots, and drawing/history limits.
- Undo/redo ordering, branching after undo, and tool settings attached to each stroke.
- Erasing to reveal an image rather than painting white.
- Draft persistence, background round trips, and rejection of malformed draft data without resetting it.
- Native touch input, cancelled gestures, brush/colour controls, activity recreation, rotation, relaunch, and confirmed clearing.
- Modern PNG export, complete MediaStore publication, successful decoding, and bounded import dimensions.
- Image selection with controlled picker results and preserving the canvas after a failed import.

Tests use the separate application ID `com.example.drawingandfun.verification`; the normal app remains `com.example.drawingandfun`. Test-only gallery images are removed afterward. Personal drawings/photos are not used as screenshot data.

```sh
./gradlew connectedDebugAndroidTest -PisolatedTests -Pandroid.testInstrumentationRunnerArguments.class=com.example.drawingandfun.DrawingFlowTest,com.example.drawingandfun.DrawingStorageTest
```

To refresh all eight app screenshots, use an API 29+ emulator:

```sh
python3 scripts/capture_screenshots.py
```

If you need separate build/cache directories for the helper:

```sh
DRAWING_CACHE_DIR=/tmp/drawing-gradle DRAWING_BUILD_DIR=/tmp/drawing-build python3 scripts/capture_screenshots.py
```

Run a normal `assembleDebug` without `-PisolatedTests` afterward when preparing the APK for the normal app ID. The Python helper is not part of the Android runtime.

## Privacy and publication

No network, location, or broad photo-library permission is requested. Import accesses a user-selected image, and export happens after tapping Save PNG. Imported pixels and draft strokes stay in app-private files until you deliberately export a copy. Backups/device transfer are disabled.

Draft storage is not an encrypted vault. Exported PNGs are intentionally visible in the destination you choose. The app does not copy the original photo's metadata into its rendered PNG.

Ignore rules exclude local SDK settings, environment files, credentials, signing keys, IDE state, generated outputs, logs, and archives. Review exact staged files before any publication. Browser uploads do not apply `.gitignore`, and ignore rules cannot remove secrets from old Git history.

## Limits

- One editable draft, not a multi-project gallery.
- Up to 500 stored strokes across undo/redo, 60,000 total points, and 2,000 points per stroke. Export and start a new canvas when reaching a limit.
- Fixed 1200 × 1600 output and a light interface; no layers UI, zoom/pan, text tool, shape tool, or pressure-sensitive brushes.
- Very long individual gestures stop collecting new points at the per-stroke limit.
- The API 37 emulator checks do not verify every document-provider UI, Android 7–9 create-document export, older EXIF decoder case, low-memory device, accessibility setup, storage failure, or process interruption.
- Test success does not guarantee the absence of every defect or dependency vulnerability. Store release needs current SDK-policy review and release signing.

The storage approach follows [Android's shared-media guidance](https://developer.android.com/training/data-storage/shared/media).
