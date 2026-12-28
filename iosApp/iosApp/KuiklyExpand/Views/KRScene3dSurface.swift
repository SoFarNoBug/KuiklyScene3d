import Metal
import OpenKuiklyIOSRender
import UIKit

/**
 * iOS KR island: CAMetalLayer host for `KRScene3dSurface`.
 * Full Present pump (IosSurfaces.create → Renderer.renderToSurface) lands with native bridge;
 * this scaffold registers the view name and surfaces props/events for packaging parity.
 */
@objc(KRScene3dSurface)
public final class KRScene3dSurface: KRView {
    private let metalHost = MetalHostView(frame: .zero)
    private var contentId: String = ""
    private var playing: Bool = true
    private var readyFired = false

    @objc public var css_onReady: KuiklyRenderCallback?
    @objc public var css_onError: KuiklyRenderCallback?

    public override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = UIColor(red: 0.05, green: 0.07, blue: 0.09, alpha: 1)
        isOpaque = true
        metalHost.translatesAutoresizingMaskIntoConstraints = false
        addSubview(metalHost)
        NSLayoutConstraint.activate([
            metalHost.leadingAnchor.constraint(equalTo: leadingAnchor),
            metalHost.trailingAnchor.constraint(equalTo: trailingAnchor),
            metalHost.topAnchor.constraint(equalTo: topAnchor),
            metalHost.bottomAnchor.constraint(equalTo: bottomAnchor),
        ])
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    @objc public var css_contentId: NSString? {
        didSet {
            contentId = (css_contentId as String?) ?? ""
        }
    }

    @objc public var css_playing: NSNumber? {
        didSet {
            playing = css_playing?.boolValue ?? true
        }
    }

    public override func didMoveToWindow() {
        super.didMoveToWindow()
        guard window != nil else { return }
        fireReadyOnce()
        css_onError?(
            [
                "code": "IOS_BRIDGE_PENDING",
                "message": "KRScene3dSurface Metal host registered; IosSurfaces pump not wired yet",
            ] as NSDictionary
        )
    }

    private func fireReadyOnce() {
        guard !readyFired else { return }
        readyFired = true
        css_onReady?(["backend": "metal-stub"] as NSDictionary)
    }
}

private final class MetalHostView: UIView {
    override class var layerClass: AnyClass { CAMetalLayer.self }

    var metalLayer: CAMetalLayer { layer as! CAMetalLayer }

    override init(frame: CGRect) {
        super.init(frame: frame)
        metalLayer.pixelFormat = .bgra8Unorm
        metalLayer.framebufferOnly = true
        metalLayer.contentsScale = UIScreen.main.scale
        backgroundColor = .black
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let scale = UIScreen.main.scale
        metalLayer.drawableSize = CGSize(
            width: max(1, bounds.width * scale),
            height: max(1, bounds.height * scale),
        )
    }
}
