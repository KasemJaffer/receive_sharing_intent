## Unreleased

### Consolidated fixes from open pull requests

* **Android**: Copy every `content://` item into the cache directory instead of resolving it to a path (fixes EACCES/"Multiple items" under scoped storage).
* **Android**: Preserve both text and files in a single share (`ACTION_SEND`/`ACTION_SEND_MULTIPLE`).
* **Android**: Report unreadable URIs instead of silently dropping them (`unreadable` media type).
* **Android**: Support `mailto:` shares (`mailto` media type).
* **Android**: Classify PDF, vCard, calendar/vCalendar attachments (`pdf`, `contact`, `calendar`, `calendarText`, `vcalendar`).
* **Android**: Treat text/plain attachments that are files as `file`, not `text`.
* **Android**: Don't abort a share when video metadata can't be read.
* **Android**: `isFile` flag on `SharedMediaFile`.
* **Android security**: Confine shared file cache writes to `cacheDir` (CWE-22); use UUID-suffixed filenames to avoid collisions.
* **iOS**: Don't claim the scene connection for non-share URLs (fixes cold-start deep links).
* **iOS**: Support PDF, vCard, calendar/vCalendar attachments; UUID-suffixed cache filenames; `.file` before `.text`.
* **iOS**: Guard `addApplicationDelegate` against share-extension targets.
* **Dart**: New `SharedMediaType` values and `isFile` field on `SharedMediaFile`.
* **Docs**: README troubleshooting and intent-filter additions.
* **Android**: Keep `compileSdk` at 36 so apps still compiled against Android 36 can depend on this plugin.
* **Android**: Migrate to AGP built-in Kotlin. The library no longer applies the Kotlin Gradle plugin, sets `namespace` and `compileSdk` on the Android extension, and leaves `src/main/kotlin` for the built-in Kotlin compiler so `ReceiveSharingIntentPlugin` is on the app classpath.
* **Android**: Requires Flutter 3.44 / Dart 3.12.

## 1.9.0

### Breaking changes

