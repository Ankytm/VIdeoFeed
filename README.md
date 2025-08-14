### VideoL

Android video feed app using Media3 ExoPlayer with a custom controller that animates in perfect sync with `DefaultTimeBar`.

### What this project does
- **Auto-play feed**: Plays the topmost visible item in a RecyclerView.
- **Shared player**: A single `ExoPlayer` instance is attached to the currently visible `PlayerView`.
- **Custom controller**: Whole controller slides in/out in sync with `DefaultTimeBar` (show: bottom→up, hide: up→down).
- **Fullscreen mode**: Seamless switch to a fullscreen dialog that reuses the same player.
- **Mute toggle**: Global mute state synced between inline and fullscreen controllers.
- **Quality selection**: Lists available video qualities and applies selection via `DefaultTrackSelector`.

### Screenshots
Add screenshots/GIFs to the `screenshots/` directory and they’ll render here:

<img src="screenshots/feed.png" alt="Feed" width="400" />
<img src="screenshots/fullscreen.png" alt="Fullscreen" width="400" />
<img src="screenshots/controller_show.gif" alt="Controller Show" width="400" />
<img src="screenshots/controller_hide.gif" alt="Controller Hide" width="400" />

### Project structure (high-level)
- `app/src/main/java/com/videol/app/player/VideoPlayerManager.kt`: Owns the player, fullscreen flow, quality selection, and controller animations
- `app/src/main/java/com/videol/app/ui/VideoAdapter.kt`: RecyclerView adapter that hosts `PlayerView` items
- `app/src/main/res/layout/view_player_controls.xml`: Custom controller layout; root id must be `exo_controller`
- Other standard Android app files (activities, fragments, themes, drawables)

### Package / namespace
- `applicationId`: `com.videol.app`
- `android.namespace`: `com.videol.app`

### Key implementation notes
- The controller animation is wired per-`PlayerView` and mirrors `DefaultTimeBar` behavior:
  - Show: slide from bottom to up
  - Hide: slide down and set `GONE` at end
  - Duplicate visibility callbacks are ignored to prevent blinking
  - Touch toggling is enabled via `controllerHideOnTouch = true`

### Snippets
Controller animation wiring (excerpt from `VideoPlayerManager.wireControllerAnimation`):

```kotlin
private fun wireControllerAnimation(playerView: PlayerView) {
    val controllerContainer: View? = playerView.findViewById(R.id.exo_controller)
    val slideDurationMs = 200L
    val interpolator = AccelerateDecelerateInterpolator()
    playerView.controllerHideOnTouch = true

    playerView.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
        val last = playerView.getTag(R.id.tag_last_controller_visibility) as? Int
        if (last == visibility) return@ControllerVisibilityListener
        playerView.setTag(R.id.tag_last_controller_visibility, visibility)

        controllerContainer ?: return@ControllerVisibilityListener
        controllerContainer.animate().cancel()

        if (visibility == View.VISIBLE) {
            val h = controllerContainer.height.takeIf { it > 0 } ?: run {
                controllerContainer.post { playerView.setControllerVisibilityListener(this) }
                return@ControllerVisibilityListener
            }
            controllerContainer.translationY = h.toFloat()
            controllerContainer.visibility = View.VISIBLE
            controllerContainer.animate()
                .translationY(0f)
                .setDuration(slideDurationMs)
                .setInterpolator(interpolator)
                .start()
        } else {
            val h = controllerContainer.height
            val target = if (h == 0) controllerContainer.resources.displayMetrics.density * 48 else h.toFloat()
            controllerContainer.visibility = View.VISIBLE
            controllerContainer.translationY = 0f
            controllerContainer.animate()
                .translationY(target)
                .setDuration(slideDurationMs)
                .setInterpolator(interpolator)
                .withEndAction {
                    controllerContainer.visibility = View.GONE
                    controllerContainer.translationY = 0f
                }
                .start()
        }
    })
}
```

Let `PlayerView` handle tap-to-toggle in the feed (excerpt from `VideoAdapter.onBindViewHolder`):

```kotlin
// Sync mute icon on controller
holder.updateMuteIcon(isMuted)
// Let PlayerView handle toggling via controllerHideOnTouch; clear any custom click
holder.playerView.setOnClickListener(null)
```

### Requirements
- Android Studio (Iguana or newer recommended)
- Gradle wrapper included
- Android SDK configured in `local.properties` (not committed)

### Build & run
1. Open the project in Android Studio
2. Let Gradle sync
3. Run the `app` configuration on a device or emulator

### Git setup and push
Run these commands in the project root to create the repo and push (replace YOUR_REPO_URL):

```bash
git init
git add .
git commit -m "Initial commit: VideoL with synchronized controller animations"
git branch -M main
git remote add origin YOUR_REPO_URL
git push -u origin main
```

### Troubleshooting (after package rename)
- If Android Studio tries to launch `{com.example.videol/com.videol.app.MainActivity}`:
  1. Uninstall the old app id from your device/emulator:
     - `adb uninstall com.example.videol`
  2. Clean and reinstall the new package:
     - `./gradlew clean installDebug` (Mac/Linux)
     - `gradlew.bat clean installDebug` (Windows)
  3. In Run/Debug configuration, set Launch Options to "Launch default activity" (do not hardcode the old activity).
  4. Optionally start explicitly:
     - `adb shell am start -n com.videol.app/com.videol.app.MainActivity`

### Notes
- The controller root id must be `exo_controller` in `view_player_controls.xml` for `PlayerView` to manage visibility.
- `tag_controller_animation_wired` and `tag_last_controller_visibility` ids are used as view tags to avoid duplicate wiring and suppress duplicate animations.


