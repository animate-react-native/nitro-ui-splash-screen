import { Splash as NativeSplash, type SplashResizeMode } from './Splash.nitro'

export type { SplashResizeMode }

const native = new NativeSplash()

export type SplashOptions = {
  /** The cover's colour, 0xRRGGBB. Use the launch screen's, so one hands over to the other unseen. Black by default. */
  backgroundColor?: number
  /** An image in the app's asset catalog (iOS) or drawables (Android), by name. */
  image?: string
  /** The image's width in points when `resizeMode` is `contain`. 100 by default. */
  imageWidth?: number
  /**
   * `contain` (the default): `imageWidth` points wide, its height following. `cover`: fills
   * the screen, cropped. `center`: the image's own size.
   */
  resizeMode?: SplashResizeMode
  /** Words under the image, or in the middle when there's none. */
  title?: string
  /** Whether the image and the words breathe while they wait. On by default, off for `cover`. */
  breathe?: boolean
  /**
   * The least time it stays up, in seconds: a `hide` that comes sooner waits for it, so a
   * quick start doesn't flash the cover by. 0 by default.
   */
  minimumDuration?: number
  /** How long `hide` takes to fade it, in seconds, unless `hide` is given its own. 0.45 by default. */
  fadeDuration?: number
  /** Seconds before it takes itself down when `hide` never comes. 8 by default, 0 for never. */
  timeout?: number
}

/** The cover that's up: when it may go at the earliest, and how. */
let current: { earliest: number; fade: number } | null = null
let waiting: ReturnType<typeof setTimeout> | null = null

export const Splash = {
  /**
   * Puts the cover up over the whole app. Call it before `registerApp`, so it's there
   * before the app's first frame.
   */
  show({
    backgroundColor = 0x000000,
    image = '',
    imageWidth = 100,
    resizeMode = 'contain',
    title = '',
    breathe,
    minimumDuration = 0,
    fadeDuration = 0.45,
    timeout = 8,
  }: SplashOptions = {}) {
    if (native.isVisible) return
    if (waiting !== null) clearTimeout(waiting)
    waiting = null
    current = { earliest: performance.now() + minimumDuration * 1000, fade: fadeDuration }
    native.show({
      background: backgroundColor,
      image,
      imageWidth,
      resizeMode,
      title,
      breathe: breathe ?? resizeMode !== 'cover',
      // Never sooner than the least time it was asked to stay.
      timeout: timeout > 0 ? Math.max(timeout, minimumDuration + 0.5) : 0,
    })
  },
  /**
   * Takes it down, fading over `duration` seconds (`fadeDuration` when left out), once it
   * has been up for its `minimumDuration`. Safe to call more than once.
   */
  hide(duration?: number) {
    const cover = current
    const fade = duration ?? cover?.fade ?? 0.45
    const wait = cover ? cover.earliest - performance.now() : 0
    if (waiting !== null) clearTimeout(waiting)
    waiting = null
    if (wait <= 0) {
      current = null
      native.hide(fade)
      return
    }
    waiting = setTimeout(() => {
      waiting = null
      current = null
      native.hide(fade)
    }, wait)
  },
  /** Whether a cover is up. */
  get isVisible() {
    return native.isVisible
  },
}
