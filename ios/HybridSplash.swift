internal import NitroModules
internal import UIKit

/// A cover over the app: a window of its own above the app's, a colour edge to edge with
/// an image, words or both in its middle. JavaScript puts it up as it starts and takes it
/// down once its first screen is ready.
final class HybridSplash: HybridSplashSpec {
  var isVisible: Bool { SplashCover.shared.isVisible }

  func show(config: SplashConfig) throws {
    SplashCover.shared.show(config)
  }

  func hide(duration: Double) throws {
    SplashCover.shared.hide(duration: duration)
  }
}

private final class SplashCover {
  static let shared = SplashCover()

  private var window: UIWindow?
  /// The image and the words: what breathes, and grows a little as the cover goes.
  private var middle: UIView?
  /// What to put up once there's a scene: JavaScript can start before one has connected.
  private var waiting: SplashConfig?
  private var observers: [NSObjectProtocol] = []
  /// Counts covers, so an old cover's timeout doesn't take a newer one down.
  private var generation = 0

  var isVisible: Bool { window != nil || waiting != nil }

  func show(_ config: SplashConfig) {
    guard !isVisible else { return }
    generation += 1
    let current = generation
    if config.timeout > 0 {
      DispatchQueue.main.asyncAfter(deadline: .now() + config.timeout) { [weak self] in
        guard let self, self.generation == current else { return }
        self.hide(duration: 0.3)
      }
    }
    if let scene = Self.scene() {
      install(in: scene, config)
      return
    }
    waiting = config
    for name in [UIScene.willConnectNotification, UIScene.didActivateNotification] {
      observers.append(
        NotificationCenter.default.addObserver(forName: name, object: nil, queue: .main) { [weak self] note in
          guard let self, let pending = self.waiting, let scene = note.object as? UIWindowScene else { return }
          self.stopWaiting()
          self.install(in: scene, pending)
        })
    }
  }

  func hide(duration: Double) {
    generation += 1
    stopWaiting()
    guard let window else { return }
    let middle = self.middle
    self.window = nil
    self.middle = nil
    // Touches go to the app from the moment it starts to show.
    window.isUserInteractionEnabled = false
    middle?.layer.removeAllAnimations()
    UIView.animate(
      withDuration: max(0, duration), delay: 0, options: [.curveEaseOut, .beginFromCurrentState],
      animations: {
        window.alpha = 0
        middle?.transform = CGAffineTransform(scaleX: 1.12, y: 1.12)
      },
      completion: { _ in
        window.isHidden = true
        window.rootViewController = nil
      })
  }

  private func stopWaiting() {
    waiting = nil
    observers.forEach(NotificationCenter.default.removeObserver)
    observers = []
  }

  private func install(in scene: UIWindowScene, _ config: SplashConfig) {
    let controller = SplashController()
    let root: UIView = controller.view
    root.backgroundColor = Self.color(config.background)
    root.clipsToBounds = true

    let image = config.image.isEmpty ? nil : UIImage(named: config.image)
    let fills = image != nil && config.resizeMode == .cover
    if fills, let image {
      let picture = UIImageView(image: image)
      picture.contentMode = .scaleAspectFill
      picture.frame = root.bounds
      picture.autoresizingMask = [.flexibleWidth, .flexibleHeight]
      root.addSubview(picture)
    }

    let stack = UIStackView()
    stack.axis = .vertical
    stack.alignment = .center
    stack.spacing = 18
    stack.translatesAutoresizingMaskIntoConstraints = false
    root.addSubview(stack)
    NSLayoutConstraint.activate([
      stack.centerXAnchor.constraint(equalTo: root.centerXAnchor),
      stack.centerYAnchor.constraint(equalTo: root.centerYAnchor),
      stack.widthAnchor.constraint(lessThanOrEqualTo: root.widthAnchor, constant: -48),
    ])

    if !fills, let image, image.size.width > 0 {
      let picture = UIImageView(image: image)
      picture.contentMode = .scaleAspectFit
      picture.translatesAutoresizingMaskIntoConstraints = false
      // Its size is the asked width's to set, not the image's own pixels'.
      for axis in [NSLayoutConstraint.Axis.horizontal, .vertical] {
        picture.setContentCompressionResistancePriority(.defaultLow, for: axis)
        picture.setContentHuggingPriority(.defaultLow, for: axis)
      }
      let width = config.resizeMode == .center ? image.size.width : CGFloat(max(1, config.imageWidth))
      let widest = picture.widthAnchor.constraint(equalToConstant: width)
      // Gives way on a screen narrower than the image.
      widest.priority = .defaultHigh
      NSLayoutConstraint.activate([
        widest,
        picture.heightAnchor.constraint(equalTo: picture.widthAnchor, multiplier: image.size.height / image.size.width),
      ])
      stack.addArrangedSubview(picture)
    }

    if !config.title.isEmpty {
      let label = UILabel()
      label.text = config.title
      label.textColor = .white
      label.font = .systemFont(ofSize: 30, weight: .bold)
      label.textAlignment = .center
      label.adjustsFontSizeToFitWidth = true
      label.minimumScaleFactor = 0.6
      stack.addArrangedSubview(label)
    }

    if config.breathe, !UIAccessibility.isReduceMotionEnabled {
      let breathe = CABasicAnimation(keyPath: "opacity")
      breathe.fromValue = 1
      breathe.toValue = 0.45
      breathe.duration = 0.9
      breathe.autoreverses = true
      breathe.repeatCount = .infinity
      breathe.timingFunction = CAMediaTimingFunction(name: .easeInEaseOut)
      stack.layer.add(breathe, forKey: "breathe")
    }

    let window = UIWindow(windowScene: scene)
    // Above the app's window, under alerts and the status bar.
    window.windowLevel = .normal + 1
    window.rootViewController = controller
    window.isHidden = false
    self.window = window
    self.middle = stack
  }

  private static func color(_ value: Double) -> UIColor {
    let rgb = UInt32(max(0, min(Double(0xFFFFFF), value)))
    return UIColor(
      red: CGFloat((rgb >> 16) & 0xFF) / 255, green: CGFloat((rgb >> 8) & 0xFF) / 255,
      blue: CGFloat(rgb & 0xFF) / 255, alpha: 1)
  }

  private static func scene() -> UIWindowScene? {
    let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
    return scenes.first { $0.activationState == .foregroundActive } ?? scenes.first
  }
}

private final class SplashController: UIViewController {
  override var preferredStatusBarStyle: UIStatusBarStyle { .lightContent }
}
