<picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/animate-react-native/nitroui-splash-screen/main/docs/banner-dark.png">
  <img alt="nitroui-splash-screen" src="https://raw.githubusercontent.com/animate-react-native/nitroui-splash-screen/main/docs/banner.png">
</picture>

# nitroui-splash-screen

A splash screen for [NitroUI](https://github.com/margelo/nitro-ui) apps: a cover over the
whole app, up from the first line of JavaScript until the app says it's ready. It shows a
colour edge to edge with an image, a title or both in its middle, and fades away when you
hide it.

Built against React Nitro 0.0.1-alpha.17 (NitroUI's name before it was open source). iOS
and Android.

## Install

```sh
bun add github:animate-react-native/nitroui-splash-screen
```

It isn't on npm yet. `bun install` runs `react-nitro prepare`, which finds the module by
its `nitro.json`, generates its bindings and links it into both native projects; there's
nothing to add by hand. Then build the app again (`bun run ios`, `bun run android`).

## Use it

Put it up before the app registers, so it's there before the app's first frame:

```ts
// src/index.tsx
import { registerApp } from 'nitro-ui-renderer'
import { Splash } from 'nitroui-splash-screen'
import { App } from './App'

Splash.show({
  backgroundColor: 0x000000,
  image: 'splash_mark',
  imageWidth: 88,
  title: 'NitroMovies',
})

registerApp(App)
```

Take it down when the first screen has what it needs:

```tsx
import { useEffect } from 'react'
import { Splash } from 'nitroui-splash-screen'

function Home() {
  const { loading } = useData()
  useEffect(() => {
    if (!loading) Splash.hide()
  }, [loading])
  // …
}
```

## API

### `Splash.show(options?)`

Puts the cover up. Does nothing while one is up.

| Option | Type | Default | What it sets |
| --- | --- | --- | --- |
| `backgroundColor` | `number` | `0x000000` | The cover's colour, as `0xRRGGBB`. |
| `image` | `string` | none | An image by name: in the asset catalog on iOS, a drawable (or mipmap) on Android. |
| `resizeMode` | `'contain' \| 'cover' \| 'center'` | `'contain'` | `contain`: `imageWidth` points wide, its height following. `cover`: fills the screen, cropped. `center`: the image's own size. |
| `imageWidth` | `number` | `100` | The image's width in points, for `contain`. Never wider than the screen. |
| `title` | `string` | none | Words under the image, or in the middle when there's no image. White, bold. |
| `breathe` | `boolean` | `true`, `false` for `cover` | The image and the title fade in and out while they wait. Off with Reduce Motion (iOS) or animations turned off (Android). |
| `minimumDuration` | `number` | `0` | The least time it stays up, in seconds. A `hide` that comes sooner waits for it, so a quick start doesn't flash the cover by. |
| `fadeDuration` | `number` | `0.45` | How long `hide` takes to fade it, in seconds, unless `hide` is given its own. |
| `timeout` | `number` | `8` | Seconds before the cover takes itself down if `hide` never comes, so a failed start can't leave the app covered. `0` for never. |

### `Splash.hide(duration?)`

Takes the cover down over `duration` seconds (`fadeDuration` when left out), once it has
been up for its `minimumDuration`: it fades as its middle grows a little. Touches reach the app from the moment the fade starts. `hide(0)` cuts.
Safe to call more than once.

### `Splash.isVisible`

Whether a cover is up, or waiting to go up.

## Set up the native side

The options are read at run time, so the launch screen the system shows before any
JavaScript runs is set by hand. Give it the same colour as `backgroundColor` and the
hand-over can't be seen.

**iOS.** Add a colour set to the asset catalog (here `LaunchBackground`) and name it in
`Info.plist`:

```xml
<key>UILaunchScreen</key>
<dict>
  <key>UIColorName</key>
  <string>LaunchBackground</string>
</dict>
```

**Android.** Set the window's background in the app's theme (`res/values/styles.xml`, and
`values-night` if there is one):

```xml
<item name="android:windowBackground">@android:color/black</item>
```

**The image.** Add it under the same name on both platforms: an image set in the asset
catalog on iOS, a file in `res/drawable-nodpi` (or any `drawable` or `mipmap` folder) on
Android. Android resource names are lower case with underscores, so `splash_mark` works
on both.

## How it works

- **iOS:** a `UIWindow` of its own one level above the app's, under alerts and the status
  bar. If JavaScript starts before a scene has connected, the cover waits for one.
- **Android:** a view added to the window's decor, over the Activity's content. A debug
  build starts JavaScript before the Activity is attached to the renderer, so the cover
  looks again each frame until it is.
- Hiding fades the whole cover and scales its middle to 1.12.

## What it doesn't do

- **Build-time configuration.** Expo's splash screen writes the native launch screen from
  `app.json`. This doesn't: the launch screen's colour is yours to set, and it can't show
  the image before JavaScript runs.
- **Images from the JavaScript bundle.** `image` is the name of a native asset, not a
  `require`d file.
- **Dark and light variants.** One colour and one image. Pick them in JavaScript before
  calling `show` if you need two.
- **Styling the title.** It is white, bold, 30 points.

## Used in

[NitroMovies](https://github.com/catalinmiron/NitroMoviews), where it was written: a settings
screen there changes every option and restarts the app under the splash.

## Tested

On an iOS 26.5 simulator and an Android 15 emulator, in debug builds of NitroMovies, with `contain`, an
image and a title. `cover` and `center` are written and not yet run.

## License

MIT