* **Requires Flutter 3.38 or newer.**
* **iOS**: Apps must now adopt a `SceneDelegate` for the new `UIScene` lifecycle — see the README and the [official guide](https://docs.flutter.dev/release/breaking-changes/uiscenedelegate#migrate-a-flutter-plugin).
* **iOS**: Now uses **Swift Package Manager only** (the CocoaPods podspec was removed). Enable it with `flutter config --enable-swift-package-manager` and link the `receive-sharing-intent` product in your Share Extension.
* **iOS**: The Share Extension compose UI was rebuilt (see below). `presentationAnimationDidFinish()`, `navigationTitle` and `characterLimit` were removed — use the new override hooks instead.
* **iOS**: Minimum deployment target raised to iOS 13.0.

### iOS — new Share Extension compose UI

* `RSIShareViewController` no longer subclasses the deprecated `SLComposeServiceViewController`; it's now a plain `UIViewController` following Apple's modern model.
* `shouldAutoRedirect() == true` (default): no UI is shown — the old flash of the dimmed white system sheet is gone and the extension redirects straight into the host app.
* `shouldAutoRedirect() == false`: a built-in compose sheet (`RSIComposeView`) is shown — a bottom card with a grabber, circular close button, "Send" button, an auto-focused message field and a thumbnail preview of the first shared item. Tapping the dimmed backdrop cancels.
* Customise it by overriding `placeholder`, `sendButtonTitle`, `contentText`, `isContentValid()`, `didSelectPost()`, `didSelectCancel()`, `cancel()` or `saveAndRedirect(message:)`.

### iOS — other

* Adopted Apple's `UIScene` lifecycle: the plugin conforms to `FlutterSceneLifeCycleDelegate`, registers via `addSceneDelegate`, and handles shared URLs through the scene delegate.
* Consolidated into a single `ReceiveSharingIntentPlugin` Swift class (the Objective-C bridge is gone). `SwiftReceiveSharingIntentPlugin` remains as a backward-compatible type alias.

### Android

* Migrated to Flutter's Built-in Kotlin: the plugin no longer applies the Kotlin Gradle Plugin (KGP) itself — Flutter's Gradle plugin applies `kotlin-android` automatically. This silences the upcoming KGP deprecation warning and keeps the plugin building on future Flutter versions.
* Upgraded Android Gradle Plugin to 9.2.1, Gradle to 9.4.1 and Kotlin to 2.4.0.
* Bumped `compileSdk` to 37, raised `minSdk` to 21 and migrated to the modern Kotlin `compilerOptions` DSL (JVM target 17).

## 1.8.1

* Fixed sharing not working on iOS 18

## 1.8.0

* Added support for cached images on iOS such as shared images from a Screenshot.

## 1.7.0

* Added `ReceiveSharingIntent.setMockValues` method to set mock values for testing purposes.
```dart
ReceiveSharingIntent.setMockValues(
      initialMedia: [],
      mediaStream: Stream.empty(),
    );
```
## Breaking change

* Use instance getter i.e. `ReceiveSharingIntent.instance.getInitialMedia()` instead of `ReceiveSharingIntent.getInitialMedia()`

## 1.6.8

* Fix sometimes file doesn't exist error on iOS

## 1.6.7

* Fix sharing url not working on iOS

## 1.6.6

* Fix compatibility issue with Android SDK <33

## 1.6.5

* Update deprecated API usage in Android

## 1.6.4

* Added a flag to disable the automatic closing of the share extension after sharing. 

```swift
class ShareViewController: RSIShareViewController {
    
    // Use this method to return false if you don't want to redirect to host app automatically.
    // Default is true
    override func shouldAutoRedirect() -> Bool {
        return false
    }
    
}
```
* Added new field `message` to the SharedMediaFile class.

## 1.6.3

* Updated readme iOS section, rearranged the steps to properly setup the plugin and added a new step #7

## 1.6.2

* Requires Swift 5.0
* Fix backward compatibility down to iOS 8.0
* Use UTType for iOS 14.0 and above

## 1.6.1

* Stop using UTType because it doesn't exist prior to iOS 14.0

## 1.6.0

### Breaking changes

* All files types now come through `getInitialMedia` and `getMediaStream`
* Your `ShareViewController` class should now inherit from `RSIShareViewController`. Eliminating the
  need to copy the whole class again. Please check the example project for more details.
* Removed `getInitialText`, `getInitialTextAsUri`, `getTextStream` and `getTextStreamAsUri` methods.
  Please use `getInitialMedia` and `getMediaStream` instead.

## 1.5.4

* Fix broken links in readme

## 1.5.3

* Update readme
* Code refactor, remove unnecessary semicolon and initialization of optional fields

## 1.5.2

* Fix wrong file path on iOS

## 1.5.1

* Update plugin's iOS build version

## 1.5.0

* Add support for custom group ID for iOS
* Update android gradle build tools to 7.3.1
* Replace deprecated jcenter with mavenCentral
* Update android to use compileSdkVersion 34

## 1.4.5

* Update android to use compileSdkVersion 30

## 1.4.4

* Enabled null safety
* Fix frozen app after sharing. Fix requires you to update your Sharing Extension Class (Check example project)
* Fix regression regarding link propagation

## 1.4.3

* Fix suppressed link propagation to other modules on iOS

## 1.4.2

* Migrate to flutter android embedding v2
* Fix crash while getting raw files path on Android

## 1.4.1

* Preserve original file name

Note. Updating your Sharing Extension Class is required (please check that in the example project)

## 1.4.0

* Added support for sharing any type of file

# Breaking changes

* In your project `ios/Runner/Info.plist` please change 'SharePhotos' to 'ShareMedia' as follows
```xml
    <key>CFBundleURLSchemes</key>
    <array>
    	<string>ShareMedia</string>
```

## 1.3.3

* Fixed the >= 4.2 Swift compiler parsing errors

## 1.3.2

* Fix Some photos and videos have wrong extension names
* Fix sharing dialog doesn't close properly

Note. Both fixes require you to update your Sharing Extension Class (please check that in the example project)

## 1.3.1+1

* Remove unnecessary code

## 1.3.1

* Fixed iOS 13 bugs

## 1.3.0

* Video support. 

# Breaking changes
### Updated
* `ShareViewController.swift` Please copy the whole class again as there are many code changes.
* `getInitialImage` changed to `getInitialMedia` for images and videos
* `getImageStream` changed to `getMediaStream` for images and videos
* both `getInitialMedia` and `getMediaStream` now return video duration and thumbnail along with the shared file path

### Removed
* `getInitialImageAsUri`
* `getImageStreamAsUri`

## 1.2.0+1

* New method added to reset the already consumed callbacks

## 1.1.5

* Example project updated. Check the method [handleImages] in example/Sharing Extension/ShareViewController.swift
* Fix some images are not successfully shared on iOS

## 1.1.4

* Add screen recorded demo

## 1.1.3

* Fix sharing image does not work sometimes on iOS and on Android when sharing from google photos (cloud)

## 1.1.2

* Return absolute path for images instead of a reference that can be used directly with File.dart
* Refactor code

## 1.0.1

* Bug fixes and updated api name

## 1.0.0

* Add support for urls

## 0.9.2

* Remove un-necessary jar libraries

## 0.9.1

* Fix issue where sharing in iOS simulator does not work
