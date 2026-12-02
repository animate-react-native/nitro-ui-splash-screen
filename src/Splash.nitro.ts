import { Android, iOS, type HybridObject } from 'nitro-core'

export * from '#nitro/Splash'

/**
 * How the image is sized. `contain`: `imageWidth` points wide (never wider than the screen),
 * its height following. `cover`: fills the screen, cropped. `center`: its own size.
 */
export type SplashResizeMode = 'contain' | 'cover' | 'center'

export interface SplashConfig {
  /** The cover's colour, 0xRRGGBB. */
  background: number
  /** An image in the app's asset catalog (iOS) or drawables (Android), by name. Empty for none. */
  image: string
  /** The image's width in points, for `contain`. */
  imageWidth: number
  resizeMode: SplashResizeMode
  /** Words under the image, or in the middle when there's none. Empty for none. */
  title: string
  /** Whether the image and the words breathe while they wait. */
  breathe: boolean
  /** Seconds before it takes itself down if nobody hides it. 0 for never. */
  timeout: number
}

/** A cover over the whole app, up from the first line of JavaScript until the app says it's ready. */
@iOS({ language: 'swift', implementation: { className: 'HybridSplash' } })
@Android({ language: 'kotlin', implementation: { className: 'HybridSplash' } })
export declare class Splash extends HybridObject {
  public constructor()
  /** Puts the cover up. Does nothing while one is up. */
  show(config: SplashConfig): void
  /** Takes the cover down over `duration` seconds: it fades as its middle grows a little. */
  hide(duration: number): void
  /** Whether a cover is up, or waiting to go up. */
  readonly isVisible: boolean
}
